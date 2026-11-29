package com.kasa.merkez

import android.Manifest
import android.app.Activity
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.Process
import android.provider.Settings as AS
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.*
import java.util.concurrent.ConcurrentHashMap

/** Ekosistemin imza sertifikaları (SHA-256): ortak anahtar + Nüsha anahtarı. */
val TRUSTED = setOf(
    "fd10fa2dfcacab2cb4c5c4eeaf36b03e08f5ec2f57815b750ba097d14c21a4fb",
    "808c01b59a1feee65e5272b51f89a00b69700b3fadded0c1239dd398a9ab1667",
)

fun trusted(ctx: Context, pkg: String?): Boolean = pkg != null && Installed.certs(Installed.info(ctx, pkg)).any { it in TRUSTED }

/** Bir izin eksikliği ve onu düzelten ayar ekranı. */
data class PermIssue(val pkg: String, val app: String, val title: String, val why: String, val fix: Intent)

data class Score(val value: Int, val crashes7: Int, val crashesPrev7: Int, val outdated: Int, val staleBackups: Int, val perms: List<PermIssue>, val okApps: Int, val installed: Int)

object Eco {
    private val healthWaits = ConcurrentHashMap<String, CompletableDeferred<String>>()

    // ---------------- çökmeler ----------------
    fun signature(trace: String): String {
        val first = trace.lineSequence().firstOrNull()?.substringBefore(':')?.substringAfterLast('.') ?: "Hata"
        val frame = trace.lineSequence().map { it.trim() }.firstOrNull { it.startsWith("at ") && !it.startsWith("at java.") && !it.startsWith("at android.") && !it.startsWith("at kotlin") && !it.startsWith("at androidx.") }
            ?.removePrefix("at ")?.substringBefore('(')?.split('.')?.let { p -> p.getOrNull(p.size - 2)?.substringBefore('$') ?: p.last() } ?: "?"
        return "$first @ $frame"
    }

    fun recordCrash(ctx: Context, pkg: String, ver: String, thread: String, trace: String, at: Long = now()) {
        val sig = signature(trace)
        Store.update { d ->
            val same = d.crashes.firstOrNull { it.pkg == pkg && it.ver == ver && signature(it.trace) == sig && at - it.at < 7 * 86_400_000L }
            if (same != null) d.copy(crashes = d.crashes.map { if (it.id == same.id) it.copy(count = it.count + 1, at = at) else it })
            else d.copy(crashes = (listOf(Crash(at, pkg, ver, at, thread, trace.take(12000))) + d.crashes).take(100))
        }
        val name = Store.app(pkg)?.name ?: pkg
        Store.log("$name $ver çöktü: $sig", false, pkg)
        Notif.post(ctx, 40 + (pkg.hashCode() and 15), "$name çöktü", "$sig · ${if (Token.has && Store.s.crashIssues) "özel depoda issue açılacak" else "Sağlık panelinde"}", "health")
        healthWaits[pkg]?.completeExceptionally(Exception("crash"))
    }

    /** Henüz issue'su olmayan çökmeleri özel depoya issue olarak işler. */
    fun pushCrashes(ctx: Context) {
        if (!Token.has || !Store.s.crashIssues) return
        val owner = Sync.owner(); val repo = Store.s.repo
        for (c in Store.data.crashes.filter { it.issue == 0 }) {
            runCatching {
                val name = Store.app(c.pkg)?.name ?: c.pkg
                val sig = signature(c.trace)
                val prev = Store.data.crashes.firstOrNull { it.issue > 0 && it.pkg == c.pkg && signature(it.trace) == sig }
                val body = "**Uygulama:** $name (`${c.pkg}`)\n**Sürüm:** ${c.ver}\n**İş parçacığı:** ${c.thread}\n**Zaman:** ${java.text.SimpleDateFormat("d MMM yyyy HH:mm", java.util.Locale("tr")).format(java.util.Date(c.at))}\n**Tekrar:** ${c.count}\n**Cihaz:** ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}\n\n```\n${c.trace.take(6000)}\n```\n\n_Kasa çökme toplayıcı tarafından otomatik açıldı._"
                val (n, url) = if (prev != null) { GitHub.comment(owner, repo, prev.issue, body); prev.issue to prev.issueUrl } else GitHub.createIssue(owner, repo, "[Çökme] $name ${c.ver} · $sig", body)
                Store.update { d -> d.copy(crashes = d.crashes.map { if (it.id == c.id) it.copy(issue = n, issueUrl = url) else it }) }
                Store.log("$name çökme raporu issue #$n olarak işlendi", pkg = c.pkg)
            }
        }
    }

