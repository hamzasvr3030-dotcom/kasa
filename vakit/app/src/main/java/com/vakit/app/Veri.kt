package com.vakit.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.*
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.*

val TR = Locale("tr")
/** Arama için: küçük harf, Türkçe ve şapkalı harfler düz, kesme işareti yok. */
fun sade(s: String): String = buildString { s.lowercase(TR).forEach { c -> when (c) { 'ç' -> append('c'); 'ğ' -> append('g'); 'ı' -> append('i'); 'ö' -> append('o'); 'ş' -> append('s'); 'ü', 'û' -> append('u'); 'â' -> append('a'); 'î' -> append('i'); 'ô' -> append('o'); '\'', '’', '‘', '-' -> {}; else -> append(c) } } }

// ============================ Kaynak metinler (değiştirilmez) ============================
data class Sure(val no: Int, val ad: String, val arapca: String, val ayet: Int, val yer: String)
class Ayet(val sure: Int, val no: Int, val ar: String, val tr: String, val dip: String)
class Hadis(val id: String, val konu: List<String>, val metin: String, val ar: String, val kaynak: String, val derece: String, val kisa: String, val aciklama: String)
data class Isim(val no: Int, val ar: String, val ad: String, val anlam: String)
data class Yer(val il: String, val lat: Double, val lon: Double, val ilceler: List<Pair<String, String>>)

object Kaynak {
    lateinit var ac: (String) -> String
    fun init(c: Context) { ac = { ad -> c.assets.open(ad).use { it.readBytes().decodeToString() } } }
    private fun satir(ad: String) = ac(ad).split('\n').filter { it.isNotEmpty() }
    val sureler by lazy { satir("sureler.txt").map { it.trim().split(';') }.map { Sure(it[0].toInt(), it[1], it[2], it[3].toInt(), it[4]) } }
    val cuzler by lazy { satir("cuzler.txt").map { it.trim().split(';') }.map { it[1].toInt() to it[2].toInt() } }
    val ayetler: Map<Int, List<Ayet>> by lazy {
        val ar = HashMap<String, String>(6400); satir("kuran-ar.txt").forEach { l -> if (l[0] != '#') { val p = l.trimEnd('\r').split('|', limit = 3); if (p.size == 3) ar[p[0] + ":" + p[1]] = p[2] } }
        satir("kuran-tr.txt").filter { it[0].isDigit() }.map { l -> val p = l.split('\t'); Ayet(p[0].toInt(), p[1].toInt(), ar[p[0] + ":" + p[1]] ?: "", p[2].replace("\\n", "\n"), p.getOrElse(3) { "" }.replace("\\n", "\n")) }.groupBy { it.sure }
    }
    val hadisler by lazy { satir("hadis.txt").map { l -> val p = l.split('\t'); Hadis(p[0], p[1].split('|'), p[2].replace("\\n", "\n"), p[3].replace("\\n", "\n"), p[4], p[5], p[6], p[7].replace("\\n", "\n")) } }
    val hadisId by lazy { hadisler.associateBy { it.id } }
    val konular by lazy { hadisler.flatMap { it.konu }.groupingBy { it }.eachCount().toList().sortedByDescending { it.second } }
    val esma by lazy { satir("esma.txt").mapIndexed { i, l -> l.trim().split('|').let { Isim(i + 1, it[0], it[1], it[2]) } } }
    val yerler by lazy { satir("yerler.txt").map { it.trim().split(';') }.map { p -> Yer(p[0].baslik(), p[1].toDouble(), p[2].toDouble(), p[3].split(',').map { it.substringBeforeLast(':').baslik() to it.substringAfterLast(':') }) } }
    fun ayet(s: Int, a: Int) = ayetler[s]?.getOrNull(a - 1)
    val BESMELE get() = ayet(1, 1)!!.ar
    /** Surelerin ilk ayetine kaynakta besmele de yazılıdır; ekranda ayrı satırda gösterilir. 95 ve 97'de harekesi farklıdır, ilk dört kelime ayrılır. */
    fun ayir(a: Ayet): Pair<Boolean, String> { if (a.no != 1 || a.sure == 1 || a.sure == 9) return false to a.ar; val k = a.ar.split(' ', limit = 5); return if (k.size == 5) true to k[4].trim() else false to a.ar }
}
fun String.baslik(): String = lowercase(TR).split(' ').joinToString(" ") { it.replaceFirstChar { c -> c.titlecase(TR) } }

