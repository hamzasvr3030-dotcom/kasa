package com.kasa.merkez

import android.app.Application
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

const val OWNER = "hamzasvr3030-dotcom"

class KasaApp : Application() {
    override fun onCreate() {
        super.onCreate(); Store.init(this); Notif.channels(this)
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e -> runCatching { Eco.recordCrash(this, packageName, Installed.version(this, packageName) ?: "?", t.name, e.stackTraceToString()) }; prev?.uncaughtException(t, e) }
    }
}

fun now() = System.currentTimeMillis()

/** Sürüm etiketi bu uygulamaya mı ait? Bir depoda birden çok uygulama olabilir: v1.2 ve vakit-v1.2. */
fun etiketli(tag: String, on: String) = tag.startsWith(on) && tag.getOrNull(on.length)?.isDigit() == true
/** Kurulacak dosya: .apk. Vakit'in ilk sürümlerinde aynı APK .paket adıyla duruyordu, o da tanınır. */
fun kurulumDosyasi(ad: String) = ad.endsWith(".apk") || ad.endsWith(".paket")
/** İnen dosya eksik mi? Yalnız sunucunun bildirdiği uzunluğa bakılır; sayfadan okunan boyut yuvarlanmıştır. */
fun yarimKaldi(inen: Long, sunucu: Long) = inen == 0L || sunucu > 0 && inen != sunucu

/** Kasa'nın tanıdığı uygulama. repo == null → yalnızca kasadaki yedekten. */
@Serializable
data class AppDef(val pkg: String, val name: String, val repo: String? = null, val color: Long = 0xFF34D399, val desc: String = "", val custom: Boolean = false, val group: String = "Araçlar", val etiket: String = "v")

val GROUPS = listOf("Verimlilik", "Medya", "Araçlar")

val CATALOG = listOf(
    AppDef("com.kasa.merkez", "Kasa", "kasa", 0xFF34D399, "Güncelleme ve yedek merkezi", group = "Araçlar"),
    AppDef("com.iz.gunluk", "İz", "iz-gunluk", 0xFFF7955F, "Kişisel günlük", group = "Verimlilik"),
    AppDef("com.perde.oynatici", "Kadraj", "perde", 0xFFA78BFA, "Video ve müzik oynatıcı", group = "Medya"),
    AppDef("com.nusha.okuyucu", "Nüsha", "nusha", 0xFF4F46E5, "Ders notları, tekrar ve sınav", group = "Verimlilik"),
    AppDef("com.acikdefter.app", "Açık Defter", "acik-defter", 0xFF2F4B8F, "Haftalık planlayıcı", group = "Verimlilik"),
    AppDef("com.rota.app", "Rota", "rota", 0xFFFF7A45, "Okul, günlük, bütçe ve odak", group = "Verimlilik"),
    AppDef("com.esik.ana", "Eşik", "kasa", 0xFFD01C26, "Ana ekran ve kilit ekranı", group = "Araçlar", etiket = "esik-v"),
    AppDef("com.pence.klavye", "Pençe", "kasa", 0xFF8C8C92, "Türkçe klavye ve çıkartmalar", group = "Araçlar", etiket = "pence-v"),
    AppDef("com.vakit.app", "Vakit", "kasa", 0xFFF0C75E, "Namaz vakitleri, Kur'an, hadis ve dua", group = "Verimlilik", etiket = "vakit-v"),
    AppDef("com.seyir.ekran", "Seyir", "seyir", 0xFF38BDF8, "Ekran süresi ve kontrol", group = "Araçlar"),
    AppDef("com.hamza.cevirbak2", "Dilmaç", "cevir-bak", 0xFF4ADE80, "Ekran çevirisi ve İngilizce", group = "Araçlar"),
    AppDef("com.hamza.cevirbak", "Çevir Bak", null, 0xFFEC4899, "Ekran çevirisi · 1.5 yedeği", group = "Araçlar"),
)

