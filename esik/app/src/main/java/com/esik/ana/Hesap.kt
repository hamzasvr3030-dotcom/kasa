package com.esik.ana

import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

val TR: java.util.Locale = java.util.Locale.forLanguageTag("tr-TR")
val GUNLER = listOf("Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar")
val GUN_KISA = listOf("Pt", "Sa", "Ça", "Pe", "Cu", "Ct", "Pz")
val AYLAR = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")
fun saatYaz(t: LocalDateTime) = "%02d.%02d".format(t.hour, t.minute)
fun sureYaz(ms: Long): String { val dk = ((ms + 59_999) / 60_000).coerceAtLeast(0); return when { dk < 60 -> "$dk dk"; dk % 60 == 0L -> "${dk / 60} sa"; else -> "${dk / 60} sa ${dk % 60} dk" } }

// ============================ Ders kartı ============================
data class DersO(val ad: String, val bas: Long, val bit: Long)
data class SinavO(val ad: String, val at: Long, val salon: String, val but: Boolean)
data class Kart(val bas: String, val iki: String, val uc: String, val oran: Float? = null)

object DersKart {
    fun yap(d: List<DersO>, s: List<SinavO>, n: Long, z: ZoneId = ZoneId.systemDefault()): Kart {
        fun t(ms: Long) = Instant.ofEpochMilli(ms).atZone(z).toLocalDateTime()
        val bugun = t(n).toLocalDate(); val ds = d.sortedBy { it.bas }
        fun gun(ms: Long): String { val g = t(ms); val f = g.toLocalDate().toEpochDay() - bugun.toEpochDay(); return when { f == 0L -> "Bugün"; f == 1L -> "Yarın"; f < 7 -> GUNLER[g.dayOfWeek.value - 1]; else -> "${g.dayOfMonth} ${AYLAR[g.monthValue - 1]}" } + " " + saatYaz(g) }
        ds.firstOrNull { n in it.bas until it.bit }?.let { return Kart(it.ad, "${sureYaz(it.bit - n)} kaldı", "Bitiş ${saatYaz(t(it.bit))}", (n - it.bas).toFloat() / (it.bit - it.bas)) }
        val sn = s.filter { it.at + 2 * 3_600_000L > n }.minByOrNull { it.at }
        fun sinav(x: SinavO): Kart {
            val f = t(x.at).toLocalDate().toEpochDay() - bugun.toEpochDay(); val salon = if (x.salon.isBlank()) saatYaz(t(x.at)) else "${saatYaz(t(x.at))}, ${x.salon}"
            val ad = "${x.ad} ${if (x.but) "bütü" else "finali"}"
            return when { x.at <= n -> Kart(ad, "Sınav sürüyor", salon); f == 0L -> Kart(ad, "${sureYaz(x.at - n)} sonra", salon); f == 1L -> Kart(ad, "Yarın", salon); else -> Kart(ad, "$f gün kaldı", "${GUNLER[t(x.at).dayOfWeek.value - 1]} ${saatYaz(t(x.at))}") }
        }
        if (sn != null && t(sn.at).toLocalDate() == bugun) return sinav(sn)
        val bu = ds.filter { t(it.bas).toLocalDate() == bugun }; val son = ds.firstOrNull { it.bas > n }
        bu.firstOrNull { it.bas > n }?.let { return Kart(it.ad, "${sureYaz(it.bas - n)} sonra", saatYaz(t(it.bas))) }
        if (sn != null && (son == null || sn.at < son.bas || bu.isEmpty() && sn.at - n < 14L * 86_400_000)) return sinav(sn)
        if (son == null) return Kart(if (bu.isEmpty()) "Ders yok" else "Bugün bitti", "Yakında ders", "görünmüyor")
        return Kart(if (bu.isEmpty()) "Bugün boş" else "Bugün bitti", gun(son.bas), son.ad)
    }
    fun suruyor(d: List<DersO>, n: Long) = d.any { n in it.bas until it.bit }
}

// ============================ Maçlar ============================
/** takim: "b" Beşiktaş, "a" Amedspor. lig boşsa elle girilmiştir; canlı skoru yoktur. */
data class Mac(val id: String, val lig: String, val takim: String, val ev: String, val dep: String, val at: Long, val saatli: Boolean = true)
data class Gol(val dk: String, val takimId: String, val oyuncu: String, val kk: Boolean)
data class Skor(val id: String, val durum: String, val ev: Int, val dep: Int, val dk: String, val evId: String, val goller: List<Gol>)

object Maclar {
    const val BJK = "1895"; const val AMED = "132335"
    val TAKIM = mapOf("b" to BJK, "a" to AMED)
    fun takimAd(t: String) = if (t == "b") "Beşiktaş" else "Amedspor"
    private val AD = mapOf("Besiktas" to "Beşiktaş", "Amed SFK" to "Amedspor", "Fenerbahce" to "Fenerbahçe", "Goztepe" to "Göztepe", "Kasimpasa" to "Kasımpaşa", "Eyupspor" to "Eyüpspor", "Istanbul Basaksehir" to "Başakşehir", "Genclerbirligi" to "Gençlerbirliği", "Caykur Rizespor" to "Rizespor", "Erzurum BB" to "Erzurumspor", "Gaziantep FK" to "Gaziantep", "Fatih Karagümrük" to "Karagümrük", "Karagumruk" to "Karagümrük", "Corum FK" to "Çorum FK")
    fun ad(s: String) = AD[s] ?: s