/** Kur'an'daki dualar: metin ve meal ayetten aynen gelir. */
val AYET_DUALAR = listOf(2 to 201, 2 to 250, 3 to 8, 3 to 16, 3 to 53, 3 to 147, 7 to 23, 7 to 126, 10 to 85, 14 to 40, 14 to 41, 17 to 24, 17 to 80, 18 to 10, 20 to 25, 20 to 114, 21 to 83, 21 to 87, 23 to 97, 23 to 118, 25 to 65, 25 to 74, 26 to 83, 27 to 19, 28 to 24, 37 to 100, 59 to 10, 60 to 5)
val DUA_KONU = listOf("Dualar", "Sabah akşam", "Zikir", "Ev ve mescit", "Sıkıntı", "Uyku", "Yolculuk", "Dua adabı")
/** Gündelik sünnetler: kısa ad ve dayandığı hadisin numarası. */
data class Sunnet(val id: String, val ad: String, val hadis: String, val cizim: String)
val SUNNETLER = listOf(Sunnet("misvak", "Misvak ya da diş fırçası", "3588", "misvak"), Sunnet("selam", "Selam vermek", "3552", "soz"), Sunnet("sag", "Besmeleyle, sağ elle yemek", "58120", "tabak"), Sunnet("guler", "Güler yüz", "5348", "gunes"), Sunnet("namaz2", "İki rekât nafile namaz", "8388", "kemer"), Sunnet("dua3", "Uyumadan önce İhlâs, Felak, Nâs", "65060", "ay"), Sunnet("hasta", "Hasta ziyareti", "5647", "soz"), Sunnet("akraba", "Akrabayı aramak", "5372", "soz"), Sunnet("tesekkur", "Teşekkür etmek", "66255", "gunes"), Sunnet("otur", "Suyu oturarak içmek", "5349", "tabak"))
data class Zikir(val ar: String, val ad: String, val hedef: Int)
val ZIKIRLER = listOf(Zikir("سُبْحَانَ اللّٰه", "Sübhânallah", 33), Zikir("الْحَمْدُ لِلّٰه", "Elhamdülillah", 33), Zikir("اللّٰهُ أَكْبَر", "Allahu ekber", 33), Zikir("لَا إِلٰهَ إِلَّا اللّٰه", "Lâ ilâhe illallah", 100), Zikir("أَسْتَغْفِرُ اللّٰه", "Estağfirullah", 100))
const val IFTAR_AR = "ذَهَبَ الظَّمَأُ وَابْتَلَّتِ الْعُرُوقُ وَثَبَتَ الأَجْرُ إِنْ شَاءَ اللَّهُ"
const val IFTAR_TR = "Susuzluk gitti, damarlar nemlendi ve inşallah ecir hâsıl oldu."

// ============================ Vakit hesabı ============================
val VAKITLER = listOf("İmsak", "Güneş", "Öğle", "İkindi", "Akşam", "Yatsı")
val VAKTE = listOf("İmsaka", "Güneşe", "Öğleye", "İkindiye", "Akşama", "Yatsıya")

object Hesap {
    /** Diyanet ölçüsü: imsak 18°, yatsı 17°, güneş −7, öğle +5, ikindi +4, akşam +7 dakika. Sonuç günün dakikası. */
    fun gun(d: LocalDate, lat: Double, lon: Double, dilim: Double): IntArray {
        val r = PI / 180; val n = d.toEpochDay() - LocalDate.of(2000, 1, 1).toEpochDay() - lon / 360; val g = r * (357.529 + .98560028 * n); val q = 280.459 + .98564736 * n; val l = r * (q + 1.915 * sin(g) + .020 * sin(2 * g)); val e = r * (23.439 - .00000036 * n)
        val ra = atan2(cos(e) * sin(l), cos(l)) / r / 15; val dec = asin(sin(e) * sin(l)); val eq = ((q / 15 - ra + 12).mod(24.0)) - 12; val ogle = 12 + dilim - lon / 15 - eq
        fun t(a: Double) = acos(((sin(r * a) - sin(r * lat) * sin(dec)) / (cos(r * lat) * cos(dec))).coerceIn(-1.0, 1.0)) / r / 15
        val ik = atan(1 / (1 + tan(abs(r * lat - dec)))) / r
        return doubleArrayOf(ogle - t(-18.0), ogle - t(-.833) - 7 / 60.0, ogle + 5 / 60.0, ogle + t(ik) + 4 / 60.0, ogle + t(-.833) + 7 / 60.0, ogle + t(-17.0)).map { (it * 60).roundToInt() }.toIntArray()
    }
    /** Kâbe'ye açı, gerçek kuzeyden. */
    fun kible(lat: Double, lon: Double): Double { val r = PI / 180; val kl = 21.4225 * r; val d = (39.8262 - lon) * r; return (atan2(sin(d), cos(lat * r) * tan(kl) - sin(lat * r) * cos(d)) / r + 360) % 360 }
    fun yon(a: Double) = listOf("kuzeyde", "kuzeydoğuda", "doğuda", "güneydoğuda", "güneyde", "güneybatıda", "batıda", "kuzeybatıda")[((a + 22.5) / 45).toInt() % 8]
}
fun saat(dk: Int) = "%02d.%02d".format(dk.mod(1440) / 60, dk.mod(1440) % 60)

