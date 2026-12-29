package com.kasa.merkez

import android.content.Context
import android.os.Build
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.net.*
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** QR'daki bilgi: eski telefonun yerel adresleri ve tek kullanımlık anahtar. */
data class AktarKod(val ipler: List<String>, val port: Int, val anahtar: ByteArray) {
    fun yaz() = "KASA2|${ipler.joinToString(",")}|$port|${Base64.encodeToString(anahtar, Base64.NO_WRAP or Base64.URL_SAFE)}"
    companion object {
        fun oku(s: String): AktarKod? = runCatching { val p = s.split('|'); require(p.size == 4 && p[0] == "KASA2"); AktarKod(p[1].split(',').filter { it.isNotBlank() }, p[2].toInt(), Base64.decode(p[3], Base64.NO_WRAP or Base64.URL_SAFE)).also { require(it.anahtar.size == 32 && it.ipler.isNotEmpty()) } }.getOrNull()
    }
}

data class AktarUyg(val pkg: String, val ad: String, val surum: String, val boyut: Long, val veri: Boolean)

/**
 * İki telefon arasında doğrudan aktarım: aynı Wi-Fi ya da erişim noktası yeter, internet ve GitHub gerekmez.
 * Her bağlantı QR'daki anahtardan türeyen ayrı bir anahtarla şifrelenir; QR'ı okutmayan kimse ne bağlanabilir ne okuyabilir.
 */