    // ---------------- açılış testi ----------------
    fun healthOk(pkg: String, ver: String?) {
        Store.update { d -> d.copy(health = d.health.filter { it.pkg != pkg } + Health(pkg, ver ?: "?", now())) }
        healthWaits[pkg]?.complete(ver ?: "?")
    }

    /** Uygulamayı açar ve sağlıklı başladığını doğrular. Çökme ya da 12 sn yanıtsızlık = başarısız. */
    suspend fun healthTest(ctx: Context, pkg: String, ver: String, foreground: Boolean): Boolean {
        val w = CompletableDeferred<String>(); healthWaits[pkg] = w
        try {
            delay(600)
            if (foreground) runCatching {
                ctx.startActivity(Intent().setComponent(ComponentName(pkg, "kasa.sdk.HealthActivity")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION))
            }
            // köprü çağrısı uygulama sürecini başlatır (Application.onCreate çalışır)
            val pinged = withContext(Dispatchers.IO) { Bridge.ping(ctx, pkg) || !Installed.hasBridge(ctx, pkg) }
            if (!pinged) return false
            val got = withTimeoutOrNull(12_000) { runCatching { w.await() }.getOrNull() }
            if (got == null && foreground) return false
            // başladıktan sonraki 3 sn içinde çökme var mı?
            delay(3000)
            return (runCatching { w.isCompleted && w.getCompletionExceptionOrNull() == null }.getOrDefault(true) || !w.isCompleted) && Store.data.crashes.none { it.pkg == pkg && it.ver == ver && now() - it.at < 20_000 }
        } finally { healthWaits.remove(pkg) }
    }

