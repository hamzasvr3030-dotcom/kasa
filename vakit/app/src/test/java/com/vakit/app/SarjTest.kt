package com.vakit.app
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.*
class SarjTest {
    private val okul = JSONObject("""{"dersler":[{"ad":"Akışkanlar Mekaniği","kisa":"Akışkanlar"}],"program":[{"gun":1,"bas":780,"bit":900,"ders":"Akışkanlar Mekaniği"},{"gun":5,"bas":540,"bit":720,"ders":"Mekanizma"}],"dersSonu":"2027-01-08","tatil":["2027-01-01"],"sinavlar":[{"ders":"Akışkanlar Mekaniği","final":"2027-01-12T10:30","but":"2027-01-25T14:30"}]}""")
    private fun d(g: String, s: String) = Sarj.ders(okul, LocalDateTime.parse("${g}T$s"))
    @Test fun ders() { assertEquals(Bilet("Pazartesi 13.00", "Akışkanlar"), d("2027-01-01", "08:00")); assertEquals(Bilet("Yarın 13.00", "Akışkanlar"), d("2027-01-03", "20:00")); assertEquals(Bilet("Şu an, bitiş 15.00", "Akışkanlar"), d("2027-01-04", "13:30"))
        assertEquals(Bilet("Cuma 09.00", "Mekanizma"), d("2027-01-04", "15:00")); assertEquals(Bilet("Salı 10.30", "Akışkanlar finali"), d("2027-01-08", "12:00")); assertEquals(Bilet("25 Oca 14.30", "Akışkanlar bütü"), d("2027-01-12", "12:30")); assertEquals("Takvim bitti", d("2027-02-01", "10:00").alt); assertEquals("Bekleniyor", Sarj.ders(null, LocalDateTime.now()).alt) }
    @Test fun mac() { val m = JSONObject(File("src/main/assets/maclar.json").readText())
        fun x(s: String) = Sarj.mac(m, LocalDateTime.parse(s))
        assertEquals(Bilet("13 gün sonra", "Kasımpaşa – BJK"), x("2027-01-01T16:00")); assertEquals("Yarın 20.30", x("2027-01-13T10:00").ust); assertEquals("Maç oynanıyor", x("2027-01-14T21:00").ust); assertEquals(Bilet("3 gün sonra", "Göztepe – BJK"), x("2027-01-14T22:31")); assertEquals("BJK – Union SG", x("2027-01-18T10:00").alt); assertEquals("Bugün", x("2027-02-07T10:00").ust); assertEquals("Yeni liste gerek", x("2027-03-15T00:00").alt) }
    @Test fun pil() { assertEquals(Bilet("Dolmasına 1 sa 5 dk", "%66"), Sarj.pil(66, true, false, 65 * 60_000L)); assertEquals("Şarj oluyor", Sarj.pil(66, true, false, -1).ust); assertEquals("Şarj doldu", Sarj.pil(100, true, false, -1).ust); assertEquals("Pil", Sarj.pil(40, false, false, -1).ust) }
    @Test fun vakitYazi() { val t = LocalDateTime.parse("2027-01-01T15:47:00"); assertEquals(Bilet("Akşama 1 sa 30 dk", "17.17"), Sarj.vakit(t, 4 to t.plusMinutes(90))); assertTrue(Sarj.gece(t.withHour(23))); assertTrue(Sarj.gece(t.withHour(6))); assertFalse(Sarj.gece(t)) }
    @Test fun donus() { assertEquals(0, SarjGorunum.donus(0, 0)); assertEquals(90, SarjGorunum.donus(270, 0)); assertEquals(0, SarjGorunum.donus(270, 90)); assertEquals(270, SarjGorunum.donus(90, 0)); assertEquals(0, SarjGorunum.donus(90, 270)) }
}
