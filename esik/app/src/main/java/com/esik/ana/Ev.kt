package com.esik.ana

import android.app.Activity
import android.app.SearchManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

// ============================ Duvar kâğıdı ============================
object Duvar {
    val AD = linkedMapOf("iki" to "İki oyuncu", "b" to "Beşiktaş", "a" to "Amedspor", "siyah" to "Siyah")
    fun dosya(c: Context) = File(c.filesDir, "duvar.jpg")
    var surum by mutableIntStateOf(0)
    /** Seçilen resim telefonda kalır; en çok ekran kadar küçültülür. */
    fun koy(c: Context, u: Uri): Boolean = runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; c.contentResolver.openInputStream(u)!!.use { BitmapFactory.decodeStream(it, null, o) }
        var k = 1; while (o.outWidth / (k * 2) >= 1080 && o.outHeight / (k * 2) >= 2000) k *= 2
        val b = c.contentResolver.openInputStream(u)!!.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = k }) }!!
        val t = File(c.filesDir, "duvar.tmp"); t.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }; t.renameTo(dosya(c)); surum++; true
    }.getOrDefault(false)
}
@Composable
fun DuvarResmi(a: Ayar, n: Long, mod: Modifier = Modifier) {
    val c = LocalContext.current; val g = n / 3_600_000; val mac = remember(g, Bilgi.fikstur, a.maclar) { if (a.macDuvar && a.duvar == "iki") Maclar.bugun(Bilgi.maclar, n) else null }; val k = mac?.takim ?: a.duvar
    Box(mod.fillMaxSize().background(Color(0xFF050505))) {
        if (k == "ozel") { val b by produceState<ImageBitmap?>(null, Duvar.surum) { value = withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(Duvar.dosya(c).path)?.asImageBitmap() }.getOrNull() } }; b?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } }
        else if (k != "siyah") Image(painterResource(when (k) { "b" -> R.drawable.g_bjk; "a" -> R.drawable.g_amed; else -> R.drawable.duvar }), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (a.koyult) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .35f)))
    }
}

// ============================ Simge ============================
private val KARO = Brush.linearGradient(listOf(Color(0xF04C4C50), Color(0xF0101011)))
@Composable
fun Simge(k: String, boy: Float, tek: Boolean) {
    val s = RoundedCornerShape((boy * .35f).dp); val z = Uygulamalar.cizgi(k)
    Box(Modifier.size(boy.dp).clip(s).background(KARO).border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .24f), Color.White.copy(alpha = .03f))), s), contentAlignment = Alignment.Center) {
        if (tek && z != null) Ikon(z, (boy * .47f).dp) else {
            val b by produceState(Uygulamalar.hazir(k, tek), k, tek, Uygulamalar.hepsi) { if (value == null) value = withContext(Dispatchers.Default) { Uygulamalar.simge(k, tek) } }
            b?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize()) } ?: Yazi(Uygulamalar.hepsi[k]?.ad?.take(1) ?: "", boy * .4f, kal = 600)
        }
    }
}
@Composable
fun Adli(k: String, ad: String, boy: Float, tek: Boolean, yaz: Boolean = true, mod: Modifier = Modifier) = Column(mod, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) { Simge(k, boy, tek); if (yaz) Yazi(ad, 13, Modifier.padding(horizontal = 1.dp), orta = true, golge = true, satir = 1) }
@Composable
private fun KlasorSimge(ic: List<String>, boy: Float, tek: Boolean) { val s = RoundedCornerShape((boy * .35f).dp); Box(Modifier.size(boy.dp).clip(s).background(Color(0x5CD2D2D2)).border(1.dp, Color.White.copy(alpha = .16f), s), contentAlignment = Alignment.Center) { Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { ic.take(4).chunked(2).forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { r.forEach { Simge(it, boy * .36f, tek) } } } } } }

// ============================ Ana ekran ============================
class EvIs(
    val ac: (String) -> Unit = {}, val hareket: (String) -> Unit = {}, val ayar: (String) -> Unit = {}, val kart: @Composable (Oge, Modifier) -> Unit = { _, m -> Box(m.clip(RoundedCornerShape(24.dp)).background(Color(0x66303033))) },
    val kartEkle: (AppWidgetProviderInfo, Int) -> Unit = { _, _ -> }, val kartSil: (Int) -> Unit = {},
)
/** Kartların (widget) uzun basışı buradan ana ekrana haber verilir. */
object EvDurum { var katman by mutableStateOf(""); var duzen by mutableStateOf(false); var acik by mutableStateOf<Long?>(null); var menu by mutableStateOf<Long?>(null); var evTusu by mutableIntStateOf(0); fun kapat() { katman = ""; duzen = false; acik = null; menu = null } }

