package com.vakit.app
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.File
import java.time.*
class YeniTest {
    @Before fun kur() { Kaynak.ac = { File("src/main/assets/$it").readText() } }
    @Test fun sessiz() { val c = LocalDate.of(2027, 1, 1); val v = Vakitler.gun(c); val s = Durum(cami = true, camiDk = 20); assertTrue(CamiSessiz.araliklar(c, Durum()).isEmpty())
        val l = CamiSessiz.araliklar(c, s); assertEquals(4, l.size); assertEquals(c.atStartOfDay().plusMinutes(v[2] - 10L), l[0].bas); assertEquals(60, Duration.between(l[0].bas, l[0].bit).toMinutes()); assertEquals(20, Duration.between(l[1].bas, l[1].bit).toMinutes())
        assertEquals(1, CamiSessiz.araliklar(c, s.copy(camiCuma = true)).size); assertEquals(0, CamiSessiz.araliklar(c.minusDays(1), s.copy(camiCuma = true)).size); assertEquals(l[0].bas, CamiSessiz.sirada(c.minusDays(1).atTime(23, 0), s.copy(camiCuma = true)))
        assertEquals(l[1], CamiSessiz.simdi(l[1].bas, s)); assertNull(CamiSessiz.simdi(l[1].bit, s)); assertEquals(l[1].bit, CamiSessiz.sirada(l[1].bas, s)); assertNull(CamiSessiz.sirada(l[1].bas, Durum())) }
    @Test fun camiler() { val t = """{"elements":[{"type":"node","lat":37.92,"lon":40.24,"tags":{"name":"Uzak Camii"}},{"type":"way","center":{"lat":37.9109,"lon":40.24},"tags":{"name":"Yakın Camii"}},{"type":"node","lat":37.91095,"lon":40.24001,"tags":{}},{"type":"way","tags":{}}]}"""
        val l = Camiler.coz(t, 37.91, 40.24); assertEquals(listOf("Yakın Camii", "Uzak Camii"), l.map { it.ad }); assertEquals(100.0, l[0].m.toDouble(), 2.0); assertEquals(2, l[0].dk); assertEquals(0.0, l[0].aci, .5); assertEquals("kuzeyde", Hesap.yon(l[0].aci)); assertEquals("1,1 km", l[1].yazi); assertEquals("100 m", l[0].yazi) }
    @Test fun ezber() { Kaynak.ayetler.values.flatten().forEach { a -> val k = Ezber.kelimeler(Kaynak.ayir(a).second); assertTrue("${a.sure}:${a.no}", k.isNotEmpty()); assertEquals(Kaynak.ayir(a).second.trim().split(Regex("\\s+")).joinToString(" "), k.joinToString(" ")); (1..3).forEach { s -> assertTrue(Ezber.kapali(k.size, s).isNotEmpty()); assertTrue(Ezber.kapali(k.size, s).all { it in k.indices }) }; assertTrue(Ezber.kapali(k.size, 3).size >= Ezber.kapali(k.size, 2).size) }
        assertEquals(1, Uyku.sonraki(1, 7)); assertEquals(5, Uyku.sonraki(1, 4)); assertEquals(.85f, Uyku.ses(90_000), 0f); assertEquals(0f, Uyku.ses(-5), 0f); assertTrue(Uyku.ses(30_000) in .4f.. .45f)
        val d = Durum(cami = true, camiCuma = true, camiDk = 45, camiTam = true, ezber = mapOf("112:1" to 4, "112:2" to 1), uykuSure = 36, uykuDk = 45); assertEquals(d, Depo.oku(org.json.JSONObject(Depo.json(d).toString()))); assertEquals(1, Ezber.biten(112, d)) }
}
