package com.kasa.merkez

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings as AS
import androidx.compose.runtime.mutableStateMapOf
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.concurrent.ConcurrentHashMap

// ============================ Görev durumu (arayüz için) ============================
object Jobs {
    /** paket → "İndiriliyor %42" gibi durum metni */
    val status = mutableStateMapOf<String, String>()
    val progress = mutableStateMapOf<String, Float>()
    @Volatile var syncing = false
}

// ============================ Kurulum ============================
object Installer {
    private val waits = ConcurrentHashMap<Int, CompletableDeferred<Pair<Boolean, String?>>>()

    fun canInstall(ctx: Context) = ctx.packageManager.canRequestPackageInstalls()
    fun askPermission(ctx: Context) = runCatching { ctx.startActivity(Intent(AS.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

    /** APK'yi kurar, kullanıcının onayını ve sonucu bekler. */
    suspend fun install(ctx: Context, f: File): Pair<Boolean, String?> {
        val pi = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        if (Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        val id = pi.createSession(params)
        val wait = CompletableDeferred<Pair<Boolean, String?>>(); waits[id] = wait
        withContext(Dispatchers.IO) {
            pi.openSession(id).use { s ->
                s.openWrite("base.apk", 0, f.length()).use { out -> f.inputStream().use { it.copyTo(out, 1 shl 16) }; s.fsync(out) }
                val flags = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
                s.commit(PendingIntent.getBroadcast(ctx, id, Intent(ctx, InstallReceiver::class.java).setPackage(ctx.packageName).putExtra("sid", id), flags or PendingIntent.FLAG_UPDATE_CURRENT).intentSender)
            }
        }
        return withTimeoutOrNull(15 * 60_000L) { wait.await() } ?: (false to "Kurulum zaman aşımına uğradı")
    }

    fun result(id: Int, ok: Boolean, msg: String?) { waits.remove(id)?.complete(ok to msg) }

    /** Paket kurucusu yoksa/başarısızsa yedek yol: sistem kurulum ekranı. */
    fun viaIntent(ctx: Context, f: File) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getIntExtra("sid", intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1))
        when (val st = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -999)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION") val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let { runCatching { ctx.startActivity(it) }.onFailure { Installer.result(id, false, "Kurulum ekranı açılamadı") } }
            }
            PackageInstaller.STATUS_SUCCESS -> Installer.result(id, true, null)
            else -> {
                val m = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Installer.result(id, false, when (st) {
                    PackageInstaller.STATUS_FAILURE_ABORTED -> "Kurulum iptal edildi"
                    PackageInstaller.STATUS_FAILURE_CONFLICT -> "İmza uyuşmuyor ya da çakışma var — eski sürümü kaldırıp tekrar dene"
                    PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "Bu telefonla uyumsuz"
                    PackageInstaller.STATUS_FAILURE_STORAGE -> "Yeterli depolama alanı yok"
                    else -> "Kurulum başarısız" + (m?.let { ": $it" } ?: "")
                })
            }
        }
    }
}

// ============================ Eşitleme ============================
object Sync {
    private val mutex = Mutex()
    private fun cache(ctx: Context) = File(ctx.cacheDir, "apk").apply { mkdirs() }
    private fun owner() = Token.login ?: OWNER