@Composable
fun Ev(a: Ayar, l: List<Oge>, n: Long, isler: EvIs, ilkSayfa: Int = 0) {
    val e = EvDurum; val sayfa = (l.maxOfOrNull { it.s } ?: 0) + 1; var surukle by remember { mutableStateOf<Oge?>(null) }; var yer by remember { mutableStateOf(Offset.Zero) }; var tut by remember { mutableStateOf(Offset.Zero) }; var basili by remember { mutableStateOf<Long?>(null) }
    val ps = rememberPagerState(ilkSayfa) { sayfa + if (surukle != null || e.duzen) 1 else 0 }; val is_ = rememberCoroutineScope(); val liste by rememberUpdatedState(l); val ay by rememberUpdatedState(a); val titres = androidx.compose.ui.platform.LocalHapticFeedback.current
    LaunchedEffect(e.evTusu) { if (e.evTusu > 0) ps.animateScrollToPage(0) }
    BackHandler(true) { if (e.katman != "" || e.duzen || e.acik != null || e.menu != null) e.kapat() else if (ps.currentPage != 0) is_.launch { ps.animateScrollToPage(0) } }
    val dens = LocalDensity.current; val ustPx = WindowInsets.statusBars.getTop(dens); val altPx = WindowInsets.navigationBars.getBottom(dens)
    val kenar by animateFloatAsState(if (e.duzen) 1f else 0f, tween(260), label = "duzen")
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = maxHeight.value; val ust = with(dens) { ustPx.toDp().value }.coerceAtLeast(30f) + 8 + 50 * kenar; val alt = with(dens) { altPx.toDp().value } + 34 + 98 * kenar
        val cw = 360f / a.kol; val ch = (h - ust - alt) / a.sat; val bx = with(dens) { cw.dp.toPx() }; val by = with(dens) { ch.dp.toPx() }; val x0 = with(dens) { 15.dp.toPx() }; val y0 = with(dens) { ust.dp.toPx() }; val g = Izgara(a.kol, a.sat)
        val olcu by rememberUpdatedState(floatArrayOf(bx, by, x0, y0)); val simge = minOf(54f, ch - if (a.adlar) 24 else 8, cw - 12)
        fun bul(p: Offset, s: Int): Oge? { val (w, y, x1, y1) = olcu.toList(); val cx = floor((p.x - x1) / w).toInt(); val cy = floor((p.y - y1) / y).toInt(); return liste.firstOrNull { it.s == s && cx in it.x until it.x + it.w && cy in it.y until it.y + it.h } }
        DuvarResmi(a, n); if (kenar > 0) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .42f * kenar)))
        Box(Modifier.fillMaxSize().pointerInput(a.kol, a.sat) {
            var sonTik = 0L; var sonYer = Offset.Zero
            awaitEachGesture {
                val d = awaitFirstDown(false); val s = ps.currentPage; val hedef = bul(d.position, s); basili = hedef?.id; val slop = viewConfiguration.touchSlop
                var t = Offset.Zero; var iki = false; var bitti = false; var iptal = false; var ust_ = 0L
                fun izle(ev: androidx.compose.ui.input.pointer.PointerEvent) { if (ev.changes.count { it.pressed } >= 2) iki = true; val c = ev.changes.firstOrNull { it.id == d.id } ?: run { iptal = true; return }; t = c.position - d.position; if (c.isConsumed) iptal = true; if (!c.pressed) { bitti = true; ust_ = c.uptimeMillis } }
                withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { while (!bitti && !iptal && t.getDistance() < slop && !iki) izle(awaitPointerEvent()) }
                if (!bitti && !iptal && !iki && t.getDistance() < slop) {
                    titres.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); basili = null
                    if (hedef == null) { e.duzen = true; while (true) { val ev = awaitPointerEvent(PointerEventPass.Initial); ev.changes.forEach { it.consume() }; if (ev.changes.none { it.pressed }) break }; return@awaitEachGesture }
                    val (w, y, x1, y1) = olcu.toList(); surukle = hedef; yer = d.position; tut = d.position - Offset(x1 + hedef.x * w, y1 + hedef.y * y); var oynadi = false
                    while (true) { val ev = awaitPointerEvent(PointerEventPass.Initial); val c = ev.changes.firstOrNull { it.id == d.id } ?: break; yer = c.position; if ((c.position - d.position).getDistance() > slop * 1.5f) oynadi = true; ev.changes.forEach { it.consume() }; if (!c.pressed) break }
                    if (oynadi) {
                        val (w2, h2, x2, y2) = olcu.toList(); val sol = yer - tut; val mx = (sol.x - x2) / w2 + .5f; val my = (sol.y - y2) / h2 + .5f; val cx = floor(mx).toInt(); val cy = floor(my).toInt(); val orta = abs(mx - cx - .5f) < .3f && abs(my - cy - .5f) < .3f
                        Depo.koy(g.sikistir(g.birak(Depo.oge, hedef.id, ps.currentPage, cx, cy, orta) { Depo.yeniId() }))
                    } else if (!e.duzen) { if (hedef.tur == Oge.KART) e.duzen = true else e.menu = hedef.id }
                    surukle = null; return@awaitEachGesture
                }
                if (iptal) { basili = null; return@awaitEachGesture }
                while (!bitti && !iptal) izle(awaitPointerEvent()); basili = null; if (iptal || e.duzen && !bitti) return@awaitEachGesture
                val esik = 56.dp.toPx()
                when {
                    t.getDistance() < slop && !iki -> if (e.duzen) { if (hedef != null) { val (w, y, x1, y1) = olcu.toList(); val sag = x1 + (hedef.x + hedef.w) * w; val tepe = y1 + hedef.y * y; if (d.position.x > sag - 26.dp.toPx() && d.position.y < tepe + 26.dp.toPx()) { if (hedef.tur == Oge.KART) { isler.kartSil(hedef.wid); Depo.koy(Depo.oge.filter { it.id != hedef.id }) } else e.menu = hedef.id } else if (hedef.tur == Oge.KLASOR) e.acik = hedef.id } }
                        else when (hedef?.tur) { Oge.UYG -> isler.ac(hedef.k); Oge.KLASOR -> e.acik = hedef.id; null -> if (d.uptimeMillis - sonTik < 350 && (d.position - sonYer).getDistance() < esik) { sonTik = 0; isler.hareket(ay.h("cift")) } else { sonTik = ust_; sonYer = d.position }; else -> {} }
                    e.duzen -> {}
                    t.y > esik && abs(t.y) > abs(t.x) -> isler.hareket(ay.h(if (iki) "iki" else "asagi")); t.y < -esik && abs(t.y) > abs(t.x) && !iki -> isler.hareket(ay.h("yukari"))
                }
            }
        }) {
            HorizontalPager(ps, Modifier.fillMaxSize(), userScrollEnabled = surukle == null, beyondViewportPageCount = 1, key = { it }) { s ->
                Box(Modifier.fillMaxSize()) {
                    if (e.duzen) for (y in 0 until a.sat) for (x in 0 until a.kol) if (g.sigar(l, s, x, y)) Box(Modifier.yer(15 + x * cw + (cw - simge) / 2, ust + y * ch + 3, simge, simge).border(1.dp, Color.White.copy(alpha = .28f * kenar), RoundedCornerShape((simge * .35f).dp)))
                    l.filter { it.s == s && it.id != surukle?.id }.forEach { o -> key(o.id) { OgeCiz(o, a, cw, ch, ust, simge, basili == o.id, e.duzen, isler) } }
                }
            }
            surukle?.let { o -> val sol = yer - tut; Box(Modifier.graphicsLayer { translationX = sol.x - 15.dp.toPx(); translationY = sol.y - ust.dp.toPx(); scaleX = 1.14f; scaleY = 1.14f; alpha = .94f; rotationZ = -3f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin((15 + cw * o.w / 2) / 390f, (ust + ch * o.h / 2) / h) }.fillMaxSize()) { OgeCiz(o.copy(x = 0, y = 0), a.copy(adlar = false), cw, ch, ust, simge, false, false, isler) } }
        }
        // kenarda bekleyince sayfa değişir
        LaunchedEffect(surukle != null) { while (surukle != null) { val ww = 390 * dens.density; val k = 26 * dens.density; val yon = if (yer.x < k) -1 else if (yer.x > ww - k) 1 else 0; if (yon == 0) delay(60) else { delay(450); if (surukle != null && (yon < 0 && yer.x < k || yon > 0 && yer.x > ww - k)) { val y = ps.currentPage + yon; if (y in 0 until ps.pageCount) ps.animateScrollToPage(y); delay(350) } } } }
        if (ps.pageCount > 1) Row(Modifier.align(Alignment.BottomCenter).padding(bottom = (alt - 20).dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) { repeat(ps.pageCount) { i -> Box(Modifier.size(6.dp).background(Color.White.copy(alpha = if (i == ps.currentPage) 1f else .35f), CircleShape)) } }
        if (kenar > 0) DuzenCubugu(kenar, ust, with(dens) { altPx.toDp().value }, isler) { e.kapat() }
        // katmanlar
        l.firstOrNull { it.id == e.acik && it.tur == Oge.KLASOR }?.let { KlasorAcik(it, a, isler) { e.acik = null } }
        l.firstOrNull { it.id == e.menu }?.let { UygMenu(it, a) { e.menu = null } }
        AnimatedVisibility(e.katman == "ara", enter = fadeIn(tween(160)), exit = fadeOut(tween(120))) { Arama(a, isler) { e.katman = "" } }
        if (e.katman == "kart") KartSec(ps.currentPage, isler) { e.katman = "" }
        if (e.katman == "klasor") KlasorYap(a, ps.currentPage) { e.katman = "" }
        if (e.katman == "not") Ortu(.78f, { e.katman = "" }) { val c = LocalContext.current; NotSayfa({ t, m -> withContext(Dispatchers.IO) { Bilgi.notYaz(c, t, m) } }) { e.katman = "" } }
        if (e.katman == "kara") Box(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { awaitEachGesture { awaitFirstDown(false); e.katman = "" } })
    }
}

