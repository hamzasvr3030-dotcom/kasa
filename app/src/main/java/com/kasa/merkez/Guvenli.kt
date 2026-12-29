package com.kasa.merkez

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.security.KeyStore
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

// ============================ Parça parça şifreleme ============================
/**
 * Büyük dosya belleğe sığmak zorunda kalmasın diye 256 KB'lık parçalar ayrı ayrı AES-GCM ile kapatılır.
 * Parça sırası nonce'ta, son parça olduğu ek veride: kesilmiş ya da sırası bozulmuş dosya açılmaz.
 */
private const val PARCA = 256 * 1024
private val PARCA_IMZA = "KGB1".toByteArray()

private fun parcaSifre(mod: Int, anahtar: ByteArray, on: ByteArray, no: Int, son: Boolean) = Cipher.getInstance("AES/GCM/NoPadding").apply {
    init(mod, SecretKeySpec(anahtar, "AES"), GCMParameterSpec(128, on + byteArrayOf((no ushr 24).toByte(), (no ushr 16).toByte(), (no ushr 8).toByte(), no.toByte())))
    updateAAD(byteArrayOf(if (son) 1 else 0))
}

class ParcaYaz(private val out: OutputStream, private val anahtar: ByteArray) : OutputStream() {
    private val on = ByteArray(8).also { SecureRandom().nextBytes(it) }
    private val tampon = ByteArray(PARCA); private var dolu = 0; private var no = 0; private var bitti = false
    init { out.write(PARCA_IMZA); out.write(on) }
    private fun bosalt(son: Boolean) {
        val c = parcaSifre(Cipher.ENCRYPT_MODE, anahtar, on, no++, son).doFinal(tampon, 0, dolu)
        out.write(if (son) 1 else 0); out.write(byteArrayOf((c.size ushr 24).toByte(), (c.size ushr 16).toByte(), (c.size ushr 8).toByte(), c.size.toByte())); out.write(c); dolu = 0
    }
    override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)
    override fun write(b: ByteArray, off: Int, len: Int) { var o = off; var n = len; while (n > 0) { if (dolu == PARCA) bosalt(false); val k = minOf(n, PARCA - dolu); System.arraycopy(b, o, tampon, dolu, k); dolu += k; o += k; n -= k } }
    /** Son parçayı yazar ama alttaki akışı kapatmaz (bağlantı açık kalabilsin). */
    fun bitir() { if (!bitti) { bitti = true; bosalt(true); out.flush() } }
    override fun close() { bitir(); out.close() }
}

class ParcaOku(giris: InputStream, private val anahtar: ByteArray) : InputStream() {
    private val d = DataInputStream(giris); private val on = ByteArray(8); private var no = 0; private var tampon = ByteArray(0); private var yer = 0; private var son = false
    init { val m = ByteArray(4); d.readFully(m); if (!m.contentEquals(PARCA_IMZA)) throw IOException("Dosya biçimi tanınmadı"); d.readFully(on) }
    private fun doldur(): Boolean {
        while (yer >= tampon.size) {
            if (son) return false
            son = d.readUnsignedByte() == 1; val n = d.readInt(); if (n < 16 || n > PARCA + 16) throw IOException("Dosya bozuk")
            val c = ByteArray(n); d.readFully(c)
            tampon = try { parcaSifre(Cipher.DECRYPT_MODE, anahtar, on, no++, son).doFinal(c) } catch (e: java.security.GeneralSecurityException) { throw IOException("Dosya bozuk ya da anahtar yanlış") }
            yer = 0
        }
        return true
    }
    override fun read(): Int = if (doldur()) tampon[yer++].toInt() and 255 else -1
    override fun read(b: ByteArray, off: Int, len: Int): Int { if (len == 0) return 0; if (!doldur()) return -1; val k = minOf(len, tampon.size - yer); System.arraycopy(tampon, yer, b, off, k); yer += k; return k }
    override fun close() = d.close()
}

