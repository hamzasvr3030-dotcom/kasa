package com.pence.klavye

import java.util.Locale

val TR: Locale = Locale.forLanguageTag("tr")
fun kucuk(s: String): String = s.lowercase(TR).replace("i\u0307", "i")
fun buyuk(s: String): String = s.uppercase(TR)
private const val OZEL = "çğıöşüâîû"
private const val DUZ = "cgiosuaiu"
/** Türkçe harfleri düz karşılığına indirir: "çalışma" → "calisma". */
fun katla(s: String): String { val b = StringBuilder(s.length); for (c in s) { val i = OZEL.indexOf(c); b.append(if (i >= 0) DUZ[i] else c) }; return b.toString() }

private val YAKIN = mapOf(
    'q' to "wa", 'w' to "qeas", 'e' to "wrsd", 'r' to "etdf", 't' to "ryfg", 'y' to "tugh", 'u' to "yihj", 'i' to "uojk", 'o' to "ipkl", 'p' to "ol",
    'a' to "qwsz", 's' to "awedzx", 'd' to "serfxc", 'f' to "drtgcv", 'g' to "ftyhvb", 'h' to "gyujbn", 'j' to "huiknm", 'k' to "jiolm", 'l' to "kop",
    'z' to "asx", 'x' to "zsdc", 'c' to "xdfv", 'v' to "cfgb", 'b' to "vghn", 'n' to "bhjm", 'm' to "njk")

/** Türkçe sözlük: kelimeler düz hâllerine göre sıralıdır. Hepsi telefonda durur, internet kullanılmaz. */
class Sozluk(satirlar: Sequence<String>) {
    private val kelime: Array<String>; private val duz: Array<String>; private val sik: IntArray
    init {
        val k = ArrayList<String>(115_000); val s = ArrayList<Int>(115_000)
        satirlar.forEach { val t = it.indexOf('\t'); if (t > 0) { k += it.substring(0, t); s += it.substring(t + 1).trim().toInt() } }
        kelime = k.toTypedArray(); duz = Array(k.size) { katla(k[it]) }; sik = IntArray(s.size) { s[it] }
    }
    val boy get() = kelime.size
    private fun alt(d: String): Int { var a = 0; var b = duz.size; while (a < b) { val m = (a + b) ushr 1; if (duz[m] < d) a = m + 1 else b = m }; return a }
    private fun yer(w: String): Int { val d = katla(w); var i = alt(d); while (i < duz.size && duz[i] == d) { if (kelime[i] == w) return i; i++ }; return -1 }
    fun var_(w: String) = yer(w) >= 0
    /** Yazılan özel harfler korunur: "ş" yazan birine "s"li kelime önerilmez. */
    private fun uyar(giris: String, w: String): Boolean { for (i in giris.indices) { val g = giris[i]; if (g in OZEL && w[i] != g) return false }; return true }

    fun oner(giris: String, n: Int, ogren: Map<String, Int> = emptyMap(), sonra: Map<String, Int> = emptyMap()): List<String> {
        val g = kucuk(giris); if (g.isEmpty()) return emptyList(); val d = katla(g)
        val en = ArrayList<Pair<String, Int>>(n + 1)
        fun koy(w: String, p: Int) { val e = en.indexOfFirst { it.first == w }; if (e >= 0) { if (en[e].second >= p) return; en.removeAt(e) }; var i = en.size; while (i > 0 && en[i - 1].second < p) i--; if (i < n) { en.add(i, w to p); if (en.size > n) en.removeAt(n) } }
        var i = alt(d)
        while (i < duz.size && duz[i].startsWith(d)) { val w = kelime[i]; if (uyar(g, w)) koy(w, sik[i] + (if (duz[i].length == d.length) 45 else 0) + (if (w.startsWith(g)) 8 else 0) + (ogren[w] ?: 0).coerceAtMost(20) * 4 + (sonra[w] ?: 0).coerceAtMost(10) * 12); i++ }
        for ((w, k) in ogren) if (k > 1 && w.length >= d.length && katla(w).startsWith(d) && uyar(g, w) && !var_(w)) koy(w, 120 + k.coerceAtMost(20) * 5)
        return en.map { it.first }
    }

    /** İlk harfi (düz hâliyle) [c] olan kelimeleri sırayla verir. */
    fun gez(c: Char, f: (String, Int) -> Unit) { var i = alt(c.toString()); while (i < duz.size && duz[i][0] == c) { f(kelime[i], sik[i]); i++ } }

