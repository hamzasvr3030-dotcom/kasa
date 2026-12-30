package com.kasa.merkez

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings as AS
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.work.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

// ============================ Görev durumu (arayüz için) ============================
object Jobs {
    val status = mutableStateMapOf<String, String>()
    val progress = mutableStateMapOf<String, Float>()
    var syncing by mutableStateOf(false)
}

// ============================ Canlı kurulum adımları ============================
enum class StepState { WAIT, RUN, OK, FAIL, SKIP }
class Step(val title: String) { var state by mutableStateOf(StepState.WAIT); var detail by mutableStateOf("") }

/** Bir kurulumun canlı akışı: İndirme → SHA-256 → imza → kurulum → açılış testi. */
class Flow(val app: AppDef, val rel: Rel, val from: String?) {
    val steps = listOf(Step("İndirme"), Step("SHA-256 doğrulama"), Step("İmza denetimi"), Step("Kurulum"), Step("Açılış testi"))
    var progress by mutableStateOf(0f)
    var done by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var rollback by mutableStateOf<String?>(null)    // geri dönülebilecek sürüm
    var rolledBack by mutableStateOf(false)
    val log = mutableStateListOf<String>()
}

object Flows {
    var current by mutableStateOf<Flow?>(null)
}

// ============================ Kurulum ============================
object Installer {
    private val waits = ConcurrentHashMap<Int, CompletableDeferred<Pair<Boolean, String?>>>()

    fun canInstall(ctx: Context) = ctx.packageManager.canRequestPackageInstalls()
    fun askPermission(ctx: Context) = runCatching { ctx.startActivity(Intent(AS.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

    /** APK'yi kurar, kullanıcının onayını (gerekirse) ve sonucu bekler. */
    suspend fun install(ctx: Context, f: File, silent: Boolean = false): Pair<Boolean, String?> {
        val pi = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        if (Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        val id = pi.createSession(params)
        val wait = CompletableDeferred<Pair<Boolean, String?>>(); waits[id] = wait
        withContext(Dispatchers.IO) {
            pi.openSession(id).use { s ->
                s.openWrite("base.apk", 0, f.length()).use { out -> f.inputStream().use { it.copyTo(out, 1 shl 16) }; s.fsync(out) }
                val flags = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
                s.commit(PendingIntent.getBroadcast(ctx, id, Intent(ctx, InstallReceiver::class.java).setPackage(ctx.packageName).putExtra("sid", id).putExtra("silent", silent), flags or PendingIntent.FLAG_UPDATE_CURRENT).intentSender)
            }
        }
        return withTimeoutOrNull(15 * 60_000L) { wait.await() } ?: (false to "Kurulum zaman aşımına uğradı")
    }

    suspend fun uninstall(ctx: Context, pkg: String): Pair<Boolean, String?> {
        val id = -(pkg.hashCode() and 0x7fffffff) - 1
        val wait = CompletableDeferred<Pair<Boolean, String?>>(); waits[id] = wait
        val flags = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        ctx.packageManager.packageInstaller.uninstall(pkg, PendingIntent.getBroadcast(ctx, id, Intent(ctx, InstallReceiver::class.java).setPackage(ctx.packageName).putExtra("sid", id), flags or PendingIntent.FLAG_UPDATE_CURRENT).intentSender)
        return withTimeoutOrNull(5 * 60_000L) { wait.await() } ?: (false to "Kaldırma zaman aşımına uğradı")
    }

    fun result(id: Int, ok: Boolean, msg: String?) { waits.remove(id)?.complete(ok to msg) }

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
                if (intent.getBooleanExtra("silent", false)) { Installer.result(id, false, "Onay gerekiyor"); return }
                @Suppress("DEPRECATION") val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let { runCatching { ctx.startActivity(it) }.onFailure { Installer.result(id, false, "Kurulum ekranı açılamadı") } }
            }
            PackageInstaller.STATUS_SUCCESS -> Installer.result(id, true, null)
            else -> {
                val m = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Installer.result(id, false, when (st) {
                    PackageInstaller.STATUS_FAILURE_ABORTED -> "İşlem iptal edildi"
                    PackageInstaller.STATUS_FAILURE_CONFLICT -> "İmza uyuşmuyor ya da çakışma var"
                    PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "Bu telefonla uyumsuz"
                    PackageInstaller.STATUS_FAILURE_STORAGE -> "Yeterli depolama alanı yok"
                    else -> "Başarısız" + (m?.let { ": $it" } ?: "")
                })
            }
        }
    }
}

// ============================ Eşitleme ============================
object Sync {
    private val mutex = Mutex()
    fun cache(ctx: Context) = File(ctx.cacheDir, "apk").apply { mkdirs() }
    fun owner() = Token.login ?: OWNER