/** Diyanet'in yayımladığı vakitler; yoksa hesap. */
object Vakitler {
    private var gelen by mutableStateOf<Map<LocalDate, IntArray>>(emptyMap()); private var ilce = ""; private lateinit var dosya: File
    val resmi get() = LocalDate.now() in gelen
    fun init(c: Context) { dosya = File(c.filesDir, "vakitler.json"); runCatching { if (dosya.exists()) JSONObject(dosya.readText()).let { ilce = it.getString("i"); if (ilce == Depo.s.ilceId) gelen = coz(it.getJSONArray("v")) } } }
    fun coz(a: JSONArray): Map<LocalDate, IntArray> = (0 until a.length()).associate { i -> val o = a.getJSONObject(i); val t = o.getString("MiladiTarihKisa").split('.').map { it.toInt() }; val s = { k: String -> o.getString(k).split(':').let { it[0].toInt() * 60 + it[1].toInt() } }; LocalDate.of(t[2], t[1], t[0]) to intArrayOf(s("Imsak"), s("Gunes"), s("Ogle"), s("Ikindi"), s("Aksam"), s("Yatsi")) }
    fun gun(d: LocalDate): IntArray { val s = Depo.s; return (if (ilce == s.ilceId) gelen[d] else null) ?: Hesap.gun(d, s.lat, s.lon, ZoneId.of("Europe/Istanbul").rules.getOffset(d.atTime(12, 0)).totalSeconds / 3600.0) }
    suspend fun yenile(zorla: Boolean = false) = withContext(Dispatchers.IO) { runCatching { val s = Depo.s; if (!zorla && ilce == s.ilceId && gelen.keys.any { it > LocalDate.now().plusDays(10) }) return@runCatching
        val t = indir("https://ezanvakti.emushaf.net/vakitler/${s.ilceId}") ?: return@runCatching; val a = JSONArray(t); val m = coz(a); if (m.isEmpty()) return@runCatching; dosya.writeText(JSONObject().put("i", s.ilceId).put("v", a).toString()); withContext(Dispatchers.Main) { ilce = s.ilceId; gelen = m } } }
    /** Sıradaki vakit: sırası, anı. */
    fun sirada(t: LocalDateTime = LocalDateTime.now()): Pair<Int, LocalDateTime> { for (g in 0L..1L) { val d = t.toLocalDate().plusDays(g); gun(d).forEachIndexed { i, dk -> val z = d.atStartOfDay().plusMinutes(dk.toLong()); if (z > t) return i to z } }; error("vakit yok") }
}
fun indir(u: String): String? { val c = URL(u).openConnection() as HttpURLConnection; c.connectTimeout = 12_000; c.readTimeout = 15_000; c.setRequestProperty("User-Agent", "Vakit"); return try { if (c.responseCode == 200) c.inputStream.bufferedReader().readText() else null } finally { c.disconnect() } }