@Composable
private fun OgeCiz(o: Oge, a: Ayar, cw: Float, ch: Float, ust: Float, simge: Float, basili: Boolean, duzen: Boolean, isler: EvIs) {
    val b by animateFloatAsState(if (basili) .9f else 1f, tween(110), label = "bas"); val m = Modifier.yer(15 + o.x * cw, ust + o.y * ch, o.w * cw, o.h * ch)
    Box(m) {
        if (o.tur == Oge.KART) {
            isler.kart(o, Modifier.fillMaxSize().padding(5.dp)); if (duzen) { Box(Modifier.fillMaxSize().padding(3.dp).border(1.5.dp, Color.White.copy(alpha = .6f), RoundedCornerShape(24.dp))); Buyut(o, cw, ch, Modifier.align(Alignment.BottomEnd)) }
        } else {
            val ad = if (o.tur == Oge.KLASOR) o.ad else Uygulamalar.hepsi[o.k]?.ad ?: ""
            Column(Modifier.fillMaxWidth().padding(top = 3.dp).graphicsLayer { scaleX = b; scaleY = b }.semantics(true) { contentDescription = if (o.tur == Oge.KLASOR) "$ad klasörü" else ad; onClick { if (o.tur == Oge.KLASOR) EvDurum.acik = o.id else isler.ac(o.k); true } }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) { if (o.tur == Oge.KLASOR) KlasorSimge(o.ic, simge, a.tekRenk) else Simge(o.k, simge, a.tekRenk); if (a.adlar) Yazi(ad, 13, Modifier.padding(horizontal = 2.dp), orta = true, golge = true, satir = 1, yuk = 1.2f) }
        }
        if (duzen) Box(Modifier.align(Alignment.TopEnd).padding(end = if (o.tur == Oge.KART) 0.dp else ((cw - simge) / 2 - 6).coerceAtLeast(0f).dp).size(21.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) { Ikon("eksi", 13.dp, Color.Black, 3.5f) }
    }
}
/** Kartın köşesinden tutup büyütme. */
@Composable
private fun Buyut(o: Oge, cw: Float, ch: Float, mod: Modifier) { val s by rememberUpdatedState(o); Box(mod.size(44.dp).pointerInput(o.id) { var t = Offset.Zero; detectDragGestures(onDragStart = { t = Offset.Zero }) { c, d -> c.consume(); t += d; val ax = (t.x / cw.dp.toPx()).let { Math.round(it) }; val ay = (t.y / ch.dp.toPx()).let { Math.round(it) }; if (ax != 0 || ay != 0) { val g = Izgara(Depo.a.kol, Depo.a.sat); val w = (s.w + ax).coerceIn(1, g.kol); val h = (s.h + ay).coerceIn(1, g.sat); if ((w != s.w || h != s.h) && g.sigar(Depo.oge, s.s, s.x, s.y, w, h, s.id)) { t -= Offset((w - s.w) * cw.dp.toPx(), (h - s.h) * ch.dp.toPx()); Depo.koy(Depo.oge.map { if (it.id == s.id) it.copy(w = w, h = h) else it }) } } } }, contentAlignment = Alignment.Center) { Box(Modifier.size(22.dp).background(Color.White, CircleShape).border(4.dp, Kirmizi, CircleShape)) } }

@Composable
private fun BoxScope.DuzenCubugu(k: Float, ust: Float, alt: Float, isler: EvIs, bitti: () -> Unit) {
    Row(Modifier.yer(20, ust - 54).width(350.dp).graphicsLayer { alpha = k }, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Yazi("Düzenle", 24, kal = 600); Dugme("Bitti", boy = 44, bas = bitti) }
    Row(Modifier.align(Alignment.BottomCenter).padding(bottom = (alt + 8).dp).width(350.dp).graphicsLayer { alpha = k }, horizontalArrangement = Arrangement.SpaceBetween) { listOf(Triple("tak", "Kart ekle") { EvDurum.katman = "kart" }, Triple("dos", "Klasör") { EvDurum.katman = "klasor" }, Triple("gal", "Duvar kâğıdı") { isler.ayar("duvar") }, Triple("ayar", "Ayarlar") { isler.ayar("") }).forEach { (i, t, f) -> Column(Modifier.width(86.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) { Yuvarlak(i, t, 56, ikonBoy = 25, bas = f); Yazi(t, 14, orta = true, satir = 1) } } }
}

@Composable
fun Ortu(koyu: Float, kapat: () -> Unit, ic: @Composable BoxScope.() -> Unit) { BackHandler(true, kapat); Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = koyu)).pointerInput(Unit) { awaitEachGesture { val d = awaitFirstDown(); val t = withTimeoutOrNull(600) { var c = d; while (c.pressed) c = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break; c }; if (t != null && !t.isConsumed && (t.position - d.position).getDistance() < viewConfiguration.touchSlop) kapat() } }, content = ic) }