    fun fikstur(j: JSONObject, takim: String): List<Mac> {
        val a = j.optJSONArray("events") ?: return emptyList()
        return (0 until a.length()).mapNotNull { i -> runCatching {
            val e = a.getJSONObject(i); val c = e.getJSONArray("competitions").getJSONObject(0); val t = c.getJSONArray("competitors")
            val h = (0 until t.length()).map { t.getJSONObject(it) }.associate { it.getString("homeAway") to it.getJSONObject("team").let { x -> x.optString("shortDisplayName").ifBlank { x.getString("displayName") } } }
            Mac(e.getString("id"), e.getJSONObject("league").getString("slug"), takim, ad(h.getValue("home")), ad(h.getValue("away")), ZonedDateTime.parse(e.getString("date")).toInstant().toEpochMilli(), e.optBoolean("timeValid", true))
        }.getOrNull() }
    }
    fun canli(j: JSONObject, id: String): Skor? {
        val a = j.optJSONArray("events") ?: return null
        val e = (0 until a.length()).map { a.getJSONObject(it) }.firstOrNull { it.optString("id") == id } ?: return null
        return runCatching {
            val c = e.getJSONArray("competitions").getJSONObject(0); val t = c.getJSONArray("competitors"); val st = (c.optJSONObject("status") ?: e.getJSONObject("status"))
            val k = (0 until t.length()).map { t.getJSONObject(it) }.associateBy { it.getString("homeAway") }; val d = c.optJSONArray("details") ?: JSONArray()
            val g = (0 until d.length()).map { d.getJSONObject(it) }.filter { it.optBoolean("scoringPlay") }.map { x -> Gol(x.optJSONObject("clock")?.optString("displayValue").orEmpty(), x.optJSONObject("team")?.optString("id").orEmpty(), x.optJSONArray("athletesInvolved")?.optJSONObject(0)?.optString("displayName").orEmpty(), x.optBoolean("ownGoal")) }
            Skor(id, st.getJSONObject("type").getString("state"), k.getValue("home").optString("score").toIntOrNull() ?: 0, k.getValue("away").optString("score").toIntOrNull() ?: 0, st.optString("displayClock"), k.getValue("home").getJSONObject("team").getString("id"), g)
        }.getOrNull()
    }
    private fun bizim(m: Mac, s: Skor) = if (s.evId == TAKIM[m.takim]) s.ev else s.dep
    /** Bizim takım gol attıysa o gol; ilk bakışta (eski yoksa) kutlama olmaz. Geri alınan gol sayılmaz. */
    fun golOldu(m: Mac, eski: Skor?, yeni: Skor): Boolean = eski != null && eski.id == yeni.id && bizim(m, yeni) > bizim(m, eski)
    fun sonGol(m: Mac, s: Skor): Gol? { val biz = TAKIM[m.takim]; return s.goller.lastOrNull { (it.takimId == biz) != it.kk } ?: s.goller.lastOrNull { it.takimId == biz } }
    fun golYazi(g: Gol?): String { if (g == null) return ""; val dk = g.dk.replace("'", "").trim(); return listOfNotNull(dk.ifBlank { null }?.let { "$it. dakika" }, g.oyuncu.ifBlank { null }?.let { if (g.kk) "$it (k.k.)" else it }).joinToString(", ") }
    /** Maçın izlendiği aralık: başlamadan 5 dk önceden 3 saat sonrasına. */
    fun izle(m: Mac, n: Long) = m.lig.isNotEmpty() && m.saatli && n in m.at - 5 * 60_000L..m.at + 3 * 3_600_000L
    fun siradaki(l: List<Mac>, n: Long) = l.filter { it.at + 110 * 60_000L > n }.minByOrNull { it.at }
    fun bugun(l: List<Mac>, n: Long, z: ZoneId = ZoneId.systemDefault()): Mac? { val g = Instant.ofEpochMilli(n).atZone(z).toLocalDate(); return l.filter { Instant.ofEpochMilli(it.at).atZone(z).toLocalDate() == g }.let { b -> b.filter { it.at + 130 * 60_000L > n }.minByOrNull { it.at } ?: b.maxByOrNull { it.at } } }
    fun kalan(m: Mac, n: Long, z: ZoneId = ZoneId.systemDefault()): String {
        val t = Instant.ofEpochMilli(m.at).atZone(z).toLocalDateTime(); val b = Instant.ofEpochMilli(n).atZone(z).toLocalDate(); val f = t.toLocalDate().toEpochDay() - b.toEpochDay(); val s = if (m.saatli) " " + saatYaz(t) else ""
        return when { m.at <= n -> "Maç sürüyor"; f == 0L -> if (m.saatli) "Bugün$s, ${sureYaz(m.at - n)} sonra" else "Bugün"; f == 1L -> "Yarın$s"; else -> "${t.dayOfMonth} ${AYLAR[t.monthValue - 1]}$s, $f gün sonra" }
    }
    fun yaz(l: List<Mac>) = JSONArray().apply { l.forEach { put(JSONObject().put("i", it.id).put("l", it.lig).put("t", it.takim).put("e", it.ev).put("d", it.dep).put("a", it.at).put("s", it.saatli)) } }
    fun oku(a: JSONArray?) = if (a == null) emptyList() else (0 until a.length()).map { a.getJSONObject(it) }.map { Mac(it.getString("i"), it.getString("l"), it.getString("t"), it.getString("e"), it.getString("d"), it.getLong("a"), it.optBoolean("s", true)) }
}

