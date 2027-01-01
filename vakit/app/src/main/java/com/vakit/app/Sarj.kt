package com.vakit.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.*
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.dreams.DreamService
import android.view.*
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject
import java.io.File
import java.time.*
import java.time.temporal.ChronoUnit
import kotlin.concurrent.thread
import kotlin.math.roundToInt

// ============================ Şarj saati: bilgiler ============================
/** Üstte küçük, altta büyük yazı. */
data class Bilet(val ust: String, val alt: String)
data class SarjHal(val t: LocalDateTime, val ders: Bilet, val vakit: Bilet, val mac: Bilet, val pil: Bilet, val hava: String)

object Sarj {
    private val AY = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")
    private fun LocalDateTime.sa() = saat(hour * 60 + minute)
    private fun gunAdi(d: LocalDate) = d.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, TR)
    fun kisaGun(d: LocalDate) = "${d.dayOfMonth} ${AY[d.monthValue - 1]}"
    fun sure(dk: Long) = if (dk < 60) "$dk dk" else if (dk % 60 == 0L) "${dk / 60} sa" else "${dk / 60} sa ${dk % 60} dk"
    /** Bugün, yarın, bu hafta gün adı, sonrası tarih. */
    private fun neZaman(z: LocalDateTime, t: LocalDateTime) = when (val n = ChronoUnit.DAYS.between(t.toLocalDate(), z.toLocalDate())) { 0L -> "Bugün"; 1L -> "Yarın"; in 2L..6L -> gunAdi(z.toLocalDate()); else -> if (n > 0) kisaGun(z.toLocalDate()) else "" } + " " + z.sa()

    fun ders(v: JSONObject?, t: LocalDateTime): Bilet {
        v ?: return Bilet("Ders programı", "Bekleniyor"); val kisa = HashMap<String, String>()
        v.optJSONArray("dersler")?.let { a -> for (i in 0 until a.length()) a.getJSONObject(i).let { kisa[it.optString("ad")] = it.optString("kisa", it.optString("ad")) } }; fun ad(o: JSONObject) = o.optString("ders").let { kisa[it] ?: it }
        val tatil = v.optJSONArray("tatil")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: emptySet(); val son = v.optString("dersSonu"); val adaylar = ArrayList<Triple<LocalDateTime, LocalDateTime, String>>()
        for (g in 0L..13L) { val d = t.toLocalDate().plusDays(g); if (d.toString() in tatil || son.isNotBlank() && d.toString() > son) continue
            v.optJSONArray("program")?.let { a -> for (i in 0 until a.length()) a.getJSONObject(i).let { o -> if (o.optInt("gun") == d.dayOfWeek.value) adaylar += Triple(d.atStartOfDay().plusMinutes(o.optLong("bas")), d.atStartOfDay().plusMinutes(o.optLong("bit")), ad(o)) } } }
        v.optJSONArray("sinavlar")?.let { a -> for (i in 0 until a.length()) a.getJSONObject(i).let { o -> listOf("final" to "finali", "but" to "bütü").forEach { (k, s) -> runCatching { LocalDateTime.parse(o.optString(k)) }.getOrNull()?.let { z -> adaylar += Triple(z, z.plusHours(2), "${ad(o)} $s") } } } }
        val b = adaylar.filter { it.second > t }.minByOrNull { it.first } ?: return Bilet("Ders", "Takvim bitti")
        return if (b.first <= t) Bilet("Şu an, bitiş ${b.second.sa()}", b.third) else Bilet(neZaman(b.first, t), b.third)
    }
    fun vakit(t: LocalDateTime, s: Pair<Int, LocalDateTime>): Bilet { val dk = (Duration.between(t, s.second).seconds + 59) / 60; return Bilet("${VAKTE[s.first]} ${sure(dk)}", s.second.sa()) }
    fun mac(v: JSONObject?, t: LocalDateTime): Bilet { val a = v?.optJSONArray("maclar") ?: return Bilet("Sıradaki maç", "Bekleniyor")
        for (i in 0 until a.length()) { val o = a.getJSONObject(i); val d = LocalDate.parse(o.getString("gun")); val s = o.optString("saat"); val bas = if (s.isBlank()) null else d.atTime(LocalTime.parse(s)); if (t >= (bas?.plusHours(2) ?: d.plusDays(1).atStartOfDay())) continue
            val n = ChronoUnit.DAYS.between(t.toLocalDate(), d); val sn = bas?.let { " ${it.sa()}" } ?: ""; val r = o.getString("rakip")
            return Bilet(when { bas != null && t >= bas -> "Maç oynanıyor"; n == 0L -> "Bugün$sn"; n == 1L -> "Yarın$sn"; else -> "$n gün sonra" }, if (o.optBoolean("ev")) "BJK – $r" else "$r – BJK") }
        return Bilet("Fikstür", "Yeni liste gerek") }
    fun pil(yuzde: Int, takili: Boolean, dolu: Boolean, kalanMs: Long) = Bilet(when { dolu || takili && yuzde >= 100 -> "Şarj doldu"; !takili -> "Pil"; kalanMs > 60_000 -> "Dolmasına ${sure(kalanMs / 60_000)}"; else -> "Şarj oluyor" }, "%$yuzde")
    fun havaAdi(k: Int) = when (k) { 0 -> "Açık"; 1, 2 -> "Az bulutlu"; 3 -> "Bulutlu"; 45, 48 -> "Sisli"; in 51..57 -> "Çiseleme"; in 61..67, in 80..82 -> "Yağmurlu"; in 71..77, 85, 86 -> "Karlı"; in 95..99 -> "Fırtına"; else -> "" }
    fun gece(t: LocalDateTime) = t.hour >= 23 || t.hour < 7

    // Maç listesi uygulamayla gelir, günde bir kez depodan tazelenir.
    private var maclar: JSONObject? = null
    fun hazirla(c: Context) { val f = File(c.filesDir, "maclar.json"); val p = c.getSharedPreferences("sarj", 0)
        if (maclar == null) maclar = runCatching { JSONObject(f.readText()) }.getOrNull() ?: runCatching { JSONObject(c.assets.open("maclar.json").use { it.readBytes().decodeToString() }) }.getOrNull()
        val s = System.currentTimeMillis(); if (s - p.getLong("havaAt", 0) > 3_600_000 && s - p.getLong("dene", 0) > 600_000) { p.edit().putLong("dene", s).apply(); thread { val d = Depo.s
            runCatching { indir("https://api.open-meteo.com/v1/forecast?latitude=${d.lat}&longitude=${d.lon}&current=temperature_2m,weather_code")?.let { val o = JSONObject(it).getJSONObject("current"); p.edit().putInt("derece", o.getDouble("temperature_2m").roundToInt()).putInt("kod", o.getInt("weather_code")).putLong("havaAt", s).apply() } }
            if (s - p.getLong("macAt", 0) > 86_400_000) runCatching { indir("https://raw.githubusercontent.com/hamzasvr3030-dotcom/kasa/main/vakit/app/src/main/assets/maclar.json")?.let { val o = JSONObject(it); if (o.getJSONArray("maclar").length() > 0) { f.writeText(it); maclar = o; p.edit().putLong("macAt", s).apply() } } }
            runCatching { Dersler.yenile() } } } }
    fun hal(c: Context, t: LocalDateTime = LocalDateTime.now()): SarjHal { val b = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)); val yuzde = b?.let { it.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / it.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1) } ?: 0
        val kalan = if (android.os.Build.VERSION.SDK_INT >= 28) runCatching { c.getSystemService(BatteryManager::class.java).computeChargeTimeRemaining() }.getOrDefault(-1L) else -1L; val p = c.getSharedPreferences("sarj", 0); val taze = System.currentTimeMillis() - p.getLong("havaAt", 0) < 4 * 3_600_000L
        return SarjHal(t, ders(Dersler.takvim, t), vakit(t, Vakitler.sirada(t)), mac(maclar, t), pil(yuzde, (b?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0, b?.getIntExtra(BatteryManager.EXTRA_STATUS, 0) == BatteryManager.BATTERY_STATUS_FULL, kalan), if (taze) "${p.getInt("derece", 0)}° ${havaAdi(p.getInt("kod", -1))}".trim() else "") }
}