    /** Bilinmeyen kelime için en olası doğru yazım; emin değilse null. */
    fun duzelt(giris: String, ogren: Map<String, Int> = emptyMap(), sonra: Map<String, Int> = emptyMap()): String? {
        val g = kucuk(giris); if (g.length < 2 || var_(g) || (ogren[g] ?: 0) > 1 || g.any { !it.isLetter() }) return null
        val d = katla(g); var en: String? = null; var puan = 0
        fun bak(a: String, ceza: Int, harf: Boolean) { var i = alt(a); while (i < duz.size && duz[i] == a) { val p = sik[i] - ceza + (sonra[kelime[i]] ?: 0).coerceAtMost(6) * 3; if (p > puan && (!harf || uyar(g, kelime[i]))) { puan = p; en = kelime[i] }; i++ } }
        bak(d, 0, true); if (en == null) bak(d, 6, false)
        if (en != null) return en
        if (g.length < 4) return null
        ekli(g, ogren)?.let { return if (it == g) null else it }
        for (i in d.indices) {
            YAKIN[d[i]]?.forEach { bak(d.substring(0, i) + it + d.substring(i + 1), 20, false) }
            bak(d.removeRange(i, i + 1), if (i > 0 && d[i] == d[i - 1]) 8 else 22, false)
            if (i < d.length - 1 && d[i] != d[i + 1]) bak(d.substring(0, i) + d[i + 1] + d[i] + d.substring(i + 2), 12, false)
        }
        for (i in 1..d.length) for (c in 'a'..'z') bak(d.substring(0, i) + c + d.substring(i), 24, false)
        return if (puan >= 92) en else null
    }

    /** Sözlükte olmayan ama bilinen bir kelimeye kurallı ek almış yazım: "ogretmenlerimizden" → "öğretmenlerimizden". Değilse null. */
    fun ekli(giris: String, ogren: Map<String, Int> = emptyMap()): String? {
        val g = kucuk(giris); val d = katla(g); if (d.any { it !in 'a'..'z' }) return null
        for (n in d.length - 1 downTo 3) {
            val k = d.substring(0, n); val kokler = ArrayList<Pair<String, Int>>(); var i = alt(k)
            while (i < duz.size && duz[i] == k) { if (sik[i] >= (if (n == 3) 128 else 104)) kokler += kelime[i] to sik[i]; i++ }
            for ((w, c) in ogren) if (c > 1 && w.length == n && katla(w) == k) kokler += w to 150
            for ((w, _) in kokler.sortedByDescending { it.second }) Ek.ekle(w, d.substring(n), 0)?.let { if (uyar(g, it)) return it }
        }
        return null
    }
}

/** İsimlere gelen kurallı ekler; ünlü ve ünsüz uyumuyla üretilir. */
object Ek {
    private val KALIP = "lAr lArI lArIn lArIm lArImIz lArInIz lArInDA lArInDAn lArInA lArInI ImIzIn InIzIn ImIz InIz Im In I sI A yA nA yI nI nIn DA nDA DAn nDAn lA ylA CA lI sIz lIk DIr yIm sIn yIz sInIz yDI DI mIş yken m n mIz nIz CI DAki nDAki".split(' ')
    private const val UNLU = "aeıioöuü"; private const val SERT = "fstkçşhp"
    private fun uret(kok: String, kalip: String): String? {
        val son = kok.last(); val unluSon = son in UNLU; val ilk = kalip[0]; val u = ilk == 'A' || ilk == 'I'
        if (u && unluSon) return null; if (!unluSon && (ilk in "ynm" && kalip != "mIş" || kalip == "sI")) return null
        val b = StringBuilder(kok); var v = kok.lastOrNull { it in UNLU } ?: return null
        for (c in kalip) { val h = when (c) { 'A' -> if (v in "aıou") 'a' else 'e'; 'I' -> when (v) { 'a', 'ı' -> 'ı'; 'e', 'i' -> 'i'; 'o', 'u' -> 'u'; else -> 'ü' }; 'D' -> if (b.last() in SERT) 't' else 'd'; 'C' -> if (b.last() in SERT) 'ç' else 'c'; else -> c }; b.append(h); if (h in UNLU) v = h }
        return b.toString()
    }
    /** [kok] sonuna ek getirerek düz hâli [kalan] olan yazımı bulur. */
    fun ekle(kok: String, kalan: String, n: Int): String? {
        if (kalan.isEmpty()) return kok; if (n > 3) return null
        for (e in KALIP) { if (e.length > kalan.length) continue; val y = uret(kok, e) ?: continue; val k = katla(y.substring(kok.length)); if (kalan.startsWith(k)) ekle(y, kalan.substring(k.length), n + 1)?.let { return it } }
        return null
    }
}

/** Sıradaki kelime bilgisi: "önceki kelime(ler)" → en sık gelenler. Anahtarlar sıralıdır, cümle başı "^" ile tutulur. */
class Sira(satirlar: Sequence<String>) {
    private val l = satirlar.filter { it.indexOf('\t') > 0 }.toList().toTypedArray()
    val boy get() = l.size
    private fun bul(k: String): List<String> { var a = 0; var b = l.size - 1; while (a <= b) { val m = (a + b) ushr 1; val s = l[m]; val t = s.indexOf('\t'); val c = s.substring(0, t).compareTo(k); if (c == 0) return s.substring(t + 1).split(' '); if (c < 0) a = m + 1 else b = m - 1 }; return emptyList() }
    fun sonra(iki: String?, bir: String?): List<String> = if (bir == null) emptyList() else ((if (iki != null) bul("$iki $bir") else emptyList()) + bul(bir)).distinct()
}