    fun online(ctx: Context, wifiOnly: Boolean = Store.s.wifiOnly): Boolean {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        val nc = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        if (!nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
        return !wifiOnly || nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    fun connect(): String {
        val l = GitHub.me(); Token.login = l
        GitHub.ensureRepo(l, Store.s.repo)
        return l
    }

    /** Tüm uygulamaların uzak durumunu yenile; yeni sürümleri ve yüklü APK'leri kasaya kopyala; çökmeleri issue yap; derleme ve depo durumunu al. */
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
                        val all = a.repo?.let { GitHub.releases(it, a.etiket) } ?: emptyList()
                        val pub = all.firstOrNull { !it.pre }
                        var list = if (vault) GitHub.vaultList(owner(), Store.s.repo, a.pkg) else emptyList()
                        rem = rem.copy(pub = pub, all = all, vault = list)
                        if (vault && mirror) {
                            val top = list.firstOrNull()?.version
                            if (pub != null && list.none { it.version == pub.version } && (top == null || !newer(top, pub.version))) {
                                Jobs.status[a.pkg] = "Kasaya kopyalanıyor"
                                val f = GitHub.download(pub, File(cache(ctx), "${a.pkg}_${pub.version}.apk")) { Jobs.progress[a.pkg] = it * 0.5f }
                                GitHub.vaultUpload(owner(), Store.s.repo, a.pkg, a.name, pub.version, f) { Jobs.progress[a.pkg] = 0.5f + it * 0.5f }
                                Store.log("${a.name} ${pub.version} kasaya kaydedildi", pkg = a.pkg); copied++
                                list = GitHub.vaultList(owner(), Store.s.repo, a.pkg)
                            }
                            val iv = Installed.version(ctx, a.pkg)
                            if (Store.s.backupInstalled && iv != null && list.none { it.version == iv } && (list.firstOrNull()?.let { !newer(it.version, iv) } ?: true)) {
                                Installed.apk(ctx, a.pkg)?.let { f ->
                                    Jobs.status[a.pkg] = "Telefondan yedekleniyor"
                                    GitHub.vaultUpload(owner(), Store.s.repo, a.pkg, a.name, iv, f) { Jobs.progress[a.pkg] = it }
                                    Store.log("${a.name} $iv telefondan kasaya yedeklendi", pkg = a.pkg); copied++
                                    list = GitHub.vaultList(owner(), Store.s.repo, a.pkg)
                                }
                            }
                            rem = rem.copy(vault = list)
                        }
                    } catch (e: Exception) {
                        val old = Store.remote(a.pkg)
                        rem = rem.copy(pub = old?.pub ?: rem.pub, all = old?.all ?: rem.all, vault = old?.vault ?: rem.vault, error = e.message ?: e.javaClass.simpleName)
                    } finally { Jobs.status.remove(a.pkg); Jobs.progress.remove(a.pkg) }
                    Store.putRemote(rem)
                }
                // derleme durumu (GitHub Actions)
                val runs = Store.apps().mapNotNull { it.repo }.distinct().mapNotNull { r -> runCatching { GitHub.lastRun(r) }.getOrNull() }
                Store.update { it.copy(builds = runs) }
                if (vault) {
                    runCatching { GitHub.vaultUsage(owner(), Store.s.repo) }.onSuccess { (b, _) -> Store.update { it.copy(vaultBytes = b) } }
                    Eco.pushCrashes(ctx)
                    runCatching { Vault.refreshList() }
                }
                Store.update { it.copy(lastSync = now(), scoreHistory = (it.scoreHistory + Eco.score(ctx).value).takeLast(30)) }
                cache(ctx).listFiles()?.filter { it.isFile && now() - it.lastModified() > 3 * 86_400_000L }?.forEach { it.delete() }
                notifyUpdates(ctx)
                Widgets.refresh(ctx)
            } finally { Jobs.syncing = false }
            copied
        }
    }

    /** Uygulamanın seçili kanalındaki sürümler (yeniden eskiye). */
    fun channelReleases(pkg: String): List<Rel> {
        val r = Store.remote(pkg) ?: return emptyList()
        val ch = Store.channel(pkg)
        val pubs = r.all.ifEmpty { listOfNotNull(r.pub) }.filter { rel ->
            when (ch) {
                Channel.STABLE -> !rel.pre
                Channel.BETA -> !rel.pre || Regex("beta|rc", RegexOption.IGNORE_CASE).containsMatchIn(rel.tag)
                Channel.EXP -> true
            }
        }
        return pubs
    }

    /** Bir uygulamanın kurulabilecek en yeni sürümü (seçili kanal ya da kasa). */
    fun latest(pkg: String): Rel? {
        val r = Store.remote(pkg) ?: return null
        val p = channelReleases(pkg).firstOrNull()
        val v = r.vault.firstOrNull()
        return when { p == null -> v; v == null -> p; newer(v.version, p.version) -> v; else -> p }
    }

    fun state(ctx: Context, pkg: String): AppState {
        val iv = Installed.version(ctx, pkg); val l = latest(pkg)
        return when {
            iv == null && l == null -> AppState.UNAVAILABLE
            iv == null -> AppState.NOT_INSTALLED
            l != null && newer(l.version, iv) -> AppState.UPDATE
            Store.remote(pkg)?.let { it.pub == null && it.all.isEmpty() && it.vault.isNotEmpty() } == true -> AppState.BACKUP_ONLY
            else -> AppState.CURRENT
        }
    }

    fun pending(ctx: Context) = Store.apps().filter { state(ctx, it.pkg) == AppState.UPDATE }
    fun pendingBytes(ctx: Context) = pending(ctx).sumOf { latest(it.pkg)?.size ?: 0 }

    /** Sürüm notlarında yazan SHA-256 (yayımlarken eklenir). */
    private fun noteSha(notes: String) = Regex("SHA-?256[^0-9a-fA-F]*([0-9a-fA-F]{64})").find(notes)?.groupValues?.get(1)?.lowercase()

    /**
     * İndir → SHA-256 → imza → (veri anlık görüntüsü) → kur → açılış testi → gerekirse otomatik geri dönüş.
     * [flow] verilirse adımlar canlı olarak işaretlenir. Başarılıysa null, değilse hata metni döner.
     */
    suspend fun install(ctx: Context, a: AppDef, r: Rel, flow: Flow? = null, silent: Boolean = false): String? = withContext(Dispatchers.IO) {
        val f0 = flow ?: Flow(a, r, Installed.version(ctx, a.pkg))
        val st = f0.steps
        fun fail(i: Int, m: String): String { st[i].state = StepState.FAIL; st[i].detail = m; f0.error = m; f0.done = true; Store.log("${a.name}: $m", false, a.pkg); return m }
        try {
            if (!Installer.canInstall(ctx)) { Installer.askPermission(ctx); return@withContext fail(0, "Önce \"bilinmeyen uygulamaları yükle\" iznini ver, sonra tekrar dene") }
            // 1) indirme
            st[0].state = StepState.RUN; Jobs.status[a.pkg] = "İndiriliyor"
            val t0 = now()
            val f = GitHub.download(r, File(cache(ctx), "${a.pkg}_${r.version}.apk")) { Jobs.progress[a.pkg] = it; f0.progress = it }
            st[0].state = StepState.OK; st[0].detail = "${mb(f.length())} · ${"%.1f".format((now() - t0) / 1000.0)} sn"
            // 2) SHA-256
            st[1].state = StepState.RUN
            val sha = Installed.shaFile(f)
            val expect = r.digest.ifBlank { null } ?: noteSha(r.notes)
            if (expect != null && expect.lowercase() != sha) return@withContext fail(1, "Özet uyuşmuyor — dosya bozuk ya da değiştirilmiş")
            st[1].state = StepState.OK; st[1].detail = (if (expect != null) "Sürüm özetiyle aynı · " else "Hesaplandı · ") + Installed.short(sha)
            // 3) imza
            st[2].state = StepState.RUN
            val (apkPkg, _) = Installed.archivePkg(ctx, f) ?: return@withContext fail(2, "İndirilen dosya geçerli bir APK değil")
            if (apkPkg != a.pkg) return@withContext fail(2, "Dosya başka bir uygulamaya ait ($apkPkg)")
            val cur = Installed.certs(Installed.info(ctx, a.pkg)); val neu = Installed.archiveCerts(ctx, f)
            if (cur.isNotEmpty() && cur.intersect(neu).isEmpty()) return@withContext fail(2, "İmza farklı: yüklü ${a.name} başka bir anahtarla imzalanmış")
            st[2].state = StepState.OK; st[2].detail = "${a.pkg} anahtarı · ${Installed.short(neu.firstOrNull() ?: "")}"
            // geri dönüş için önceki APK ve veri anlık görüntüsü
            val old = Installed.version(ctx, a.pkg)
            if (old != null && a.pkg != ctx.packageName) Rollback.snapshot(ctx, a, old)
            // 4) kurulum
            st[3].state = StepState.RUN; st[3].detail = "PackageInstaller oturumu"; Jobs.status[a.pkg] = "Kuruluyor"; Jobs.progress.remove(a.pkg)
            if (a.pkg == ctx.packageName) Store.log("Kasa kendini güncelliyor → ${r.version}")
            val (ok, msg) = runCatching { Installer.install(ctx, f, silent) }.getOrElse { if (silent) false to it.message else { Installer.viaIntent(ctx, f); true to null } }
            if (!ok) return@withContext fail(3, msg ?: "Kurulum başarısız")
            st[3].state = StepState.OK; st[3].detail = if (old != null) "$old → ${r.version} · verilerin korundu" else "${r.version} kuruldu"
            Store.log("${a.name} ${r.version} kuruldu", pkg = a.pkg)
            // 5) açılış testi
            if (!Store.s.healthTest || a.pkg == ctx.packageName || !Installed.hasSdk(ctx, a.pkg)) {
                st[4].state = StepState.SKIP; st[4].detail = if (a.pkg == ctx.packageName) "Kasa yeniden başlayacak" else if (!Store.s.healthTest) "Kapalı" else "Bu sürümde açılış testi yok"
            } else {
                st[4].state = StepState.RUN; st[4].detail = "Uygulama arka planda açılıyor"
                val passed = Eco.healthTest(ctx, a.pkg, r.version, foreground = !silent)
                if (passed) { st[4].state = StepState.OK; st[4].detail = "Sorunsuz açıldı" }
                else {
                    st[4].state = StepState.FAIL; st[4].detail = "Uygulama açılmadı ya da çöktü"
                    f0.rollback = old
                    Store.log("${a.name} ${r.version} açılış testinden geçemedi", false, a.pkg)
                    if (old != null && Store.s.autoRollback && !silent) {
                        val e = Rollback.restore(ctx, a, old, f0)
                        f0.done = true
                        return@withContext e ?: "Açılış testi başarısız; ${a.name} $old sürümüne geri döndü"
                    }
                    f0.error = "Açılış testi başarısız"; f0.done = true
                    return@withContext "Açılış testi başarısız"
                }
            }
            f0.done = true
            null
        } catch (e: Exception) {
            val i = st.indexOfFirst { it.state == StepState.RUN }.coerceAtLeast(0)
            fail(i, e.message ?: "Hata")
        } finally { Jobs.status.remove(a.pkg); Jobs.progress.remove(a.pkg) }
    }

    suspend fun backupNow(ctx: Context, a: AppDef): String? = withContext(Dispatchers.IO) {
        try {
            if (!Token.has) return@withContext "Önce Ayarlar'dan GitHub kasasını bağla"
            if (Token.login == null) connect()
            val iv = Installed.version(ctx, a.pkg) ?: return@withContext "Uygulama yüklü değil"
            val f = Installed.apk(ctx, a.pkg) ?: return@withContext "Bu uygulama bölünmüş APK olarak yüklü; tek dosya yedeklenemiyor"
            Jobs.status[a.pkg] = "Kasaya yükleniyor"
            GitHub.vaultUpload(Token.login!!, Store.s.repo, a.pkg, a.name, iv, f) { Jobs.progress[a.pkg] = it }
            Store.putRemote((Store.remote(a.pkg) ?: Remote(a.pkg)).copy(vault = GitHub.vaultList(Token.login!!, Store.s.repo, a.pkg), checked = now()))
            Store.log("${a.name} $iv kasaya yedeklendi", pkg = a.pkg); null
        } catch (e: Exception) { Store.log("${a.name} yedeklenemedi: ${e.message}", false, a.pkg); e.message }
        finally { Jobs.status.remove(a.pkg); Jobs.progress.remove(a.pkg) }
    }

    private fun notifyUpdates(ctx: Context) {
        if (!Store.s.notifyUpdates) return
        val ups = pending(ctx)
        val key = ups.joinToString { "${it.pkg}:${latest(it.pkg)?.version}" }
        if (ups.isEmpty() || key in Store.data.notified) return
        Store.update { it.copy(notified = (it.notified + key).takeLast(30)) }
        Notif.post(ctx, 1, "${ups.size} güncelleme hazır · ${mb(pendingBytes(ctx))}", ups.joinToString { "${it.name} ${latest(it.pkg)?.version}" } + if (Store.s.nightInstall) "\n${nightLabel()} şarjda ve Wi-Fi'de kurulacak" else "")
    }

    /** Arka plan işleri: 3 saatte bir eşitleme, gece kurulumu, veri yedekleri. */
    fun schedule(ctx: Context) {
        val wm = WorkManager.getInstance(ctx)
        if (Store.s.autoSync) wm.enqueueUniquePeriodicWork("sync", ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<SyncWorker>(3, TimeUnit.HOURS).setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build())
        else wm.cancelUniqueWork("sync")
        if (Store.s.nightInstall) scheduleNight(ctx) else wm.cancelUniqueWork("night")
        if (Store.s.backupPlan.values.any { it != "off" }) wm.enqueueUniquePeriodicWork("data", ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<DataWorker>(12, TimeUnit.HOURS).setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build()).build())
        else wm.cancelUniqueWork("data")
    }

    fun nextNight(): Long {
        val c = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, Store.s.nightHour); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }
        if (c.timeInMillis <= now() + 60_000) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    /** nightHour = 0: saat beklemeden, telefon şarja takılı ve Wi-Fi'deyken (en geç ~30 dk içinde). */
    fun nightLabel() = if (Store.s.nightHour == 0) "Şarj + Wi-Fi olunca" else "Gece ${"%02d".format(Store.s.nightHour)}:00'te"

    fun scheduleNight(ctx: Context, after: Boolean = false) {
        val delay = if (Store.s.nightHour == 0) (if (after) 30 * 60_000L else 0L) else nextNight() - now()
        WorkManager.getInstance(ctx).enqueueUniqueWork("night", ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<NightWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setConstraints(Constraints.Builder().setRequiresCharging(true).setRequiredNetworkType(NetworkType.UNMETERED).build()).build())
    }

    /** Gece kurulumu: şarjda + Wi-Fi'de, kullanıcı onayı gerekmeyenleri sessizce kurar. */
    suspend fun nightInstall(ctx: Context) {
        runCatching { run(ctx) }
        val ups = pending(ctx).sortedBy { it.pkg == ctx.packageName }
        if (ups.isEmpty()) return
        val done = mutableListOf<String>(); val need = mutableListOf<String>()
        for (a in ups) {
            val r = latest(a.pkg) ?: continue
            val e = install(ctx, a, r, silent = true)
            if (e == null) done += "${a.name} ${r.version}" else need += a.name
        }
        if (done.isNotEmpty()) { Store.log("Otomatik kurulum: ${done.joinToString()}"); Notif.post(ctx, 2, "${done.size} güncelleme kendiliğinden kuruldu", done.joinToString()) }
        if (need.isNotEmpty()) Notif.post(ctx, 3, "${need.size} güncelleme onayını bekliyor", need.joinToString() + " — dokun ve kur")
    }
}