// ============================ Şarj saati: çizim ============================
class SarjCizer(c: Context) {
    private val ince = c.resources.getFont(R.font.pence_400); private val kalin = c.resources.getFont(R.font.pence_700); private val forma = c.resources.getFont(R.font.forma)
    private val kartal: Bitmap = BitmapFactory.decodeResource(c.resources, R.drawable.sarj_kartal)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private fun yaz(k: Canvas, s: String, x: Float, y: Float, boy: Float, f: Typeface, renk: Int = BEYAZ, en: Float = 0f) { p.typeface = f; p.color = renk; p.textSize = boy; val w = p.measureText(s); if (en > 0 && w > en) p.textSize = boy * en / w; k.drawText(s, x, y, p) }
    private fun bilet(k: Canvas, b: Bilet, x: Float, y: Float, en: Float, o: Float = 1f) { yaz(k, b.ust, x, y, 42 * o, ince, GRI, en); yaz(k, b.alt, x, y + 76 * o, 60 * o, kalin, BEYAZ, en) }
    private fun resim(k: Canvas, x: Float, y: Float, w: Float) { p.color = BEYAZ; k.drawBitmap(kartal, null, RectF(x, y, x + w, y + w * kartal.height / kartal.width), p) }
    private fun tarihYaz(k: Canvas, h: SarjHal, x: Float, y: Float, boy: Float, en: Float) { val d = h.t.toLocalDate(); val a = "${tarih(d)} ${d.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, TR)}"; yaz(k, a, x, y, boy, kalin, BEYAZ, en); val w = p.measureText(a); if (h.hava.isNotEmpty() && x + w + 60 < x + en) yaz(k, h.hava, x + w + 46, y, boy, ince, GRI, en - w - 46) }
    /** Tasarım yatayda 2400×1080, dikeyde 1080×2400; ekrana sığdırılıp ortalanır. kay: ekranda iz kalmasın diye dakikada bir değişen küçük kayma. */
    fun ciz(k: Canvas, gen: Float, yuk: Float, h: SarjHal, los: Boolean) {
        val yatay = gen > yuk; val tw = if (yatay) 2400f else 1080f; val th = if (yatay) 1080f else 2400f; val o = minOf(gen / tw, yuk / th); val m = (h.t.toLocalTime().toSecondOfDay() / 60); k.save()
        k.translate((gen - tw * o) / 2 + o * KAY[m % KAY.size].first, (yuk - th * o) / 2 + o * KAY[m % KAY.size].second); k.scale(o, o); val st = "%02d:%02d".format(h.t.hour, h.t.minute)
        if (yatay) { resim(k, 1310f, 96f, 1040f); yaz(k, st, 84f, 530f, 415f, forma); tarihYaz(k, h, 128f, 745f, 64f, 1180f); p.color = CIZGI; k.drawRect(128f, 842f, 2272f, 845f, p)
            bilet(k, h.ders, 128f, 922f, 560f); bilet(k, h.vakit, 738f, 922f, 500f); bilet(k, h.mac, 1288f, 922f, 560f); bilet(k, h.pil, 1898f, 922f, 374f) }
        else { resim(k, 50f, 370f, 1000f); yaz(k, st, 50f, 1390f, 350f, forma); tarihYaz(k, h, 84f, 1530f, 56f, 920f); p.color = CIZGI; k.drawRect(84f, 1640f, 996f, 1643f, p)
            bilet(k, h.ders, 84f, 1750f, 430f); bilet(k, h.vakit, 560f, 1750f, 436f); bilet(k, h.mac, 84f, 1980f, 430f); bilet(k, h.pil, 560f, 1980f, 436f) }
        k.restore(); if (los) k.drawColor(0xA6000000.toInt())
    }
    companion object { const val BEYAZ = 0xFFF2F2F3.toInt(); const val GRI = 0xFFA2A2A8.toInt(); const val CIZGI = 0xFF333336.toInt(); val KAY = listOf(0f to 0f, 9f to 5f, 16f to -4f, 8f to -12f, -6f to -14f, -16f to -6f, -12f to 7f, -3f to 13f) }
}