@Composable
private fun KlasorAcik(o: Oge, a: Ayar, isler: EvIs, kapat: () -> Unit) = Ortu(.8f, kapat) {
    var ad by remember(o.id) { mutableStateOf(o.ad) }; var sec by remember { mutableStateOf<String?>(null) }; val sat = ceil(o.ic.size / 3f).toInt().coerceIn(2, 4)
    DisposableEffect(o.id) { onDispose { if (ad != o.ad) Depo.koy(Depo.oge.map { if (it.id == o.id) it.copy(ad = ad.trim().ifBlank { "Klasör" }) else it }) } }
    Column(Modifier.align(Alignment.Center).padding(bottom = 60.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        BasicTextField(ad, { if (it.length <= 24) ad = it }, Modifier.width(320.dp), textStyle = TextStyle(Color.White, 30.sp, FontWeight(600), fontFamily = Hanken, textAlign = TextAlign.Center), singleLine = true, cursorBrush = SolidColor(Color.White))
        LazyVerticalGrid(GridCells.Fixed(3), Modifier.width(330.dp).height((28 + sat * 112).dp).cam(40, Color(0xF02A2A2D)).pointerInput(Unit) { awaitEachGesture { awaitFirstDown(false); do { val e = awaitPointerEvent(PointerEventPass.Final); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed }) } }, contentPadding = PaddingValues(14.dp, 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            items(o.ic, key = { it }) { k -> val u = Uygulamalar.hepsi[k]; Box(Modifier.basTut({ isler.ac(k); kapat() }) { sec = k }, contentAlignment = Alignment.Center) { Adli(k, u?.ad ?: "", 66f, a.tekRenk) } }
        }
        val s = sec; if (s == null) Yazi("Adı değiştirmek için üstüne dokun, çıkarmak için basılı tut", 15, Modifier.width(300.dp), Color(0xFFC9C9C9), orta = true) else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Dugme("${Uygulamalar.hepsi[s]?.ad ?: ""}, klasörden çıkar", Modifier.widthIn(max = 330.dp), boy = 50) { Depo.koy(Izgara(a.kol, a.sat).cikar(Depo.oge, o.id, s, true) { Depo.yeniId() }); sec = null } }
    }
}
@Composable
fun Modifier.basTut(bas: () -> Unit, tut: () -> Unit): Modifier { val b by rememberUpdatedState(bas); val t by rememberUpdatedState(tut); return pointerInput(Unit) { detectTapGestures(onLongPress = { t() }, onTap = { b() }) }.semantics { onClick { b(); true } } }