enum class AppState(val label: String) { CURRENT("Güncel"), UPDATE("Güncelleme var"), NOT_INSTALLED("Yüklü değil"), UNAVAILABLE("Henüz yayın yok"), BACKUP_ONLY("Yalnızca yedek") }

class SyncWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result { Store.init(applicationContext); runCatching { Sync.run(applicationContext) }; return Result.success() }
}
class NightWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result {
        Store.init(applicationContext)
        try { Sync.nightInstall(applicationContext) } finally { if (Store.s.nightInstall) Sync.scheduleNight(applicationContext, after = true) }
        return Result.success()
    }
}
class DataWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result { Store.init(applicationContext); runCatching { Vault.backupDue(applicationContext) }; return Result.success() }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) { Store.init(ctx); Sync.schedule(ctx) }
}

/** Kurulumdan önce önceki APK'yi ve verileri saklar; açılış testi başarısızsa geri döner. */
object Rollback {
    private fun dir(ctx: Context) = File(ctx.filesDir, "rollback").apply { mkdirs() }
    fun apkFile(ctx: Context, pkg: String, ver: String) = File(dir(ctx), "${pkg}_$ver.apk")
    fun dataFile(ctx: Context, pkg: String) = File(dir(ctx), "$pkg.data")

    fun snapshot(ctx: Context, a: AppDef, ver: String) {
        dir(ctx).listFiles()?.filter { it.name.startsWith(a.pkg + "_") }?.forEach { it.delete() }
        Installed.apk(ctx, a.pkg)?.let { runCatching { it.copyTo(apkFile(ctx, a.pkg, ver), true) } }
        if (Installed.hasBridge(ctx, a.pkg)) runCatching { Bridge.pull(ctx, a.pkg, dataFile(ctx, a.pkg)) }.onFailure { dataFile(ctx, a.pkg).delete() }
    }

