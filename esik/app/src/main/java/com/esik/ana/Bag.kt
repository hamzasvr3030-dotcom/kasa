package com.esik.ana

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kasa.sdk.KasaSdk
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

fun indir(u: String): String? = runCatching {
    val c = URL(u).openConnection() as HttpURLConnection; c.connectTimeout = 10_000; c.readTimeout = 12_000; c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) Esik/1.0")
    try { if (c.responseCode == 200) c.inputStream.bufferedReader().readText() else null } finally { c.disconnect() }
}.getOrNull()

/** Yalnız aynı imzalı kendi uygulamalarımız; imza tutmazsa hiç çağrılmaz. */
private fun cagir(c: Context, pkg: String, oto: String, m: String, arg: String? = null, e: Bundle? = null): Bundle? =
    if (!KasaSdk.trusted(c, pkg)) null else runCatching { c.contentResolver.call(Uri.parse("content://$oto"), m, arg, e) }.getOrNull()

data class OdakO(val son: Long = 0, val dur: Long = 0, val calisma: Boolean = true, val plan: Int = 45, val tur: Int = 1, val mola: Int = 10, val ad: String = "") {
    val var_ get() = son > 0 || dur > 0
    fun kalan(n: Long) = if (dur > 0) dur else (son - n).coerceAtLeast(0)
}

/** Rota, Vakit ve hava: son bilinen hâli saklanır, kilit açılır açılmaz ekranda olur. */
object Bilgi {
    var ders by mutableStateOf<List<DersO>>(emptyList()); var sinav by mutableStateOf<List<SinavO>>(emptyList()); var rota by mutableStateOf(false)
    var odak by mutableStateOf(OdakO())
    var vakit by mutableStateOf<List<Pair<String, Long>>>(emptyList())
    var derece by mutableStateOf<Int?>(null); var havaKod by mutableStateOf(-1)
    var fikstur by mutableStateOf<List<Mac>>(emptyList()); var skor by mutableStateOf<Skor?>(null)
    private fun p(c: Context) = c.getSharedPreferences("bilgi", Context.MODE_PRIVATE)

    fun init(c: Context) {
        val s = p(c); runCatching { s.getString("rota", null)?.let { rotaOku(JSONObject(it)) } }; runCatching { s.getString("vakit", null)?.let { vakitOku(JSONArray(it)) } }
        if (s.contains("derece")) { derece = s.getInt("derece", 0); havaKod = s.getInt("kod", -1) }; runCatching { fikstur = Maclar.oku(s.getString("mac", null)?.let { JSONArray(it) }) }
    }
    private fun rotaOku(j: JSONObject) {
        fun <T> l(k: String, f: (JSONObject) -> T) = j.optJSONArray(k)?.let { a -> (0 until a.length()).map { f(a.getJSONObject(it)) } } ?: emptyList()
        ders = l("ders") { DersO(it.getString("ad"), it.getLong("bas"), it.getLong("bit")) }; sinav = l("sinav") { SinavO(it.getString("ad"), it.getLong("at"), it.optString("salon"), it.optBoolean("but")) }
        j.optJSONObject("odak")?.let { o -> odak = OdakO(o.optLong("son"), o.optLong("dur"), o.optBoolean("calisma", true), o.optInt("plan", 45), o.optInt("tur", 1), o.optInt("mola", 10), o.optString("ad")) }; rota = true
    }
    private fun vakitOku(a: JSONArray) { vakit = (0 until a.length()).map { a.getJSONObject(it) }.map { it.getString("a") to it.getLong("t") } }

