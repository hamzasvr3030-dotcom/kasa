package com.esik.ana

import android.app.Activity
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.MediaStore
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/** Kilit sayfasının açabileceği işler; testte boş verilir. */
class KilitIs(
    val ac: () -> Unit = {}, val telefon: () -> Unit = {}, val kamera: () -> Unit = {}, val ders: () -> Unit = {}, val takvim: () -> Unit = {}, val mac: () -> Unit = {}, val fener: () -> Unit = {},
    val muzik: (Int) -> Unit = {}, val odak: (String) -> Unit = {}, val not: suspend (String, String) -> Boolean = { _, _ -> true }, val parlak: (Float?) -> Unit = {}, val kapat: () -> Unit = {},
)

private val SUYU = Brush.horizontalGradient(0f to Color.Black.copy(alpha = .88f), .46f to Color.Black.copy(alpha = .78f), .7f to Color.Transparent)

@Composable
fun KilitZemin(a: Ayar, karart: Float = 0f) = Box(Modifier.fillMaxSize().background(Color(0xFF050505))) {
    if (a.kilitArka != "siyah") Image(painterResource(R.drawable.kilit_arka), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    if (a.kilitArka == "kartal") Image(painterResource(R.drawable.kilit_kartal), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    if (karart > 0) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = karart)))
}

/** Kilit sayfasının tamamı: ana görünüm, odak, şarj, hesap, not ve siyah ekran. */
@Composable
fun KilitSayfasi(n: Long, a: Ayar, sarj: SarjO?, isler: KilitIs, ilk: String = "", sarjBitti: () -> Unit = {}) {
    var sayfa by remember { mutableStateOf(ilk) }; var don by remember { mutableFloatStateOf(0f) }; var son by remember { mutableLongStateOf(n) }; var gece by remember { mutableStateOf(ilk == "gece") }
    val o = Bilgi.odak; val odakta = o.var_ && (o.dur > 0 || o.son > n)
    val simdi by rememberUpdatedState(n); val ayar by rememberUpdatedState(a)
    LaunchedEffect(n, odakta) { if (ilk != "gece") gece = odakta && a.masaSaati && sayfa == "" && n - son > 30_000 }
    LaunchedEffect(gece, sayfa) { isler.parlak(when { sayfa == "kara" -> 0f; gece -> .03f; else -> null }) }
    BackHandler(true) { sayfa = "" }
    fun yap(h: String) { when (h) { "not" -> sayfa = "not"; "kamera" -> isler.kamera(); "telefon" -> isler.telefon(); "hesap" -> sayfa = "hesap"; "fener" -> isler.fener(); "kapat" -> { sayfa = "kara"; isler.kapat() }; "ac" -> isler.ac() } }
    BoxWithConstraints(Modifier.fillMaxSize().pointerInput(Unit) {
        var sonTik = 0L; var sonYer = Offset.Zero
        awaitEachGesture {
            val d = awaitFirstDown(false, PointerEventPass.Initial); son = simdi; val geceydi = gece; gece = false
            if (geceydi || sayfa == "hesap" || sayfa == "not" || sayfa == "sarj") return@awaitEachGesture
            var t = Offset.Zero; var tuketildi = false; var zaman = d.uptimeMillis
            while (true) { val e = awaitPointerEvent(); val c = e.changes.firstOrNull { it.id == d.id } ?: break; t = c.position - d.position; zaman = c.uptimeMillis; if (c.isConsumed && !c.pressed) tuketildi = true; if (!c.pressed) break; if (sayfa == "" && t.y < 0 && abs(t.y) > abs(t.x)) don = t.y }
            val esik = 70.dp.toPx()
            when {
                t.y < -esik && abs(t.y) > abs(t.x) -> isler.ac()
                t.x < -esik && abs(t.x) > abs(t.y) -> yap(ayar.h("ksol")); t.x > esik && abs(t.x) > abs(t.y) -> yap(ayar.h("ksag"))
                !tuketildi && t.getDistance() < 12.dp.toPx() && zaman - d.uptimeMillis < 300 -> { if (d.uptimeMillis - sonTik < 350 && (d.position - sonYer).getDistance() < 60.dp.toPx()) { sonTik = 0; yap(ayar.h("kcift")) } else { sonTik = d.uptimeMillis; sonYer = d.position } }
            }
            don = 0f
        }
    }) {
        val h = maxHeight.value; val w = maxWidth.value
        if (sarj != null && sayfa == "") { Sarj(n, sarj, h, w) { sarjBitti() }; return@BoxWithConstraints }
        if (gece && odakta) { Gece(n, o, h, w); return@BoxWithConstraints }
        KilitZemin(a, if (sayfa == "hesap") .66f else if (sayfa == "not") .7f else if (odakta) .62f else 0f)
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.width(390.dp).height(h.dp).align(Alignment.TopCenter).graphicsLayer { translationY = don * .35f; alpha = 1f + (don / size.height * 1.6f).coerceIn(-.7f, 0f) }) {
                when {
                    sayfa == "hesap" -> HesapSayfa(h) { sayfa = "" }
                    sayfa == "not" -> NotSayfa(isler.not) { sayfa = "" }
                    odakta -> OdakSayfa(n, o, h, isler)
                    else -> AnaKilit(n, a, h, isler) { sayfa = "hesap" }
                }
                if (sayfa == "") AltSira(h, a, if (odakta) "Odak bitene kadar kartlar gizli" else "Parmağını okut ya da yukarı kaydır", isler)
            }
        }
        if (sayfa == "kara") Box(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { awaitEachGesture { awaitFirstDown(false); sayfa = "" } })
    }
}