@Composable
private fun UygMenu(o: Oge, a: Ayar, kapat: () -> Unit) = Ortu(.7f, kapat) {
    val c = LocalContext.current; val k = remember(o.id) { if (o.tur == Oge.UYG) Uygulamalar.kisayollar(o.k) else emptyList() }; val ad = if (o.tur == Oge.KLASOR) o.ad else Uygulamalar.hepsi[o.k]?.ad ?: ""
    Column(Modifier.align(Alignment.Center).width(330.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) { if (o.tur == Oge.KLASOR) KlasorSimge(o.ic, 60f, a.tekRenk) else Simge(o.k, 60f, a.tekRenk); Yazi(ad, 24, kal = 600, satir = 2) }
        Kutu {
            k.forEach { s -> Satir(s.shortLabel?.toString() ?: "") { Uygulamalar.kisayolAc(s); EvDurum.kapat() } }
            if (o.tur == Oge.UYG) { Satir("Uygulama bilgisi") { Uygulamalar.bilgi(o.k); EvDurum.kapat() }; Satir("Ana ekrandan kaldır", alt = "Silinmez, aramada bulunur") { Depo.koy(Izgara(a.kol, a.sat).sikistir(Depo.oge.filter { it.id != o.id })); kapat() }; Satir("Telefondan sil") { Uygulamalar.sil(c, o.k); EvDurum.kapat() } }
            else Satir("Klasörü dağıt", alt = "Uygulamalar ana ekrana döner") { val g = Izgara(a.kol, a.sat); var l = Depo.oge.filter { it.id != o.id }; o.ic.forEach { x -> val (s, x1, y1) = g.bos(l, o.s); l = l + Oge(Depo.yeniId(), Oge.UYG, s, x1, y1, k = x) }; Depo.koy(l); kapat() }
            Satir("Ekranı düzenle") { kapat(); EvDurum.duzen = true }
        }
    }
}

@Composable
private fun KlasorYap(a: Ayar, s: Int, kapat: () -> Unit) = Ortu(.96f, kapat) {
    val sec = remember { mutableStateListOf<Oge>() }; val l = Depo.oge.filter { it.tur == Oge.UYG }.sortedBy { sade(Uygulamalar.hepsi[it.k]?.ad ?: "") }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Yuvarlak("geri", "Kapat", 46, bas = kapat); Column(Modifier.weight(1f)) { Yazi("Yeni klasör", 24, kal = 600); Yazi(if (sec.size < 2) "En az iki uygulama seç" else "${sec.size} uygulama seçildi", 15, renk = Gri) }; if (sec.size >= 2) Dugme("Yap", boy = 46) { val ids = sec.map { it.id }.toSet(); val g = Izgara(a.kol, a.sat); val kalan = Depo.oge.filter { it.id !in ids }; val (p, x, y) = g.bos(kalan, s); Depo.koy(g.sikistir(kalan + Oge(Depo.yeniId(), Oge.KLASOR, p, x, y, ad = "Klasör", ic = sec.map { it.k }))); kapat() } }
        LazyVerticalGrid(GridCells.Fixed(4), Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(bottom = 30.dp)) { items(l, key = { it.id }) { o -> val x = sec.any { it.id == o.id }; Box(Modifier.dokun { if (x) sec.removeAll { it.id == o.id } else sec += o }, contentAlignment = Alignment.TopCenter) { Adli(o.k, Uygulamalar.hepsi[o.k]?.ad ?: "", 60f, a.tekRenk); if (x) Box(Modifier.align(Alignment.TopEnd).padding(end = 6.dp).size(24.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) { Ikon("tik", 16.dp, Color.Black, 3f) } } } }
    }
}

@Composable
private fun KartSec(sayfa: Int, isler: EvIs, kapat: () -> Unit) = Ortu(.96f, kapat) {
    val c = LocalContext.current; var acik by remember { mutableStateOf<String?>(null) }
    val l by produceState<List<Pair<String, List<AppWidgetProviderInfo>>>?>(null) { value = withContext(Dispatchers.Default) { AppWidgetManager.getInstance(c).installedProviders.groupBy { i -> runCatching { c.packageManager.getApplicationLabel(c.packageManager.getApplicationInfo(i.provider.packageName, 0)).toString() }.getOrDefault(i.provider.packageName) }.toList().sortedBy { sade(it.first) } } }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 18.dp)) {
        Row(Modifier.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Yuvarlak("geri", "Kapat", 46, bas = kapat); Yazi("Kart ekle", 26, kal = 600) }
        if (l?.isEmpty() == true) Yazi("Telefonda eklenebilir kart yok", 17, renk = Gri)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 30.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { items(l ?: emptyList(), key = { it.first }) { (ad, k) -> Kutu {
            Satir(ad, "${k.size}") { acik = if (acik == ad) null else ad }
            if (acik == ad) k.forEach { i -> val b by produceState<ImageBitmap?>(null, i) { value = withContext(Dispatchers.Default) { runCatching { (i.loadPreviewImage(c, 0) ?: i.loadIcon(c, 0))?.let { d -> val w = d.intrinsicWidth.coerceIn(1, 600); val h = d.intrinsicHeight.coerceIn(1, 600); val o = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); d.setBounds(0, 0, w, h); d.draw(android.graphics.Canvas(o)); o.asImageBitmap() } }.getOrNull() } }
                Column(Modifier.fillMaxWidth().dokun { isler.kartEkle(i, sayfa); kapat() }.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { b?.let { Image(it, null, Modifier.heightIn(max = 150.dp).fillMaxWidth(), contentScale = ContentScale.Fit, alignment = Alignment.CenterStart) }; Yazi(i.loadLabel(c.packageManager) ?: "", 16, kal = 600) } }
        } } }
    }
}

