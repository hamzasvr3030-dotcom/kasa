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

interface Dinleyici { fun harf(s: String); fun sil(kelime: Boolean); fun bosluk(); fun enter(); fun shift(); fun sayfa(n: Int); fun panel(ad: String); fun oneri(i: Int); fun imlec(yon: Int) }

/** Tuşlar ve öneri şeridi. Tek görünümde çizilir, böylece balonlar şeridin üstüne taşabilir. */
@SuppressLint("ViewConstructor")
class KlavyeView(c: Context, private val a: Ayarlar, private val d: Dinleyici) : View(c) {
    private val k = resources.displayMetrics.density
    private val font: Typeface = runCatching { resources.getFont(R.font.hanken) }.getOrDefault(Typeface.DEFAULT)
    private val yaz = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = font; textAlign = Paint.Align.CENTER }
    private val dolgu = Paint(Paint.ANTI_ALIAS_FLAG); private val resim = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG); private val r = RectF(); private val kesim = Rect()
    private val el = android.os.Handler(android.os.Looper.getMainLooper())
    private val simge = HashMap<Int, Bitmap>()
    private fun bmp(id: Int) = simge.getOrPut(id) { BitmapFactory.decodeResource(resources, id) }
    var satirlar: List<List<Tus>> = emptyList(); private set
    var shift = 0; set(v) { field = v; invalidate() }
    var oneriler: List<String> = emptyList(); var vurgulu = -1; var enterSimge = R.drawable.i_enter; var bosYazi = "Pençe"; var sesli = false; var seritAcik = true
    private val serit get() = if (seritAcik) 46 * k else 8 * k
    private var g = a.g; private var arka: Bitmap? = null
    private fun satirBoy(i: Int): Float = (if (satirlar.size > 4 && i == 0) 45f else 55f) * k * a.boy / 100f

    fun yenile() { g = a.g; arka = if (g.arka == 0) null else BitmapFactory.decodeResource(resources, g.arka); requestLayout(); invalidate() }
    fun goster(s: List<List<Tus>>) { satirlar = s; basili.clear(); uzunKapat(); requestLayout(); yerles(width.toFloat()); invalidate() }
    fun onerYaz(l: List<String>, v: Int = -1) { if (l != oneriler || v != vurgulu) { oneriler = l; vurgulu = v; invalidate() } }
    override fun onMeasure(w: Int, h: Int) { val g_ = MeasureSpec.getSize(w); setMeasuredDimension(g_, (serit + satirlar.indices.sumOf { satirBoy(it).toDouble() } + 6 * k).toInt()) }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) = yerles(w.toFloat())
    private fun yerles(w: Float) {
        if (w <= 0) return; val kenar = 3 * k; var y = serit; val tam = w - 2 * kenar; val genis = satirlar.maxOfOrNull { s -> s.count { it.is_ == Is.HARF } } ?: 10
        satirlar.forEachIndexed { i, s -> val top = s.sumOf { it.en.toDouble() }.toFloat(); val harfli = s.all { it.is_ == Is.HARF } && s.size > 9 && genis > 10; val b = if (harfli && s.size == 11) tam / 11.5f else tam / top; var x = kenar + (tam - b * top) / 2; val h = satirBoy(i); s.forEach { it.x = x; it.y = y; it.w = b * it.en; it.h = h; x += it.w }; y += h }
    }

    // ---------------- çizim
    override fun onDraw(c: Canvas) {
        c.drawColor(g.zemin); arka?.let { b -> val o = maxOf(width / b.width.toFloat(), height / b.height.toFloat()); val gw = (width / o).toInt(); val gh = (height / o).toInt(); kesim.set((b.width - gw) / 2, (b.height - gh) / 2, (b.width + gw) / 2, (b.height + gh) / 2); r.set(0f, 0f, width.toFloat(), height.toFloat()); c.drawBitmap(b, kesim, r, resim.apply { colorFilter = null; alpha = 255 }); if (g.perde != 0) c.drawColor(g.perde) }
        if (seritAcik) seritCiz(c)
        val bas = basili.values
        for (s in satirlar) for (t in s) tusCiz(c, t, bas.any { it.tus === t })
        uzun?.let { uzunCiz(c, it) } ?: run { if (a.balon) bas.forEach { b -> if (b.tus?.is_ == Is.HARF && !b.iptal) balon(c, b.tus!!) } }
    }
    private fun ikon(c: Canvas, id: Int, x: Float, y: Float, b: Float, renk: Int) { r.set(x - b / 2, y - b / 2, x + b / 2, y + b / 2); resim.colorFilter = PorterDuffColorFilter(renk, PorterDuff.Mode.SRC_IN); c.drawBitmap(bmp(id), null, r, resim) }
    private fun metin(c: Canvas, s: String, x: Float, y: Float, b: Float, renk: Int, en: Float = 0f) { yaz.textSize = b; yaz.color = renk; if (en > 0) { val w = yaz.measureText(s); if (w > en) yaz.textSize = b * en / w }; c.drawText(s, x, y - (yaz.descent() + yaz.ascent()) / 2, yaz) }
    private fun seritCiz(c: Canvas) {
        val y = serit / 2
        if (oneriler.isNotEmpty()) { val w = (width - 52 * k) / 3
            oneriler.take(3).forEachIndexed { i, s -> val x = w * (i + .5f) + 4 * k; if (i == vurgulu) { dolgu.color = g.tus; r.set(x - w / 2 + 3 * k, 5 * k, x + w / 2 - 3 * k, serit - 5 * k); c.drawRoundRect(r, 14 * k, 14 * k, dolgu) }; metin(c, s, x, y, 16.5f * k, if (i == vurgulu) g.yazi else g.soluk.let { if (vurgulu < 0) g.yazi else it }, w - 14 * k); if (i in 1..2 && vurgulu != i && vurgulu != i - 1) { dolgu.color = g.soluk; dolgu.alpha = 70; c.drawRect(x - w / 2, y - 9 * k, x - w / 2 + k, y + 9 * k, dolgu) } }
            ikon(c, R.drawable.i_gizle, width - 26 * k, y, 22 * k, g.soluk)
        } else araclar().let { l -> val w = width / l.size.toFloat(); l.forEachIndexed { i, (_, id) -> ikon(c, id, w * (i + .5f), y, 22 * k, g.soluk) } }
    }
    private fun araclar() = buildList { add("cikartma" to R.drawable.i_cikartma); add("pano" to R.drawable.i_pano); add("emoji" to R.drawable.i_emoji); if (sesli) add("ses" to R.drawable.i_mik); add("ayar" to R.drawable.i_ayar); add("gizle" to R.drawable.i_gizle) }
    private fun gor(t: Tus) = if (shift > 0 && satirlar.size in 4..5 && t.yazi.length == 1) buyuk(t.yazi) else t.yazi
    private fun tusCiz(c: Canvas, t: Tus, bas: Boolean) {
        val m = 2.6f * k; val x = t.x + t.w / 2; val y = t.y + t.h / 2; r.set(t.x + m, t.y + 3.6f * k, t.x + t.w - m, t.y + t.h - 3.6f * k)
        val parlak = t.is_ == Is.ENTER || t.is_ == Is.SHIFT && shift > 0
        dolgu.color = when { parlak -> g.vurgu; t.is_ == Is.HARF && t.yazi.length == 1 || t.is_ == Is.BOSLUK -> g.tus; else -> g.koyu }; c.drawRoundRect(r, 11 * k, 11 * k, dolgu)
        if (bas) { dolgu.color = g.yazi; dolgu.alpha = 60; c.drawRoundRect(r, 11 * k, 11 * k, dolgu) }
        val renk = if (parlak) g.vurguYazi else g.yazi
        when (t.is_) {
            Is.SHIFT -> { ikon(c, if (shift > 0) R.drawable.i_shift_dolu else R.drawable.i_shift, x, y - (if (shift == 2) 2.5f * k else 0f), 23 * k, renk); if (shift == 2) { dolgu.color = renk; c.drawRoundRect(x - 8 * k, y + 11 * k, x + 8 * k, y + 13.2f * k, k, k, dolgu) } }
            Is.SIL -> ikon(c, R.drawable.i_sil, x, y, 23 * k, renk); Is.EMOJI -> ikon(c, R.drawable.i_emoji, x, y, 22 * k, renk); Is.ENTER -> ikon(c, enterSimge, x, y, 23 * k, renk)
            Is.BOSLUK -> metin(c, bosYazi, x, y, 13 * k, g.soluk, t.w - 20 * k); Is.SAYFA -> metin(c, t.yazi, x, y, 15 * k, renk)
            Is.HARF -> { metin(c, gor(t), x, y, (if (t.yazi.length > 1) 14 else 23) * k, renk); if (t.alt.isNotEmpty() && t.yazi != "." && t.yazi != ",") metin(c, t.alt.take(1), t.x + t.w - 9 * k, t.y + 11.5f * k, 9.5f * k, g.soluk) }
        }
    }
    private fun balon(c: Canvas, t: Tus) { if (t.yazi.length > 1) return; val w = maxOf(t.w * 1.25f, 46 * k); val h = 56 * k; val x = (t.x + t.w / 2).coerceIn(w / 2 + 2 * k, width - w / 2 - 2 * k); val u = (t.y - h + 6 * k).coerceAtLeast(0f); kutu(c, x - w / 2, u, x + w / 2, u + h); metin(c, gor(t), x, u + h / 2, 30 * k, g.vurguYazi) }
    private fun kutu(c: Canvas, l: Float, t: Float, s: Float, b: Float) { dolgu.color = 0x40000000; r.set(l - k, t + 2 * k, s + k, b + 2.5f * k); c.drawRoundRect(r, 15 * k, 15 * k, dolgu); dolgu.color = g.vurgu; r.set(l, t, s, b); c.drawRoundRect(r, 14 * k, 14 * k, dolgu) }

    // ---------------- uzun basış
    private class Uzun(val harfler: List<String>, val sol: Float, val ust: Float, val en: Float, var sec: Int)
    private var uzun: Uzun? = null
    private fun uzunAc(t: Tus) { val l = (t.alt.map { it.toString() } + t.yazi).distinct().map { if (shift > 0) buyuk(it) else it }; val en = 42 * k; val w = en * l.size; val sol = (t.x + t.w / 2 - en / 2).coerceIn(3 * k, maxOf(3 * k, width - w - 3 * k)); uzun = Uzun(l, sol, (t.y - 52 * k).coerceAtLeast(0f), en, ((t.x + t.w / 2 - sol) / en).toInt().coerceIn(0, l.size - 1).let { 0 }); titre(HapticFeedbackConstants.LONG_PRESS); invalidate() }
    private fun uzunKapat() { uzun = null }
    private fun uzunCiz(c: Canvas, u: Uzun) { kutu(c, u.sol, u.ust, u.sol + u.en * u.harfler.size, u.ust + 52 * k); u.harfler.forEachIndexed { i, s -> val x = u.sol + u.en * (i + .5f); if (i == u.sec) { dolgu.color = g.vurguYazi; r.set(x - u.en / 2 + 3 * k, u.ust + 4 * k, x + u.en / 2 - 3 * k, u.ust + 48 * k); c.drawRoundRect(r, 11 * k, 11 * k, dolgu) }; metin(c, s, x, u.ust + 26 * k, 23 * k, if (i == u.sec) g.vurgu else g.vurguYazi) } }

    // ---------------- dokunma
    private class Basis(val tus: Tus?, val x: Float, var sonX: Float) { var iptal = false; var tekrar = 0; var kaydi = false; var is_: Runnable? = null }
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
        if (seritAcik && y < serit) { basili[id] = Basis(null, x, x); return }
        basili.entries.toList().forEach { (i, b) -> if (b.tus?.is_ == Is.HARF || b.tus?.is_ == Is.BOSLUK) { bitir(b); basili.remove(i) } }
        val t = tusBul(x, y) ?: return; val b = Basis(t, x, x); basili[id] = b; tikla(t.is_)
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
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> bas(e.getPointerId(e.actionIndex), e.getX(e.actionIndex), e.getY(e.actionIndex))
            MotionEvent.ACTION_MOVE -> for (i in 0 until e.pointerCount) { val b = basili[e.getPointerId(i)] ?: continue; val x = e.getX(i)
                uzun?.let { u -> val s = ((x - u.sol) / u.en).toInt().coerceIn(0, u.harfler.size - 1); if (abs(x - b.x) > 8 * k && s != u.sec) { u.sec = s; titre(); invalidate() } }
                if (b.tus?.is_ == Is.BOSLUK) { val adim = 9 * k; if (!b.kaydi && abs(x - b.x) > 22 * k) { b.kaydi = true; b.sonX = x; b.is_?.let(el::removeCallbacks) }; if (b.kaydi) while (abs(x - b.sonX) >= adim) { val y = if (x > b.sonX) 1 else -1; d.imlec(y); b.sonX += adim * y } } }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { val b = basili.remove(e.getPointerId(e.actionIndex)); if (b != null) { if (b.tus == null) { if (e.getY(e.actionIndex) < serit * 1.4f) seritBas(e.getX(e.actionIndex)) } else bitir(b) }; invalidate() }
            MotionEvent.ACTION_CANCEL -> { basili.values.forEach { it.is_?.let(el::removeCallbacks) }; basili.clear(); uzunKapat(); invalidate() }
        }
        return true
    }
    private fun seritBas(x: Float) { titre(); if (oneriler.isNotEmpty()) { if (x > width - 52 * k) d.panel("gizle") else d.oneri((x / ((width - 52 * k) / 3)).toInt().coerceIn(0, 2)) } else araclar().let { d.panel(it[(x / (width / it.size.toFloat())).toInt().coerceIn(0, it.size - 1)].first) } }
    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); basili.values.forEach { it.is_?.let(el::removeCallbacks) }; basili.clear() }
}