    /** Kaldır → önceki sürümü kur → verileri geri yükle. */
    suspend fun restore(ctx: Context, a: AppDef, ver: String, flow: Flow?): String? {
        val apk = apkFile(ctx, a.pkg, ver).takeIf { it.exists() }
            ?: Store.remote(a.pkg)?.vault?.firstOrNull { it.version == ver }?.let { GitHub.download(it, File(Sync.cache(ctx), "${a.pkg}_$ver.apk")) {} }
            ?: return "Önceki sürüm ($ver) bulunamadı".also { Store.log(it, false, a.pkg) }
        flow?.log?.add("Geri dönüş: ${a.name} kaldırılıyor")
        val (u, um) = Installer.uninstall(ctx, a.pkg)
        if (!u) return "Geri dönüş durdu: ${um ?: "kaldırılamadı"}"
        flow?.log?.add("$ver kuruluyor")
        val (ok, m) = Installer.install(ctx, apk)
        if (!ok) return "Geri dönüş kurulamadı: $m"
        val data = dataFile(ctx, a.pkg)
        if (data.exists()) { flow?.log?.add("Veriler geri yükleniyor"); runCatching { Bridge.push(ctx, a.pkg, data) }.onFailure { flow?.log?.add("Veriler geri yüklenemedi: ${it.message}") } }
        flow?.rolledBack = true
        Store.log("${a.name} $ver sürümüne geri dönüldü", pkg = a.pkg)
        return null
    }
}