// ============================ Arama ============================
class Bulunan(val ikon: String, val ad: String, val git: Intent)
val AYARLAR = listOf("Kablosuz ayarları" to Settings.ACTION_WIFI_SETTINGS, "Bluetooth ayarları" to Settings.ACTION_BLUETOOTH_SETTINGS, "Ekran ve parlaklık" to Settings.ACTION_DISPLAY_SETTINGS, "Ses ayarları" to Settings.ACTION_SOUND_SETTINGS, "Pil ayarları" to Intent.ACTION_POWER_USAGE_SUMMARY, "Depolama" to Settings.ACTION_INTERNAL_STORAGE_SETTINGS, "Uygulamalar" to Settings.ACTION_APPLICATION_SETTINGS, "Konum" to Settings.ACTION_LOCATION_SOURCE_SETTINGS, "Güvenlik ve kilit" to Settings.ACTION_SECURITY_SETTINGS, "Mobil veri ve uçak modu" to Settings.ACTION_WIRELESS_SETTINGS, "Tarih ve saat" to Settings.ACTION_DATE_SETTINGS, "Dil ve klavye" to Settings.ACTION_INPUT_METHOD_SETTINGS, "Erişilebilirlik" to Settings.ACTION_ACCESSIBILITY_SETTINGS, "NFC" to Settings.ACTION_NFC_SETTINGS, "Veri kullanımı" to Settings.ACTION_DATA_USAGE_SETTINGS, "Varsayılan uygulamalar" to Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, "Geliştirici seçenekleri" to Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, "Telefon hakkında" to Settings.ACTION_DEVICE_INFO_SETTINGS, "Bütün ayarlar" to Settings.ACTION_SETTINGS)
private fun kisiAra(c: Context, q: String): List<Pair<String, String>> = if (q.length < 2 || c.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) emptyList() else runCatching { c.contentResolver.query(Uri.withAppendedPath(ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI, Uri.encode(q)), arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)?.use { k -> buildList { while (k.moveToNext() && size < 12) add((k.getString(0) ?: "") to (k.getString(1) ?: "")) } }.orEmpty().distinctBy { it.first }.take(4) }.getOrDefault(emptyList())