// ============================ Güvenli bölme ============================
data class Belge(val id: String, val ad: String, val tur: String, val boyut: Long, val eklendi: Long, val grup: String, val silindi: Long = 0) {
    val resim get() = tur.startsWith("image/"); val pdf get() = tur == "application/pdf"
    fun json(): JSONObject = JSONObject().put("id", id).put("ad", ad).put("tur", tur).put("boyut", boyut).put("eklendi", eklendi).put("grup", grup).put("silindi", silindi)
    companion object { fun oku(o: JSONObject) = Belge(o.getString("id"), o.optString("ad"), o.optString("tur"), o.optLong("boyut"), o.optLong("eklendi"), o.optString("grup", "Belge"), o.optLong("silindi")) }
}

/**
 * Kimlik, belge ve sertifikaların şifreli bölmesi. Rastgele bir ana anahtar dosyaları kapatır; ana anahtarın iki kilidi vardır:
 * parmak izi ya da ekran kilidi isteyen telefon anahtarı ve kurtarma parolası (Argon2id). Dosyalar yalnızca bu telefonda durur.
 */
object Guvenli {
    val GRUPLAR = listOf("Kimlik", "Belge", "Sertifika", "Diğer")
    const val COP = 30 * 86_400_000L
    private const val TAKMA = "kasa-guvenli"
    private lateinit var dir: File
    private lateinit var gecici: File
    private var ana: ByteArray? = null
    val belgeler = mutableStateListOf<Belge>()
    var acik by mutableStateOf(false); private set
    var mesgul by mutableStateOf<String?>(null)
    /** Dosya seçici, kamera ya da paylaşım açıkken Kasa arkaya gider; bu sırada hemen kilitlenmez. */
    @Volatile private var disari = 0L

    fun init(ctx: Context) { if (!::dir.isInitialized) { dir = File(ctx.filesDir, "guvenli").apply { mkdirs() }; gecici = File(ctx.cacheDir, "guvenli").apply { deleteRecursively(); mkdirs() } } }
    private val parolaF get() = File(dir, "parola.json")
    private val sariliF get() = File(dir, "telefon.bin")
    private val dizinF get() = File(dir, "dizin.bin")
    private fun dosya(id: String) = File(dir, "$id.kgb")
    val kurulu get() = parolaF.exists()
    val parmakVar get() = sariliF.exists()

    // ---- kilit ----
    private fun telefonAnahtari(yeni: Boolean): SecretKey? {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!yeni) return ks.getKey(TAKMA, null) as? SecretKey
        runCatching { ks.deleteEntry(TAKMA) }
        val b = KeyGenParameterSpec.Builder(TAKMA, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setUserAuthenticationRequired(true)
        if (Build.VERSION.SDK_INT >= 30) b.setUserAuthenticationParameters(30, KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL) else @Suppress("DEPRECATION") b.setUserAuthenticationValidityDurationSeconds(30)
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply { init(b.build()) }.generateKey()
    }

    fun ekranKilidiVar(ctx: Context) = ctx.getSystemService(android.app.KeyguardManager::class.java).isDeviceSecure