// ============================ Dini günler ============================
data class DiniGun(val gun: LocalDate, val ad: String)
object Gunler {
    /** Diyanet'in 2027 takvimi. Sonraki yıllar hicri takvimden hesaplanır, bir gün oynayabilir. */
    private val resmi = listOf("2027-01-04" to "Miraç Kandili", "2027-01-22" to "Berat Kandili", "2027-02-08" to "Ramazan", "2027-03-05" to "Kadir Gecesi", "2027-03-09" to "Ramazan Bayramı", "2027-05-16" to "Kurban Bayramı", "2027-12-02" to "Regaip Kandili", "2027-12-24" to "Miraç Kandili").map { DiniGun(LocalDate.parse(it.first), it.second) }
    data class Ramazan(val bas: LocalDate, val bayram: LocalDate, val kadir: LocalDate, val kesin: Boolean) { val uzun get() = ChronoUnit.DAYS.between(bas, bayram).toInt() }
    private fun hicri(d: LocalDate) = java.time.chrono.HijrahDate.from(d)
    fun ramazan(b: LocalDate = LocalDate.now()): Ramazan {
        val r = Ramazan(LocalDate.of(2027, 2, 8), LocalDate.of(2027, 3, 9), LocalDate.of(2027, 3, 5), true); if (b < r.bayram) return r
        var y = hicri(b).get(java.time.temporal.ChronoField.YEAR_OF_ERA); while (true) { val a = LocalDate.from(java.time.chrono.HijrahDate.of(y, 9, 1)); val z = LocalDate.from(java.time.chrono.HijrahDate.of(y, 10, 1)); if (z > b) return Ramazan(a, z, a.plusDays(25), false); y++ }
    }
    fun ramazandaMi(d: LocalDate = LocalDate.now()) = ramazan(d).let { d >= it.bas && d < it.bayram }
    fun siradaki(b: LocalDate = LocalDate.now()) = resmi.filter { it.gun >= b }
    val HICRI = listOf("Muharrem", "Safer", "Rebiülevvel", "Rebiülahir", "Cemaziyelevvel", "Cemaziyelahir", "Recep", "Şaban", "Ramazan", "Şevval", "Zilkade", "Zilhicce")
}
fun tarih(d: LocalDate) = "${d.dayOfMonth} ${d.month.getDisplayName(java.time.format.TextStyle.FULL, TR)}"