// ============================ Hava ============================
fun havaYazi(kod: Int): String = when (kod) { 0 -> "Açık"; 1 -> "Az\nbulutlu"; 2 -> "Parçalı\nbulutlu"; 3 -> "Bulutlu"; 45, 48 -> "Sisli"; in 51..57 -> "Çisenti"; in 61..67 -> "Yağmurlu"; in 71..77, 85, 86 -> "Karlı"; in 80..82 -> "Sağanak"; in 95..99 -> "Fırtınalı"; else -> "" }

// ============================ Hesap makinesi ============================
/** Parantez, dört işlem, virgül. Yazım yarımsa null döner. */
object Makine {
    fun hesap(s: String): BigDecimal? = runCatching { val p = Coz(s.replace('×', '*').replace('÷', '/').replace('−', '-').replace(',', '.').filter { !it.isWhitespace() }); val v = p.topla(); if (p.i != p.s.length) null else v }.getOrNull()
    private class Coz(val s: String) {
        var i = 0; private val mc = MathContext(18, RoundingMode.HALF_UP)
        fun topla(): BigDecimal { var v = carp(); while (i < s.length && s[i] in "+-") { val o = s[i++]; val b = carp(); v = if (o == '+') v.add(b, mc) else v.subtract(b, mc) }; return v }
        private fun carp(): BigDecimal { var v = tek(); while (i < s.length && (s[i] in "*/" || s[i] == '(')) { val o = if (s[i] == '(') '*' else s[i++]; val b = tek(); v = if (o == '*') v.multiply(b, mc) else v.divide(b, mc) }; return v }
        private fun tek(): BigDecimal {
            if (s[i] == '-') { i++; return tek().negate() }
            if (s[i] == '(') { i++; val v = topla(); require(i >= s.length || s[i] == ')'); if (i < s.length) i++; return v }
            val b = i; while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++; return BigDecimal(s.substring(b, i))
        }
    }
    fun yaz(v: BigDecimal): String {
        val r = v.round(MathContext(10, RoundingMode.HALF_UP)).stripTrailingZeros()
        if (r.signum() != 0 && (r.abs() >= BigDecimal("1E12") || r.abs() < BigDecimal("1E-7"))) return r.toEngineeringString().replace('.', ',')
        val p = r.toPlainString().split('.'); val t = p[0].removePrefix("-").reversed().chunked(3).joinToString(".").reversed()
        return (if (r.signum() < 0) "−" else "") + t + if (p.size > 1) "," + p[1] else ""
    }
    fun bas(s: String, t: String): String {
        val isl = "+−×÷"
        return when (t) {
            "C" -> ""; "sil" -> s.dropLast(1)
            "=" -> hesap(s)?.let { yaz(it).replace(".", "") } ?: s
            in listOf("+", "−", "×", "÷") -> if (s.isEmpty()) (if (t == "−") "−" else "") else if (s.last() in isl) s.dropLast(1) + t else s + t
            "," -> { val son = s.takeLastWhile { it.isDigit() || it == ',' }; if (',' in son) s else if (son.isEmpty()) s + "0," else "$s," }
            else -> if (s.length >= 40) s else s + t
        }
    }
}

/** Arama: Türkçe harfler sade harfle de bulunur. */
fun sade(s: String): String = s.lowercase(TR).map { when (it) { 'ı' -> 'i'; 'ş' -> 's'; 'ğ' -> 'g'; 'ü', 'û' -> 'u'; 'ö' -> 'o'; 'ç' -> 'c'; 'â' -> 'a'; 'î' -> 'i'; else -> it } }.joinToString("").replace("\u0307", "")
fun bul(ad: String, q: String): Int { val a = sade(ad); val b = sade(q.trim()); return when { b.isEmpty() -> 0; a.startsWith(b) -> 3; a.split(' ', '-', '.').any { it.startsWith(b) } -> 2; b in a -> 1; else -> 0 } }

fun haftaninGunleri(g: LocalDate): List<LocalDate> { val p = g.minusDays(g.dayOfWeek.value - 1L); return (0L..6L).map { p.plusDays(it) } }
