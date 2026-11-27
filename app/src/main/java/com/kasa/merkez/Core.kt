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

class KasaApp : Application() { override fun onCreate() { super.onCreate(); Store.init(this); Notif.channels(this) } }

fun now() = System.currentTimeMillis()

/** Kasa'nın tanıdığı uygulama. repo == null → yalnızca kasadaki yedekten. */
@Serializable
data class AppDef(val pkg: String, val name: String, val repo: String? = null, val color: Long = 0xFF5B8CFF, val desc: String = "", val custom: Boolean = false)

val CATALOG = listOf(
    AppDef("com.kasa.merkez", "Kasa", "kasa", 0xFFF5B14C, "Uygulamalarının özel bulut kasası"),
    AppDef("com.iz.gunluk", "İz", "iz-gunluk", 0xFF2F7BFF, "Günlük"),
    AppDef("com.perde.oynatici", "Kadraj", "perde", 0xFFE5484D, "Video ve müzik oynatıcı"),
    AppDef("com.nusha.okuyucu", "Nüsha", "nusha", 0xFF8B5CF6, "PDF okuyucu"),
    AppDef("com.acikdefter.app", "Açık Defter", "acik-defter", 0xFF22C55E, "Haftalık planlayıcı"),
    AppDef("com.rota.app", "Rota", "rota", 0xFF246BFF, "Planla · takip et · başar"),
    AppDef("com.seyir.ekran", "Seyir", "seyir", 0xFF2DD4BF, "Ekran süresi ve kontrol"),
    AppDef("com.hamza.cevirbak", "Çevir Bak", null, 0xFFEC4899, "Ekran çevirisi · telefondan yedeklenir"),
)

@Serializable data class LogEntry(val at: Long, val text: String, val ok: Boolean = true)

@Serializable
data class Settings(
    val repo: String = "kasa-depo",
    val autoSync: Boolean = true,
    val autoMirror: Boolean = true,
    val backupInstalled: Boolean = true,
    val wifiOnly: Boolean = false,
    val notifyUpdates: Boolean = true,
)

/** Bir uygulamanın en son bilinen uzak durumu (önbellek). */
@Serializable data class Remote(val pkg: String, val pub: Rel? = null, val vault: List<Rel> = emptyList(), val checked: Long = 0, val error: String? = null)
@Serializable data class Rel(val version: String, val url: String, val size: Long, val notes: String = "", val assetId: Long = 0, val private: Boolean = false, val date: String = "")

@Serializable
data class KasaData(
    val settings: Settings = Settings(),
    val custom: List<AppDef> = emptyList(),
    val hidden: List<String> = emptyList(),
    val remote: List<Remote> = emptyList(),
    val log: List<LogEntry> = emptyList(),
    val lastSync: Long = 0,
    val notified: List<String> = emptyList(),
)

val KJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }

object Store {
    var data by mutableStateOf(KasaData()); private set
    private lateinit var file: File
    lateinit var ctx: Context

    @Synchronized fun init(c: Context) {
        if (::file.isInitialized) return
        ctx = c.applicationContext
        file = File(c.filesDir, "kasa.json")
        data = runCatching { KJson.decodeFromString(KasaData.serializer(), file.readText()) }.getOrElse { KasaData() }
    }

    @Synchronized fun update(f: (KasaData) -> KasaData) {
        data = f(data)
        runCatching { val t = File(file.path + ".tmp"); t.writeText(KJson.encodeToString(KasaData.serializer(), data)); if (!t.renameTo(file)) { file.delete(); t.renameTo(file) } }
    }

    val s get() = data.settings
    fun settings(f: (Settings) -> Settings) = update { it.copy(settings = f(it.settings)) }
    fun log(text: String, ok: Boolean = true) = update { it.copy(log = (listOf(LogEntry(now(), text, ok)) + it.log).take(200)) }
    fun remote(pkg: String) = data.remote.firstOrNull { it.pkg == pkg }
    fun putRemote(r: Remote) = update { d -> d.copy(remote = d.remote.filter { it.pkg != r.pkg } + r) }

    fun apps(): List<AppDef> = (CATALOG + data.custom).filter { it.pkg !in data.hidden }.distinctBy { it.pkg }
    fun addCustom(a: AppDef) = update { d -> d.copy(custom = d.custom.filter { it.pkg != a.pkg } + a, hidden = d.hidden - a.pkg) }
    fun remove(pkg: String) = update { d -> d.copy(custom = d.custom.filter { it.pkg != pkg }, hidden = if (CATALOG.any { it.pkg == pkg }) (d.hidden + pkg).distinct() else d.hidden) }
}

/** GitHub anahtarı Android Keystore ile şifrelenmiş olarak saklanır. */
object Token {
    private const val ALIAS = "kasa-token"
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    private fun prefs() = Store.ctx.getSharedPreferences("tok", Context.MODE_PRIVATE)
    @Volatile private var cached: String? = null
    var login by mutableStateOf<String?>(null)

    fun get(): String? = cached ?: runCatching {
        val p = prefs(); val iv = p.getString("iv", null) ?: return null; val ct = p.getString("ct", null) ?: return null
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, 0)))
        String(c.doFinal(Base64.decode(ct, 0))).also { cached = it }
    }.getOrNull()

    fun set(t: String?) {
        cached = null
        if (t.isNullOrBlank()) { prefs().edit().clear().apply(); login = null; return }
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, key())
        prefs().edit().putString("iv", Base64.encodeToString(c.iv, 0)).putString("ct", Base64.encodeToString(c.doFinal(t.toByteArray()), 0)).apply()
        cached = t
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

    /** Kullanıcının yüklediği (sistem dışı) uygulamalar. */
    fun userApps(ctx: Context): List<Pair<String, String>> = ctx.packageManager.getInstalledApplications(0)
        .filter { it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM == 0 && it.packageName != ctx.packageName }
        .map { it.packageName to ctx.packageManager.getApplicationLabel(it).toString() }.sortedWith(compareBy(java.text.Collator.getInstance(java.util.Locale.forLanguageTag("tr")) ) { it.second })

    /** Yüklü uygulamanın APK'si (bölünmüş APK'lerde null). */
    fun apk(ctx: Context, pkg: String): File? = runCatching {
        val ai = ctx.packageManager.getApplicationInfo(pkg, 0)
        if (!ai.splitSourceDirs.isNullOrEmpty()) null else File(ai.sourceDir)
    }.getOrNull()
}

fun newer(a: String?, b: String?): Boolean {
    if (a == null) return false; if (b == null) return true
    val x = a.removePrefix("v").split('.', '-').map { it.toIntOrNull() ?: 0 }; val y = b.removePrefix("v").split('.', '-').map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(x.size, y.size)) { val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }; if (d != 0) return d > 0 }
    return false
}