@Composable
private fun BoxScope.AnaKilit(n: Long, a: Ayar, h: Float, i: KilitIs, hesap: () -> Unit) {
    val z = ZoneId.systemDefault(); val t = Instant.ofEpochMilli(n).atZone(z).toLocalDateTime(); val k = ((h - 844) / 3).coerceIn(-8f, 14f); val y = 58 + k
    Foto(R.drawable.k_saat, Modifier.yer(18, y, 354, 178), 36, Brush.horizontalGradient(0f to Color.Black.copy(alpha = .35f), .55f to Color.Transparent)) { Column(Modifier.yer(26, 23)) { Yazi("%02d".format(t.hour), 76, sikla = -.04f, yuk = .87f); Yazi("%02d".format(t.minute), 76, sikla = -.04f, yuk = .87f) } }
    val d = if (Bilgi.rota) DersKart.yap(Bilgi.ders, Bilgi.sinav, n, z) else Kart("Ders yok", "Rota kurulunca", "burada görünür")
    val genis = a.hava && Bilgi.derece != null
    Foto(R.drawable.l_ders3, Modifier.yer(18, y + 194, if (genis) 200 else 354, 110).dokun("Ders", i.ders), 29, if (genis) SUYU else Brush.horizontalGradient(0f to Color.Black.copy(alpha = .9f), .5f to Color.Black.copy(alpha = .6f), .75f to Color.Transparent)) {
        Column(Modifier.yer(16, 12).width(if (genis) 122.dp else 200.dp)) { Yazi(d.bas, 16, kal = 700, golge = true, satir = 2, yuk = 1.22f); Yazi(d.iki, 14, Modifier.padding(top = 3.dp), Color(0xFFF4F4F4), golge = true, satir = 1); Yazi(d.uc, 14, renk = Color(0xFFF4F4F4), golge = true, satir = 1) }
        d.oran?.let { o -> Box(Modifier.yer(16, 97, 112, 4).clip(CircleShape).background(Color.White.copy(alpha = .3f))) { Box(Modifier.fillMaxWidth(o.coerceIn(0f, 1f)).height(4.dp).clip(CircleShape).background(Color.White)) } }
    }
    if (genis) Foto(R.drawable.k_hava3, Modifier.yer(234, y + 194, 138, 110), 29, Brush.horizontalGradient(0f to Color.Black.copy(alpha = .6f), .5f to Color.Transparent)) { Column(Modifier.yer(14, 13)) { Yazi("${Bilgi.derece}°", 30, kal = 600, golge = true, yuk = 1.1f); Yazi(havaYazi(Bilgi.havaKod), 14, renk = Color(0xFFF0F0F0), golge = true) } }
    val bugun = t.toLocalDate()
    Foto(R.drawable.l_takvim, Modifier.yer(18, y + 320, 240, 232).dokun("Takvim", i.takvim), 35, Brush.verticalGradient(0f to Color.Black.copy(alpha = .66f), .42f to Color.Black.copy(alpha = .05f), .74f to Color.Black.copy(alpha = .8f), 1f to Color.Black.copy(alpha = .8f))) {
        Column(Modifier.yer(18, 16)) { Yazi("${AYLAR[bugun.monthValue - 1]} ${bugun.year}", 16, renk = Color(0xFFF0F0F0), golge = true); val g = "${bugun.dayOfMonth} ${GUNLER[bugun.dayOfWeek.value - 1]}"; Yazi(g, if (g.length > 10) 23 else if (g.length > 7) 27 else 34, Modifier.width(146.dp), kal = 700, golge = true, sikla = -.03f, satir = 1, yuk = 1.18f) }
        Bilgi.vakit.firstOrNull { it.second > n }?.let { (ad, at) -> Column(Modifier.align(Alignment.TopEnd).padding(top = 17.dp, end = 15.dp), horizontalAlignment = Alignment.End) { Yazi("$ad ${saatYaz(Instant.ofEpochMilli(at).atZone(z).toLocalDateTime())}", 14, kal = 600, golge = true, satir = 1); Yazi(sureYaz(at - n), 14, renk = Color(0xFFF0F0F0), golge = true) } }
        Row(Modifier.yer(9, 150).width(222.dp), horizontalArrangement = Arrangement.SpaceBetween) { haftaninGunleri(bugun).forEachIndexed { j, x -> val s = x == bugun; Column(horizontalAlignment = Alignment.CenterHorizontally) { Yazi(GUN_KISA[j], 14, renk = Color(0xFFF0F0F0), golge = true); Box(Modifier.padding(top = 4.dp).size(30.dp).then(if (s) Modifier.background(Color.White, CircleShape) else Modifier), contentAlignment = Alignment.Center) { Yazi("${x.dayOfMonth}", 17, renk = if (s) Color(0xFF0A0A0A) else Color.White, kal = if (s) 700 else 500, golge = !s) } } } }
    }
    Foto(R.drawable.t_bjk, Modifier.yer(270, y + 320, 102, 89).dokun("Fener", i.fener).then(if (Fener.acik) Modifier.border(3.dp, Color.White, RoundedCornerShape(28.dp)) else Modifier), 28)
    Yazi(if (Fener.acik) "Fener açık" else "Fener", 14, Modifier.yer(270, y + 412).width(102.dp), orta = true, golge = true)
    Foto(R.drawable.t_amed, Modifier.yer(270, y + 441, 102, 89).dokun("Hesap makinesi", hesap), 28)
    Yazi("Hesap", 14, Modifier.yer(270, y + 533).width(102.dp), orta = true, golge = true)
    MuzikYaDaMac(n, a, maxOf(y + 562, h - 212), i)
}