/** Uygulamaların Kasa SDK köprüsü (content://<paket>.kasa/backup|restore). */
object Bridge {
    fun pull(ctx: Context, pkg: String, dest: File) {
        ctx.contentResolver.openInputStream(Uri.parse("content://$pkg.kasa/backup"))!!.use { i -> dest.outputStream().use { i.copyTo(it) } }
        if (dest.length() == 0L) { dest.delete(); throw Exception("Boş yedek") }
    }
    fun push(ctx: Context, pkg: String, src: File) {
        ctx.contentResolver.openOutputStream(Uri.parse("content://$pkg.kasa/restore"))!!.use { o -> src.inputStream().use { it.copyTo(o) } }
    }
    fun ping(ctx: Context, pkg: String): Boolean = runCatching { ctx.contentResolver.call(Uri.parse("content://$pkg.kasa"), "info", null, null) != null }.getOrDefault(false)
}

object Notif {
    fun channels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("upd", "Güncellemeler", NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel("health", "Sağlık ve çökmeler", NotificationManager.IMPORTANCE_LOW))
    }
    fun post(ctx: Context, id: Int, title: String, text: String, ch: String = "upd") {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val pi = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
        runCatching { NotificationManagerCompat.from(ctx).notify(id, NotificationCompat.Builder(ctx, ch).setSmallIcon(R.drawable.ic_notif).setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text)).setContentIntent(pi).setAutoCancel(true).setColor(0xFF2A3034.toInt()).build()) }
    }
}

fun mb(b: Long) = if (b <= 0) "0 MB" else if (b < 1048576) "%.0f KB".format(b / 1024.0) else "%.1f MB".format(b / 1048576.0).replace('.', ',')
fun ago(t: Long): String { if (t == 0L) return "hiç"; val m = (now() - t) / 60_000; return when { m < 1 -> "az önce"; m < 60 -> "$m dk önce"; m < 1440 -> "${m / 60} sa önce"; else -> "${m / 1440} gün önce" } }
fun hm(t: Long): String = java.text.SimpleDateFormat("HH:mm", java.util.Locale("tr")).format(java.util.Date(t))
fun dayMonth(t: Long): String = java.text.SimpleDateFormat("d MMM", java.util.Locale("tr")).format(java.util.Date(t))