    /** Arka plan iş parçacığında çağrılır. */
    fun yerel(c: Context) {
        cagir(c, "com.rota.app", "com.rota.app.eco", "esik")?.getString("json")?.let { s -> runCatching { rotaOku(JSONObject(s)) }; p(c).edit().putString("rota", s).apply() } ?: run { if (!KasaSdk.trusted(c, "com.rota.app")) { rota = false; ders = emptyList(); sinav = emptyList(); odak = OdakO() } }
        cagir(c, "com.vakit.app", "com.vakit.app.eco", "vakit")?.let { b -> val ad = b.getStringArrayList("ad") ?: return@let; val at = b.getLongArray("at") ?: return@let; val a = JSONArray(); ad.zip(at.toList()).forEach { (x, y) -> a.put(JSONObject().put("a", x).put("t", y)) }; vakitOku(a); p(c).edit().putString("vakit", a.toString()).apply() }
    }
    fun odakEmri(c: Context, e: String) { cagir(c, "com.rota.app", "com.rota.app.eco", "odak", e); yerel(c) }
    fun notYaz(c: Context, tur: String, metin: String): Boolean = cagir(c, "com.rota.app", "com.rota.app.eco", "not", tur, Bundle().apply { putString("metin", metin) })?.getBoolean("ok") == true

    fun havaAl(c: Context, zorla: Boolean = false) {
        val s = p(c); if (!Depo.a.hava || !zorla && System.currentTimeMillis() - s.getLong("havaAt", 0) < 30 * 60_000) return
        val j = indir("https://api.open-meteo.com/v1/forecast?latitude=${Depo.a.lat}&longitude=${Depo.a.lon}&current=temperature_2m,weather_code") ?: return
        runCatching { val x = JSONObject(j).getJSONObject("current"); val d = Math.round(x.getDouble("temperature_2m")).toInt(); val k = x.getInt("weather_code"); derece = d; havaKod = k; s.edit().putInt("derece", d).putInt("kod", k).putLong("havaAt", System.currentTimeMillis()).apply() }
    }
    fun sehirAra(ad: String): List<Triple<String, Double, Double>> = runCatching {
        val a = JSONObject(indir("https://geocoding-api.open-meteo.com/v1/search?count=6&language=tr&name=" + URLEncoder.encode(ad, "UTF-8")) ?: return emptyList()).optJSONArray("results") ?: return emptyList()
        (0 until a.length()).map { a.getJSONObject(it) }.map { Triple(listOfNotNull(it.getString("name"), it.optString("admin1").ifBlank { null }).distinct().joinToString(", "), it.getDouble("latitude"), it.getDouble("longitude")) }
    }.getOrDefault(emptyList())

    private const val ESPN = "https://site.api.espn.com/apis/site/v2/sports/soccer/"
    /** Altı saatte bir iki takımın fikstürü. Biri gelmezse eskisi kalır. */
    fun fiksturAl(c: Context, zorla: Boolean = false): Boolean {
        val s = p(c); if (!zorla && System.currentTimeMillis() - s.getLong("macAt", 0) < 6 * 3_600_000L) return true
        val y = Maclar.TAKIM.map { (t, id) -> val j = indir("${ESPN}all/teams/$id/schedule?fixture=true"); if (j == null) null else runCatching { Maclar.fikstur(JSONObject(j), t) }.getOrNull() ?: emptyList() }
        if (y.any { it == null }) return false
        val n = System.currentTimeMillis(); val l = (y.filterNotNull().flatten() + fikstur.filter { it.at in n - 4 * 3_600_000L..n + 10 * 60_000L }).distinctBy { it.id + it.takim }.filter { it.at < n + 90L * 86_400_000 }.sortedBy { it.at }
        fikstur = l; s.edit().putString("mac", Maclar.yaz(l).toString()).putLong("macAt", n).apply(); return true
    }
    fun canliAl(m: Mac): Skor? {
        val g = java.time.Instant.ofEpochMilli(m.at).atZone(java.time.ZoneId.of("America/New_York")).toLocalDate().toString().replace("-", "")
        return indir("$ESPN${m.lig}/scoreboard?dates=$g")?.let { runCatching { Maclar.canli(JSONObject(it), m.id) }.getOrNull() }
    }
    val maclar: List<Mac> get() = fikstur + Depo.a.maclar
}