    fun online(ctx: Context): Boolean {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        val nc = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        if (!nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
        return !Store.s.wifiOnly || nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    /** Anahtar varsa giriş adını öğren ve kasa deposunu hazırla. */
    fun connect(): String {
        val l = GitHub.me(); Token.login = l
        GitHub.ensureRepo(l, Store.s.repo)
        return l
    }

    /** Tüm uygulamaların uzak durumunu yenile; açıksa yeni sürümleri ve yüklü APK'leri kasaya kopyala. */
    suspend fun run(ctx: Context, mirror: Boolean = Store.s.autoMirror): Int = mutex.withLock {
        withContext(Dispatchers.IO) {
            Jobs.syncing = true
            var copied = 0
            try {
                if (!online(ctx)) { Store.log("Eşitleme atlandı: uygun bağlantı yok", false); return@withContext 0 }
                val vault = Token.has && runCatching { if (Token.login == null) connect() else Token.login!! }.onFailure { Store.log("Kasa bağlantısı: ${it.message}", false) }.isSuccess
                for (a in Store.apps()) {
                    var rem = Remote(a.pkg, checked = now())
                    try {
                        val pub = a.repo?.let { GitHub.latestPublic(it) }
                        var list = if (vault) GitHub.vaultList(owner(), Store.s.repo, a.pkg) else emptyList()
                        rem = rem.copy(pub = pub, vault = list)
                        if (vault && mirror) {
                            val top = list.firstOrNull()?.version
                            // 1) yeni yayımlanan sürümü kasaya kopyala
                            if (pub != null && list.none { it.version == pub.version } && (top == null || !newer(top, pub.version))) {
                                Jobs.status[a.pkg] = "Kasaya kopyalanıyor"
                                val f = GitHub.download(pub, File(cache(ctx), "${a.pkg}_${pub.version}.apk")) { Jobs.progress[a.pkg] = it * 0.5f }
                                GitHub.vaultUpload(owner(), Store.s.repo, a.pkg, a.name, pub.version, f) { Jobs.progress[a.pkg] = 0.5f + it * 0.5f }
                                Store.log("${a.name} ${pub.version} kasaya kaydedildi"); copied++
                                list = GitHub.vaultList(owner(), Store.s.repo, a.pkg)
                            }
                            // 2) yüklü sürüm kasada yoksa telefondan yedekle (deposu olmayanlar için asıl yol)
                            val iv = Installed.version(ctx, a.pkg)
                            if (Store.s.backupInstalled && iv != null && list.none { it.version == iv } && (list.firstOrNull()?.let { !newer(it.version, iv) } ?: true)) {
                                Installed.apk(ctx, a.pkg)?.let { f ->
                                    Jobs.status[a.pkg] = "Telefondan yedekleniyor"
                                    GitHub.vaultUpload(owner(), Store.s.repo, a.pkg, a.name, iv, f) { Jobs.progress[a.pkg] = it }
                                    Store.log("${a.name} $iv telefondan kasaya yedeklendi"); copied++
                                    list = GitHub.vaultList(owner(), Store.s.repo, a.pkg)
                                }
                            }
                            rem = rem.copy(vault = list)
                        }
                    } catch (e: Exception) {
                        rem = rem.copy(pub = Store.remote(a.pkg)?.pub ?: rem.pub, vault = Store.remote(a.pkg)?.vault ?: rem.vault, error = e.message ?: e.javaClass.simpleName)
                    } finally { Jobs.status.remove(a.pkg); Jobs.progress.remove(a.pkg) }
                    Store.putRemote(rem)
                }
                Store.update { it.copy(lastSync = now()) }
                cache(ctx).listFiles()?.filter { now() - it.lastModified() > 3 * 86_400_000L }?.forEach { it.delete() }
                notifyUpdates(ctx)
            } finally { Jobs.syncing = false }
            copied
        }
    }

    /** Bir uygulamanın kurulabilecek en yeni sürümü (herkese açık ya da kasa). */
    fun latest(pkg: String): Rel? {
        val r = Store.remote(pkg) ?: return null
        val v = r.vault.firstOrNull()
        return when { r.pub == null -> v; v == null -> r.pub; newer(v.version, r.pub.version) -> v; else -> r.pub }
    }

    fun state(ctx: Context, pkg: String): AppState {
        val iv = Installed.version(ctx, pkg); val l = latest(pkg)
        return when {
            iv == null && l == null -> AppState.UNAVAILABLE
            iv == null -> AppState.NOT_INSTALLED
            l != null && newer(l.version, iv) -> AppState.UPDATE
            else -> AppState.CURRENT
        }
    }

    /** İndir → imzayı denetle → kur. */
    suspend fun install(ctx: Context, a: AppDef, r: Rel): String? = withContext(Dispatchers.IO) {
        try {
            if (!Installer.canInstall(ctx)) { Installer.askPermission(ctx); return@withContext "Önce \"bilinmeyen uygulamaları yükle\" iznini ver, sonra tekrar dokun" }
            Jobs.status[a.pkg] = "İndiriliyor"
            val f = GitHub.download(r, File(cache(ctx), "${a.pkg}_${r.version}.apk")) { Jobs.progress[a.pkg] = it }
            val (apkPkg, _) = Installed.archivePkg(ctx, f) ?: return@withContext "İndirilen dosya geçerli bir APK değil"
            if (apkPkg != a.pkg) return@withContext "Dosya başka bir uygulamaya ait ($apkPkg)"
            val cur = Installed.certs(Installed.info(ctx, a.pkg))
            if (cur.isNotEmpty() && cur.intersect(Installed.archiveCerts(ctx, f)).isEmpty())
                return@withContext "İmza farklı: yüklü ${a.name} başka bir anahtarla imzalanmış. Güncellemek için önce kaldırman gerekir (verileri silinir)."
            if (a.pkg == ctx.packageName) Store.log("Kasa kendini güncelliyor → ${r.version}")
            Jobs.status[a.pkg] = "Kuruluyor"; Jobs.progress.remove(a.pkg)
            val (ok, msg) = runCatching { Installer.install(ctx, f) }.getOrElse { Installer.viaIntent(ctx, f); true to null }
            if (ok) { Store.log("${a.name} ${r.version} kuruldu"); null } else { Store.log("${a.name}: $msg", false); msg }
        } catch (e: Exception) { Store.log("${a.name}: ${e.message}", false); e.message ?: "Hata" }
        finally { Jobs.status.remove(a.pkg); Jobs.progress.remove(a.pkg) }
    }

    /** Elle kasaya yedekle. */
    suspend fun backupNow(ctx: Context, a: AppDef): String? = withContext(Dispatchers.IO) {
        try {
            if (!Token.has) return@withContext "Önce Ayarlar'dan GitHub kasasını bağla"
            if (Token.login == null) connect()
            val iv = Installed.version(ctx, a.pkg) ?: return@withContext "Uygulama yüklü değil"
            val f = Installed.apk(ctx, a.pkg) ?: return@withContext "Bu uygulama bölünmüş APK olarak yüklü; tek dosya yedeklenemiyor"
            Jobs.status[a.pkg] = "Kasaya yükleniyor"
            GitHub.vaultUpload(Token.login!!, Store.s.repo, a.pkg, a.name, iv, f) { Jobs.progress[a.pkg] = it }
            Store.putRemote((Store.remote(a.pkg) ?: Remote(a.pkg)).copy(vault = GitHub.vaultList(Token.login!!, Store.s.repo, a.pkg), checked = now()))
            Store.log("${a.name} $iv kasaya yedeklendi"); null
        } catch (e: Exception) { Store.log("${a.name} yedeklenemedi: ${e.message}", false); e.message }
        finally { Jobs.status.remove(a.pkg); Jobs.progress.remove(a.pkg) }
    }

    private fun notifyUpdates(ctx: Context) {
        if (!Store.s.notifyUpdates) return
        val ups = Store.apps().filter { state(ctx, it.pkg) == AppState.UPDATE }
        val key = ups.joinToString { "${it.pkg}:${latest(it.pkg)?.version}" }
        if (ups.isEmpty() || key in Store.data.notified) return
        Store.update { it.copy(notified = (it.notified + key).takeLast(30)) }
        Notif.post(ctx, 1, "${ups.size} güncelleme hazır", ups.joinToString { "${it.name} ${latest(it.pkg)?.version}" })
    }

    fun schedule(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(ctx, 7, Intent(ctx, SyncReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        am.cancel(pi)
        if (Store.s.autoSync) am.setInexactRepeating(AlarmManager.RTC, now() + AlarmManager.INTERVAL_HOUR, 3 * AlarmManager.INTERVAL_HOUR, pi)
    }
}

enum class AppState(val label: String) { CURRENT("Güncel"), UPDATE("Güncelleme var"), NOT_INSTALLED("Yüklü değil"), UNAVAILABLE("Henüz yayın yok") }

class SyncReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Store.init(ctx)
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) { Sync.schedule(ctx); if (intent.action == Intent.ACTION_BOOT_COMPLETED) return }
        val p = goAsync()
        CoroutineScope(Dispatchers.IO).launch { try { runCatching { Sync.run(ctx) } } finally { p.finish() } }
    }
}

object Notif {
    fun channels(ctx: Context) = ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("upd", "Güncellemeler", NotificationManager.IMPORTANCE_DEFAULT))
    fun post(ctx: Context, id: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val pi = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
        runCatching { NotificationManagerCompat.from(ctx).notify(id, NotificationCompat.Builder(ctx, "upd").setSmallIcon(R.drawable.ic_notif).setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text)).setContentIntent(pi).setAutoCancel(true).setColor(0xFFF5B14C.toInt()).build()) }
    }
}