/** İmlecin solundaki metinden son iki kelime. Cümle başında son kelime "^", kestirilemeyen yerde null. */
fun baglam(sol: String): Pair<String?, String?> {
    val t = sol.trimEnd(' '); if (t.isEmpty() || t.last() in ".!?…\n") return null to "^"
    fun harf(c: Char) = c.isLetter() || c == '\'' || c == '’'
    var i = t.length; while (i > 0 && harf(t[i - 1])) i--; if (i == t.length) return null to null
    val bir = kucuk(t.substring(i)); val o = t.substring(0, i); val p = o.trimEnd(' '); if (p.length == o.length && o.isNotEmpty()) return null to bir
    var j = p.length; while (j > 0 && harf(p[j - 1])) j--; return (if (j == p.length) null else kucuk(p.substring(j))) to bir
}
/** İmlecin hemen solundaki, yeniden açılabilecek kelime. Adres ve kod parçalarına dokunulmaz. */
fun sonKelime(sol: String): String? {
    var i = sol.length; while (i > 0 && (sol[i - 1].isLetter() || sol[i - 1] == '\'')) i--; val w = sol.substring(i).trimStart('\'')
    if (w.isEmpty() || w.length > 40 || i == 0 && sol.length >= 64) return null; val o = sol.getOrNull(sol.length - w.length - 1)
    return if (o == null || o.isWhitespace() || o in "(\"“‘'[") w else null
}
private val GENEL = listOf("ve", "bir", "için", "çok", "bu")
/** Henüz harf yazılmadan gösterilecek kelimeler: önce kullanıcının alışkanlığı, sonra genel bilgi. */
fun tahmin(iki: String?, bir: String?, sira: Sira?, h: Hafiza, n: Int = 3): List<String> {
    if (bir == null) return emptyList(); val kendi = h.sonra(bir).entries.filter { it.value > 1 }.sortedByDescending { it.value }.take(2).map { it.key }
    return (kendi + (sira?.sonra(iki, bir) ?: emptyList()) + (if (bir == "^") emptyList() else GENEL)).distinct().filter { it !in h.yasak && it != bir }.take(n)
}
/** Tamamlama ve düzeltmede kullanılacak ağırlıklar. */
fun agirlik(iki: String?, bir: String?, sira: Sira?, h: Hafiza): Map<String, Int> {
    val k = if (bir == "^") emptyMap() else h.sonra(bir); val s = sira?.sonra(iki, bir) ?: return k; if (s.isEmpty()) return k
    val m = HashMap<String, Int>(k); s.forEachIndexed { i, w -> m[w] = (m[w] ?: 0) + (6 - i).coerceAtLeast(2) }; return m
}

/** Önerinin büyük küçük harfini yazılana uydurur. */
fun uydur(oneri: String, yazilan: String): String = when {
    yazilan.length > 1 && yazilan.any { it.isLetter() } && yazilan == buyuk(yazilan) -> buyuk(oneri)
    yazilan.firstOrNull()?.isUpperCase() == true -> buyuk(oneri.take(1)) + oneri.drop(1)
    else -> oneri
}

/** Kullanıcının kendi kelimeleri ve ardışık kelime çiftleri. Yalnız telefonda durur. */
class Hafiza(private val sinir: Int = 4000) {
    val kelime = LinkedHashMap<String, Int>(); val cift = LinkedHashMap<String, LinkedHashMap<String, Int>>(); val yasak = LinkedHashSet<String>(); var degisti = false
    /** Kelimeyi unutur ve bir daha önermez. */
    fun unut(w: String) { val k = kucuk(w); kelime.remove(k); cift.values.forEach { it.remove(k) }; yasak += k; degisti = true }
    fun yaz(once: String?, w: String) {
        val k = kucuk(w); if (k.length !in 1..24 || k.any { !it.isLetter() && it != '\'' }) return
        kelime[k] = (kelime.remove(k) ?: 0) + 1; if (kelime.size > sinir) kelime.remove(kelime.keys.first())
        if (!once.isNullOrEmpty()) { val m = cift.remove(once) ?: LinkedHashMap(); m[k] = (m.remove(k) ?: 0) + 1; if (m.size > 12) m.remove(m.keys.first()); cift[once] = m; if (cift.size > sinir) cift.remove(cift.keys.first()) }
        degisti = true
    }
    fun sonra(w: String?): Map<String, Int> = cift[w] ?: emptyMap()
    fun metin() = buildString { kelime.forEach { (k, n) -> append("k\t$k\t$n\n") }; cift.forEach { (a, m) -> m.forEach { (b, n) -> append("c\t$a\t$b\t$n\n") } }; yasak.forEach { append("y\t$it\n") } }
    fun oku(t: String) { sil(); t.lineSequence().forEach { l -> val p = l.split('\t'); runCatching { if (p[0] == "k") kelime[p[1]] = p[2].toInt() else if (p[0] == "c") cift.getOrPut(p[1]) { LinkedHashMap() }[p[2]] = p[3].toInt() else if (p[0] == "y") yasak += p[1] } }; degisti = false }
    fun sil() { kelime.clear(); cift.clear(); yasak.clear(); degisti = true }
}