/** Rota içine taşınan ya da yerini yenisi alan uygulamalar: yalnızca telefonda duruyorsa görünür. */
val EMEKLI = setOf("com.iz.gunluk", "com.acikdefter.app", "com.seyir.ekran", "com.hamza.cevirbak")

/** Sürüm kanalları. */
enum class Channel(val label: String) { STABLE("Kararlı"), BETA("Beta"), EXP("Deneysel") }

@Serializable data class LogEntry(val at: Long, val text: String, val ok: Boolean = true, val pkg: String? = null)

@Serializable
data class Settings(
    val repo: String = "kasa-depo",
    val autoSync: Boolean = true,
    val autoMirror: Boolean = true,
    val backupInstalled: Boolean = true,
    val wifiOnly: Boolean = false,
    val notifyUpdates: Boolean = true,
    // 2.0
    val channels: Map<String, Channel> = emptyMap(),
    val nightInstall: Boolean = false,
    val nightHour: Int = 3,
    val bioConfirm: Boolean = true,
    val healthTest: Boolean = true,
    val autoRollback: Boolean = true,
    val order: List<String> = emptyList(),
    val groupOf: Map<String, String> = emptyMap(),
    val ecoTheme: Boolean = false,
    val ecoMode: String = "system",
    val ecoAccent: Long = 0xFF34D399,
    val kimlik: Boolean = false,
    val backupPlan: Map<String, String> = emptyMap(),   // paket → "off" | "daily" | "weekly"
    val keepBackups: Int = 7,
    val crashIssues: Boolean = true,
    val reduceMotion: Boolean = false,
    val userName: String = "",
)

/** Bir uygulamanın en son bilinen uzak durumu (önbellek). */
@Serializable data class Remote(val pkg: String, val pub: Rel? = null, val vault: List<Rel> = emptyList(), val all: List<Rel> = emptyList(), val checked: Long = 0, val error: String? = null)
@Serializable data class Rel(
    val version: String, val url: String, val size: Long, val notes: String = "", val assetId: Long = 0, val private: Boolean = false, val date: String = "",
    val pre: Boolean = false, val tag: String = "", val digest: String = "",
)

@Serializable data class Crash(val id: Long, val pkg: String, val ver: String, val at: Long, val thread: String, val trace: String, val issue: Int = 0, val issueUrl: String = "", val count: Int = 1)
@Serializable data class Health(val pkg: String, val ver: String, val at: Long)
@Serializable data class CiRun(val repo: String, val status: String, val conclusion: String, val seconds: Long, val url: String, val at: String)
@Serializable data class DataBackup(val pkg: String, val name: String, val at: Long, val size: Long, val assetId: Long, val url: String)

@Serializable
data class KasaData(
    val settings: Settings = Settings(),
    val custom: List<AppDef> = emptyList(),
    val hidden: List<String> = emptyList(),
    val remote: List<Remote> = emptyList(),
    val log: List<LogEntry> = emptyList(),
    val lastSync: Long = 0,
    val notified: List<String> = emptyList(),
    // 2.0
    val crashes: List<Crash> = emptyList(),
    val health: List<Health> = emptyList(),
    val builds: List<CiRun> = emptyList(),
    val backups: List<DataBackup> = emptyList(),
    val vaultBytes: Long = 0,
    val vaultSalt: String = "",          // Argon2 tuzu (base64); boş = veri kasası kurulmadı
    val lastBackup: Map<String, Long> = emptyMap(),
    val scoreHistory: List<Int> = emptyList(),
)

val KJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }

object Store {
    var data by mutableStateOf(KasaData()); private set
    private lateinit var file: File
    lateinit var ctx: Context

    @Synchronized fun init(c: Context) {
        if (::file.isInitialized) return
        ctx = c.applicationContext; Guvenli.init(ctx)
        file = File(c.filesDir, "kasa.json")
        data = runCatching { KJson.decodeFromString(KasaData.serializer(), file.readText()) }.getOrElse { KasaData() }
    }

