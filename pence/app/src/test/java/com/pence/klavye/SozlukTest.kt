package com.pence.klavye

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class SozlukTest {
    companion object { val s = Sozluk(File("src/main/assets/sozluk.txt").readLines().asSequence()) }
    @Test fun boy() = assertTrue(s.boy > 100_000)
    @Test fun turkceHarf() { assertEquals("çalışma", kucuk("ÇALIŞMA")); assertEquals("İYİ", buyuk("iyi")); assertEquals("calisma", katla("çalışma")); assertEquals("iyi", kucuk("İYİ")) }
    @Test fun harfDuzeltme() = mapOf("cok" to "çok", "guzel" to "güzel", "icin" to "için", "degil" to "değil", "ogrenci" to "öğrenci", "besiktas" to "beşiktaş", "calisiyorum" to "çalışıyorum", "tesekkurler" to "teşekkürler").forEach { (y, d) -> assertEquals(y, d, s.duzelt(y)) }
    @Test fun tusHatasi() = mapOf("gidiyprum" to "gidiyorum", "merhava" to "merhaba", "yarin" to "yarın", "nasilsim" to "nasılsın", "bekliyrum" to "bekliyorum", "tamma" to "tamam").forEach { (y, d) -> assertEquals(y, d, s.duzelt(y)) }
    @Test fun dogruyaDokunma() = listOf("merhaba", "geliyorum", "kartal", "ders", "akışkanlar", "Hamza", "evdeyim", "slm", "kar").forEach { w -> val k = kucuk(w); if (s.var_(k)) assertNull(w, s.duzelt(w)) }
    @Test fun bilinmeyenUzunKelime() { assertNull(s.duzelt("toplantıdaymışsınızdır")); assertNull(s.duzelt("x7k")) }
    @Test fun ogrenilenDuzeltilmez() = assertNull(s.duzelt("dicleli", mapOf("dicleli" to 2)))
    @Test fun oneri() { assertTrue("güzel" in s.oner("guz", 3)); assertTrue("merhaba" in s.oner("merh", 3)); assertEquals("bir", s.oner("bir", 3).first()); assertTrue(s.oner("ş", 3).all { it.startsWith("ş") }); assertTrue("svrgames" in s.oner("svr", 3, mapOf("svrgames" to 3))) }
    @Test fun sirali() { assertEquals("akşam", s.oner("ak", 1, emptyMap(), mapOf("akşam" to 5)).first()) }
    @Test fun uydurma() { assertEquals("Güzel", uydur("güzel", "Guz")); assertEquals("GÜZEL", uydur("güzel", "GUZ")); assertEquals("İyi", uydur("iyi", "İy")) }
    @Test fun hafiza() { val h = Hafiza(3); h.yaz(null, "iyi"); h.yaz("iyi", "geceler"); h.yaz("iyi", "geceler"); assertEquals(2, h.sonra("iyi")["geceler"]); val y = Hafiza(); y.oku(h.metin()); assertEquals(h.kelime, y.kelime); assertEquals(2, y.sonra("iyi")["geceler"]); h.yaz(null, "ab"); h.yaz(null, "cd"); assertEquals(3, h.kelime.size); h.yaz(null, "12345"); assertFalse("12345" in h.kelime) }
    @Test fun duzenler() { for (p in 0..2) for (r in listOf(true, false)) for (y in 0..2) { val d = duzen(p, r, y); assertEquals(if (p == 0 && r) 5 else 4, d.size); assertEquals(1, d.flatten().count { it.is_ == Is.SIL }); assertEquals(1, d.flatten().count { it.is_ == Is.ENTER }) }; val h = duzen(0, false, 0).flatten().filter { it.is_ == Is.HARF }.joinToString("") { it.yazi }; "abcçdefgğhıijklmnoöprsştuüvyz".forEach { assertTrue("$it", it in h) } }
    @Test fun hiz() { val t = System.nanoTime(); repeat(20) { s.duzelt("gidiyprum"); s.oner("g", 3) }; val ms = (System.nanoTime() - t) / 1e6 / 20; println("SURE $ms ms"); assertTrue(ms < 60) }
}
