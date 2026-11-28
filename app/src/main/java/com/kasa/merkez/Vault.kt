package com.kasa.merkez

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import org.json.JSONObject
import java.io.DataInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Veri kasası (isteğe bağlı): uygulamaların kendi yedek dosyaları AES-256-GCM ile şifrelenip özel depoya yüklenir.
 * Anahtar yalnızca kullanıcının parolasından Argon2id ile türetilir; GitHub dahil kimse okuyamaz.
 */
object Vault {
    private const val MAGIC = "KBK1"
    private val rnd = SecureRandom()
    var busy by mutableStateOf<String?>(null)

    // Argon2id parametreleri (telefonda ~1 sn)
    private const val MEM_KB = 65536; private const val ITER = 3; private const val PAR = 1

    fun argon2(password: CharArray, salt: ByteArray, mem: Int = MEM_KB, iter: Int = ITER, par: Int = PAR): ByteArray {
        val p = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id).withSalt(salt).withMemoryAsKB(mem).withIterations(iter).withParallelism(par).build()
        val g = Argon2BytesGenerator(); g.init(p)
        val out = ByteArray(32); g.generateBytes(password, out); return out
    }

    fun ready() = Store.data.vaultSalt.isNotBlank() && key() != null
    fun key(): ByteArray? = Token.unseal("vk")

    private fun gcm(mode: Int, key: ByteArray, iv: ByteArray) = Cipher.getInstance("AES/GCM/NoPadding").apply { init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv)) }

    fun seal(key: ByteArray, plain: ByteArray): ByteArray { val iv = ByteArray(12).also(rnd::nextBytes); return iv + gcm(Cipher.ENCRYPT_MODE, key, iv).doFinal(plain) }
    fun open(key: ByteArray, box: ByteArray): ByteArray = gcm(Cipher.DECRYPT_MODE, key, box.copyOfRange(0, 12)).doFinal(box, 12, box.size - 12)

    fun encrypt(key: ByteArray, input: InputStream, out: OutputStream) {
        val iv = ByteArray(12).also(rnd::nextBytes)
        out.write(MAGIC.toByteArray()); out.write(iv)
        CipherOutputStream(out, gcm(Cipher.ENCRYPT_MODE, key, iv)).use { input.copyTo(it, 1 shl 16) }
    }
    fun decrypt(key: ByteArray, input: InputStream, out: OutputStream) {
        val d = DataInputStream(input)
        val m = ByteArray(4); d.readFully(m); if (String(m) != MAGIC) throw Exception("Kasa yedeği değil")
        val iv = ByteArray(12); d.readFully(iv)
        CipherInputStream(d, gcm(Cipher.DECRYPT_MODE, key, iv)).use { it.copyTo(out, 1 shl 16) }
    }

    /** İlk kurulum: parola belirle, yapılandırmayı özel depoya yaz. */
    suspend fun setup(ctx: Context, password: CharArray): String? = withContext(Dispatchers.Default) {
        try {
            if (!Token.has) return@withContext "Önce GitHub kasasını bağla"
            if (Token.login == null) withContext(Dispatchers.IO) { Sync.connect() }
            val salt = ByteArray(16).also(rnd::nextBytes)
            val key = argon2(password, salt)
            val cfg = JSONObject().put("v", 1).put("kdf", "argon2id").put("m", MEM_KB).put("t", ITER).put("p", PAR)
                .put("salt", Base64.encodeToString(salt, Base64.NO_WRAP)).put("check", Base64.encodeToString(seal(key, "kasa-ok".toByteArray()), Base64.NO_WRAP))
            withContext(Dispatchers.IO) { GitHub.putConfig(Sync.owner(), Store.s.repo, cfg.toString(), File(ctx.cacheDir, "cfg.json")) }
            Token.seal("vk", key)
            Store.update { it.copy(vaultSalt = Base64.encodeToString(salt, Base64.NO_WRAP)) }
            Store.log("Veri kasası kuruldu (Argon2id + AES-256-GCM)")
            null
        } catch (e: Exception) { e.message ?: "Kurulamadı" }
    }

    /** Var olan veri kasasını bu telefonda açar (parola özel depodaki yapılandırmayla doğrulanır). */
    suspend fun unlock(ctx: Context, password: CharArray): String? = withContext(Dispatchers.Default) {
        try {
            val txt = withContext(Dispatchers.IO) { GitHub.getConfig(Sync.owner(), Store.s.repo, File(ctx.cacheDir, "cfg.json")) } ?: return@withContext "Özel depoda veri kasası bulunamadı"
            val c = JSONObject(txt); val salt = Base64.decode(c.getString("salt"), 0)
            val key = argon2(password, salt, c.optInt("m", MEM_KB), c.optInt("t", ITER), c.optInt("p", PAR))
            val ok = runCatching { String(open(key, Base64.decode(c.getString("check"), 0))) == "kasa-ok" }.getOrDefault(false)
            if (!ok) return@withContext "Parola yanlış"
            Token.seal("vk", key); Store.update { it.copy(vaultSalt = c.getString("salt")) }
            null
        } catch (e: Exception) { e.message ?: "Açılamadı" }
    }

    fun lock() { Token.seal("vk", null) }

    /** Uygulamanın verisini köprüden al → şifrele → özel depoya yükle. */
    suspend fun backupApp(ctx: Context, a: AppDef): String? = withContext(Dispatchers.IO) {
        val key = key() ?: return@withContext "Veri kasası kilitli"
        if (!Installed.hasBridge(ctx, a.pkg)) return@withContext "${a.name} bu sürümde veri yedeğini desteklemiyor"
        val plain = File(ctx.cacheDir, "${a.pkg}.plain"); val enc = File(ctx.cacheDir, "${a.pkg}.kbak")
        busy = a.pkg
        try {
            Bridge.pull(ctx, a.pkg, plain)
            plain.inputStream().use { i -> enc.outputStream().use { o -> encrypt(key, i, o) } }
            GitHub.dataUpload(Sync.owner(), Store.s.repo, a.pkg, a.name, enc, Store.s.keepBackups) { Jobs.progress[a.pkg] = it }
            Store.update { d -> d.copy(lastBackup = d.lastBackup + (a.pkg to now())) }
            refreshList()
            Store.log("${a.name} verisi şifreli olarak yedeklendi (${mb(enc.length())})", pkg = a.pkg)
            null
        } catch (e: Exception) { Store.log("${a.name} verisi yedeklenemedi: ${e.message}", false, a.pkg); e.message ?: "Hata" }
        finally { plain.delete(); enc.delete(); busy = null; Jobs.progress.remove(a.pkg) }
    }

    suspend fun restoreApp(ctx: Context, a: AppDef, b: DataBackup): String? = withContext(Dispatchers.IO) {
        val key = key() ?: return@withContext "Veri kasası kilitli"
        if (!Installed.hasBridge(ctx, a.pkg)) return@withContext "${a.name} yüklü değil ya da geri yüklemeyi desteklemiyor"
        val enc = File(ctx.cacheDir, "${a.pkg}.dl"); val plain = File(ctx.cacheDir, "${a.pkg}.plain")
        busy = a.pkg
        try {
            GitHub.download(Rel(b.name, b.url, b.size, private = true), enc) { Jobs.progress[a.pkg] = it }
            enc.inputStream().use { i -> plain.outputStream().use { o -> decrypt(key, i, o) } }
            Bridge.push(ctx, a.pkg, plain)
            Store.log("${a.name} verisi geri yüklendi (${dayMonth(b.at)} ${hm(b.at)})", pkg = a.pkg)
            null
        } catch (e: Exception) { Store.log("${a.name} verisi geri yüklenemedi: ${e.message}", false, a.pkg); e.message ?: "Hata" }
        finally { plain.delete(); enc.delete(); busy = null; Jobs.progress.remove(a.pkg) }
    }

    fun refreshList() {
        if (!Token.has) return
        val list = Store.apps().flatMap { a -> runCatching { GitHub.dataList(Sync.owner(), Store.s.repo, a.pkg) }.getOrDefault(emptyList()) }
        Store.update { d -> d.copy(backups = list, lastBackup = d.lastBackup + list.groupBy { it.pkg }.mapValues { (_, v) -> maxOf(v.maxOf { it.at }, d.lastBackup[v.first().pkg] ?: 0) }) }
    }

    /** Yedek takvimine göre zamanı gelenleri yedekler. */
    suspend fun backupDue(ctx: Context) {
        if (!ready()) return
        for ((pkg, plan) in Store.s.backupPlan) {
            if (plan == "off") continue
            val a = Store.app(pkg) ?: continue
            val every = if (plan == "daily") 20 * 3_600_000L else 6 * 86_400_000L
            if (now() - (Store.data.lastBackup[pkg] ?: 0) < every) continue
            backupApp(ctx, a)
        }
    }

    // ---------------- yeni telefona taşı ----------------
    /** QR içeriği: sahip, depo, tuz ve veri kasası anahtarıyla şifrelenmiş GitHub anahtarı. */
    fun movePayload(): String? {
        val key = key() ?: return null; val tok = Token.get() ?: return null
        return JSONObject().put("k", "kasa1").put("o", Sync.owner()).put("r", Store.s.repo).put("s", Store.data.vaultSalt)
            .put("t", Base64.encodeToString(seal(key, tok.toByteArray()), Base64.NO_WRAP)).toString()
    }

    /** Yeni telefonda: QR + parola → GitHub anahtarı ve veri kasası anahtarı. */
    suspend fun importMove(payload: String, password: CharArray): String? = withContext(Dispatchers.Default) {
        try {
            val j = JSONObject(payload); if (j.optString("k") != "kasa1") return@withContext "Bu bir Kasa taşıma kodu değil"
            val salt = Base64.decode(j.getString("s"), 0)
            val key = argon2(password, salt)
            val tok = runCatching { String(open(key, Base64.decode(j.getString("t"), 0))) }.getOrNull() ?: return@withContext "Parola yanlış"
            Token.set(tok); Token.seal("vk", key)
            Store.settings { it.copy(repo = j.getString("r")) }
            Store.update { it.copy(vaultSalt = j.getString("s")) }
            withContext(Dispatchers.IO) { Sync.connect() }
            Store.log("Bu telefon kasaya taşındı: ${j.getString("o")}/${j.getString("r")}")
            null
        } catch (e: Exception) { e.message ?: "Taşınamadı" }
    }

    fun qr(text: String, size: Int = 720): Bitmap {
        val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.MARGIN to 1))
        val px = IntArray(size * size) { i -> if (m[i % size, i / size]) 0xFF06100D.toInt() else 0xFFE9FFF6.toInt() }
        return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
    }
}

/** Yeni telefona taşıma akışı: bütün uygulamalar sırayla kurulur, ardından verileri geri gelir. */
object Move {
    var step by mutableStateOf<String?>(null)
    var doneCount by mutableStateOf(0)
    var total by mutableStateOf(0)

    suspend fun run(ctx: Context): List<String> {
        val errs = mutableListOf<String>()
        runCatching { Sync.run(ctx) }
        Vault.refreshList()
        val apps = Store.apps().filter { it.pkg != ctx.packageName && Sync.latest(it.pkg) != null }
        total = apps.size; doneCount = 0
        for (a in apps) {
            val r = Sync.latest(a.pkg)!!
            if (Installed.version(ctx, a.pkg) == null) {
                step = "${a.name} ${r.version} kuruluyor"
                Sync.install(ctx, a, r)?.let { errs += "${a.name}: $it" }
            }
            val b = Store.data.backups.filter { it.pkg == a.pkg }.maxByOrNull { it.at }
            if (b != null && Installed.version(ctx, a.pkg) != null) {
                step = "${a.name} verisi geri yükleniyor"
                Vault.restoreApp(ctx, a, b)?.let { errs += "${a.name} verisi: $it" }
            }
            doneCount++
        }
        step = null
        return errs
    }
}
