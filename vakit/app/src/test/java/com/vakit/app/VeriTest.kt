package com.vakit.app
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.File
import java.time.*
import kotlin.math.abs
class VeriTest {
    @Before fun kur() { Kaynak.ac = { File("src/main/assets/$it").readText() } }
    @Test fun kuranTam() { assertEquals(114, Kaynak.sureler.size); assertEquals(6236, Kaynak.ayetler.values.sumOf { it.size }); Kaynak.sureler.forEach { s -> assertEquals(s.ayet, Kaynak.ayetler[s.no]!!.size); Kaynak.ayetler[s.no]!!.forEachIndexed { i, a -> assertEquals(i + 1, a.no); assertTrue(a.ar.isNotBlank() && a.tr.isNotBlank()) } }; assertEquals(30, Kaynak.cuzler.size); assertEquals(2 to 142, Kaynak.cuzler[1])
        // Besmele 1 ve 9 dışında her surede ayrılır, geriye ayet kalır.
        assertEquals(112, Kaynak.sureler.count { Kaynak.ayir(Kaynak.ayet(it.no, 1)!!).first }) }
    @Test fun kaynaklar() { assertEquals(712, Kaynak.hadisler.size); assertTrue(Kaynak.hadisler.all { it.metin.isNotBlank() && it.kaynak.isNotBlank() }); SUNNETLER.forEach { assertNotNull(it.ad, Kaynak.hadisId[it.hadis]) }; AYET_DUALAR.forEach { assertNotNull(Kaynak.ayet(it.first, it.second)) }; assertEquals(99, Kaynak.esma.size); assertEquals(81, Kaynak.yerler.size); assertTrue(Kaynak.yerler.any { y -> y.ilceler.any { it.second == "9402" } }) }
    @Test fun diyanetleAyni() { val m = Vakitler.coz(JSONArray(File("src/test/diyanet-diyarbakir.json").readText())); assertTrue(m.size >= 28); m.forEach { (d, v) -> Hesap.gun(d, 37.91, 40.24, 3.0).forEachIndexed { i, x -> assertTrue("$d ${VAKITLER[i]} $x ${v[i]}", abs(x - v[i]) <= 1) } } }
    @Test fun kible() { assertEquals(181.0, Hesap.kible(37.91, 40.24), 1.0); assertEquals(151.6, Hesap.kible(41.01, 28.98), 1.0); assertEquals("güneyde", Hesap.yon(181.0)) }
    @Test fun ramazan() { val r = Gunler.ramazan(LocalDate.of(2026, 12, 28)); assertEquals(29, r.uzun); assertEquals(42, java.time.temporal.ChronoUnit.DAYS.between(LocalDate.of(2026, 12, 28), r.bas)); assertTrue(Gunler.ramazandaMi(LocalDate.of(2027, 3, 8))); assertFalse(Gunler.ramazandaMi(LocalDate.of(2027, 3, 9))); val s = Gunler.ramazan(LocalDate.of(2027, 3, 9)); assertEquals(2028, s.bas.year); assertEquals(1, s.bas.monthValue); assertFalse(s.kesin) }
    @Test fun sirada() { val (i, z) = Vakitler.sirada(LocalDateTime.of(2026, 12, 28, 1, 45)); assertEquals(0, i); assertEquals(LocalDate.of(2026, 12, 28), z.toLocalDate()); val (j, y) = Vakitler.sirada(LocalDateTime.of(2026, 12, 28, 22, 0)); assertEquals(0, j); assertEquals(LocalDate.of(2026, 12, 29), y.toLocalDate()) }
    @Test fun arama() { assertTrue((Ara.bul("36:12").single() as Bulgu.A).a.let { it.sure == 36 && it.no == 12 }); assertEquals("Yâsîn", (Ara.bul("yasin").first() as Bulgu.S).s.ad); assertTrue((Ara.bul("yasin 12").first() as Bulgu.A).a.no == 12); assertTrue(Ara.bul("kolaylaştırınız").any { it is Bulgu.H }); assertTrue(Ara.bul("zorlukla beraber").any { it is Bulgu.A && it.a.sure == 94 }) }
    @Test fun saklama() { val d = Durum(namaz = mapOf("2026-12-28" to setOf(0, 2)), sunnet = mapOf("2026-12-28" to mapOf("selam" to 3)), oruc = setOf("2027-02-08"), kazaNamaz = 4, isaret = listOf(Isaret("a", "ayet", "2:255", 1, 5)), cuz = setOf(1, 30), sonSure = 36, sonAyet = 12); assertEquals(d, Depo.oku(org.json.JSONObject(Depo.json(d).toString()))) }
    @Test fun gunun() { val g = LocalDate.of(2026, 12, 28); assertEquals(Gunun.hadis(g).id, Gunun.hadis(g).id); assertTrue((0L..200L).map { Gunun.hadis(g.plusDays(it)).id }.toSet().size > 80); println("HADIS " + Gunun.hadis(g).kisa); (0L..28L).forEach { val a = Gunun.dua(g.plusDays(it)); println("DUA ${a.sure}:${a.no} ${a.tr}") } }
}