/** Çalan müzik. Bildirim izni istemeden: her uygulamada düğmeler çalışır; ad ve kapak Kadraj ile Spotify'dan gelir. */
object Muzik {
    data class Durum(val caliyor: Boolean, val ad: String, val alt: String, val kapak: Bitmap? = null)
    var d by mutableStateOf<Durum?>(null)
    private var durduruldu = 0L; private var anahtar = ""; private var kapak: Bitmap? = null
    @Volatile private var spotify: Pair<String, String>? = null; @Volatile private var spotifyCalar = false
    fun spotifyGeldi(i: Intent) {
        if (i.action?.endsWith("metadatachanged") == true) { val t = i.getStringExtra("track")?.take(120); if (!t.isNullOrBlank()) spotify = t to i.getStringExtra("artist").orEmpty().take(120) }
        if (i.hasExtra("playing")) spotifyCalar = i.getBooleanExtra("playing", false)
    }
    fun bak(c: Context) {
        val am = c.getSystemService(AudioManager::class.java); val calar = am.isMusicActive; val n = System.currentTimeMillis()
        if (!calar && n - durduruldu > 10 * 60_000) { d = null; return }
        val k = cagir(c, "com.perde.oynatici", "com.perde.oynatici.eco", "calan", null, Bundle().apply { putString("key", anahtar) })
        d = if (k != null && k.getBoolean("var") && (k.getBoolean("caliyor") || !calar)) {
            val a = k.getString("key").orEmpty(); k.getByteArray("art")?.let { kapak = BitmapFactory.decodeByteArray(it, 0, it.size); anahtar = a } ?: run { if (a != anahtar) { kapak = null; anahtar = a } }
            Durum(k.getBoolean("caliyor"), k.getString("title").orEmpty().ifBlank { "Çalan şarkı" }, k.getString("artist").orEmpty().ifBlank { "Kadraj" }, kapak)
        } else if (spotify != null && (spotifyCalar || !calar)) Durum(calar, spotify!!.first, spotify!!.second.ifBlank { "Spotify" }) else Durum(calar, "Müzik çalıyor", "Müzik uygulaman")
    }
    fun tus(c: Context, kod: Int) {
        val am = c.getSystemService(AudioManager::class.java)
        if (kod == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) { durduruldu = System.currentTimeMillis(); d = d?.copy(caliyor = d?.caliyor != true) }
        runCatching { am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, kod)); am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, kod)) }
    }
}

object Fener {
    var acik by mutableStateOf(false); private set
    private var id: String? = null
    fun init(c: Context) = runCatching {
        val m = c.getSystemService(CameraManager::class.java); id = m.cameraIdList.firstOrNull { m.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        m.registerTorchCallback(object : CameraManager.TorchCallback() { override fun onTorchModeChanged(x: String, a: Boolean) { if (x == id) acik = a } }, null)
    }
    fun bas(c: Context) { runCatching { c.getSystemService(CameraManager::class.java).setTorchMode(id ?: return, !acik) } }
}

/**
 * Ekranı kapatma. Erişilebilirlik izni istenmez (Play Protect engeller), yönetici kilidi de parmak izini kapatır.
 * Ekran önce simsiyah olur, sistemin bekleme süresi geçici olarak en aza iner; kapanınca eski süre geri yazılır.
 */
object Ekran {
    private fun p(c: Context) = c.getSharedPreferences("ekran", Context.MODE_PRIVATE)
    fun izin(c: Context) = Settings.System.canWrite(c)
    fun kis(c: Context) { if (!izin(c)) return; runCatching { val e = Settings.System.getInt(c.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 60_000); if (!p(c).contains("eski")) p(c).edit().putInt("eski", e).commit(); Settings.System.putInt(c.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 1000) } }
    fun geri(c: Context) { val s = p(c); if (!s.contains("eski")) return; runCatching { if (izin(c)) Settings.System.putInt(c.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, s.getInt("eski", 60_000)); s.edit().remove("eski").commit() } }
}
