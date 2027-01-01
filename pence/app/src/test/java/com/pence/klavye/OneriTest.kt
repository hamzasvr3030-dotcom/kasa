package com.pence.klavye

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class OneriTest {
    companion object { val s get() = SozlukTest.s; val sira = Sira(File("src/main/assets/sira.txt").readLines().asSequence()) }
    @Test fun baglamlar() { assertEquals(null to "^", baglam("")); assertEquals(null to "^", baglam("Geldim. ")); assertEquals("çok" to "teşekkür", baglam("sana Çok teşekkür ")); assertEquals(null to "selam", baglam("selam ")); assertEquals(null to null, baglam("saat 12 ")); assertEquals("tamam" to "hamza'nın", baglam("tamam Hamza'nın ")); assertEquals(null to "gel", baglam("evet, gel ")) }
    @Test fun kelimeyeDonus() { assertEquals("kitap", sonKelime("yeni kitap")); assertEquals("Hamza'nın", sonKelime("Hamza'nın")); assertNull(sonKelime("yeni ")); assertNull(sonKelime("site.com")); assertNull(sonKelime("a@b")); assertNull(sonKelime("12kg")); assertEquals("ev", sonKelime("(ev")); assertNull(sonKelime("")) }
    @Test fun sirada() { assertTrue(sira.boy > 50_000)
        fun t(x: String) = baglam(x).let { (a, b) -> tahmin(a, b, sira, Hafiza()) }
        assertEquals("ederim", t("teşekkür ").first()); assertTrue("geceler" in tahmin("sana", "iyi", sira, Hafiza(), 8)); assertTrue("dilerim" in t("özür ")); assertTrue("özledim" in t("seni çok ")); assertEquals(3, t("").size); assertEquals(3, t("akışkanlarcılık ").size); assertTrue(t("saat 12 ").isEmpty())
        val h = Hafiza(); repeat(2) { h.yaz("teşekkür", "hocam") }; assertEquals("hocam", tahmin(null, "teşekkür", sira, h).first()); h.unut("hocam"); assertFalse("hocam" in tahmin(null, "teşekkür", sira, h)); val y = Hafiza(); y.oku(h.metin()); assertTrue("hocam" in y.yasak) }
    @Test fun baglamliTamamlama() { assertEquals("ederim", s.oner("ed", 1, emptyMap(), agirlik(null, "teşekkür", sira, Hafiza())).first()); assertTrue("geceler" in s.oner("gec", 2, emptyMap(), agirlik(null, "iyi", sira, Hafiza()))) }
    @Test fun ekler() { mapOf("ogretmenlerimizden" to "öğretmenlerimizden", "kartallarimizin" to "kartallarımızın", "bilgisayarimdaki" to "bilgisayarımdaki", "telefonlarinizdan" to "telefonlarınızdan").forEach { (y, d) -> assertEquals(y, d, s.ekli(y)) }; assertNull(s.ekli("gidiyprum")); assertNull(s.ekli("kitaplerden")); assertEquals("dicleliler", s.ekli("dicleliler", mapOf("dicleli" to 3))); assertNull(s.duzelt("akışkanlarımızdan")) }
    /** Ek kuralı gerçek yazım hatalarını kaçırmamalı. */
    @Test fun hataIsabeti() {
        val r = java.util.Random(1903); val yakin = mapOf('a' to "sq", 'e' to "wr", 'i' to "uo", 'k' to "lj", 'l' to "k", 'm' to "n", 'n' to "bm", 'r' to "et", 's' to "ad", 't' to "ry", 'd' to "sf", 'o' to "ip", 'u' to "yı", 'y' to "tu", 'b' to "vn", 'g' to "fh", 'z' to "x")
        val l = ArrayList<Pair<String, Int>>(); ('a'..'z').forEach { c -> s.gez(c) { w, n -> if (w.length in 6..11 && n > 128) l += w to n } }; l.shuffle(r); var dogru = 0; var yanlis = 0; val ornek = l.take(1500)
        for ((w, _) in ornek) { val i = 1 + r.nextInt(w.length - 2); val y = yakin[w[i]]?.let { w.substring(0, i) + it[r.nextInt(it.length)] + w.substring(i + 1) } ?: (w.substring(0, i) + w.substring(i + 1)); val d = s.duzelt(y); if (d == w) dogru++ else if (d != null) yanlis++ }
        println("DUZELTME ${ornek.size} dogru ${100 * dogru / ornek.size} yanlis ${100 * yanlis / ornek.size}"); assertTrue(dogru > ornek.size * .6)
    }
    @Test fun hiz() { val t = System.nanoTime(); repeat(50) { s.duzelt("bekliyrumlar"); tahmin("seni", "çok", sira, Hafiza()); s.ekli("arkadaslarimizdan") }; val ms = (System.nanoTime() - t) / 5e7; println("SURE2 $ms ms"); assertTrue(ms < 60) }
}