    /** Parmak izi, yüz ya da ekran kilidi. Kasa'nın öbür onaylarından farklı olarak kilit yoksa geçirmez. */
    fun sor(a: FragmentActivity, alt: String, tamam: () -> Unit, olmadi: (String) -> Unit) {
        if (!ekranKilidiVar(a)) { olmadi("Önce telefonuna ekran kilidi koy"); return }
        val p = BiometricPrompt(a, ContextCompat.getMainExecutor(a), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { disari = 0; tamam() }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { disari = 0; olmadi(if (errorCode in listOf(BiometricPrompt.ERROR_USER_CANCELED, BiometricPrompt.ERROR_NEGATIVE_BUTTON, BiometricPrompt.ERROR_CANCELED)) "" else errString.toString()) }
        })
        val i = BiometricPrompt.PromptInfo.Builder().setTitle("Güvenli bölme").setSubtitle(alt)
        if (Build.VERSION.SDK_INT >= 30) i.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL) else @Suppress("DEPRECATION") i.setDeviceCredentialAllowed(true)
        runCatching { p.authenticate(i.build()) }.onFailure { olmadi(it.message ?: "Kilit ekranı açılamadı") }
    }

    fun kur(parola: CharArray) { val a = ByteArray(32).also { SecureRandom().nextBytes(it) }; parolaYaz(a, parola); ana = a; belgeler.clear(); dizinYaz(); acik = true }

    private fun parolaYaz(a: ByteArray, parola: CharArray) {
        val tuz = ByteArray(16).also { SecureRandom().nextBytes(it) }
        yaz(parolaF, JSONObject().put("v", 1).put("m", 65536).put("t", 3).put("p", 1).put("tuz", Base64.encodeToString(tuz, Base64.NO_WRAP))
            .put("kutu", Base64.encodeToString(Vault.seal(Vault.argon2(parola, tuz), a), Base64.NO_WRAP)).toString().toByteArray())
    }
    fun parolaDegis(parola: CharArray) = parolaYaz(ana!!, parola)

    /** [sor] başarılı olduktan hemen sonra çağrılır: ana anahtarı telefon anahtarıyla da sarar. */
    fun parmakBagla(): Boolean = runCatching {
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, telefonAnahtari(true)); yaz(sariliF, c.iv + c.doFinal(ana!!)); true
    }.getOrDefault(false)

    fun parmaklaAc(): Boolean = runCatching {
        val b = sariliF.readBytes(); val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, telefonAnahtari(false)!!, GCMParameterSpec(128, b, 0, 12)); acildi(c.doFinal(b, 12, b.size - 12))
    }.isSuccess

    fun parolaylaAc(parola: CharArray): Boolean = runCatching { acildi(cozParola(parolaF.readText(), parola)) }.isSuccess
    private fun cozParola(j: String, parola: CharArray): ByteArray { val o = JSONObject(j); return Vault.open(Vault.argon2(parola, Base64.decode(o.getString("tuz"), 0), o.getInt("m"), o.getInt("t"), o.getInt("p")), Base64.decode(o.getString("kutu"), 0)) }

    private fun acildi(a: ByteArray) {
        val l = if (dizinF.exists()) JSONArray(ParcaOku(dizinF.inputStream(), a).use { it.readBytes() }.decodeToString()) else JSONArray()
        ana = a; belgeler.clear(); for (i in 0 until l.length()) belgeler += Belge.oku(l.getJSONObject(i))
        belgeler.filter { it.silindi > 0 && now() - it.silindi > COP }.let { if (it.isNotEmpty()) kaliciSil(it.map { b -> b.id }) }
        acik = true
    }

    fun kilitle() { ana?.fill(0); ana = null; belgeler.clear(); acik = false; disari = 0; if (::gecici.isInitialized) gecici.listFiles()?.forEach { it.delete() } }
    fun disariCik() { disari = now() }
    fun arkadaKaldi() { if (acik && disari == 0L) { if (mesgul != null) disari = now() else kilitle() } }
    fun dondu() { if (disari > 0 && now() - disari > 5 * 60_000L) kilitle(); disari = 0 }

    // ---- belgeler ----
    private fun yaz(f: File, b: ByteArray) { val t = File(f.path + ".yeni"); FileOutputStream(t).use { it.write(b); it.fd.sync() }; if (!t.renameTo(f)) throw IOException("Yazılamadı") }
    @Synchronized private fun dizinYaz() { val o = ByteArrayOutputStream(); ParcaYaz(o, ana!!).use { it.write(JSONArray().apply { belgeler.forEach { b -> put(b.json()) } }.toString().toByteArray()) }; yaz(dizinF, o.toByteArray()) }

    fun ekle(ad: String, tur: String, grup: String, giris: InputStream): Belge {
        val id = java.util.UUID.randomUUID().toString(); var n = 0L
        try {
            giris.use { i -> ParcaYaz(BufferedOutputStream(dosya(id).outputStream()), ana ?: throw IOException("Bölme kilitli")).use { o -> val t = ByteArray(1 shl 16); while (true) { val k = i.read(t); if (k < 0) break; o.write(t, 0, k); n += k } } }
            val b = Belge(id, ad.ifBlank { "Belge" }.take(200), tur, n, now(), grup); belgeler.add(0, b); dizinYaz(); return b
        } catch (e: Exception) { dosya(id).delete(); belgeler.removeAll { it.id == id }; throw e }
    }

    fun ekle(ctx: Context, u: Uri, grup: String): Belge {
        var ad = u.lastPathSegment?.substringAfterLast('/') ?: "Belge"
        runCatching { ctx.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0)?.let { ad = it } } }
        val tur = ctx.contentResolver.getType(u) ?: android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ad.substringAfterLast('.', "").lowercase()) ?: "application/octet-stream"
        return ekle(ad, tur, grup, ctx.contentResolver.openInputStream(u) ?: throw IOException("Dosya açılamadı"))
    }

    fun ac(b: Belge): InputStream = ParcaOku(BufferedInputStream(dosya(b.id).inputStream()), ana ?: throw IOException("Bölme kilitli"))
    /** Görüntüleme ya da paylaşma için açık kopya; bölme kilitlenince silinir. */
    fun acikKopya(b: Belge): File { val d = File(gecici, b.ad.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "belge" }); ac(b).use { i -> d.outputStream().use { i.copyTo(it) } }; return d }
    fun kameraDosyasi() = File(gecici, "cekim.jpg").apply { delete() }

    fun degis(ids: Collection<String>, f: (Belge) -> Belge) { for (i in belgeler.indices) if (belgeler[i].id in ids) belgeler[i] = f(belgeler[i]); dizinYaz() }
    fun copeAt(ids: Collection<String>) = now().let { t -> degis(ids) { it.copy(silindi = t) } }
    fun geriAl(ids: Collection<String>) = degis(ids) { it.copy(silindi = 0) }
    fun kaliciSil(ids: Collection<String>) { val s = ids.toSet(); s.forEach { dosya(it).delete() }; belgeler.removeAll { it.id in s }; dizinYaz() }

    // ---- paket: yedek dosyası ve yeni telefon ----
    /** İçindekiler zaten şifrelidir; paket kurtarma parolasıyla açılır. Telefon anahtarı pakete girmez. */
    fun paketle(out: OutputStream) = ZipOutputStream(out).let { z -> z.setLevel(0); dir.listFiles()!!.filter { it.name == "parola.json" || it.name == "dizin.bin" || it.name.endsWith(".kgb") }.forEach { f -> z.putNextEntry(ZipEntry(f.name)); f.inputStream().use { it.copyTo(z) }; z.closeEntry() }; z.finish() }

    /** Paketi bu telefona yerleştirir. Burada zaten bölme varsa dokunmaz. */
    fun paketAc(giris: InputStream): String? {
        if (kurulu) return "Bu telefonda zaten güvenli bölme var, üstüne yazılmadı"
        val y = File(dir.parentFile, "guvenli.gelen").apply { deleteRecursively(); mkdirs() }
        return try {
            ZipInputStream(giris).let { z -> while (true) { val e = z.nextEntry ?: break; if (!Regex("parola\\.json|dizin\\.bin|[0-9a-f-]{36}\\.kgb").matches(e.name)) continue; File(y, e.name).outputStream().use { z.copyTo(it) } } }
            if (!File(y, "parola.json").exists() || !File(y, "dizin.bin").exists()) return "Bu bir güvenli bölme yedeği değil"
            dir.deleteRecursively(); if (!y.renameTo(dir)) return "Yerleştirilemedi"
            null
        } catch (e: Exception) { e.message ?: "Açılamadı" } finally { y.deleteRecursively(); dir.mkdirs() }
    }
}