/** Saati çizen görünüm. Yön kilidi açık olsa da telefon yan yatınca yazı düz durur. */
class SarjGorunum(c: Context, private val ornek: Boolean = false) : View(c) {
    private val cizer = SarjCizer(c); private val el = Handler(Looper.getMainLooper()); private var aci = 0; private var hal: SarjHal? = null
    private val vur = object : Runnable { override fun run() { tazele(); el.postDelayed(this, 1000) } }
    private val yon = object : OrientationEventListener(c) { override fun onOrientationChanged(o: Int) { if (o == ORIENTATION_UNKNOWN) return; val e = (o + 45) / 90 * 90 % 360; val f = kotlin.math.abs(o - e).let { minOf(it, 360 - it) }; if (f > 30) return; @Suppress("DEPRECATION") val d = (context.getSystemService(WindowManager::class.java).defaultDisplay.rotation) * 90; val y = donus(e, d); if (y != aci) { aci = y; invalidate() } } }
    fun tazele() { val t = LocalDateTime.now(); if (t.second == 0 || hal == null) Sarj.hazirla(context); val y = runCatching { Sarj.hal(context, t) }.getOrNull() ?: return; val e = hal; hal = y; if (e == null || e.copy(t = y.t) != y || e.t.minute != y.t.minute) invalidate() }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); setBackgroundColor(Color.BLACK); if (!ornek && yon.canDetectOrientation()) yon.enable(); vur.run() }
    override fun onDetachedFromWindow() { el.removeCallbacks(vur); yon.disable(); super.onDetachedFromWindow() }
    override fun onDraw(k: Canvas) { val h = hal ?: return; contentDescription = "Saat ${h.t.hour}.${h.t.minute}, ${h.pil.alt} şarj"; val w = width.toFloat(); val y = height.toFloat(); val los = !ornek && Sarj.gece(h.t)
        if (aci % 180 == 0) { k.save(); k.rotate(aci.toFloat(), w / 2, y / 2); cizer.ciz(k, w, y, h, los); k.restore() } else { k.save(); k.translate(w / 2, y / 2); k.rotate(aci.toFloat()); k.translate(-y / 2, -w / 2); cizer.ciz(k, y, w, h, los); k.restore() } }
    companion object { /** Telefonun duruşu ve ekranın kendi dönüşü bilinince çizimin kaç derece döneceği. */ fun donus(durus: Int, ekran: Int) = ((360 - durus - ekran) % 360 + 360) % 360 }
}