@Composable
fun Arama(a: Ayar, isler: EvIs, ilk: String = "", kapat: () -> Unit) = Ortu(.84f, kapat) {
    val c = LocalContext.current; var q by remember { mutableStateOf(ilk) }; val f = remember { FocusRequester() }; val on = LocalInspectionMode.current; LaunchedEffect(Unit) { if (!on) runCatching { f.requestFocus() } }
    val uy = remember(q, Uygulamalar.hepsi) { if (q.isBlank()) emptyList() else Uygulamalar.hepsi.values.map { it to bul(it.ad, q) }.filter { it.second > 0 }.sortedWith(compareBy({ -it.second }, { sade(it.first.ad) })).map { it.first }.take(10) }
    val ki by produceState(emptyList<Pair<String, String>>(), q) { value = withContext(Dispatchers.IO) { kisiAra(c, q.trim()) } }; val ay = remember(q) { if (q.isBlank()) emptyList() else AYARLAR.filter { bul(it.first, q) >= 2 }.take(3) }; var sec by remember { mutableStateOf<String?>(null) }
    fun git(i: Intent) { runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }; kapat() }
    fun web() = if (q.isNotBlank()) git(if (Intent(Intent.ACTION_WEB_SEARCH).resolveActivity(c.packageManager) != null) Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, q.trim()) else Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q.trim())))) else Unit
    LazyColumn(Modifier.fillMaxSize().systemBarsPadding().imePadding(), contentPadding = PaddingValues(20.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Row(Modifier.fillMaxWidth().height(58.dp).cam(29, Color(0x40FFFFFF)).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Ikon("ara", 23.dp); Box(Modifier.weight(1f)) { BasicTextField(q, { q = it.take(80) }, Modifier.fillMaxWidth().focusRequester(f), textStyle = TextStyle(Color.White, 19.sp, FontWeight(500), fontFamily = Hanken), singleLine = true, cursorBrush = SolidColor(Color.White), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { uy.firstOrNull()?.let { isler.ac(it.k); kapat() } ?: web() })); if (q.isEmpty()) Yazi("Uygulama, kişi ya da ayar ara", 18, renk = Color(0xFFBDBDBD), satir = 1) } } }
        if (uy.isNotEmpty()) { item { Yazi("Uygulamalar", 16, Modifier.padding(start = 4.dp, top = 6.dp), Color(0xFFBDBDBD)) }
            items(uy.chunked(5), key = { it[0].k }) { r -> Row(Modifier.fillMaxWidth()) { r.forEach { u -> Box(Modifier.weight(1f).basTut({ isler.ac(u.k); kapat() }) { sec = u.k }, contentAlignment = Alignment.TopCenter) { Adli(u.k, u.ad, 54f, a.tekRenk) } }; repeat(5 - r.size) { Spacer(Modifier.weight(1f)) } } }
            sec?.let { k -> item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { val var_ = Depo.oge.any { it.k == k || k in it.ic }; if (!var_) Dugme("Ana ekrana ekle", boy = 46) { Uygulamalar.ekle(k); sec = null }; Dugme("Bilgi", dolu = false, boy = 46) { Uygulamalar.bilgi(k); kapat() }; Dugme("Sil", dolu = false, boy = 46) { Uygulamalar.sil(c, k); kapat() } } } } }
        if (ki.isNotEmpty()) { item { Yazi("Kişiler", 16, Modifier.padding(start = 4.dp, top = 6.dp), Color(0xFFBDBDBD)) }; items(ki, key = { "k" + it.first }) { (ad, no) -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) { Box(Modifier.size(48.dp).background(Color(0xFF333337), CircleShape), contentAlignment = Alignment.Center) { Yazi(ad.take(1).uppercase(TR), 19, kal = 600) }; Column(Modifier.weight(1f)) { Yazi(ad, 18, satir = 1); Yazi(no, 14, renk = Gri, satir = 1) }; Yuvarlak("mesaj", "$ad, mesaj yaz", 46, Color(0x1FFFFFFF)) { git(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", no, null))) }; Yuvarlak("tel", "$ad, ara", 46, Color(0x1FFFFFFF)) { git(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", no, null))) } } } }
        if (q.isNotBlank()) { item { Yazi("Telefonda ve internette", 16, Modifier.padding(start = 4.dp, top = 6.dp), Color(0xFFBDBDBD)) }; items(ay, key = { "a" + it.first }) { (ad, i) -> AraSatir("ayar", ad) { git(Intent(i)) } }; item { AraSatir("web", "İnternette ara: ${q.trim()}") { web() } } }
    }
}
@Composable private fun AraSatir(i: String, t: String, bas: () -> Unit) = Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).dokun(null, bas), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) { Box(Modifier.width(46.dp), contentAlignment = Alignment.Center) { Ikon(i, 24.dp) }; Yazi(t, 18, satir = 1) }

// ============================ Etkinlik ============================
/** Kart görünümü: dokunuşu kart alır, uzun basış ana ekranı düzenlemeye açar. */
class KartGorunum(c: Context) : AppWidgetHostView(c) {
    var uzun: () -> Unit = {}; private var x0 = 0f; private var y0 = 0f; private var basildi = false; private val sl = ViewConfiguration.get(c).scaledTouchSlop
    private val r = Runnable { basildi = true; performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); uzun() }
    override fun onInterceptTouchEvent(e: MotionEvent): Boolean { when (e.actionMasked) { MotionEvent.ACTION_DOWN -> { basildi = false; x0 = e.x; y0 = e.y; postDelayed(r, ViewConfiguration.getLongPressTimeout().toLong()) }; MotionEvent.ACTION_MOVE -> if (abs(e.x - x0) > sl || abs(e.y - y0) > sl) removeCallbacks(r); MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> removeCallbacks(r) }; return basildi }
    override fun onTouchEvent(e: MotionEvent): Boolean { if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) removeCallbacks(r); return basildi || super.onTouchEvent(e) }
    override fun onDetachedFromWindow() { removeCallbacks(r); super.onDetachedFromWindow() }
}
class KartSahibi(c: Context) : AppWidgetHost(c, 1903) { override fun onCreateView(c: Context, id: Int, i: AppWidgetProviderInfo?): AppWidgetHostView = KartGorunum(c) }

