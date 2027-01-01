package com.pence.klavye

import kotlin.math.hypot

/** Parmağı kaldırmadan çizilen yolu kelimeye çevirir. [tus]: harf → tuşun ortası, [en]: tuş genişliği. */
object Kaydirma {
    private const val N = 28
    fun uzunluk(p: List<FloatArray>): Float { var u = 0f; for (i in 1 until p.size) u += hypot(p[i][0] - p[i - 1][0], p[i][1] - p[i - 1][1]); return u }
    private fun ornekle(p: List<FloatArray>, u: Float, o: FloatArray) {
        val adim = u / (N - 1); var gecen = 0f; var k = 1; o[0] = p[0][0]; o[1] = p[0][1]; var n = 1; var ax = p[0][0]; var ay = p[0][1]
        while (k < p.size && n < N - 1) { val d = hypot(p[k][0] - ax, p[k][1] - ay); if (gecen + d >= adim && d > 0f) { val t = (adim - gecen) / d; ax += (p[k][0] - ax) * t; ay += (p[k][1] - ay) * t; o[2 * n] = ax; o[2 * n + 1] = ay; n++; gecen = 0f } else { gecen += d; ax = p[k][0]; ay = p[k][1]; k++ } }
        while (n < N) { o[2 * n] = p.last()[0]; o[2 * n + 1] = p.last()[1]; n++ }
    }
    fun coz(yol: List<FloatArray>, tus: Map<Char, FloatArray>, en: Float, s: Sozluk, kac: Int = 4, ogren: Map<String, Int> = emptyMap(), sonra: Map<String, Int> = emptyMap()): List<String> {
        if (yol.size < 3) return emptyList(); val u = uzunluk(yol); if (u < en) return emptyList()
        val b = yol.first(); val z = yol.last(); val g = FloatArray(2 * N); val t = FloatArray(2 * N); ornekle(yol, u, g)
        fun uzak(c: Char, p: FloatArray) = tus[c]?.let { hypot(it[0] - p[0], (it[1] - p[1]) * .8f) } ?: Float.MAX_VALUE
        val en_ = ArrayList<Pair<String, Float>>()
        fun dene(w: String, sik: Int) {
            if (w.length < 2 || uzak(w[0], b) > en * 1.25f || uzak(w[w.length - 1], z) > en * 1.35f) return
            val k = ArrayList<FloatArray>(w.length); for (c in w) { val m = tus[c] ?: tus[katla(c.toString())[0]] ?: return; if (k.isEmpty() || k.last() !== m) k += m }
            if (k.size < 2) return; val l = uzunluk(k); if (l > u * 1.45f + en || l < u * .55f - en) return
            ornekle(k, l, t); var d = 0f; for (i in 0 until N) d += hypot(g[2 * i] - t[2 * i], g[2 * i + 1] - t[2 * i + 1]) * (if (i < 2 || i > N - 3) 1.6f else 1f)
            val p = d / (N * en) * 100f + kotlin.math.abs(l - u) / en * 2.2f - sik * .17f - (ogren[w] ?: 0).coerceAtMost(15) * .9f - (sonra[w] ?: 0).coerceAtMost(8) * 3f
            var i = en_.size; while (i > 0 && en_[i - 1].second > p) i--; if (i < kac && en_.none { it.first == w }) { en_.add(i, w to p); if (en_.size > kac) en_.removeAt(kac) }
        }
        tus.keys.filter { uzak(it, b) <= en * 1.25f }.map { katla(it.toString())[0] }.distinct().forEach { s.gez(it, ::dene) }
        ogren.forEach { (w, n) -> if (n > 1 && !s.var_(w)) dene(w, 130) }
        return en_.map { it.first }
    }
}

/** Geri al ve yinele: imlecin solundaki değişiklikleri tutar. */
class Gecmis(private val sinir: Int = 80) {
    class Adim(val eski: String, val yeni: String, val tur: String)
    val geri = ArrayDeque<Adim>(); val ileri = ArrayDeque<Adim>()
    fun sil() { geri.clear(); ileri.clear() }
    /** İki hâl arasındaki farkı kaydeder; aynı türden art arda gelenler tek adım olur. */
    fun ekle(once: String, simdi: String, tur: String, birlestir: Boolean) {
        if (once == simdi) return; ileri.clear(); var o = 0; while (o < once.length && o < simdi.length && once[o] == simdi[o]) o++
        var a = Adim(once.substring(o), simdi.substring(o), tur); val s = geri.lastOrNull()
        if (birlestir && s != null && s.tur == tur) { if (a.eski.isEmpty()) { geri.removeLast(); a = Adim(s.eski, s.yeni + a.yeni, tur) } else if (a.yeni.isEmpty() && s.yeni.isEmpty()) { geri.removeLast(); a = Adim(a.eski + s.eski, "", tur) } else if (s.yeni.endsWith(a.eski)) { geri.removeLast(); a = Adim(s.eski, s.yeni.dropLast(a.eski.length) + a.yeni, tur) } }
        else if (tur == "bosluk" && a.eski.isEmpty() && a.yeni == " " && s != null && s.tur in listOf("harf", "kaydir")) { geri.removeLast(); a = Adim(s.eski, s.yeni + " ", "bosluk") }
        geri += a; if (geri.size > sinir) geri.removeFirst()
    }
    fun geriAl(): Adim? = geri.removeLastOrNull()?.also { ileri += it }
    fun yinele(): Adim? = ileri.removeLastOrNull()?.also { geri += it }
}
/** Sık kelimelere emoji önerisi. */
val KELIME_EMOJI = "günaydın ☀️ gece 🌙 geceler 🌙 kalp 🖤 seviyorum ❤️ tamam 👍 tamamdır 👍 kahve ☕ çay ☕ gol ⚽ maç ⚽ kartal 🦅 beşiktaş 🖤 güldüm 😂 komik 😂 üzgünüm 😔 üzüldüm 😔 ağlıyorum 😭 yemek 🍽️ acıktım 😋 pizza 🍕 uyku 😴 uyuyorum 😴 uykum 😴 ders 📚 dersteyim 📚 sınav 📝 final 📝 teşekkürler 🙏 eyvallah 🤝 inşallah 🤲 amin 🤲 mübarek 🤲 doğum 🎂 kutlu 🎉 tebrikler 🎉 harika 🔥 süper 🔥 ateş 🔥 kar ❄️ yağmur 🌧 güneş ☀️ soğuk 🥶 sıcak 🥵 araba 🚗 otobüs 🚌 yolda 🚶 geliyorum 🏃 koşuyorum 🏃 müzik 🎵 şarkı 🎶 oyun 🎮 telefon 📱 para 💸 ev 🏠 evde 🏠 yurt 🏢 okul 🏫 robot 🤖 motor ⚙️ makine ⚙️ bayrak 🇹🇷 türkiye 🇹🇷 kupa 🏆 kazandık 🏆 şampiyon 🏆 spor 💪 güçlü 💪 merhaba 👋 selam 👋 bekle ⏳ saat ⏰ alarm ⏰ kedi 🐱 köpek 🐶 çiçek 🌹 gül 🌹 yıldız ⭐".split(' ').chunked(2).associate { it[0] to it[1] }