object Aktar {
    private fun oturum(k: ByteArray, a: ByteArray, b: ByteArray, yon: String) = Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(k, "HmacSHA256")); update(a); update(b); doFinal(yon.toByteArray()) }

    // ---------------- eski telefon ----------------
    var kod by mutableStateOf<AktarKod?>(null); private set
    var durum by mutableStateOf("")
    var bitti by mutableStateOf(false)
    private var soket: ServerSocket? = null

    fun yerelIpler(): List<String> = runCatching { NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback }.flatMap { it.inetAddresses.toList() }.filterIsInstance<Inet4Address>().filter { it.isSiteLocalAddress }.mapNotNull { it.hostAddress } }.getOrDefault(emptyList())

    fun baslat(ctx: Context, ipler: List<String> = yerelIpler()): String? {
        dur(); bitti = false; durum = "Yeni telefon bekleniyor"
        if (ipler.isEmpty()) return "Önce Wi-Fi'ye bağlan ya da erişim noktasını aç"
        val s = ServerSocket(0); val k = AktarKod(ipler, s.localPort, ByteArray(32).also { SecureRandom().nextBytes(it) })
        soket = s; kod = k
        Thread({
            var tek: InetAddress? = null
            while (!s.isClosed) { val c = try { s.accept() } catch (_: Exception) { break }
                // ilk doğru anahtarla bağlanan telefondan başkası alınmaz
                if (tek != null && tek != c.inetAddress) { runCatching { c.close() }; continue }
                runCatching { c.use { it.soTimeout = 60_000; if (karsila(ctx.applicationContext, it, k.anahtar)) tek = c.inetAddress } } }
        }, "aktar").apply { isDaemon = true }.start()
        return null
    }

    fun dur() { runCatching { soket?.close() }; soket = null; kod = null }

    private fun karsila(ctx: Context, c: Socket, k: ByteArray): Boolean {
        val g = DataInputStream(BufferedInputStream(c.getInputStream())); val o = BufferedOutputStream(c.getOutputStream(), 1 shl 16)
        val b = ByteArray(16).also { SecureRandom().nextBytes(it) }; o.write(b); o.flush()
        val a = ByteArray(16); g.readFully(a)
        val istek = JSONObject(ParcaOku(g, oturum(k, a, b, "istek")).readBytes().decodeToString())   // anahtar yanlışsa burada düşer
        val w = ParcaYaz(o, oturum(k, a, b, "cevap")); val pkg = istek.optString("p"); val ad = CATALOG.firstOrNull { it.pkg == pkg }?.name ?: pkg
        fun hata(m: String) { w.write(1); w.write(m.toByteArray()) }
        when (istek.optString("i")) {
            "liste" -> { durum = "Yeni telefon bağlandı"; w.write(0); w.write(liste(ctx).toString().toByteArray()) }
            "apk" -> { val f = paylasilir(pkg)?.let { Installed.apk(ctx, it) }; if (f == null) hata("Bu uygulama tek dosya olarak yüklü değil") else { durum = "$ad gönderiliyor"; w.write(0); f.inputStream().use { it.copyTo(w, 1 shl 16) } } }
            "veri" -> { val t = File(ctx.cacheDir, "aktar.veri"); try { durum = "$ad verileri gönderiliyor"; Bridge.pull(ctx, paylasilir(pkg)!!, t); w.write(0); t.inputStream().use { it.copyTo(w) } } catch (e: Exception) { hata(e.message ?: "Veri alınamadı") } finally { t.delete() } }
            "guvenli" -> { durum = "Güvenli bölme gönderiliyor"; w.write(0); Guvenli.paketle(w) }
            "ayar" -> { w.write(0); w.write(ayarlar().toString().toByteArray()) }
            "bitti" -> { w.write(0); durum = "Taşıma bitti"; bitti = true }
            else -> hata("Bilinmeyen istek")
        }
        w.bitir(); return true
    }

    private fun paylasilir(p: String) = p.takeIf { x -> CATALOG.any { it.pkg == x } }

    private fun liste(ctx: Context): JSONObject = JSONObject().put("ad", "${Build.MANUFACTURER} ${Build.MODEL}").put("guvenli", Guvenli.kurulu).put("uyg", JSONArray().apply {
        Store.apps().filter { it.pkg != ctx.packageName && CATALOG.any { c -> c.pkg == it.pkg } }.forEach { a -> Installed.version(ctx, a.pkg)?.let { v -> put(JSONObject().put("p", a.pkg).put("ad", a.name).put("s", v).put("b", Installed.size(ctx, a.pkg)).put("v", Installed.hasBridge(ctx, a.pkg))) } } })

    /** Kasa'nın kendi ayarları; GitHub anahtarı ve veri kasası da bağlıysa birlikte gider. */
    private fun ayarlar(): JSONObject = JSONObject().put("ayar", KJson.encodeToString(Settings.serializer(), Store.s)).put("tuz", Store.data.vaultSalt)
        .put("gh", Token.get() ?: "").put("vk", Vault.key()?.let { Base64.encodeToString(it, Base64.NO_WRAP) } ?: "")

    // ---------------- yeni telefon ----------------
    var karsi by mutableStateOf<String?>(null)
    var uygulamalar by mutableStateOf<List<AktarUyg>>(emptyList())
    var karsiGuvenli by mutableStateOf(false)
    var adim by mutableStateOf<String?>(null)
    var oran by mutableStateOf(0f)
    val sorunlar = mutableStateListOf<String>()
    var sonuc by mutableStateOf<String?>(null)
    private var hedef: Pair<String, AktarKod>? = null

    internal fun <T> iste(ip: String, k: AktarKod, i: String, pkg: String = "", al: (InputStream) -> T): T = Socket().use { c ->
        c.connect(InetSocketAddress(ip, k.port), 4000); c.soTimeout = 90_000
        val g = DataInputStream(BufferedInputStream(c.getInputStream(), 1 shl 16)); val o = BufferedOutputStream(c.getOutputStream())
        val b = ByteArray(16); g.readFully(b); val a = ByteArray(16).also { SecureRandom().nextBytes(it) }; o.write(a)
        ParcaYaz(o, oturum(k.anahtar, a, b, "istek")).run { write(JSONObject().put("i", i).put("p", pkg).toString().toByteArray()); bitir() }
        val r = ParcaOku(g, oturum(k.anahtar, a, b, "cevap"))
        if (r.read() != 0) throw IOException(r.readBytes().decodeToString().ifBlank { "Karşı telefon veremedi" })
        al(r)
    }

    suspend fun baglan(s: String): String? = withContext(Dispatchers.IO) {
        val k = AktarKod.oku(s) ?: return@withContext "Bu, Kasa'nın taşıma kodu değil"
        sonuc = null; sorunlar.clear()
        for (ip in k.ipler) {
            val j = runCatching { iste(ip, k, "liste") { JSONObject(it.readBytes().decodeToString()) } }.getOrNull() ?: continue
            hedef = ip to k; karsi = j.optString("ad"); karsiGuvenli = j.optBoolean("guvenli")
            uygulamalar = j.getJSONArray("uyg").let { u -> List(u.length()) { u.getJSONObject(it) } }.filter { o -> CATALOG.any { it.pkg == o.getString("p") } }.map { AktarUyg(it.getString("p"), it.optString("ad"), it.optString("s"), it.optLong("b"), it.optBoolean("v")) }
            return@withContext null
        }
        "Eski telefona ulaşılamadı. İkisi aynı Wi-Fi'de mi? Yurt ve okul ağları telefonları birbirine göstermeyebilir, o zaman eski telefonun erişim noktasına bağlan."
    }

    suspend fun tasi(ctx: Context, secili: Set<String>, guvenli: Boolean, ayar: Boolean) = withContext(Dispatchers.IO) {
        val (ip, k) = hedef ?: return@withContext
        sorunlar.clear(); sonuc = null; val l = uygulamalar.filter { it.pkg in secili }; val top = l.size + (if (guvenli) 1 else 0) + (if (ayar) 1 else 0); var n = 0
        fun ilerle() { n++; oran = n.toFloat() / top.coerceAtLeast(1) }
        oran = 0f
        try {
            if (ayar) { adim = "Kasa ayarları alınıyor"; runCatching { iste(ip, k, "ayar") { ayarYaz(JSONObject(it.readBytes().decodeToString())) } }.onFailure { sorunlar += "Kasa ayarları: ${it.message}" }; ilerle() }
            if (guvenli) { adim = "Güvenli bölme alınıyor"; runCatching { iste(ip, k, "guvenli") { Guvenli.paketAc(it) } }.fold({ h -> h?.let { sorunlar += "Güvenli bölme: $it" } }, { sorunlar += "Güvenli bölme: ${it.message}" }); ilerle() }
            for (u in l) {
                val f = File(ctx.cacheDir, "aktar_${u.pkg}.apk"); val v = File(ctx.cacheDir, "aktar_${u.pkg}.veri")
                try {
                    val var_ = Installed.version(ctx, u.pkg)
                    if (var_ == null || newer(u.surum, var_)) {
                        adim = "${u.ad} alınıyor"; iste(ip, k, "apk", u.pkg) { i -> f.outputStream().use { i.copyTo(it, 1 shl 16) } }
                        if (Installed.archivePkg(ctx, f)?.first != u.pkg) throw Exception("Gelen dosya başka bir uygulamaya ait")
                        if (Installed.archiveCerts(ctx, f).none { it in TRUSTED }) throw Exception("İmza tanınmadı, kurulmadı")
                        adim = "${u.ad} kuruluyor, onay isterse izin ver"; val (tamam, m) = Installer.install(ctx, f); if (!tamam) throw Exception(m ?: "Kurulamadı")
                        Store.log("${u.ad} ${u.surum} eski telefondan kuruldu", pkg = u.pkg)
                    }
                    if (u.veri) { adim = "${u.ad} verileri yerleştiriliyor"; iste(ip, k, "veri", u.pkg) { i -> v.outputStream().use { i.copyTo(it) } }; if (!Installed.hasBridge(ctx, u.pkg)) throw Exception("Veri kapısı açılmadı"); Bridge.push(ctx, u.pkg, v) }
                } catch (e: Exception) { sorunlar += "${u.ad}: ${e.message ?: "taşınamadı"}" } finally { f.delete(); v.delete() }
                ilerle()
            }
            runCatching { iste(ip, k, "bitti") { it.readBytes() } }
            sonuc = if (sorunlar.isEmpty()) "Taşıma bitti" else "Taşıma bitti, ${sorunlar.size} sorun var"
            Store.log("Eski telefondan taşındı: ${l.size} uygulama", sorunlar.isEmpty())
        } finally { adim = null }
    }

    private fun ayarYaz(o: JSONObject) {
        val s = KJson.decodeFromString(Settings.serializer(), o.getString("ayar")); Store.settings { s }
        o.optString("gh").takeIf { it.isNotBlank() }?.let { Token.set(it) }
        o.optString("vk").takeIf { it.isNotBlank() }?.let { v -> Token.seal("vk", Base64.decode(v, 0)); Store.update { it.copy(vaultSalt = o.optString("tuz")) } }
    }

    fun sifirla() { karsi = null; uygulamalar = emptyList(); hedef = null; sonuc = null; sorunlar.clear(); oran = 0f }
}