class EvActivity : ComponentActivity() {
    private val sahip by lazy { KartSahibi(applicationContext) }; private val wm by lazy { AppWidgetManager.getInstance(this) }; private var bekleyen: Triple<Int, ComponentName, Int>? = null; private val gorunum = HashMap<Int, AppWidgetHostView>()
    override fun onCreate(s: Bundle?) {
        super.onCreate(s); enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0)); if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        s?.getIntArray("b")?.let { b -> s.getString("bk")?.let { ComponentName.unflattenFromString(it) }?.let { k -> bekleyen = Triple(b[0], k, b[1]) } }
        val isler = EvIs({ k -> if (k.startsWith("$packageName/")) ayar("") else if (!Uygulamalar.ac(k)) { android.widget.Toast.makeText(this, "Uygulama açılamadı", android.widget.Toast.LENGTH_SHORT).show(); Uygulamalar.tara() } }, ::hareket, ::ayar, { o, m -> Kart(o, m) }, ::kartEkle, { sahip.deleteAppWidgetId(it); gorunum.remove(it) })
        setContent {
            val n by produceState(System.currentTimeMillis()) { while (true) { delay(60_000); value = System.currentTimeMillis() } }
            LaunchedEffect(EvDurum.katman) { window.attributes = window.attributes.apply { screenBrightness = if (EvDurum.katman == "kara") 0f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE }; if (EvDurum.katman != "kara") Ekran.geri(this@EvActivity) }
            Olcek { Ev(Depo.a, Depo.oge, n, isler) }
            if (!Depo.a.kuruldu) LaunchedEffect(Unit) { ayar("kurulum") }
        }
    }
    @Composable private fun Kart(o: Oge, m: Modifier) {
        val d = resources.displayMetrics.density
        LaunchedEffect(o.id, o.wid) { if (o.wid == 0) { val k = ComponentName.unflattenFromString(o.k) ?: return@LaunchedEffect; val id = sahip.allocateAppWidgetId(); if (wm.bindAppWidgetIdIfAllowed(id, k)) Depo.koy(Depo.oge.map { if (it.id == o.id) it.copy(wid = id) else it }) else sahip.deleteAppWidgetId(id) } }
        val i = remember(o.wid) { if (o.wid == 0) null else runCatching { wm.getAppWidgetInfo(o.wid) }.getOrNull() }
        if (i == null) { Box(m.cam(24, Color(0xB0202022)), contentAlignment = Alignment.Center) { Yazi("Kart açılamadı.\nBasılı tutup kaldır, yeniden ekle.", 14, orta = true) }; return }
        AndroidView({ c -> (gorunum[o.wid] ?: sahip.createView(applicationContext, o.wid, i).also { gorunum[o.wid] = it }).also { v -> (v.parent as? ViewGroup)?.removeView(v); v.setPadding(0, 0, 0, 0) } }, m, update = { v -> (v as? KartGorunum)?.uzun = { EvDurum.duzen = true }; v.post { val w = (v.width / d).toInt(); val h = (v.height / d).toInt(); if (w > 0 && h > 0 && v.tag != w to h) { v.tag = w to h; runCatching { @Suppress("DEPRECATION") v.updateAppWidgetSize(null, w, h, w, h) } } } })
    }
    private fun kartEkle(i: AppWidgetProviderInfo, s: Int) { val id = sahip.allocateAppWidgetId(); bekleyen = Triple(id, i.provider, s); if (wm.bindAppWidgetIdIfAllowed(id, i.provider)) ayarla() else runCatching { @Suppress("DEPRECATION") startActivityForResult(Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, i.provider), 1) } }
    private fun ayarla() { val (id, _, _) = bekleyen ?: return; val i = wm.getAppWidgetInfo(id) ?: return; if (i.configure != null && !(Build.VERSION.SDK_INT >= 28 && i.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0)) runCatching { sahip.startAppWidgetConfigureActivityForResult(this, id, 0, 2, null) }.onFailure { koy() } else koy() }
    private fun koy() {
        val (id, k, s) = bekleyen ?: return; bekleyen = null; val i = wm.getAppWidgetInfo(id) ?: return; val g = Izgara(Depo.a.kol, Depo.a.sat); val dm = resources.displayMetrics; val cw = dm.widthPixels * 360f / 390 / g.kol; val ch = dm.heightPixels * .86f / g.sat
        val w = ceil((i.minWidth - dm.density * 8) / cw).toInt().coerceIn(1, g.kol); val h = ceil((i.minHeight - dm.density * 8) / ch).toInt().coerceIn(1, g.sat); val (p, x, y) = g.bos(Depo.oge, s, w, h)
        Depo.koy(Depo.oge + Oge(Depo.yeniId(), Oge.KART, p, x, y, w, h, k.flattenToString(), wid = id)); if (p != s) android.widget.Toast.makeText(this, "Bu sayfada yer yoktu, ${p + 1}. sayfaya eklendi", android.widget.Toast.LENGTH_LONG).show()
    }
    @Deprecated("Kart bağlama sonucu") override fun onActivityResult(r: Int, c: Int, d: Intent?) { @Suppress("DEPRECATION") super.onActivityResult(r, c, d); if (r !in 1..2) return; if (c == Activity.RESULT_OK) { if (r == 1) ayarla() else koy() } else { bekleyen?.let { sahip.deleteAppWidgetId(it.first) }; bekleyen = null } }
    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); bekleyen?.let { o.putIntArray("b", intArrayOf(it.first, it.third)); o.putString("bk", it.second.flattenToString()) } }
    override fun onStart() { super.onStart(); runCatching { sahip.startListening() }; KilitServisi.baslat(this) }
    override fun onStop() { super.onStop(); runCatching { sahip.stopListening() }; if (EvDurum.katman == "kara" || EvDurum.katman == "ara") EvDurum.katman = ""; Ekran.geri(this) }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); if (i.hasCategory(Intent.CATEGORY_HOME)) { EvDurum.kapat(); EvDurum.evTusu++ } }
    private fun ayar(s: String) { EvDurum.kapat(); startActivity(Intent(this, AyarActivity::class.java).putExtra("sayfa", s)) }
    private fun hareket(h: String) { when (h) {
        "ara", "not" -> EvDurum.katman = h; "kapat" -> { EvDurum.katman = "kara"; Ekran.kis(this) }; "fener" -> Fener.bas(this); "kamera" -> runCatching { startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) }; "telefon" -> runCatching { startActivity(Intent(Intent.ACTION_DIAL)) }; "ayar" -> ayar("")
        "panel" -> runCatching { @Suppress("WrongConstant") val s = getSystemService("statusbar"); Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(s) }
        "kilit" -> startActivity(Intent(this, KilitActivity::class.java)); "duzen" -> EvDurum.duzen = true
    } }
}