// ============================ Kullanıcının kayıtları ============================
data class Isaret(val id: String, val tur: String, val ref: String, val at: Long, val sil: Long = 0)
data class Durum(
    val il: String = "Diyarbakır", val ilce: String = "Diyarbakır", val ilceId: String = "9402", val lat: Double = 37.91, val lon: Double = 40.24,
    val ezan: Boolean = true, val once15: Boolean = true, val dersSessiz: Boolean = true, val hareket: Boolean = true, val buyukArapca: Boolean = false, val sahur: Boolean = true,
    val namaz: Map<String, Set<Int>> = emptyMap(), val sunnet: Map<String, Map<String, Int>> = emptyMap(), val oruc: Set<String> = emptySet(), val kazaNamaz: Int = 0, val kazaOruc: Int = 0,
    val tesbih: Int = 0, val zikir: Int = 0, val tesbihToplam: Map<String, Int> = emptyMap(), val sonSure: Int = 0, val sonAyet: Int = 1, val cuz: Set<Int> = emptySet(), val isaret: List<Isaret> = emptyList(),
    /** camide sessiz: açık mı, yalnız cuma mı, kaç dakika, titreşimsiz mi; ezber: "sure:ayet" → 0–4 */
    val cami: Boolean = false, val camiCuma: Boolean = false, val camiDk: Int = 30, val camiTam: Boolean = false, val ezber: Map<String, Int> = emptyMap(), val uykuSure: Int = 67, val uykuDk: Int = 20,
) {
    fun kilinan(g: LocalDate = LocalDate.now()) = namaz[g.toString()] ?: emptySet()
    val kayitlar get() = isaret.filter { it.sil == 0L }; val cop get() = isaret.filter { it.sil > 0 }.sortedByDescending { it.sil }
}
object Depo {
    var s by mutableStateOf(Durum()); private set
    private lateinit var dosya: File; var degisti: () -> Unit = {}
    fun init(c: Context) { dosya = File(c.filesDir, "vakit.json"); runCatching { if (dosya.exists()) s = oku(JSONObject(dosya.readText())) }; val e = System.currentTimeMillis() - 30L * 86_400_000; if (s.isaret.any { it.sil in 1 until e }) ver { it.copy(isaret = it.isaret.filter { x -> x.sil == 0L || x.sil >= e }) } }
    @Synchronized fun ver(f: (Durum) -> Durum) { s = f(s); yaz(); degisti() }
    fun yaz() { if (::dosya.isInitialized) { val t = File(dosya.parentFile, "vakit.tmp"); t.writeText(json(s).toString()); if (!t.renameTo(dosya)) { dosya.delete(); t.renameTo(dosya) } } }
    fun json(s: Durum): JSONObject = JSONObject().put("il", s.il).put("ilce", s.ilce).put("ilceId", s.ilceId).put("lat", s.lat).put("lon", s.lon).put("ezan", s.ezan).put("once15", s.once15).put("ders", s.dersSessiz).put("hareket", s.hareket).put("buyuk", s.buyukArapca).put("sahur", s.sahur)
        .put("namaz", JSONObject().apply { s.namaz.forEach { (k, v) -> put(k, JSONArray(v.toList())) } }).put("sunnet", JSONObject().apply { s.sunnet.forEach { (k, v) -> put(k, JSONObject(v)) } }).put("oruc", JSONArray(s.oruc.toList())).put("kn", s.kazaNamaz).put("ko", s.kazaOruc)
        .put("cami", s.cami).put("camiCuma", s.camiCuma).put("camiDk", s.camiDk).put("camiTam", s.camiTam).put("ezber", JSONObject(s.ezber)).put("us", s.uykuSure).put("ud", s.uykuDk).put("tesbih", s.tesbih).put("zikir", s.zikir).put("tt", JSONObject(s.tesbihToplam)).put("ss", s.sonSure).put("sa", s.sonAyet).put("cuz", JSONArray(s.cuz.toList())).put("isaret", JSONArray(s.isaret.map { JSONObject().put("id", it.id).put("t", it.tur).put("r", it.ref).put("at", it.at).put("sil", it.sil) }))
    fun oku(o: JSONObject): Durum { val d = Durum(); fun ob(k: String) = o.optJSONObject(k) ?: JSONObject()
 fun ar(k: String) = o.optJSONArray(k) ?: JSONArray()
 fun <T> JSONArray.l(f: (Int) -> T) = (0 until length()).map(f)
        return Durum(o.optString("il", d.il), o.optString("ilce", d.ilce), o.optString("ilceId", d.ilceId), o.optDouble("lat", d.lat), o.optDouble("lon", d.lon), o.optBoolean("ezan", true), o.optBoolean("once15", true), o.optBoolean("ders", true), o.optBoolean("hareket", true), o.optBoolean("buyuk", false), o.optBoolean("sahur", true),
            ob("namaz").let { n -> n.keys().asSequence().associateWith { k -> n.getJSONArray(k).let { a -> a.l { a.getInt(it) }.toSet() } } }, ob("sunnet").let { n -> n.keys().asSequence().associateWith { k -> n.getJSONObject(k).let { m -> m.keys().asSequence().associateWith { x -> m.getInt(x) } } } }, ar("oruc").let { a -> a.l { a.getString(it) }.toSet() }, o.optInt("kn"), o.optInt("ko"),
            o.optInt("tesbih"), o.optInt("zikir"), ob("tt").let { m -> m.keys().asSequence().associateWith { m.getInt(it) } }, o.optInt("ss"), o.optInt("sa", 1), ar("cuz").let { a -> a.l { a.getInt(it) }.toSet() }, ar("isaret").let { a -> a.l { a.getJSONObject(it) } }.map { Isaret(it.getString("id"), it.getString("t"), it.getString("r"), it.optLong("at"), it.optLong("sil")) }, o.optBoolean("cami"), o.optBoolean("camiCuma"), o.optInt("camiDk", 30), o.optBoolean("camiTam"), ob("ezber").let { m -> m.keys().asSequence().associateWith { m.getInt(it) } }, o.optInt("us", 67), o.optInt("ud", 20)) }
    fun namaz(i: Int, g: LocalDate = LocalDate.now()) = ver { val k = g.toString(); val v = it.namaz[k] ?: emptySet(); it.copy(namaz = it.namaz + (k to if (i in v) v - i else v + i)) }
    fun sunnet(id: String, n: Int, g: LocalDate = LocalDate.now()) = ver { val k = g.toString(); val v = it.sunnet[k] ?: emptyMap(); it.copy(sunnet = it.sunnet + (k to if (n <= 0) v - id else v + (id to n))) }
    fun cek() = ver { val z = ZIKIRLER[it.zikir]; val n = if (it.tesbih >= z.hedef) 1 else it.tesbih + 1; it.copy(tesbih = n, tesbihToplam = it.tesbihToplam + (z.ad to (it.tesbihToplam[z.ad] ?: 0) + 1)) }
    fun isaretli(t: String, r: String) = s.isaret.any { it.tur == t && it.ref == r && it.sil == 0L }
    fun isaretle(t: String, r: String) = ver { d -> val v = d.isaret.firstOrNull { it.tur == t && it.ref == r }; when { v == null -> d.copy(isaret = d.isaret + Isaret(java.util.UUID.randomUUID().toString().take(12), t, r, System.currentTimeMillis())); v.sil > 0 -> d.copy(isaret = d.isaret.map { if (it.id == v.id) it.copy(sil = 0) else it }); else -> d.copy(isaret = d.isaret.map { if (it.id == v.id) it.copy(sil = System.currentTimeMillis()) else it }) } }
    fun sil(ids: Set<String>, tumuyle: Boolean = false) = ver { d -> d.copy(isaret = if (tumuyle) d.isaret.filter { it.id !in ids } else d.isaret.map { if (it.id in ids) it.copy(sil = System.currentTimeMillis()) else it }) }
    fun geriAl(ids: Set<String>) = ver { d -> d.copy(isaret = d.isaret.map { if (it.id in ids) it.copy(sil = 0) else it }) }
}

