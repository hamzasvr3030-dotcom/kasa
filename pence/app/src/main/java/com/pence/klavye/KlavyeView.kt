package com.pence.klavye

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.AudioManager
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

interface Dinleyici { fun harf(s: String); fun sil(kelime: Boolean); fun bosluk(); fun enter(); fun shift(); fun sayfa(n: Int); fun panel(ad: String); fun oneri(i: Int); fun unut(i: Int); fun imlec(yon: Int); fun kaydir(yol: List<FloatArray>, tus: Map<Char, FloatArray>, en: Float); fun boyutBitti() }

/** Tuşlar ve öneri şeridi. Tek görünümde çizilir, böylece balonlar şeridin üstüne taşabilir. */
@SuppressLint("ViewConstructor")
class KlavyeView(c: Context, private val a: Ayarlar, private val d: Dinleyici) : View(c) {
    private val k = resources.displayMetrics.density
    private val font: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    private val yaz = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = font; textAlign = Paint.Align.CENTER }
    private val dolgu = Paint(Paint.ANTI_ALIAS_FLAG); private val resim = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG); private val r = RectF(); private val kesim = Rect()
    private val el = android.os.Handler(android.os.Looper.getMainLooper())
    private val simge = HashMap<Int, Bitmap>()
    private fun bmp(id: Int) = simge.getOrPut(id) { BitmapFactory.decodeResource(resources, id) }
    var geriVar = false; var ileriVar = false; var yapistir: String? = null; var kaydirilir = true
    var boyut = false; set(v) { field = v; basili.clear(); uzunKapat(); invalidate() }
    var satirlar: List<List<Tus>> = emptyList(); private set
    var shift = 0; set(v) { field = v; invalidate() }
    var oneriler: List<String> = emptyList(); var vurgulu = -1; var enterSimge = R.drawable.i_enter; var bosYazi = "Türkçe"; var sesli = false; var seritAcik = true; private var aracAc = false
    /** Öneri şeridi: solda araçlar düğmesi, sağda geri al. */
    private val oSol get() = 42 * k; private val oEn get() = (width - oSol - 46 * k) / 3
    private val oneriGor get() = oneriler.isNotEmpty() && !aracAc
    private val serit get() = if (seritAcik) 44 * k else 8 * k
    private var g = a.g; private var arka: Bitmap? = null
    private fun satirBoy(i: Int): Float = (if (satirlar.size > 4 && i == 0) 46f else 54f) * k * a.boy / 100f

    fun yenile() { g = a.g; arka = if (g.arka == 0) null else BitmapFactory.decodeResource(resources, g.arka); requestLayout(); invalidate() }
    fun goster(s: List<List<Tus>>) { satirlar = s; basili.clear(); uzunKapat(); requestLayout(); yerles(width.toFloat()); invalidate() }
    fun onerYaz(l: List<String>, v: Int = -1) { if (l != oneriler || v != vurgulu || aracAc) { aracAc = false; oneriler = l; vurgulu = v; invalidate() } }
    override fun onMeasure(w: Int, h: Int) { val g_ = MeasureSpec.getSize(w); setMeasuredDimension(g_, (serit + satirlar.indices.sumOf { satirBoy(it).toDouble() } + (6 + a.altB) * k).toInt()) }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) = yerles(w.toFloat())
    private fun yerles(w: Float) {
        if (w <= 0) return; val kenar = 3 * k + w * a.solB / 1000f; var y = serit; val tam = w - 6 * k - w * (a.solB + a.sagB) / 1000f; val genis = satirlar.maxOfOrNull { s -> s.count { it.is_ == Is.HARF } } ?: 10
        satirlar.forEachIndexed { i, s -> val top = s.sumOf { it.en.toDouble() }.toFloat(); val b = if (genis > 10 && s.size == 11 && s.all { it.is_ == Is.HARF }) tam / genis else tam / top; var x = kenar + (tam - b * top) / 2; val h = satirBoy(i); s.forEach { it.x = x; it.y = y; it.w = b * it.en; it.h = h; x += it.w }; y += h }
    }

    // ---------------- çizim
    override fun onDraw(c: Canvas) {
        c.drawColor(g.zemin); arka?.let { b -> val o = maxOf(width / b.width.toFloat(), height / b.height.toFloat()); val gw = (width / o).toInt(); val gh = (height / o).toInt(); kesim.set((b.width - gw) / 2, (b.height - gh) / 2, (b.width + gw) / 2, (b.height + gh) / 2); r.set(0f, 0f, width.toFloat(), height.toFloat()); c.drawBitmap(b, kesim, r, resim.apply { colorFilter = null; alpha = 255 }); if (g.perde != 0) c.drawColor(g.perde) }
        if (seritAcik) seritCiz(c)
        val bas = basili.values
        for (s in satirlar) for (t in s) tusCiz(c, t, bas.any { it.tus === t })
        if (iz.size > 1) izCiz(c)
        if (boyut) { boyutCiz(c); return }
        uzun?.let { uzunCiz(c, it) } ?: run { if (a.balon) bas.forEach { b -> if (b.tus?.is_ == Is.HARF && !b.iptal) balon(c, b.tus!!) } }
    }
    private fun ikon(c: Canvas, id: Int, x: Float, y: Float, b: Float, renk: Int) { r.set(x - b / 2, y - b / 2, x + b / 2, y + b / 2); resim.colorFilter = PorterDuffColorFilter(renk, PorterDuff.Mode.SRC_IN); c.drawBitmap(bmp(id), null, r, resim) }
    private fun metin(c: Canvas, s: String, x: Float, y: Float, b: Float, renk: Int, en: Float = 0f) { yaz.textSize = b; yaz.color = renk; if (en > 0) { val w = yaz.measureText(s); if (w > en) yaz.textSize = b * en / w }; c.drawText(s, x, y - (yaz.descent() + yaz.ascent()) / 2, yaz) }
    private fun seritCiz(c: Canvas) {
        val y = serit / 2
        if (oneriGor) { val w = oEn; ikon(c, R.drawable.i_menu, 23 * k, y, 20 * k, g.soluk)
            oneriler.take(3).forEachIndexed { i, s -> val x = oSol + w * (i + .5f); if (i == vurgulu) { dolgu.color = g.tus; r.set(x - w / 2 + 3 * k, 5 * k, x + w / 2 - 3 * k, serit - 5 * k); c.drawRoundRect(r, 14 * k, 14 * k, dolgu) }; metin(c, s, x, y, 16.5f * k, if (i == vurgulu) g.yazi else g.soluk.let { if (vurgulu < 0) g.yazi else it }, w - 14 * k); if (i in 1..2 && vurgulu != i && vurgulu != i - 1) { dolgu.color = g.soluk; dolgu.alpha = 70; c.drawRect(x - w / 2, y - 9 * k, x - w / 2 + k, y + 9 * k, dolgu) } }
            ikon(c, R.drawable.i_geri, width - 23 * k, y, 22 * k, if (geriVar) g.yazi else g.soluk)
        } else araclar().let { l -> val w = width / l.size.toFloat(); l.forEachIndexed { i, (ad, id) -> if (ad == "yapistir") { r.set(w * i + 3 * k, 6 * k, w * (i + 1) - 3 * k, serit - 6 * k); dolgu.color = g.tus; c.drawRoundRect(r, 14 * k, 14 * k, dolgu) }; ikon(c, id, w * (i + .5f), y, 22 * k, if (ad == "geri" && geriVar || ad == "yinele" && ileriVar || ad == "yapistir") g.yazi else g.soluk) } }
    }
    private fun araclar() = buildList { add("menu" to R.drawable.i_menu); add("geri" to R.drawable.i_geri); add("yinele" to R.drawable.i_yinele); if (yapistir != null) add("yapistir" to R.drawable.i_yapistir); add("pano" to R.drawable.i_pano); add("cikartma" to R.drawable.i_cikartma); if (sesli) add("ses" to R.drawable.i_mik); add("gizle" to R.drawable.i_gizle) }
    private fun gor(t: Tus) = if (shift > 0 && satirlar.size in 4..5 && t.yazi.length == 1) buyuk(t.yazi) else t.yazi
    private fun tusCiz(c: Canvas, t: Tus, bas: Boolean) {
        val m = 2.6f * k; val x = t.x + t.w / 2; val y = t.y + t.h / 2; val d_ = t.h * .1f; r.set(t.x + m, t.y + d_, t.x + t.w - m, t.y + t.h - d_)
        // Giriş ve sayfa tuşu hap biçiminde, harfler hafif yuvarlak.
        val ko = if (t.is_ == Is.ENTER || t.is_ == Is.SAYFA && t.en > 1.6f) r.height() / 2 else 7 * k
        val parlak = t.is_ == Is.ENTER || t.is_ == Is.SHIFT && shift > 0
        dolgu.color = when { parlak -> g.vurgu; t.is_ == Is.HARF && t.yazi.length == 1 || t.is_ == Is.BOSLUK -> g.tus; else -> g.koyu }; c.drawRoundRect(r, ko, ko, dolgu)
        if (bas) { dolgu.color = g.yazi; dolgu.alpha = 60; c.drawRoundRect(r, ko, ko, dolgu) }
        val renk = if (parlak) g.vurguYazi else g.yazi
        when (t.is_) {
            Is.SHIFT -> { ikon(c, if (shift > 0) R.drawable.i_shift_dolu else R.drawable.i_shift, x, y - (if (shift == 2) 2.5f * k else 0f), 23 * k, renk); if (shift == 2) { dolgu.color = renk; c.drawRoundRect(x - 8 * k, y + 11 * k, x + 8 * k, y + 13.2f * k, k, k, dolgu) } }
            Is.SIL -> ikon(c, R.drawable.i_sil, x, y, 23 * k, renk); Is.EMOJI -> ikon(c, R.drawable.i_emoji, x, y, 22 * k, renk); Is.ENTER -> ikon(c, enterSimge, x, y, 23 * k, renk)
            Is.BOSLUK -> metin(c, bosYazi, x, y, 13 * k, g.soluk, t.w - 20 * k); Is.SAYFA -> metin(c, t.yazi, x, y, 15 * k, renk)
            Is.HARF -> { metin(c, gor(t), x, y, (if (t.yazi.length > 1) 14f else 22.5f) * k, renk); if (t.alt.isNotEmpty() && t.yazi != "." && t.yazi != "," && (a.isaret || t.alt[0].isDigit())) metin(c, t.alt.take(1), t.x + t.w - 9 * k, t.y + 11.5f * k, 9.5f * k, g.soluk) }
        }
    }
    private fun balon(c: Canvas, t: Tus) { if (t.yazi.length > 1) return; val w = maxOf(t.w * 1.25f, 46 * k); val h = 56 * k; val x = (t.x + t.w / 2).coerceIn(w / 2 + 2 * k, width - w / 2 - 2 * k); val u = (t.y - h + 6 * k).coerceAtLeast(0f); kutu(c, x - w / 2, u, x + w / 2, u + h); metin(c, gor(t), x, u + h / 2, 30 * k, g.vurguYazi) }
    private fun kutu(c: Canvas, l: Float, t: Float, s: Float, b: Float) { dolgu.color = 0x40000000; r.set(l - k, t + 2 * k, s + k, b + 2.5f * k); c.drawRoundRect(r, 15 * k, 15 * k, dolgu); dolgu.color = g.vurgu; r.set(l, t, s, b); c.drawRoundRect(r, 14 * k, 14 * k, dolgu) }

    // ---------------- kaydırarak yazma izi ve elle boyut
    private val iz = ArrayList<FloatArray>(); private var kayan = -1
    private val izB = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private fun izCiz(c: Canvas) { val n = iz.size; val b = (n - 45).coerceAtLeast(1); for (i in b until n) { val o = (i - b + 1f) / (n - b); izB.color = g.vurgu; izB.alpha = (210 * o).toInt(); izB.strokeWidth = (2 + 6 * o) * k; c.drawLine(iz[i - 1][0], iz[i - 1][1], iz[i][0], iz[i][1], izB) } }
    fun tusOrtalari(): Map<Char, FloatArray> { val m = HashMap<Char, FloatArray>(); for (s in satirlar) for (t in s) if (t.is_ == Is.HARF && t.yazi.length == 1 && t.yazi[0].isLetter()) m[t.yazi[0]] = floatArrayOf(t.x + t.w / 2, t.y + t.h / 2); return m }
    private fun sol() = width * a.solB / 1000f; private fun sag() = width - width * a.sagB / 1000f; private fun alt() = height - a.altB * k
    private fun boyutCiz(c: Canvas) {
        c.drawColor(if (g.id == "forma") 0xB3FFFFFF.toInt() else 0xB3000000.toInt()); val l = sol() + 2 * k; val s = sag() - 2 * k; val u = 2 * k; val b = alt() - 2 * k; izB.color = g.yazi; izB.alpha = 255; izB.strokeWidth = 2 * k; c.drawRoundRect(l, u, s, b, 16 * k, 16 * k, izB); dolgu.color = g.yazi
        fun tut(x: Float, y: Float, yatik: Boolean) = if (yatik) c.drawRoundRect(x - 30 * k, y - 4.5f * k, x + 30 * k, y + 4.5f * k, 5 * k, 5 * k, dolgu) else c.drawRoundRect(x - 4.5f * k, y - 30 * k, x + 4.5f * k, y + 30 * k, 5 * k, 5 * k, dolgu)
        val x = (l + s) / 2; val y = (u + b) / 2; tut(x, u + 4 * k, true); tut(x, b - 4 * k, true); tut(l + 4 * k, y, false); tut(s - 4 * k, y, false)
        metin(c, "Kenarlardan çek", x, y - 46 * k, 16 * k, g.yazi, s - l - 40 * k)
        listOf(-36f to R.drawable.i_sifirla, 36f to R.drawable.i_bitti).forEach { (o, i) -> dolgu.color = if (o > 0) g.vurgu else g.koyu or 0xFF000000.toInt(); c.drawCircle(x + o * k, y + 8 * k, 27 * k, dolgu); ikon(c, i, x + o * k, y + 8 * k, 24 * k, if (o > 0) g.vurguYazi else if (g.id == "forma") -1 else g.yazi) }
    }
    private var tutulan = ' '; private var ilkX = 0f; private var ilkY = 0f; private var ilk = IntArray(4)
    private fun boyutDokun(e: MotionEvent): Boolean {
        val x = e.x; val y = e.y; val ox = (sol() + sag()) / 2; val oy = (2 * k + alt()) / 2
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { ilkX = e.rawX; ilkY = e.rawY; ilk = intArrayOf(a.boy, a.solB, a.sagB, a.altB)
                tutulan = when { abs(y - oy - 8 * k) < 32 * k && abs(x - ox + 36 * k) < 32 * k -> 'r'; abs(y - oy - 8 * k) < 32 * k && abs(x - ox - 36 * k) < 32 * k -> 'o'; else -> listOf('u' to abs(y - 6 * k), 'a' to abs(y - alt()), 's' to abs(x - sol()), 'g' to abs(x - sag())).minByOrNull { it.second }!!.takeIf { it.second < 60 * k }?.first ?: ' ' }; if (tutulan != ' ') titre() }
            MotionEvent.ACTION_MOVE -> { val dx = e.rawX - ilkX; val dy = e.rawY - ilkY; when (tutulan) { 'u' -> a.boy = ilk[0] - (dy / (satirlar.indices.sumOf { satirBoy(it).toDouble() } / a.boy).toFloat()).toInt(); 'a' -> a.altB = ilk[3] - (dy / k).toInt(); 's' -> a.solB = ilk[1] + (dx / width * 1000).toInt(); 'g' -> a.sagB = ilk[2] - (dx / width * 1000).toInt() }
                if (a.solB + a.sagB > 450) { if (tutulan == 's') a.solB = 450 - a.sagB else a.sagB = 450 - a.solB }; if (tutulan in "uasg") { requestLayout(); yerles(width.toFloat()); invalidate() } }
            MotionEvent.ACTION_UP -> { if (tutulan == 'r') { a.boyutSifirla(); requestLayout(); yerles(width.toFloat()); invalidate() } else if (tutulan == 'o') d.boyutBitti(); tutulan = ' ' }
        }
        return true
    }

    // ---------------- uzun basış
    private class Uzun(val harfler: List<String>, val sol: Float, val ust: Float, val en: Float, var sec: Int)
    private var uzun: Uzun? = null
    private fun uzunAc(t: Tus) { val l = (t.alt.map { it.toString() } + t.yazi).distinct().map { if (shift > 0) buyuk(it) else it }; val en = 42 * k; val w = en * l.size; val sol = (t.x + t.w / 2 - en / 2).coerceIn(3 * k, maxOf(3 * k, width - w - 3 * k)); uzun = Uzun(l, sol, (t.y - 52 * k).coerceAtLeast(0f), en, ((t.x + t.w / 2 - sol) / en).toInt().coerceIn(0, l.size - 1).let { 0 }); titre(HapticFeedbackConstants.LONG_PRESS); invalidate() }
    private fun uzunKapat() { uzun = null }
    private fun uzunCiz(c: Canvas, u: Uzun) { kutu(c, u.sol, u.ust, u.sol + u.en * u.harfler.size, u.ust + 52 * k); u.harfler.forEachIndexed { i, s -> val x = u.sol + u.en * (i + .5f); if (i == u.sec) { dolgu.color = g.vurguYazi; r.set(x - u.en / 2 + 3 * k, u.ust + 4 * k, x + u.en / 2 - 3 * k, u.ust + 48 * k); c.drawRoundRect(r, 11 * k, 11 * k, dolgu) }; metin(c, s, x, u.ust + 26 * k, 23 * k, if (i == u.sec) g.vurgu else g.vurguYazi) } }

    // ---------------- dokunma
    private class Basis(val tus: Tus?, val x: Float, var sonX: Float) { var iptal = false; var silme = false; var tekrar = 0; var kaydi = false; var is_: Runnable? = null }
    private val basili = LinkedHashMap<Int, Basis>()
    fun tusBul(x: Float, y: Float): Tus? { if (y < serit || satirlar.isEmpty()) return null; val s = satirlar.firstOrNull { y < it[0].y + it[0].h } ?: satirlar.last(); return s.minByOrNull { t -> if (x < t.x) t.x - x else if (x > t.x + t.w) x - t.x - t.w else 0f } }
    private fun titre(n: Int = HapticFeedbackConstants.KEYBOARD_TAP) { if (a.titre) performHapticFeedback(n) }
    private val ses by lazy { context.getSystemService(AudioManager::class.java) }
    private fun tikla(t: Is) { titre(); if (a.ses) ses?.playSoundEffect(when (t) { Is.SIL -> AudioManager.FX_KEYPRESS_DELETE; Is.ENTER -> AudioManager.FX_KEYPRESS_RETURN; Is.BOSLUK -> AudioManager.FX_KEYPRESS_SPACEBAR; else -> AudioManager.FX_KEYPRESS_STANDARD }, .5f) }
    private fun bitir(b: Basis) {
        b.is_?.let(el::removeCallbacks); val t = b.tus ?: return
        uzun?.let { u -> uzunKapat(); d.harf(u.harfler[u.sec]); return }
        if (b.iptal || b.kaydi || b.tekrar > 0) return
        when (t.is_) { Is.HARF -> d.harf(gor(t)); Is.BOSLUK -> d.bosluk(); Is.ENTER -> d.enter(); Is.EMOJI -> d.panel("emoji"); Is.SAYFA -> d.sayfa(t.sayfa); else -> {} }
    }
    private fun bas(id: Int, x: Float, y: Float) {
        if (seritAcik && y < serit) { val b = Basis(null, x, x); basili[id] = b; if (oneriGor && x > oSol && x < width - 46 * k) b.is_ = Runnable { b.iptal = true; titre(HapticFeedbackConstants.LONG_PRESS); d.unut(((x - oSol) / oEn).toInt().coerceIn(0, 2)) }.also { el.postDelayed(it, 600) }; return }
        basili.entries.toList().forEach { (i, b) -> if (b.tus?.is_ == Is.HARF || b.tus?.is_ == Is.BOSLUK) { bitir(b); basili.remove(i) } }
        if (kayan >= 0) return
        val t = tusBul(x, y) ?: return; iz.clear(); iz += floatArrayOf(x, y); val b = Basis(t, x, x); basili[id] = b; tikla(t.is_)
        when (t.is_) {
            Is.SIL -> { d.sil(false); b.is_ = object : Runnable { override fun run() { b.tekrar++; titre(); d.sil(b.tekrar > 14); el.postDelayed(this, if (b.tekrar > 14) 190 else 55) } }.also { el.postDelayed(it, 380) } }
            Is.SHIFT -> d.shift()
            Is.HARF -> if (t.alt.isNotEmpty()) b.is_ = Runnable { if (!b.iptal) uzunAc(t) }.also { el.postDelayed(it, 330) }
            Is.BOSLUK -> b.is_ = Runnable { if (!b.kaydi) { b.kaydi = true; d.panel("klavyesec") } }.also { el.postDelayed(it, 650) }
            else -> {}
        }
        invalidate()
    }
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (boyut) return boyutDokun(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> bas(e.getPointerId(e.actionIndex), e.getX(e.actionIndex), e.getY(e.actionIndex))
            MotionEvent.ACTION_MOVE -> for (i in 0 until e.pointerCount) { val b = basili[e.getPointerId(i)] ?: continue; val x = e.getX(i)
                // Harften harfe kayan tek parmak kelime çizer.
                if (kaydirilir && uzun == null && b.tus?.is_ == Is.HARF && (kayan < 0 || kayan == e.getPointerId(i)) && basili.size == 1) { for (j in 0 until e.historySize) iz += floatArrayOf(e.getHistoricalX(i, j), e.getHistoricalY(i, j)); iz += floatArrayOf(x, e.getY(i)); val t = b.tus; if (kayan < 0 && t.yazi[0].isLetter() && Kaydirma.uzunluk(iz) > t.w * 1.15f && tusBul(x, e.getY(i)) !== t) { kayan = e.getPointerId(i); b.iptal = true; b.is_?.let(el::removeCallbacks) }; if (kayan >= 0) invalidate() }
                if (b.tus?.is_ == Is.SIL && b.tekrar == 0 || b.silme) { val adim = 26 * k; if (!b.silme && b.x - x > 30 * k) { b.silme = true; b.sonX = x; b.is_?.let(el::removeCallbacks); titre(); d.sil(true) }; if (b.silme) while (b.sonX - x >= adim) { b.sonX -= adim; titre(); d.sil(true) } }
                uzun?.let { u -> val s = ((x - u.sol) / u.en).toInt().coerceIn(0, u.harfler.size - 1); if (abs(x - b.x) > 8 * k && s != u.sec) { u.sec = s; titre(); invalidate() } }
                if (b.tus?.is_ == Is.BOSLUK) { val adim = 9 * k; if (!b.kaydi && abs(x - b.x) > 22 * k) { b.kaydi = true; b.sonX = x; b.is_?.let(el::removeCallbacks) }; if (b.kaydi) while (abs(x - b.sonX) >= adim) { val y = if (x > b.sonX) 1 else -1; d.imlec(y); b.sonX += adim * y } } }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { val b = basili.remove(e.getPointerId(e.actionIndex)); if (kayan == e.getPointerId(e.actionIndex)) { val y = iz.toList(); kayan = -1; iz.clear(); d.kaydir(y, tusOrtalari(), satirlar.flatten().first { it.is_ == Is.HARF }.w); invalidate(); return true }; if (kayan < 0) iz.clear(); if (b != null) { if (b.tus == null) { b.is_?.let(el::removeCallbacks); if (!b.iptal && e.getY(e.actionIndex) < serit * 1.4f) seritBas(e.getX(e.actionIndex)) } else bitir(b) }; invalidate() }
            MotionEvent.ACTION_CANCEL -> { basili.values.forEach { it.is_?.let(el::removeCallbacks) }; basili.clear(); uzunKapat(); iz.clear(); kayan = -1; invalidate() }
        }
        return true
    }
    private fun seritBas(x: Float) { titre(); if (oneriGor) { if (x < oSol) { aracAc = true; invalidate() } else if (x > width - 46 * k) d.panel("geri") else d.oneri(((x - oSol) / oEn).toInt().coerceIn(0, 2)) } else araclar().let { d.panel(it[(x / (width / it.size.toFloat())).toInt().coerceIn(0, it.size - 1)].first) } }
    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); basili.values.forEach { it.is_?.let(el::removeCallbacks) }; basili.clear() }
}