    @Synchronized fun update(f: (KasaData) -> KasaData) {
        data = f(data)
        runCatching { val t = File(file.path + ".tmp"); t.writeText(KJson.encodeToString(KasaData.serializer(), data)); if (!t.renameTo(file)) { file.delete(); t.renameTo(file) } }
    }

    val s get() = data.settings
    fun settings(f: (Settings) -> Settings) = update { it.copy(settings = f(it.settings)) }
    fun log(text: String, ok: Boolean = true, pkg: String? = null) = update { it.copy(log = (listOf(LogEntry(now(), text, ok, pkg)) + it.log).take(400)) }
    fun remote(pkg: String) = data.remote.firstOrNull { it.pkg == pkg }
    fun putRemote(r: Remote) = update { d -> d.copy(remote = d.remote.filter { it.pkg != r.pkg } + r) }

    fun group(a: AppDef) = data.settings.groupOf[a.pkg] ?: a.group
    fun channel(pkg: String) = data.settings.channels[pkg] ?: Channel.STABLE

    /** Kullanıcının sürükle-bırak sırasıyla uygulamalar. */
    fun apps(): List<AppDef> {
        val all = (CATALOG + data.custom).filter { it.pkg !in data.hidden && (it.pkg !in EMEKLI || Installed.version(ctx, it.pkg) != null) }.distinctBy { it.pkg }
        val ord = data.settings.order
        return all.sortedBy { a -> ord.indexOf(a.pkg).let { if (it < 0) 1000 + all.indexOf(a) else it } }
    }
    fun app(pkg: String) = apps().firstOrNull { it.pkg == pkg }
    fun addCustom(a: AppDef) = update { d -> d.copy(custom = d.custom.filter { it.pkg != a.pkg } + a, hidden = d.hidden - a.pkg) }
    fun remove(pkg: String) = update { d -> d.copy(custom = d.custom.filter { it.pkg != pkg }, hidden = if (CATALOG.any { it.pkg == pkg }) (d.hidden + pkg).distinct() else d.hidden) }
}

/** GitHub anahtarı Android Keystore ile şifrelenmiş olarak saklanır. */
object Token {
    private const val ALIAS = "kasa-token"
    fun key(alias: String = ALIAS): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    private fun prefs() = Store.ctx.getSharedPreferences("tok", Context.MODE_PRIVATE)
    @Volatile private var cached: String? = null
    var login by mutableStateOf<String?>(null)

    /** Keystore ile şifreli küçük değer saklama (anahtar, veri kasası anahtarı, PIN özeti). */
    fun seal(name: String, value: ByteArray?, alias: String = ALIAS) {
        val p = prefs()
        if (value == null) { p.edit().remove("$name.iv").remove("$name.ct").apply(); return }
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, key(alias))
        p.edit().putString("$name.iv", Base64.encodeToString(c.iv, 0)).putString("$name.ct", Base64.encodeToString(c.doFinal(value), 0)).apply()
    }
    fun unseal(name: String, alias: String = ALIAS): ByteArray? = runCatching {
        val p = prefs(); val iv = p.getString("$name.iv", null) ?: return null; val ct = p.getString("$name.ct", null) ?: return null
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, key(alias), GCMParameterSpec(128, Base64.decode(iv, 0)))
        c.doFinal(Base64.decode(ct, 0))
    }.getOrNull()

    fun get(): String? = cached ?: (unseal("t") ?: legacy())?.let { String(it) }?.also { cached = it }
    /** 1.x biçimi ("iv"/"ct") → 2.0'a taşınır. */
    private fun legacy(): ByteArray? = runCatching {
        val p = prefs(); val iv = p.getString("iv", null) ?: return null; val ct = p.getString("ct", null) ?: return null
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, 0)))
        c.doFinal(Base64.decode(ct, 0)).also { seal("t", it); p.edit().remove("iv").remove("ct").apply() }
    }.getOrNull()

    fun set(t: String?) {
        cached = null
        if (t.isNullOrBlank()) { seal("t", null); login = null; return }
        seal("t", t.toByteArray()); cached = t
    }
    val has get() = get() != null
}

