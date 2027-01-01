package com.esik.ana

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class HesapTest {
    private val z = ZoneId.of("Europe/Istanbul")
    private fun ms(s: String) = LocalDateTime.parse(s).atZone(z).toInstant().toEpochMilli()
    private var n = 100L
    private val g = Izgara(5, 8)
    private fun u(id: Long, s: Int, x: Int, y: Int) = Oge(id, Oge.UYG, s, x, y, k = "p$id/c")
    private val ders = listOf(DersO("Mekanizma Tekniği", ms("2027-01-01T09:00"), ms("2027-01-01T12:00")), DersO("Akışkanlar", ms("2027-01-04T13:00"), ms("2027-01-04T15:00")), DersO("Isı Transferi", ms("2027-01-06T09:00"), ms("2027-01-06T12:00")))

    @Test fun dersKartininHalleri() {
        fun k(t: String, s: List<SinavO> = emptyList(), d: List<DersO> = ders) = DersKart.yap(d, s, ms(t), z)
        assertEquals(Kart("Mekanizma Tekniği", "40 dk sonra", "09.00"), k("2027-01-01T08:20"))
        k("2027-01-01T10:30").let { assertEquals("1 sa 30 dk kaldı", it.iki); assertEquals("Bitiş 12.00", it.uc); assertEquals(.5f, it.oran!!, .001f) }
        assertEquals(Kart("Bugün bitti", "Pazartesi 13.00", "Akışkanlar"), k("2027-01-01T12:10"))
        assertEquals(Kart("Bugün boş", "Yarın 09.00", "Isı Transferi"), k("2027-01-05T10:00"))
        val s = listOf(SinavO("Isı Transferi", ms("2027-01-11T10:00"), "D-204", false))
        assertEquals(Kart("Isı Transferi finali", "3 gün kaldı", "Pazartesi 10.00"), k("2027-01-08T10:00", s, emptyList()))
        assertEquals(Kart("Isı Transferi finali", "1 sa sonra", "10.00, D-204"), k("2027-01-11T09:00", s))
        assertEquals("Sınav sürüyor", k("2027-01-11T10:30", s).iki)
        assertEquals("ders günü sınav araya girmez", "40 dk sonra", k("2027-01-01T08:20", s).iki)
        assertEquals("Ders yok", k("2027-06-01T10:00").bas)
    }
    @Test fun birakmaVeKlasor() {
        val l = listOf(u(1, 0, 0, 0), u(2, 0, 1, 0))
        g.birak(l, 1, 0, 3, 3, false) { n++ }.first { it.id == 1L }.let { assertEquals(3 to 3, it.x to it.y) }
        val k = g.birak(l, 1, 0, 1, 0, true) { n++ }; assertEquals(1, k.size); assertEquals(Oge.KLASOR, k[0].tur); assertEquals(listOf("p2/c", "p1/c"), k[0].ic)
        g.birak(l, 1, 0, 1, 0, false) { n++ }.let { r -> assertEquals(2, r.size); assertEquals(1, r.first { it.id == 1L }.x); assertEquals("yer değişir", 0, r.first { it.id == 2L }.x) }
        val w = l + Oge(3, Oge.KART, 0, 0, 2, 4, 2); assertEquals("kart dolu yere inmez", w, g.birak(w, 3, 0, 0, 0, false) { n++ }); assertEquals("simge kartın üstüne inmez", w, g.birak(w, 1, 0, 1, 2, true) { n++ })
        val geri = g.cikar(k, k[0].id, "p1/c", true) { n++ }; assertEquals(2, geri.size); assertTrue(geri.all { it.tur == Oge.UYG })
    }
    @Test fun duzenKucuktenKaybetmez() {
        val l = (0 until 40).map { u(it.toLong(), 0, it % 5, it / 5) } + Oge(99, Oge.KART, 1, 0, 0, 5, 3)
        val k = Izgara(4, 6).yeniden(l); assertEquals(41, k.size); assertTrue(k.all { it.x + it.w <= 4 && it.y + it.h <= 6 })
        k.forEach { a -> assertTrue(Izgara(4, 6).sigar(k, a.s, a.x, a.y, a.w, a.h, a.id)) }
        assertEquals(Triple(0, 2, 0), g.sona(listOf(u(1, 0, 0, 0), u(2, 0, 1, 0))))
    }
    @Test fun makine() {
        fun h(s: String) = Makine.hesap(s)?.let { Makine.yaz(it) }
        assertEquals("576", h("128×4,5")); assertEquals("14", h("2+3×4")); assertEquals("20", h("(2+3)×4")); assertEquals("0,3333333333", h("1÷3")); assertEquals("1.234.567", h("1234567")); assertNull(h("5÷0")); assertNull(h("5+")); assertEquals("−2", h("3−5")); assertEquals("0,3", h("0,1+0,2")); assertEquals("10", h("2(5"))
        var s = ""; listOf("1", "2", "+", "×", "3", ",", ",", "5", "=").forEach { s = Makine.bas(s, it) }; assertEquals("42", s)
        assertEquals("sonuçla devam edilir", "1234568", Makine.bas(Makine.bas("1234567", "+") + "1", "="))
    }
    @Test fun fiksturVeGol() {
        val f = JSONObject("""{"events":[{"id":"1","date":"2027-01-16T16:00Z","timeValid":true,"league":{"slug":"tur.1"},"competitions":[{"competitors":[{"homeAway":"home","team":{"id":"436","displayName":"Fenerbahce","shortDisplayName":"Fenerbahce"}},{"homeAway":"away","team":{"id":"132335","displayName":"Amed SFK","shortDisplayName":"Amed SFK"}}]}]},{"id":"bozuk"}]}""")
        val m = Maclar.fikstur(f, "a").single(); assertEquals("Fenerbahçe" to "Amedspor", m.ev to m.dep); assertEquals(ms("2027-01-16T19:00"), m.at)
        assertEquals("16 Ocak 19.00, 15 gün sonra", Maclar.kalan(m, ms("2027-01-01T09:00"), z)); assertEquals("Bugün 19.00, 1 sa sonra", Maclar.kalan(m, ms("2027-01-16T18:00"), z))
        fun c(h: Int, a: Int, d: String = "") = Maclar.canli(JSONObject("""{"events":[{"id":"1","status":{"displayClock":"67'","type":{"state":"in"}},"competitions":[{"competitors":[{"homeAway":"home","score":"$h","team":{"id":"436"}},{"homeAway":"away","score":"$a","team":{"id":"132335"}}],"details":[$d]}]}]}"""), "1")!!
        val gol = """{"scoringPlay":true,"ownGoal":false,"clock":{"displayValue":"67'"},"team":{"id":"132335"},"athletesInvolved":[{"displayName":"Oyuncu Bir"}]}"""
        assertFalse("ilk bakış kutlanmaz", Maclar.golOldu(m, null, c(0, 1))); assertTrue(Maclar.golOldu(m, c(0, 0), c(0, 1))); assertFalse("rakibin golü", Maclar.golOldu(m, c(0, 1), c(1, 1))); assertFalse("iptal", Maclar.golOldu(m, c(0, 1), c(0, 0)))
        assertEquals("67. dakika, Oyuncu Bir", Maclar.golYazi(Maclar.sonGol(m, c(0, 1, gol))))
        assertTrue(Maclar.izle(m, m.at)); assertFalse(Maclar.izle(m.copy(lig = ""), m.at)); assertEquals(listOf(m), Maclar.oku(Maclar.yaz(listOf(m))))
        assertEquals(m, Maclar.bugun(listOf(m), ms("2027-01-16T23:30"), z)); assertNull(Maclar.bugun(listOf(m), ms("2027-01-17T00:30"), z))
    }
    @Test fun aramaTurkce() { assertTrue(bul("Çağrı", "cag") == 3); assertTrue(bul("İş Bankası", "is") == 3); assertEquals(0, bul("Rota", "x")); assertEquals(2, bul("Google Haritalar", "har")) }
}
