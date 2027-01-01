package com.esik.ana

/** Ana ekrandaki bir şey: uygulama, klasör ya da kart (widget). x,y,w,h hücre birimidir; s sayfadır. */
data class Oge(
    val id: Long, val tur: Int, val s: Int, val x: Int, val y: Int, val w: Int = 1, val h: Int = 1,
    /** uygulama: bileşen anahtarı; kart: sağlayıcının bileşeni */
    val k: String = "", val ad: String = "", val ic: List<String> = emptyList(), val wid: Int = 0,
) { companion object { const val UYG = 0; const val KLASOR = 1; const val KART = 2 } }

/** Yan etkisiz yerleşim hesapları; birim testleri doğrudan bunları çağırır. */
class Izgara(val kol: Int, val sat: Int) {
    fun sigar(l: List<Oge>, s: Int, x: Int, y: Int, w: Int = 1, h: Int = 1, haric: Long = -1): Boolean {
        if (x < 0 || y < 0 || x + w > kol || y + h > sat) return false
        return l.none { it.s == s && it.id != haric && it.x < x + w && x < it.x + it.w && it.y < y + h && y < it.y + it.h }
    }
    /** İlk boş yer: (sayfa, x, y). [bas] sayfasından arar, hiçbiri uymazsa yeni sayfa açar. */
    fun bos(l: List<Oge>, bas: Int = 0, w: Int = 1, h: Int = 1): Triple<Int, Int, Int> {
        val son = maxOf(l.maxOfOrNull { it.s } ?: -1, bas - 1)
        for (s in bas..son) for (y in 0..sat - h) for (x in 0..kol - w) if (sigar(l, s, x, y, w, h)) return Triple(s, x, y)
        return Triple(son + 1, 0, 0)
    }
    /** Aynı sayfada verilen hücreye en yakın boş hücre. */
    fun yakin(l: List<Oge>, s: Int, x: Int, y: Int): Pair<Int, Int>? =
        (0 until sat).flatMap { b -> (0 until kol).map { a -> a to b } }.filter { (a, b) -> sigar(l, s, a, b) }.minByOrNull { (a, b) -> (a - x) * (a - x) + (b - y) * (b - y) }

    /** Yeni uygulama dolu sayfaların en sonuna gider. */
    fun sona(l: List<Oge>): Triple<Int, Int, Int> {
        val son = l.filter { it.tur != Oge.KART }.maxOfOrNull { it.s } ?: return Triple(0, 0, 0)
        val dolu = l.filter { it.s == son && it.tur != Oge.KART }.maxOf { it.y * kol + it.x }
        for (i in dolu + 1 until kol * sat) if (sigar(l, son, i % kol, i / kol)) return Triple(son, i % kol, i / kol)
        return bos(l, son)
    }

    /** Düzen değişince taşanları sıradaki boş yere alır; hiçbir şey kaybolmaz. */
    fun yeniden(l: List<Oge>): List<Oge> {
        val o = mutableListOf<Oge>(); val tasan = mutableListOf<Oge>()
        l.sortedWith(compareBy({ it.s }, { it.y }, { it.x })).forEach { e ->
            val w = e.w.coerceIn(1, kol); val h = e.h.coerceIn(1, sat)
            if (sigar(o, e.s, e.x, e.y, w, h)) o += e.copy(w = w, h = h) else tasan += e.copy(w = w, h = h)
        }
        tasan.forEach { e -> val (s, x, y) = bos(o, e.s, e.w, e.h); o += e.copy(s = s, x = x, y = y) }
        return sikistir(o)
    }
    /** Boş kalan sayfaları kapatır; ilk sayfa boş olsa da kalır. */
    fun sikistir(l: List<Oge>): List<Oge> {
        val dolu = (l.map { it.s } + 0).distinct().sorted()
        return l.map { it.copy(s = dolu.indexOf(it.s)) }
    }

    /**
     * Bırakma. Boş hücre: taşır. Simgenin ortası ([orta]): klasör yapar ya da klasöre ekler.
     * Simgenin kenarı: o simge en yakın boş yere kayar. Kart başka kartın üstüne bırakılamaz; eski yerinde kalır.
     */
    fun birak(l: List<Oge>, id: Long, s: Int, x0: Int, y0: Int, orta: Boolean, yeniId: () -> Long): List<Oge> {
        val e = l.firstOrNull { it.id == id } ?: return l
        val x = x0.coerceIn(0, kol - e.w); val y = y0.coerceIn(0, sat - e.h)
        if (sigar(l, s, x, y, e.w, e.h, id)) return l.map { if (it.id == id) it.copy(s = s, x = x, y = y) else it }
        if (e.tur == Oge.KART) return l
        val h = l.firstOrNull { it.s == s && it.id != id && x in it.x until it.x + it.w && y in it.y until it.y + it.h } ?: return l
        if (h.tur == Oge.KART) return l
        if (orta && e.tur == Oge.UYG) {
            val kalan = l.filter { it.id != id }
            return if (h.tur == Oge.KLASOR) kalan.map { if (it.id == h.id) it.copy(ic = (it.ic + e.k).distinct()) else it }
            else kalan.map { if (it.id == h.id) Oge(yeniId(), Oge.KLASOR, h.s, h.x, h.y, ad = "Klasör", ic = listOf(h.k, e.k)) else it }
        }
        val b = l.filter { it.id != id }.let { k -> val (a, c) = yakin(k, s, x, y) ?: return l; a to c }
        return l.map { when (it.id) { id -> it.copy(s = s, x = x, y = y); h.id -> it.copy(x = b.first, y = b.second); else -> it } }
    }

    /** Klasörden çıkarır; tek uygulama kalırsa klasör o uygulamaya döner. */
    fun cikar(l: List<Oge>, klasor: Long, k: String, koy: Boolean, yeniId: () -> Long): List<Oge> {
        val f = l.firstOrNull { it.id == klasor } ?: return l
        val kalan = f.ic - k
        var o = when (kalan.size) { 0 -> l.filter { it.id != klasor }; 1 -> l.map { if (it.id == klasor) it.copy(tur = Oge.UYG, k = kalan[0], ad = "", ic = emptyList()) else it }; else -> l.map { if (it.id == klasor) it.copy(ic = kalan) else it } }
        if (koy) { val (s, x, y) = bos(o, f.s); o = o + Oge(yeniId(), Oge.UYG, s, x, y, k = k) }
        return o
    }
}