// ============================ Yüklü uygulamalar ============================
object Installed {
    fun info(ctx: Context, pkg: String): PackageInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= 28) ctx.packageManager.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES) else @Suppress("DEPRECATION") ctx.packageManager.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
    }.getOrNull()
    fun version(ctx: Context, pkg: String) = info(ctx, pkg)?.versionName
    fun label(ctx: Context, pkg: String) = runCatching { ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrNull()
    fun size(ctx: Context, pkg: String): Long = runCatching { File(ctx.packageManager.getApplicationInfo(pkg, 0).sourceDir).length() }.getOrDefault(0)

    fun certs(pi: PackageInfo?): Set<String> {
        pi ?: return emptySet()
        val sigs = if (Build.VERSION.SDK_INT >= 28) pi.signingInfo?.let { if (it.hasMultipleSigners()) it.apkContentsSigners else it.signingCertificateHistory } else @Suppress("DEPRECATION") pi.signatures
        return sigs.orEmpty().map { sha(it.toByteArray()) }.toSet()
    }
    fun archiveCerts(ctx: Context, f: File): Set<String> {
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        return certs(ctx.packageManager.getPackageArchiveInfo(f.path, flags))
    }
    fun archivePkg(ctx: Context, f: File) = ctx.packageManager.getPackageArchiveInfo(f.path, 0)?.let { it.packageName to it.versionName }
    fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
    fun shaFile(f: File): String { val md = MessageDigest.getInstance("SHA-256"); f.inputStream().use { i -> val buf = ByteArray(1 shl 16); while (true) { val n = i.read(buf); if (n < 0) break; md.update(buf, 0, n) } }; return md.digest().joinToString("") { "%02x".format(it) } }
    /** "4F:A1:7C:…:E2:9C" biçiminde kısa parmak izi. */
    fun short(hex: String) = if (hex.length < 12) hex.uppercase() else hex.uppercase().let { "${it.substring(0, 2)}:${it.substring(2, 4)}:${it.substring(4, 6)}:…:${it.substring(it.length - 4, it.length - 2)}:${it.takeLast(2)}" }

    /** Kullanıcının yüklediği (sistem dışı) uygulamalar. */
    fun userApps(ctx: Context): List<Pair<String, String>> = ctx.packageManager.getInstalledApplications(0)
        .filter { it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM == 0 && it.packageName != ctx.packageName }
        .map { it.packageName to ctx.packageManager.getApplicationLabel(it).toString() }.sortedWith(compareBy(java.text.Collator.getInstance(java.util.Locale.forLanguageTag("tr"))) { it.second })

    /** Yüklü uygulamanın APK'si (bölünmüş APK'lerde null). */
    fun apk(ctx: Context, pkg: String): File? = runCatching {
        val ai = ctx.packageManager.getApplicationInfo(pkg, 0)
        if (!ai.splitSourceDirs.isNullOrEmpty()) null else File(ai.sourceDir)
    }.getOrNull()

    /** Uygulamada Kasa SDK'sı var mı (açılış testi / veri yedeği)? */
    fun hasSdk(ctx: Context, pkg: String) = runCatching { ctx.packageManager.getActivityInfo(android.content.ComponentName(pkg, "kasa.sdk.HealthActivity"), 0); true }.getOrDefault(false)
    fun hasBridge(ctx: Context, pkg: String) = ctx.packageManager.resolveContentProvider("$pkg.kasa", 0) != null
}

fun newer(a: String?, b: String?): Boolean {
    if (a == null) return false; if (b == null) return true
    val x = a.removePrefix("v").split('.', '-').map { it.toIntOrNull() ?: 0 }; val y = b.removePrefix("v").split('.', '-').map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(x.size, y.size)) { val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }; if (d != 0) return d > 0 }
    return false
}

fun cmpVer(a: String, b: String) = if (newer(a, b)) 1 else if (newer(b, a)) -1 else 0
