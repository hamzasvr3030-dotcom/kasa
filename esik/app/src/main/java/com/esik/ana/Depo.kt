package com.esik.ana

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Ayar(
    val duvar: String = "iki", val kol: Int = 5, val sat: Int = 8, val tekRenk: Boolean = true, val adlar: Boolean = true, val koyult: Boolean = false,
    val kilit: Boolean = true, val kilitArka: String = "tribun", val hava: Boolean = true, val parmakY: Int = 0,
    val sehir: String = "Diyarbakır", val lat: Double = 37.91, val lon: Double = 40.24,
    val macDuvar: Boolean = true, val golEkrani: Boolean = true, val sarj: Boolean = true, val masaSaati: Boolean = true, val muzik: Boolean = true,
    val hareket: Map<String, String> = VARSAYILAN, val maclar: List<Mac> = emptyList(), val kuruldu: Boolean = false,
) {
    fun h(k: String) = hareket[k] ?: VARSAYILAN[k] ?: "yok"
    companion object { val VARSAYILAN = mapOf("asagi" to "ara", "yukari" to "yok", "cift" to "kapat", "iki" to "panel", "ksol" to "not", "ksag" to "kamera", "kcift" to "kapat") }
}

object Depo {
    var a by mutableStateOf(Ayar()); private set
    var oge by mutableStateOf<List<Oge>>(emptyList()); private set
    /** Bilinen uygulamalar: yeni kurulanı ayırt etmek ve kaldırılanı geri koymamak için. */
    var bilinen: Set<String> = emptySet(); private set
    private var dosya: File? = null
    private var sonId = 0L

    fun init(c: Context) { dosya = File(c.filesDir, "esik.json"); runCatching { dosya!!.takeIf { it.exists() }?.let { oku(JSONObject(it.readText())) } } }
    @Synchronized fun yeniId(): Long { sonId = maxOf(sonId + 1, (oge.maxOfOrNull { it.id } ?: 0) + 1); return sonId }
    @Synchronized fun ayar(f: (Ayar) -> Ayar) { a = f(a); yaz() }
    @Synchronized fun koy(l: List<Oge>, b: Set<String> = bilinen) { oge = l; bilinen = b; yaz() }
    private fun yaz() { val f = dosya ?: return; val t = File(f.parentFile, "esik.tmp"); t.writeText(json().toString()); if (!t.renameTo(f)) { f.delete(); t.renameTo(f) } }

    fun json(): JSONObject = JSONObject().put("s", 1)
        .put("a", JSONObject().put("duvar", a.duvar).put("kol", a.kol).put("sat", a.sat).put("tek", a.tekRenk).put("adlar", a.adlar).put("koyult", a.koyult).put("kilit", a.kilit).put("karka", a.kilitArka).put("hava", a.hava).put("py", a.parmakY)
            .put("sehir", a.sehir).put("lat", a.lat).put("lon", a.lon).put("mduvar", a.macDuvar).put("gol", a.golEkrani).put("sarj", a.sarj).put("masa", a.masaSaati).put("muzik", a.muzik).put("har", JSONObject(a.hareket)).put("mac", Maclar.yaz(a.maclar)).put("kur", a.kuruldu))
        .put("o", JSONArray().apply { oge.forEach { e -> put(JSONObject().put("i", e.id).put("t", e.tur).put("s", e.s).put("x", e.x).put("y", e.y).put("w", e.w).put("h", e.h).put("k", e.k).put("ad", e.ad).put("ic", JSONArray(e.ic)).put("wid", e.wid)) } })
        .put("b", JSONArray(bilinen.toList()))

    fun oku(j: JSONObject) {
        val x = j.getJSONObject("a"); val v = Ayar()
        val y = Ayar(x.optString("duvar", v.duvar), x.optInt("kol", 5).coerceIn(4, 5), x.optInt("sat", 8).coerceIn(6, 8), x.optBoolean("tek", true), x.optBoolean("adlar", true), x.optBoolean("koyult", false), x.optBoolean("kilit", true), x.optString("karka", v.kilitArka), x.optBoolean("hava", true), x.optInt("py", 0),
            x.optString("sehir", v.sehir), x.optDouble("lat", v.lat), x.optDouble("lon", v.lon), x.optBoolean("mduvar", true), x.optBoolean("gol", true), x.optBoolean("sarj", true), x.optBoolean("masa", true), x.optBoolean("muzik", true),
            x.optJSONObject("har")?.let { h -> h.keys().asSequence().associateWith { h.getString(it) } } ?: Ayar.VARSAYILAN, Maclar.oku(x.optJSONArray("mac")), x.optBoolean("kur", false))
        val o = j.getJSONArray("o"); val l = (0 until o.length()).map { o.getJSONObject(it) }.map { e -> Oge(e.getLong("i"), e.getInt("t"), e.getInt("s"), e.getInt("x"), e.getInt("y"), e.optInt("w", 1), e.optInt("h", 1), e.optString("k"), e.optString("ad"), e.optJSONArray("ic")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(), e.optInt("wid")) }
        val b = j.optJSONArray("b")?.let { b -> (0 until b.length()).map { b.getString(it) }.toSet() } ?: emptySet()
        a = y; oge = l; bilinen = b
    }
    /** Yedekten dönüşte kart numaraları bu telefona ait değildir; sıfırlanır, ana ekran yeniden bağlar. */
    fun geriYukle(j: JSONObject) { val eski = oge.associateBy { it.wid }; oku(j); koy(oge.map { if (it.tur == Oge.KART && eski[it.wid]?.k != it.k) it.copy(wid = 0) else it }) }
}