/** Çalan müzik varsa o; yoksa yaklaşan ya da süren maç. İkisi de yoksa fotoğraf açık kalır. */
@Composable
private fun MuzikYaDaMac(n: Long, a: Ayar, y: Float, i: KilitIs) {
    val m = Muzik.d; val s = Bilgi.skor
    if (a.muzik && m != null) { MuzikSerit(m, y, i); return }
    val mac = Maclar.siradaki(Bilgi.maclar, n) ?: return; if (mac.at - n > 7L * 86_400_000) return
    val canli = s != null && s.id == mac.id && s.durum != "pre"
    Box(Modifier.yer(18, y, 354, 70).dokun("Maç", i.mac).cam(28)) {
        Foto(if (mac.takim == "b") R.drawable.t_bjk else R.drawable.t_amed, Modifier.yer(10, 9, 60, 52), 17, cizgi = false)
        Column(Modifier.yer(82, 12).width(if (canli) 176.dp else 256.dp)) { Yazi("${mac.ev} - ${mac.dep}", 17, kal = 600, satir = 1); Yazi(if (canli) (if (s!!.durum == "post") "Maç bitti" else "${s.dk.replace("'", "")}. dakika") else Maclar.kalan(mac, n), 14, renk = Color(0xFFD6D6D6), satir = 1) }
        if (canli) Yazi("${s!!.ev} - ${s.dep}", 30, Modifier.align(Alignment.CenterEnd).padding(end = 18.dp), kal = 700, sikla = -.03f)
    }
}
@Composable
private fun MuzikSerit(m: Muzik.Durum, y: Float, i: KilitIs) = Box(Modifier.yer(18, y, 354, 70).cam(28)) {
    Box(Modifier.yer(10, 9, 52, 52).clip(RoundedCornerShape(17.dp)).background(Brush.radialGradient(listOf(Color(0xFF6A6A6E), Color(0xFF1B1B1C)))), contentAlignment = Alignment.Center) { if (m.kapak != null) Image(m.kapak.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Ikon("muz", 24.dp) }
    Column(Modifier.yer(74, 12).width(132.dp)) { Yazi(m.ad, 17, kal = 600, satir = 1); Yazi(m.alt, 14, renk = Color(0xFFD6D6D6), satir = 1) }
    Row(Modifier.yer(208, 11).width(140.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Yuvarlak("onc", "Önceki şarkı", 44, Color.Transparent, ikonBoy = 24) { i.muzik(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }; Yuvarlak(if (m.caliyor) "dur" else "oynat", if (m.caliyor) "Duraklat" else "Çal", 48, Color.White, Color(0xFF0A0A0A), 24) { i.muzik(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }; Yuvarlak("son", "Sonraki şarkı", 44, Color.Transparent, ikonBoy = 24) { i.muzik(KeyEvent.KEYCODE_MEDIA_NEXT) }
    }
}
@Composable
private fun AltSira(h: Float, a: Ayar, yazi: String, i: KilitIs) {
    val k = Color.Black.copy(alpha = .42f); val y = h - 115
    Canvas(Modifier.yer(60, y + 24, 270, 20)) { listOf(Color(0xFFB2141C), Beyaz, Color(0xFF00803A)).forEachIndexed { j, c -> drawRect(Brush.horizontalGradient(0f to Color.Transparent, .22f to c, .78f to c, 1f to Color.Transparent), Offset(0f, j * 7.dp.toPx()), Size(size.width, 5.dp.toPx())) } }
    Foto(R.drawable.d_trib, Modifier.yer(26, y, 66, 66).dokun("Telefon", i.telefon), 25, SolidColor(k)) { Ikon("tel", 28.dp, kalin = 2f, mod = Modifier.align(Alignment.Center)) }
    Foto(R.drawable.d_kam, Modifier.yer(298, y, 66, 66).dokun("Kamera", i.kamera), 25, SolidColor(k)) { Ikon("kam", 28.dp, kalin = 2f, mod = Modifier.align(Alignment.Center)) }
    Box(Modifier.yer(153, y - 9 - a.parmakY, 84, 84).dokun("Kilidi aç", i.ac).background(Color(0xFF050505), CircleShape).border(1.5.dp, Color.White.copy(alpha = .55f), CircleShape), contentAlignment = Alignment.Center) { Ikon("parmak", 50.dp, kalin = 1.5f) }
    Yazi(yazi, 14, Modifier.yer(0, h - 34).width(390.dp), orta = true, golge = true)
}

// ============================ Odak ============================
@Composable
private fun OdakSayfa(n: Long, o: OdakO, h: Float, i: KilitIs) {
    val k = ((h - 844) / 3).coerceIn(-8f, 14f); val kalan = o.kalan(n); val sn = (kalan + 999) / 1000; val top = (if (o.calisma) o.plan else o.mola) * 60_000f
    Yazi(if (o.dur > 0) "Duraklatıldı" else if (o.calisma) "Odak modu" else "Ara", 20, Modifier.yer(0, 72 + k).width(390.dp), kal = 600, orta = true)
    Halka(1 - kalan / top, Modifier.yer(61, 158 + k, 268, 268), 12f)
    Yazi("%02d.%02d".format(sn / 60, sn % 60), 78, Modifier.yer(0, 234 + k).width(390.dp), kal = 600, orta = true, sikla = -.05f, yuk = 1.03f)
    Yazi(o.ad.ifBlank { if (o.calisma) "Çalışma" else "Dinlen" }, 18, Modifier.yer(80, 316 + k).width(230.dp), Color(0xFFE4E4E4), orta = true, satir = 1)
    Yazi(if (o.calisma) "${o.tur}. tur, sonra ${o.mola} dk ara" else "Sonra ${o.tur + 1}. tur", 16, Modifier.yer(0, 444 + k).width(390.dp), Color(0xFFD2D2D2), orta = true)
    Row(Modifier.yer(18, 486 + k).width(354.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) { Dugme(if (o.dur > 0) "Devam et" else "Ara ver", Modifier.weight(1f), boy = 58) { i.odak(if (o.dur > 0) "devam" else "dur") }; Dugme("Bitir", Modifier.weight(1f), false, 58) { i.odak("bitir") } }
    val t = Instant.ofEpochMilli(n).atZone(ZoneId.systemDefault()).toLocalDateTime(); val v = Bilgi.vakit.firstOrNull { it.second > n }
    Row(Modifier.yer(18, 562 + k, 354, 54).cam(27).padding(horizontal = 22.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Yazi("Saat ${saatYaz(t)}", 16); if (v != null) Yazi("${vakteHal(v.first)} ${sureYaz(v.second - n)}", 16) }
    Muzik.d?.let { MuzikSerit(it, maxOf(626 + k, h - 212), i) }
}
fun vakteHal(v: String) = mapOf("İmsak" to "İmsaka", "Güneş" to "Güneşe", "Öğle" to "Öğleye", "İkindi" to "İkindiye", "Akşam" to "Akşama", "Yatsı" to "Yatsıya")[v] ?: v

@Composable
private fun Gece(n: Long, o: OdakO, h: Float, w: Float) {
    val t = Instant.ofEpochMilli(n).atZone(ZoneId.systemDefault()).toLocalDateTime(); val kay = (t.minute % 5 - 2) * 5; val g = Color(0xFF8D8D8D); val top = (if (o.calisma) o.plan else o.mola) * 60_000f; val kalan = o.kalan(n)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(Modifier.yer(kay, h * .23f + kay).width(w.dp), horizontalAlignment = Alignment.CenterHorizontally) { Yazi("%02d".format(t.hour), 210, renk = g, kal = 600, orta = true, sikla = -.07f, yuk = .86f); Yazi("%02d".format(t.minute), 210, renk = g, kal = 600, orta = true, sikla = -.07f, yuk = .86f) }
        Canvas(Modifier.yer((w - 270) / 2 + kay, h * .71f, 270, 4)) { val r = androidx.compose.ui.geometry.CornerRadius(size.height / 2); drawRoundRect(Color(0xFF242424), cornerRadius = r); val son = size.width * (1 - kalan / top).coerceIn(0f, 1f); val p = size.width / 3; listOf(Yesil, Color(0xFFDDDDDD), Kirmizi).forEachIndexed { i, c -> val b = i * p + if (i > 0) 3.dp.toPx() else 0f; val s = minOf(son, (i + 1) * p - 3.dp.toPx()); if (s > b) drawRoundRect(c.copy(alpha = .55f), Offset(b, 0f), Size(s - b, size.height), r) } }
        Column(Modifier.yer(kay, h * .74f).width(w.dp), horizontalAlignment = Alignment.CenterHorizontally) { Yazi("${if (o.dur > 0) "Duraklatıldı" else if (o.calisma) "Odak" else "Ara"}, ${sureYaz(kalan)} kaldı", 19, renk = Color(0xFF8A8A8A)); if (o.ad.isNotBlank()) Yazi(o.ad, 16, renk = Color(0xFF777777), satir = 1) }
        Yazi("Dokununca düğmeler gelir", 14, Modifier.yer(0, h - 74).width(w.dp), Color(0xFF747474), orta = true)
    }
}

// ============================ Şarj ============================
@Composable
private fun Sarj(n: Long, s: SarjO, h: Float, w: Float, bitti: () -> Unit) = Box(Modifier.fillMaxSize().background(Color(0xFF040404)).dokun("Kilit ekranına geç", bitti)) {
    val cy = h * .43f; val cx = w / 2; val z = ZoneId.systemDefault()
    Box(Modifier.yer(cx - 138, cy - 138, 276, 276).clip(CircleShape)) { Image(painterResource(R.drawable.kilit_kartal), null, Modifier.graphicsLayer { scaleX = 1.02f; scaleY = 1.02f; translationY = -40.dp.toPx() }.fillMaxSize(), contentScale = ContentScale.FillWidth, alignment = Alignment.Center); Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .5f))) }
    Halka(s.yuzde / 100f, Modifier.yer(cx - 157, cy - 157, 314, 314), 10f, true)
    Column(Modifier.yer(0, cy - 62).width(w.dp), horizontalAlignment = Alignment.CenterHorizontally) { Yazi("%${s.yuzde}", 88, kal = 600, sikla = -.05f, yuk = 1.05f, golge = true); Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Ikon("simsek", 20.dp, kalin = .5f); Yazi(if (s.yuzde >= 100) "Dolu" else if (s.hizli) "Hızlı şarj" else "Şarj oluyor", 17, golge = true) } }
    Column(Modifier.yer(0, cy + 200).width(w.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (s.yuzde >= 100) Yazi("Pil doldu, çekebilirsin", 24, kal = 600) else if (s.dolar > 0) { Yazi("${sureYaz(s.dolar)} sonra dolar", 24, kal = 600, sikla = -.02f); Yazi("Saat ${saatYaz(Instant.ofEpochMilli(n + s.dolar).atZone(z).toLocalDateTime())}", 17, Modifier.padding(top = 4.dp), Color(0xFFC8C8C8)) } else Yazi("Süre hesaplanıyor", 20, renk = Color(0xFFD0D0D0))
    }
    Yazi("Saat ${saatYaz(Instant.ofEpochMilli(n).atZone(z).toLocalDateTime())}, dokununca kilit ekranı gelir", 14, Modifier.yer(0, h - 44).width(w.dp), Color(0xFFDADADA), orta = true)
}

// ============================ Hesap makinesi ============================
@Composable
private fun HesapSayfa(h: Float, kapat: () -> Unit) {
    var s by remember { mutableStateOf("") }; var once by remember { mutableStateOf("") }
    val sonuc = remember(s) { if (s.any { it in "+−×÷(" }) Makine.hesap(s)?.let { Makine.yaz(it) } else null }; val y = h - 544
    Yuvarlak("geri", "Kapat", 48, mod = Modifier.yer(18, 50), bas = kapat)
    Yazi(if (sonuc != null) s else once, 24, Modifier.yer(24, y - 176).width(342.dp), Color(0xFFCFCFCF), sag = true, satir = 2)
    val b = sonuc ?: s.ifEmpty { "0" }.let { x -> if (x.all { it.isDigit() || it == ',' || it == '−' }) x.substringBefore(',').removePrefix("−").reversed().chunked(3).joinToString(".").reversed().let { (if (x.startsWith("−")) "−" else "") + it + if (',' in x) "," + x.substringAfter(',') else "" } else x }
    Yazi(b, if (b.length > 15) 34 else if (b.length > 11) 46 else if (b.length > 7) 62 else 86, Modifier.yer(24, y - 112).width(342.dp), sag = true, sikla = -.04f, satir = 1, yuk = 1.12f)
    Column(Modifier.yer(21, y).width(348.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { listOf("C", "(", ")", "÷", "7", "8", "9", "×", "4", "5", "6", "−", "1", "2", "3", "+", "0", ",", "sil", "=").chunked(4).forEach { r -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { r.forEach { t ->
        val z = when { t == "=" -> Color.White; t in listOf("÷", "×", "−", "+") -> Color(0xBFB2141C); t in listOf("C", "(", ")") -> Color(0xBF006E34); else -> Color(0xB846464A) }
        Box(Modifier.size(76.dp).dokun(when (t) { "sil" -> "Sil"; "C" -> "Temizle"; else -> t }) { if (t == "=" && Makine.hesap(s) != null) once = s; if (t == "C") once = ""; s = Makine.bas(s, t) }.background(z, CircleShape), contentAlignment = Alignment.Center) { if (t == "sil") Ikon("sil", 28.dp) else Yazi(t, 29, renk = if (t == "=") Color(0xFF0A0A0A) else Color.White) } } } } }
    Yazi("Kilit açılmadan kullanılır", 15, Modifier.yer(0, h - 56).width(390.dp), Color(0xFFD0D0D0), orta = true)
}

// ============================ Hızlı not ============================
@Composable
fun NotSayfa(kaydet: suspend (String, String) -> Boolean, kapat: () -> Unit) {
    var m by remember { mutableStateOf("") }; var tur by remember { mutableStateOf("Görev") }; var durum by remember { mutableStateOf("") }; val f = remember { FocusRequester() }; val is_ = androidx.compose.runtime.rememberCoroutineScope(); val onizleme = LocalInspectionMode.current
    LaunchedEffect(Unit) { if (!onizleme) runCatching { f.requestFocus() } }
    Column(Modifier.fillMaxSize().imePadding().padding(start = 18.dp, end = 18.dp, top = 62.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Yuvarlak("geri", "Kapat", 46, bas = kapat); Yazi("Hızlı not", 26, Modifier.weight(1f), kal = 600); Dugme("Kaydet", boy = 46) { if (m.isBlank() || durum == "Kaydediliyor") return@Dugme; durum = "Kaydediliyor"; is_.launch { if (kaydet(tur, m)) { durum = "Rota'ya kaydedildi"; delay(700); kapat() } else durum = "Kaydedilemedi. Rota 4.1 kurulu olmalı." } } }
        Box(Modifier.fillMaxWidth().height(210.dp).cam(32, Color(0xF0222224)).padding(20.dp)) { BasicTextField(m, { if (it.length <= 2000) m = it }, Modifier.fillMaxSize().focusRequester(f), textStyle = TextStyle(Color.White, 21.sp, FontWeight(500), fontFamily = Hanken, lineHeight = 30.sp), cursorBrush = SolidColor(Color.White), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)); if (m.isEmpty()) Yazi("Aklındakini yaz", 21, renk = Color(0xFF8A8A8E)) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { listOf("Görev", "Not", "Günlük").forEach { t -> Dugme(t, Modifier.weight(1f), t == tur, 50) { tur = t } } }
        Yazi(durum.ifEmpty { "Rota'ya düşer. Eski notlar kilit açılmadan görünmez." }, 16, renk = Color(0xFFD2D2D2))
    }
}

// ============================ GOOOL ============================
@Composable
fun GolSayfa(takim: String, ev: String, dep: String, a: Int, b: Int, yazi: String, kapat: () -> Unit) {
    val onizleme = LocalInspectionMode.current; var t by remember { mutableFloatStateOf(if (onizleme) 1.6f else 0f) }; val bjk = takim == "b"
    LaunchedEffect(Unit) { if (!onizleme) { val b0 = androidx.compose.runtime.withFrameNanos { it }; while (true) androidx.compose.runtime.withFrameNanos { t = (it - b0) / 1e9f } } }
    val p = remember { val r = Random(7); List(90) { floatArrayOf(r.nextFloat(), r.nextFloat() * 1.3f, .16f + r.nextFloat() * .2f, 4 + r.nextFloat() * 4, 9 + r.nextFloat() * 9, r.nextFloat() * 360, 60 + r.nextFloat() * 200, r.nextInt(3).toFloat()) } }
    val renk = if (bjk) listOf(Color.White, Color(0xFF111111), Color(0xFFBDBDBD)) else listOf(Yesil, Kirmizi, Color.White)
    BoxWithConstraints(Modifier.fillMaxSize().dokun("Kapat", kapat)) {
        val h = maxHeight.value; val w = maxWidth.value
        Image(painterResource(if (bjk) R.drawable.g_bjk else R.drawable.g_amed), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = .5f), .3f to Color.Transparent, .46f to Color.Black.copy(alpha = .05f), .78f to Color.Black.copy(alpha = .94f), 1f to Color.Black.copy(alpha = .94f))))
        Canvas(Modifier.fillMaxSize()) { p.forEach { q -> val y = ((q[1] + t * q[2]) % 1.3f - .1f) * size.height * .8f; val x = q[0] * size.width + sin(t * 2 + q[5]) * 14.dp.toPx(); val o = Offset(x, y); rotate(q[5] + t * q[6], o) { drawRoundRect(renk[q[7].toInt()].copy(alpha = (1.25f - y / (size.height * .72f)).coerceIn(0f, .95f)), o, Size(q[3].dp.toPx(), q[4].dp.toPx()), androidx.compose.ui.geometry.CornerRadius(1.5.dp.toPx())) } } }
        Box(Modifier.width(390.dp).height(h.dp).align(Alignment.Center)) {
            val y = h * .585f; val s = if (t < .45f) 1.5f - t / .45f * .5f else 1f + .025f * sin(t * 6)
            Yazi("GOOOL", 104, Modifier.yer(0, y).width(390.dp).graphicsLayer { scaleX = s; scaleY = s; alpha = (t / .25f).coerceIn(0f, 1f) }, kal = 700, orta = true, sikla = -.07f, yuk = 1.13f, satir = 1)
            Row(Modifier.yer(18, y + 130).width(354.dp), verticalAlignment = Alignment.CenterVertically) { Yazi(ev, 18, Modifier.weight(1f), kal = 600, satir = 2); Yazi("$a - $b", 44, kal = 700, sikla = -.03f); Yazi(dep, 18, Modifier.weight(1f), kal = 600, sag = true, satir = 2) }
            Yazi(yazi, 18, Modifier.yer(20, y + 200).width(350.dp), Color(0xFFEDEDED), orta = true, satir = 2); Yazi("Kapatmak için dokun", 15, Modifier.yer(0, h - 74).width(390.dp), Color(0xFFCFCFCF), orta = true)
        }
    }
}

// ============================ Etkinlikler ============================
private fun ComponentActivity.kenardan() = enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))

class KilitActivity : ComponentActivity() {
    private var sarj by mutableStateOf<SarjO?>(null); private var yenile by mutableLongStateOf(0); private var tur by mutableLongStateOf(0)
    private val alici = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { when (i.action) {
        Intent.ACTION_USER_PRESENT -> finish()
        Intent.ACTION_SCREEN_OFF -> { Ekran.geri(c); sarj = null; tur++; yenile++ }
        Intent.ACTION_POWER_DISCONNECTED -> sarj = null
        Intent.ACTION_BATTERY_CHANGED -> if (sarj != null) sarj = sarjOku(c)
    } } }
    override fun onCreate(s: Bundle?) {
        super.onCreate(s); if (Build.VERSION.SDK_INT >= 27) setShowWhenLocked(true) else @Suppress("DEPRECATION") window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        kenardan(); registerReceiver(alici, IntentFilter().apply { listOf(Intent.ACTION_USER_PRESENT, Intent.ACTION_SCREEN_OFF, Intent.ACTION_POWER_DISCONNECTED, Intent.ACTION_BATTERY_CHANGED).forEach { addAction(it) } }); niyet(intent)
        val isler = KilitIs({ ac {} }, { ac { git(Intent(Intent.ACTION_DIAL)) } }, ::kamera, { ac { git(packageManager.getLaunchIntentForPackage("com.rota.app")?.putExtra("go", "okul")) } }, { ac { git(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)) } }, { ac { git(Intent(this, AyarActivity::class.java).putExtra("sayfa", "mac")) } }, { Fener.bas(this) },
            { Muzik.tus(this, it) }, { e -> Thread { Bilgi.odakEmri(this, e) }.start() }, { t, m -> withContext(Dispatchers.IO) { Bilgi.notYaz(this@KilitActivity, t, m) } }, ::parlak, { Ekran.kis(this) })
        setContent {
            val n = zaman(); val c = LocalContext.current
            androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { yenile++; onPauseOrDispose { } }
            LaunchedEffect(yenile) { while (true) { withContext(Dispatchers.IO) { Bilgi.yerel(c); Bilgi.havaAl(c) }; delay(if (Bilgi.odak.var_) 15_000 else 60_000) } }
            LaunchedEffect(yenile) { while (true) { withContext(Dispatchers.IO) { Muzik.bak(c) }; delay(1500) } }
            Olcek(true) { androidx.compose.runtime.key(tur) { KilitSayfasi(n, Depo.a, sarj, isler) { sarj = null } } }
        }
    }
    private fun niyet(i: Intent?) { if (i?.getBooleanExtra("sarj", false) == true) { sarj = sarjOku(this); if (Build.VERSION.SDK_INT >= 27) setTurnScreenOn(true) } else if (Build.VERSION.SDK_INT >= 27) setTurnScreenOn(false) }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); niyet(i) }
    override fun onDestroy() { runCatching { unregisterReceiver(alici) }; super.onDestroy() }
    override fun onStop() { super.onStop(); Ekran.geri(this) }
    private fun git(i: Intent?) { if (i != null) runCatching { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    /** Telefonun kendi kilidini açtırır; açılmazsa hiçbir şey çalışmaz. */
    private fun ac(sonra: () -> Unit) {
        val k = getSystemService(KeyguardManager::class.java); if (!k.isKeyguardLocked) { sonra(); finish(); return }
        k.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() { override fun onDismissSucceeded() { sonra(); finish() } })
    }
    private fun kamera() { val k = getSystemService(KeyguardManager::class.java); if (k.isKeyguardLocked) runCatching { startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE)) }.onFailure { ac { git(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) } } else { git(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)); finish() } }
    /** null: telefonun kendi parlaklığı. Başucu saatinde ekran kısık ama açık kalır. */
    private fun parlak(p: Float?) { window.attributes = window.attributes.apply { screenBrightness = p ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE }; if (p == .03f && sarjOku(this).let { it.takili || it.yuzde > 30 }) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); if (p != 0f) Ekran.geri(this) }
}
/** Saniyede bir tazelenen an. */
@Composable fun zaman(): Long { var n by remember { mutableLongStateOf(System.currentTimeMillis()) }; LaunchedEffect(Unit) { while (true) { delay(1000 - System.currentTimeMillis() % 1000); n = System.currentTimeMillis() } }; return n }

class GolActivity : ComponentActivity() {
    private var i_ by mutableStateOf<Intent?>(null)
    override fun onCreate(s: Bundle?) {
        super.onCreate(s); if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) } else @Suppress("DEPRECATION") window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); kenardan(); i_ = intent; titre()
        setContent { val i = i_ ?: return@setContent; LaunchedEffect(i) { delay(15_000); finish() }; Olcek(true) { androidx.compose.runtime.key(i) { GolSayfa(i.getStringExtra("t") ?: "b", i.getStringExtra("ev").orEmpty(), i.getStringExtra("dep").orEmpty(), i.getIntExtra("a", 0), i.getIntExtra("b", 0), i.getStringExtra("y").orEmpty()) { finish() } } } }
    }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); i_ = i; titre() }
    private fun titre() { runCatching { @Suppress("DEPRECATION") (getSystemService(Context.VIBRATOR_SERVICE) as Vibrator).vibrate(VibrationEffect.createWaveform(longArrayOf(0, 180, 90, 180, 90, 600), -1)) } }
}
