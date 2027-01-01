package com.pence.klavye

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import java.io.File
import kotlin.concurrent.thread

class Servis : InputMethodService(), Dinleyici {
    private lateinit var a: Ayarlar; private var kok: FrameLayout? = null; private var kv: KlavyeView? = null; private var panel: Panel? = null
    private val el = Handler(Looper.getMainLooper()); private val kel = StringBuilder(); private var once: String? = null; private var oneriler = emptyList<String>()
    private var yazilabilir = true; private var ogrenilir = true; private var yer = 0; private var sayfa = 0; private var sayi = 0
    private var geri: Pair<String, String>? = null; private var boslukAni = 0L; private val pano = ArrayDeque<String>(); private var otoBosluk = false
    private val dosya by lazy { File(filesDir, "hafiza.txt") }

    override fun onCreate() {
        super.onCreate(); a = Ayarlar(this)
        thread { if (sozluk == null) runCatching { sozluk = assets.open("sozluk.txt").bufferedReader().useLines { Sozluk(it) } }; if (!hazir) { runCatching { if (dosya.exists()) hafiza.oku(dosya.readText()) }; hazir = true }; el.post { oner() } }
        getSystemService(ClipboardManager::class.java)?.addPrimaryClipChangedListener(panoDinle)
    }
    override fun onDestroy() { getSystemService(ClipboardManager::class.java)?.removePrimaryClipChangedListener(panoDinle); super.onDestroy() }
    private val panoDinle = ClipboardManager.OnPrimaryClipChangedListener { runCatching { val c = getSystemService(ClipboardManager::class.java).primaryClip ?: return@runCatching; if (c.description.extras?.getBoolean("android.content.extra.IS_SENSITIVE") == true) return@runCatching; if (!c.description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) && !c.description.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML)) return@runCatching; val t = c.getItemAt(0).text?.toString()?.trim().orEmpty(); if (t.isNotEmpty()) { pano.remove(t); pano.addFirst(t.take(4000)); while (pano.size > 12) pano.removeLast() } } }

    override fun onCreateInputView(): View {
        kv = KlavyeView(this, a, this); panel = null
        return FrameLayout(this).apply { kok = this; setBackgroundColor(a.g.zemin); addView(kv, FrameLayout.LayoutParams(-1, -2))
            // Alttaki gezinme çubuğu tuşların üstüne binmesin.
            setOnApplyWindowInsetsListener { v, i -> val alt = if (Build.VERSION.SDK_INT >= 30) i.getInsets(WindowInsets.Type.navigationBars()).bottom else @Suppress("DEPRECATION") i.systemWindowInsetBottom; v.setPadding(0, 0, 0, alt); i } }
    }
    override fun onStartInputView(e: EditorInfo, r: Boolean) {
        super.onStartInputView(e, r); panelKapat(); val t = e.inputType; val sinif = t and InputType.TYPE_MASK_CLASS; val tur = t and InputType.TYPE_MASK_VARIATION
        val parola = sinif == InputType.TYPE_CLASS_TEXT && tur in listOf(InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD) || sinif == InputType.TYPE_CLASS_NUMBER && tur == InputType.TYPE_NUMBER_VARIATION_PASSWORD
        yer = if (sinif != InputType.TYPE_CLASS_TEXT) 0 else when (tur) { InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS -> 1; InputType.TYPE_TEXT_VARIATION_URI -> 2; else -> 0 }
        sayi = when (sinif) { InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_DATETIME -> 1; InputType.TYPE_CLASS_PHONE -> 2; else -> 0 }
        yazilabilir = sinif == InputType.TYPE_CLASS_TEXT && !parola && yer == 0 && t and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS == 0
        ogrenilir = yazilabilir && a.ogren && e.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING == 0
        kel.clear(); once = null; geri = null; otoBosluk = false; sayfa = 0
        kv?.apply { yenile(); shift = 0; seritAcik = true; enterSimge = when (if (e.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) EditorInfo.IME_ACTION_NONE else e.imeOptions and EditorInfo.IME_MASK_ACTION) { EditorInfo.IME_ACTION_SEARCH -> R.drawable.i_ara; EditorInfo.IME_ACTION_SEND -> R.drawable.i_gonder; EditorInfo.IME_ACTION_GO, EditorInfo.IME_ACTION_NEXT -> R.drawable.i_ileri; EditorInfo.IME_ACTION_DONE -> R.drawable.i_bitti; else -> R.drawable.i_enter }; sesli = sesKlavyesi() != null }
        kok?.setBackgroundColor(a.g.zemin); window?.window?.let { w -> @Suppress("DEPRECATION") w.navigationBarColor = a.g.zemin }
        diz(); otoBuyuk(); oner()
    }
    override fun onFinishInputView(f: Boolean) { super.onFinishInputView(f); kel.clear(); panelKapat(); kaydet() }
    override fun onEvaluateFullscreenMode() = false
    private fun kaydet() { if (hafiza.degisti && hazir) { hafiza.degisti = false; val m = hafiza.metin(); thread { runCatching { val y = File(filesDir, "hafiza.yeni"); y.writeText(m); y.renameTo(dosya) } } } }
    private fun diz() { kv?.goster(if (sayi > 0) sayiDuzeni(sayi == 2) else duzen(sayfa, a.rakam, yer)) }
    private fun otoBuyuk() { val e = currentInputEditorInfo ?: return; val v = kv ?: return; if (v.shift == 2 || sayi > 0 || sayfa > 0) return; v.shift = if (kel.isEmpty() && e.inputType != 0 && (currentInputConnection?.getCursorCapsMode(e.inputType) ?: 0) != 0) 1 else 0 }

    override fun onUpdateSelection(oa: Int, ob: Int, na: Int, nb: Int, ca: Int, cb: Int) {
        super.onUpdateSelection(oa, ob, na, nb, ca, cb)
        if (kel.isNotEmpty() && (na != nb || ca >= 0 && nb != cb)) { kel.clear(); currentInputConnection?.finishComposingText(); once = null; oner() }
        if (kel.isEmpty()) otoBuyuk()
    }

    // ---------------- öneri
    private fun oner() {
        val v = kv ?: return; if (!yazilabilir || !a.oneri) { oneriler = emptyList(); v.onerYaz(oneriler); return }
        val s = sozluk; val g = kel.toString()
        if (g.isEmpty()) { oneriler = once?.let { o -> hafiza.sonra(o).entries.filter { it.value > 1 }.sortedByDescending { it.value }.take(3).map { if (v.shift > 0) uydur(it.key, "A") else it.key } }.orEmpty(); v.onerYaz(oneriler); return }
        if (s == null) { v.onerYaz(listOf(g)); oneriler = listOf(g); return }
        val d = if (a.duzelt) s.duzelt(g, hafiza.kelime) else null; val l = s.oner(g, 4, hafiza.kelime, hafiza.sonra(once)).map { uydur(it, g) }
        if (d != null) { val y = uydur(d, g); oneriler = listOf(g, y) + l.filter { it != g && it != y }.take(1); v.onerYaz(oneriler, 1) }
        else { oneriler = (listOf(g) + l.filter { it != g }).take(3); v.onerYaz(oneriler, 0) }
    }
    private inline fun ic(f: (InputConnection) -> Unit) { currentInputConnection?.let { it.beginBatchEdit(); f(it); it.endBatchEdit() } }
    /** Yazılmakta olan kelimeyi bitirir; gerekiyorsa düzeltir. */
    private fun bitir(c: InputConnection, duzelt: Boolean) {
        val g = kel.toString(); if (g.isEmpty()) return; val y = if (duzelt && a.duzelt && a.oneri) sozluk?.duzelt(g, hafiza.kelime)?.let { uydur(it, g) } else null
        val s = y ?: g; c.commitText(s, 1); kel.clear(); geri = if (y != null && y != g) g to y else null
        if (ogrenilir) hafiza.yaz(once, s); once = kucuk(s)
    }
    override fun oneri(i: Int) { val s = oneriler.getOrNull(i) ?: return; ic { c -> c.commitText("$s ", 1) }; kel.clear(); geri = null; otoBosluk = true; if (ogrenilir) { hafiza.yaz(once, s); if (sozluk?.var_(kucuk(s)) == false) hafiza.yaz(null, s) }; once = kucuk(s); shiftBirak(); otoBuyuk(); oner() }

    // ---------------- tuşlar
    private fun shiftBirak() { kv?.let { if (it.shift == 1) it.shift = 0 } }
    override fun harf(s: String) {
        geri = null; val h = s.length == 1 && (s[0].isLetter() || s[0] == '\'' && kel.isNotEmpty())
        ic { c ->
            if (h && yazilabilir) { kel.append(s); c.setComposingText(kel, 1) }
            else { val bitis = s.length == 1 && s[0] in ".,!?;:)…"; if (kel.isNotEmpty()) bitir(c, bitis)
                if (otoBosluk && bitis && c.getTextBeforeCursor(1, 0) == " ") { c.deleteSurroundingText(1, 0); c.commitText("$s ", 1); otoBosluk = true; if (s[0] in ".!?…") once = null; return@ic }
                c.commitText(s, 1); if (bitis && s[0] != ',') once = null }
            otoBosluk = false }
        shiftBirak(); if (kel.isEmpty()) otoBuyuk(); oner()
    }
    override fun bosluk() {
        val z = System.currentTimeMillis()
        ic { c -> if (kel.isNotEmpty()) { bitir(c, true); c.commitText(" ", 1) }
            else { geri = null; val o = c.getTextBeforeCursor(2, 0) ?: ""; if (a.cift && yazilabilir && z - boslukAni < 700 && o.length == 2 && o[1] == ' ' && o[0].isLetterOrDigit()) { c.deleteSurroundingText(1, 0); c.commitText(". ", 1); once = null } else c.commitText(" ", 1) } }
        boslukAni = z; otoBosluk = false; if (sayfa > 0 && sayi == 0) { sayfa = 0; diz() }; otoBuyuk(); oner()
    }
    override fun sil(kelime: Boolean) {
        val c = currentInputConnection ?: return; val g = geri; otoBosluk = false
        // Otomatik düzeltmeden hemen sonra silme, yazdığını geri getirir ve kelimeyi öğrenir.
        if (g != null && !kelime) { geri = null; val t = c.getTextBeforeCursor(g.second.length + 1, 0)?.toString(); if (t == g.second + " ") { c.beginBatchEdit(); c.deleteSurroundingText(t.length, 0); c.commitText(g.first + " ", 1); c.endBatchEdit(); if (ogrenilir) { hafiza.yaz(null, g.first); hafiza.yaz(null, g.first) }; once = kucuk(g.first); oner(); return } }
        geri = null
        if (kel.isNotEmpty() && !kelime) { kel.deleteCharAt(kel.length - 1); if (kel.isEmpty()) c.commitText("", 1) else c.setComposingText(kel, 1) }
        else if (kelime) { c.beginBatchEdit(); if (kel.isNotEmpty()) { kel.clear(); c.commitText("", 1) } else { val t = c.getTextBeforeCursor(60, 0)?.toString().orEmpty(); val n = t.trimEnd().let { u -> t.length - (u.lastIndexOfAny(charArrayOf(' ', '\n')) + 1) }; if (n > 0) c.deleteSurroundingText(n, 0) else sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) }; c.endBatchEdit() }
        else { once = null; if (!c.getSelectedText(0).isNullOrEmpty()) c.commitText("", 1) else sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) }
        if (kel.isEmpty()) otoBuyuk(); oner()
    }
    override fun enter() {
        ic { c -> bitir(c, false); c.finishComposingText() }; geri = null; once = null; val e = currentInputEditorInfo ?: return; val i = e.imeOptions and EditorInfo.IME_MASK_ACTION
        if (e.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION == 0 && i != EditorInfo.IME_ACTION_NONE && i != EditorInfo.IME_ACTION_UNSPECIFIED) currentInputConnection?.performEditorAction(i) else if (e.inputType and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_TEXT && e.inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE != 0) currentInputConnection?.commitText("\n", 1) else sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        otoBuyuk(); oner()
    }
    private var shiftAni = 0L
    override fun shift() { val v = kv ?: return; val z = System.currentTimeMillis(); v.shift = if (v.shift == 2) 0 else if (z - shiftAni < 330) 2 else if (v.shift == 1) 0 else 1; shiftAni = z }
    override fun sayfa(n: Int) { sayfa = n; diz(); if (n == 0) otoBuyuk() else kv?.shift = 0 }
    override fun imlec(yon: Int) { if (kel.isNotEmpty()) { kel.clear(); currentInputConnection?.finishComposingText(); oner() }; geri = null; sendDownUpKeyEvents(if (yon > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT) }

    // ---------------- paneller
    private fun panelKapat() { panel?.let { kok?.removeView(it) }; panel = null; kv?.visibility = View.VISIBLE }
    override fun panel(ad: String) {
        when (ad) {
            "gizle" -> requestHideSelf(0)
            "ayar" -> { requestHideSelf(0); startActivity(Intent(this, AyarActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            "klavyesec" -> getSystemService(InputMethodManager::class.java).showInputMethodPicker()
            "ses" -> sesKlavyesi()?.let { (i, s) -> if (Build.VERSION.SDK_INT >= 28) switchInputMethod(i, s) else @Suppress("DEPRECATION") switchInputMethod(i) }
            else -> { ic { c -> bitir(c, false) }; oner(); val k = kok ?: return; val boy = (kv?.height ?: 0).coerceAtLeast((250 * resources.displayMetrics.density).toInt()); panelKapat()
                val p = Panel(this, a.g, ::panelKapat) { sil(false) }; panel = p; k.addView(p, FrameLayout.LayoutParams(-1, boy)); kv?.visibility = View.INVISIBLE
                when (ad) { "emoji" -> p.emoji(a) { currentInputConnection?.commitText(it, 1) }; "cikartma" -> p.cikartma(::cikartmaGonder); else -> p.pano(pano.toList(), { pano.clear(); panel("pano") }) { currentInputConnection?.commitText(it, 1); panelKapat(); otoBuyuk() } } }
        }
    }
    private fun cikartmaGonder(ad: String) {
        val e = currentInputEditorInfo ?: return; val c = currentInputConnection ?: return; val t = EditorInfoCompat.getContentMimeTypes(e); fun olur(m: String) = t.any { ClipDescription.compareMimeTypes(m, it) }
        val m = when { olur("image/webp.wasticker") -> "image/webp.wasticker"; olur("image/png") -> "image/png"; olur("image/webp") -> "image/webp"; else -> null }
        val oldu = m != null && runCatching { InputConnectionCompat.commitContent(c, e, InputContentInfoCompat(cikartmaUri(this, ad, m == "image/png"), ClipDescription(ad.drop(3), arrayOf(m)), null), InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null) }.getOrDefault(false)
        if (!oldu) Toast.makeText(this, "Burası çıkartma kabul etmiyor", Toast.LENGTH_SHORT).show()
    }
    private fun sesKlavyesi() = runCatching { getSystemService(InputMethodManager::class.java).let { m -> m.enabledInputMethodList.filter { it.packageName != packageName }.firstNotNullOfOrNull { i -> m.getEnabledInputMethodSubtypeList(i, true).firstOrNull { it.mode == "voice" }?.let { i.id to it } } } }.getOrNull()

    companion object { @Volatile var sozluk: Sozluk? = null; val hafiza = Hafiza(); @Volatile var hazir = false }
}