    // ---------------- izin denetçisi ----------------
    private fun op(ctx: Context, op: String, pkg: String): Boolean = runCatching {
        val uid = ctx.packageManager.getApplicationInfo(pkg, 0).uid
        val ao = ctx.getSystemService(AppOpsManager::class.java)
        val m = if (Build.VERSION.SDK_INT >= 29) ao.unsafeCheckOpNoThrow(op, uid, pkg) else @Suppress("DEPRECATION") ao.checkOpNoThrow(op, uid, pkg)
        m == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(true)

    private fun notifOk(ctx: Context, pkg: String) = Build.VERSION.SDK_INT < 33 || ctx.packageManager.checkPermission(Manifest.permission.POST_NOTIFICATIONS, pkg) == PackageManager.PERMISSION_GRANTED
    private fun battery(ctx: Context, pkg: String) = ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(pkg)
    private fun listener(ctx: Context, pkg: String) = AS.Secure.getString(ctx.contentResolver, "enabled_notification_listeners")?.contains("$pkg/") == true

    private fun details(pkg: String) = Intent(AS.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
    private fun notifSettings(pkg: String) = Intent(AS.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(AS.EXTRA_APP_PACKAGE, pkg)

    fun permissions(ctx: Context): List<PermIssue> {
        val out = mutableListOf<PermIssue>()
        fun installed(p: String) = Installed.version(ctx, p) != null
        fun name(p: String) = Store.app(p)?.name ?: p
        if (!Installer.canInstall(ctx)) out += PermIssue(ctx.packageName, "Kasa", "Uygulama yükleme izni kapalı", "Kasa güncelleme kuramaz", Intent(AS.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")))
        "com.seyir.ekran".takeIf { installed(it) }?.let { p ->
            if (!op(ctx, AppOpsManager.OPSTR_GET_USAGE_STATS, p)) out += PermIssue(p, name(p), "Kullanım erişimi kapalı", "Ekran süresi ölçülemez", Intent(AS.ACTION_USAGE_ACCESS_SETTINGS))
            if (!op(ctx, "android:system_alert_window", p)) out += PermIssue(p, name(p), "Üstte gösterme izni kapalı", "Limit ve duraklama ekranları açılamaz", Intent(AS.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$p")))
            if (!battery(ctx, p)) out += PermIssue(p, name(p), "Pil muafiyeti kapalı", "Arka plan ölçümleri durabilir", details(p))
            if (!listener(ctx, p)) out += PermIssue(p, name(p), "Bildirim erişimi kapalı", "Tetikleyici analizi yapılamaz", Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
        }
        listOf("com.hamza.cevirbak2", "com.hamza.cevirbak").filter { installed(it) }.forEach { p ->
            if (!op(ctx, "android:system_alert_window", p)) out += PermIssue(p, name(p), "Üstte gösterme izni kapalı", "Çeviri baloncuğu görünmez", Intent(AS.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$p")))
        }
        listOf("com.rota.app", "com.iz.gunluk", "com.perde.oynatici", "com.acikdefter.app", "com.nusha.okuyucu", "com.seyir.ekran", ctx.packageName).filter { installed(it) }.forEach { p ->
            if (!notifOk(ctx, p)) out += PermIssue(p, name(p), "Bildirimler kapalı", "Hatırlatıcı ve uyarılar gelmez", notifSettings(p))
        }
        return out
    }

    // ---------------- sağlık puanı ----------------
    fun score(ctx: Context): Score {
        val apps = Store.apps().filter { Installed.version(ctx, it.pkg) != null }
        val week = 7 * 86_400_000L
        val cr = Store.data.crashes
        val c7 = cr.filter { now() - it.at < week }.sumOf { it.count }
        val cp = cr.filter { now() - it.at in week until 2 * week }.sumOf { it.count }
        val outdated = apps.count { Sync.state(ctx, it.pkg) == AppState.UPDATE }
        val plan = Store.s.backupPlan.filterValues { it != "off" }
        val stale = plan.count { (p, v) -> now() - (Store.data.lastBackup[p] ?: 0) > (if (v == "daily") 2 else 8) * 86_400_000L }
        val perms = permissions(ctx)
        val bad = apps.count { a -> cr.any { it.pkg == a.pkg && now() - it.at < week } || perms.any { it.pkg == a.pkg } }
        val v = (100 - minOf(40, c7 * 8) - outdated * 4 - stale * 4 - perms.size * 3).coerceIn(0, 100)
        return Score(v, c7, cp, outdated, stale, perms, apps.size - bad, apps.size)
    }
}

/** Diğer uygulamaların Kasa ile konuştuğu imza korumalı kapı: content://com.kasa.merkez.eco */
class EcoProvider : ContentProvider() {
    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val ctx = context ?: return null
        Store.init(ctx)
        val caller = callingPackage
        if (!trusted(ctx, caller)) throw SecurityException("Ekosistem dışı uygulama")
        val s = Store.s
        return when (method) {
            "crash" -> { val e = extras ?: return null; Eco.recordCrash(ctx, caller!!, e.getString("ver") ?: "?", e.getString("thread") ?: "main", e.getString("trace") ?: "", e.getLong("at", now())); Bundle().apply { putBoolean("ok", true) } }
            "health" -> { Eco.healthOk(caller!!, extras?.getString("ver")); Bundle().apply { putBoolean("ok", true) } }
            "theme" -> Bundle().apply { putBoolean("on", s.ecoTheme); putString("mode", s.ecoMode); putLong("accent", s.ecoAccent) }
            "lock" -> Bundle().apply { putBoolean("on", s.kimlik) }
            "profile" -> Bundle().apply { putString("name", s.userName.trim()) }
            // Uygulamalar güncellemeyi GitHub yerine Kasa'ya sorar: istek sınırı tek yerden harcanır.
            "latest" -> Bundle().apply {
                val l = Sync.latest(caller!!)
                putBoolean("known", Store.remote(caller) != null)
                if (l != null) {
                    putString("version", l.version); putString("notes", l.notes); putLong("size", l.size)
                    putString("url", if (l.private) "" else l.url)
                }
            }
            else -> null
        }
    }

    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
}

/** Kasa Kimlik: ortak kilit. Diğer uygulamalar kilit açarken buraya sorar; parmak izi/yüz ya da telefon şifresi. */
class KimlikActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        val caller = callingActivity?.packageName ?: callingPackage
        if (caller != null && caller != packageName && !trusted(this, caller)) { setResult(RESULT_CANCELED); finish(); return }
        val name = caller?.let { Store.app(it)?.name ?: Installed.label(this, it) } ?: "Kasa"
        Auth.prompt(this, "$name kilidini aç", "Kasa Kimlik · ortak kilit", { setResult(RESULT_OK); finish() }, { setResult(RESULT_CANCELED); finish() })
    }
}

object Auth {
    private fun authenticators() = if (Build.VERSION.SDK_INT >= 30) BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL else BiometricManager.Authenticators.BIOMETRIC_WEAK
    fun available(ctx: Context) = BiometricManager.from(ctx).canAuthenticate(authenticators()) == BiometricManager.BIOMETRIC_SUCCESS

    fun prompt(a: FragmentActivity, title: String, sub: String, ok: () -> Unit, cancel: () -> Unit = {}) {
        if (!available(a)) { ok(); return }
        val p = BiometricPrompt(a, ContextCompat.getMainExecutor(a), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = ok()
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = cancel()
        })
        val info = BiometricPrompt.PromptInfo.Builder().setTitle(title).setSubtitle(sub)
        if (Build.VERSION.SDK_INT >= 30) info.setAllowedAuthenticators(authenticators()) else info.setNegativeButtonText("Vazgeç")
        p.authenticate(info.build())
    }
}