/** Günün sayfası her gün aynı kalır, gece yarısı değişir. */
object Gunun {
    private val kisa by lazy { Kaynak.hadisler.filter { h -> h.kisa.isNotBlank() && h.konu.any { it in KONU } } }
    private val KONU = setOf("Güzel ahlak", "İlim", "Anne baba", "Merhamet", "İyilik", "Selam ve komşuluk", "Sadaka", "Konuşma", "Dua adabı", "Zikir", "Kalp", "Tövbe", "Kur'an", "Yeme içme", "Oruç", "Dünya")
    fun hadis(g: LocalDate = LocalDate.now()): Hadis = kisa[(g.toEpochDay() * 37).mod(kisa.size)]
    fun dua(g: LocalDate = LocalDate.now()): Ayet = AYET_DUALAR[g.toEpochDay().mod(AYET_DUALAR.size)].let { Kaynak.ayet(it.first, it.second)!! }
    fun sunnet(g: LocalDate = LocalDate.now()): Sunnet = SUNNETLER[g.toEpochDay().mod(SUNNETLER.size)]
}

// ============================ Arama ============================
sealed interface Bulgu { data class S(val s: Sure) : Bulgu; data class A(val a: Ayet) : Bulgu; data class H(val h: Hadis) : Bulgu; data class E(val e: Isim) : Bulgu }
object Ara {
    private val ay by lazy { Kaynak.ayetler.values.flatten().map { it to sade(it.tr) } }; private val ha by lazy { Kaynak.hadisler.map { it to sade(it.metin + " " + it.konu.joinToString(" ") + " " + it.kaynak) } }
    fun bul(q: String): List<Bulgu> { val s = sade(q.trim()); if (s.length < 2) return emptyList()
        Regex("^(\\d{1,3})\\s*[:.,/ ]\\s*(\\d{1,3})$").find(s)?.let { m -> Kaynak.ayet(m.groupValues[1].toInt(), m.groupValues[2].toInt())?.let { return listOf(Bulgu.A(it)) } }
        val adli = Regex("^(.+?)\\s+(\\d{1,3})$").find(s)?.let { m -> Kaynak.sureler.firstOrNull { sade(it.ad) == m.groupValues[1] }?.let { Kaynak.ayet(it.no, m.groupValues[2].toInt()) } }
        val k = s.split(' ').filter { it.isNotEmpty() }
        return listOfNotNull(adli?.let { Bulgu.A(it) }) + Kaynak.sureler.filter { sade(it.ad).contains(s) }.map { Bulgu.S(it) } + Kaynak.esma.filter { sade(it.ad).contains(s) }.map { Bulgu.E(it) } + ay.filter { (_, t) -> k.all { it in t } }.take(60).map { Bulgu.A(it.first) } + ha.filter { (_, t) -> k.all { it in t } }.take(40).map { Bulgu.H(it.first) } }
}