/** Ekran koruyucu: şarja takılınca sistem açar, dokununca kapanır. */
class SarjSaati : DreamService() {
    override fun onAttachedToWindow() { super.onAttachedToWindow(); isInteractive = false; isFullscreen = true; isScreenBright = !Sarj.gece(LocalDateTime.now()); setContentView(SarjGorunum(this)) }
}
/** Ekran koruyucu ayarı olmayan telefonlarda elle açılır. */
class SarjEkrani : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); if (android.os.Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        if (Sarj.gece(LocalDateTime.now())) window.attributes = window.attributes.apply { screenBrightness = .02f }; setContentView(SarjGorunum(this).apply { setOnClickListener { finish() } }) }
    @Suppress("DEPRECATION") override fun onWindowFocusChanged(o: Boolean) { super.onWindowFocusChanged(o); if (o) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION }
}

@Composable
fun SarjAyar() { val c = LocalContext.current
    Sayfa("Şarj saati") { AndroidView({ SarjGorunum(it, true) }, Modifier.fillMaxWidth().aspectRatio(2400f / 1080f).clip(androidx.compose.foundation.shape.RoundedCornerShape(26.dp))); Spacer(Modifier.height(14.dp))
        Yazi("Telefon şarjdayken ekranda saat, sıradaki ders, vakit ve maç durur. Gece 23.00 ile 07.00 arası kısılır.", 19, Rk.buz, modifier = Modifier.padding(horizontal = 6.dp)); Spacer(Modifier.height(16.dp))
        Dugme("Ekran koruyucu yap", Modifier.fillMaxWidth()) { val oldu = runCatching { c.startActivity(Intent(Settings.ACTION_DREAM_SETTINGS)) }.isSuccess; if (!oldu) Toast.makeText(c, "Bu telefonda ekran koruyucu ayarı yok. Şimdi aç düğmesini kullan.", Toast.LENGTH_LONG).show() }; Spacer(Modifier.height(10.dp))
        Dugme("Şimdi aç", Modifier.fillMaxWidth(), Rk.desen, Rk.krem) { c.startActivity(Intent(c, SarjEkrani::class.java)) }; Spacer(Modifier.height(14.dp))
        Yazi("Açılan ayarda Şarj saati'ni seç, ne zaman başlasın kısmında Şarj olurken'i işaretle.", 17, Rk.soluk, modifier = Modifier.padding(horizontal = 6.dp)) } }
