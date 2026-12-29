package com.vakit.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.*
object Rk { val gece = Color(0xFF151D45); val koyu = Color(0xFF0C1230); val desen = Color(0xFF28346E); val altin = Color(0xFFF0C75E); val krem = Color(0xFFF7F2E4); val kum = Color(0xFFE3D9BD); val cizgi = Color(0xFFD9CFB2); val yesil = Color(0xFF1F6B5C); val yesilDesen = Color(0xFF2C7D6D); val yesilKoyu = Color(0xFF17564A); val kahve = Color(0xFF7A4B00); val buz = Color(0xFFCBD1EE); val bakir = Color(0xFFB07A12); val turuncu = Color(0xFFE08A00); val soluk = Color(0xFF4A5170) }
val Aleg = FontFamily(Font(R.font.alegreyasans_regular, FontWeight.Normal), Font(R.font.alegreyasans_medium, FontWeight.Medium), Font(R.font.alegreyasans_bold, FontWeight.Bold), Font(R.font.alegreyasans_extrabold, FontWeight.ExtraBold))
val Amiri = FontFamily(Font(R.font.amiri_regular))

private val yolBellek = HashMap<String, Path>()
fun yol(d: String): Path = yolBellek.getOrPut(d) { PathParser().parsePathString(d).toPath() }
@Composable fun Cizim(w: Float, h: Float, modifier: Modifier = Modifier, anlat: String? = null, ciz: DrawScope.() -> Unit) = Canvas(modifier.aspectRatio(w / h).then(if (anlat != null) Modifier.semantics { contentDescription = anlat } else Modifier)) { val k = size.width / w; scale(k, k, Offset.Zero) { ciz() } }
@Composable fun dongu(ms: Int, geri: Boolean = false): State<Float> { if (!Depo.s.hareket) return remember { mutableFloatStateOf(0f) }; return rememberInfiniteTransition(label = "d").animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = if (geri) FastOutSlowInEasing else LinearEasing), if (geri) RepeatMode.Reverse else RepeatMode.Restart), label = "d") }
@Composable fun acilis(ms: Int, bekle: Int = 0, anahtar: Any? = Unit): State<Float> { val a = remember(anahtar) { Animatable(if (Depo.s.hareket) 0f else 1f) }; LaunchedEffect(anahtar) { a.animateTo(1f, tween(ms, bekle, CubicBezierEasing(.2f, .8f, .2f, 1f))) }; return a.asState() }
fun Modifier.gir(sira: Int = 0, anahtar: Any? = Unit): Modifier = composed { val a = acilis(700, sira.coerceAtMost(9) * 70, anahtar); graphicsLayer { alpha = a.value; translationY = (1 - a.value) * 22.dp.toPx() } }
private const val YILDIZ = "M30 8L36.5 14.5H45.5V23.5L52 30L45.5 36.5V45.5H36.5L30 52L23.5 45.5H14.5V36.5L8 30L14.5 23.5V14.5H23.5Z"
/** Sekiz köşeli yıldız deseni. */
fun Modifier.desen(zemin: Color = Rk.gece, cizgi: Color = Rk.desen) = clipToBounds().background(zemin).drawBehind { val k = density; val a = 60 * k; val p = yol(YILDIZ); var y = 0f; while (y < size.height) { var x = 0f; while (x < size.width) { withTransform({ translate(x, y); scale(k, k, Offset.Zero) }) { drawPath(p, cizgi, style = Stroke(1.2f)) }; x += a }; y += a } }

@Composable fun Baslik(t: String, modifier: Modifier = Modifier, boy: Int = 38, renk: Color = Rk.krem, satir: Int = 2) = Text(t, modifier.semantics { heading() }, color = renk, fontFamily = Aleg, fontWeight = FontWeight.ExtraBold, fontSize = boy.sp, lineHeight = (boy * 1.1f).sp, maxLines = satir, overflow = TextOverflow.Ellipsis)
@Composable fun Yazi(t: String, boy: Int = 18, renk: Color = Rk.krem, kalin: Boolean = false, modifier: Modifier = Modifier, satir: Int = Int.MAX_VALUE, hiza: TextAlign? = null) = Text(t, modifier, color = renk, fontFamily = Aleg, fontWeight = if (kalin) FontWeight.Bold else FontWeight.Normal, fontSize = boy.sp, lineHeight = (boy * 1.33f).sp, maxLines = satir, overflow = TextOverflow.Ellipsis, textAlign = hiza)
@Composable fun Arapca(t: String, boy: Int = 33, renk: Color = Rk.gece, modifier: Modifier = Modifier, hiza: TextAlign = TextAlign.Right) { val b = if (Depo.s.buyukArapca) boy * 1.3f else boy.toFloat(); Text(t, modifier, color = renk, fontFamily = Amiri, fontSize = b.sp, lineHeight = (b * 1.85f).sp, textAlign = hiza, style = LocalTextStyle.current.copy(textDirection = TextDirection.Rtl, localeList = androidx.compose.ui.text.intl.LocaleList("ar"))) }
@Composable fun Dugme(t: String, modifier: Modifier = Modifier, renk: Color = Rk.altin, yazi: Color = Rk.gece, boy: Int = 56, tikla: () -> Unit) = Box(modifier.heightIn(min = boy.dp).clip(RoundedCornerShape(28.dp)).background(renk).clickable(role = Role.Button, onClick = tikla).padding(16.dp, 6.dp), contentAlignment = Alignment.Center) { Yazi(t, if (boy >= 54) 20 else 18, yazi, true, satir = 2, hiza = TextAlign.Center) }
@Composable fun Ikon(i: ImageVector, ad: String, renk: Color = Rk.kum, tint: Color = Rk.gece, boy: Int = 48, tikla: () -> Unit) = Box(Modifier.size(boy.dp).clip(CircleShape).background(renk).clickable(role = Role.Button, onClickLabel = ad, onClick = tikla), contentAlignment = Alignment.Center) { Icon(i, ad, Modifier.size((boy * .5f).dp), tint = tint) }
@Composable fun Kutu(renk: Color, modifier: Modifier = Modifier, kose: Int = 20, tikla: (() -> Unit)? = null, ic: @Composable ColumnScope.() -> Unit) = Column(modifier.fillMaxWidth().clip(RoundedCornerShape(kose.dp)).background(renk).then(if (tikla != null) Modifier.clickable(onClick = tikla) else Modifier).padding(22.dp, 16.dp), content = ic)
@Composable fun AnahtarKart(ad: String, alt: String, acik: Boolean, modifier: Modifier = Modifier, degis: (Boolean) -> Unit) { val x by animateDpAsState(if (acik) 24.dp else 0.dp, if (Depo.s.hareket) tween(200) else snap(), label = "a")
    Row(modifier.fillMaxWidth().heightIn(min = 72.dp).clip(RoundedCornerShape(20.dp)).background(Rk.desen).toggleable(acik, role = Role.Switch, onValueChange = degis).padding(18.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Yazi(ad, 19, kalin = true); Yazi(alt, 16, Rk.buz) }; Spacer(Modifier.width(14.dp)); Box(Modifier.size(56.dp, 32.dp).clip(CircleShape).background(if (acik) Rk.bakir else Color(0xFF7D8790)).padding(4.dp)) { Box(Modifier.offset(x = x).size(24.dp).clip(CircleShape).background(Color.White)) } } }
@Composable fun SatirKart(ad: String, alt: String, modifier: Modifier = Modifier, sag: String = "", renk: Color = Rk.desen, yazi: Color = Rk.krem, tikla: () -> Unit) = Row(modifier.fillMaxWidth().heightIn(min = 72.dp).clip(RoundedCornerShape(20.dp)).background(renk).clickable(role = Role.Button, onClick = tikla).padding(18.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Yazi(ad, 19, yazi, true); if (alt.isNotEmpty()) Yazi(alt, 16, yazi.copy(alpha = .85f)) }; if (sag.isNotEmpty()) Yazi(sag, 18, yazi, true); Icon(Icons.Rounded.ChevronRight, null, tint = yazi) }

fun DrawScope.ayCiz(renk: Color = Rk.altin) = drawPath(yol("M62 12a46 46 0 1 0 34 66a38 38 0 1 1 -34 -66z"), renk)
@Composable fun AyCizimi(modifier: Modifier = Modifier) { val s = dongu(2500, true); val p = dongu(1500, true); Cizim(112f, 112f, modifier) { translate(top = -7 * s.value) { ayCiz() }; drawCircle(Rk.krem.copy(alpha = 1 - .8f * p.value), 4f, Offset(92f, 30f)) } }
@Composable fun Fener(modifier: Modifier = Modifier) { val s = dongu(3000, true); val n = dongu(1000, true); Cizim(80f, 124f, modifier) { rotate((s.value - .5f) * 8, Offset(40f, 0f)) { drawLine(Rk.altin, Offset(40f, -20f), Offset(40f, 24f), 4f); drawPath(yol("M24 40A16 16 0 0 1 56 40Z"), Rk.altin); drawPath(yol("M20 40h40l8 40 -14 24H26L12 80z"), Rk.turuncu); drawPath(yol("M32 48h16l5 32 -7 16H34l-7 -16z"), Color(0xFFFFE9A8)); drawCircle(Color(0xFFFF8F3D).copy(alpha = 1 - .4f * n.value), 9f + 2 * n.value, Offset(40f, 76f)) } } }
@Composable fun SunnetCizimi(c: String, modifier: Modifier = Modifier) { val s = dongu(2500, true); val d = dongu(9000); Cizim(40f, 40f, modifier) { when (c) {
    "misvak" -> translate(top = -4 * s.value) { drawLine(Rk.yesil, Offset(6f, 34f), Offset(32f, 12f), 6f, StrokeCap.Round) }
    "soz" -> drawPath(yol("M4 8h32v20H18l-8 8v-8H4z"), Rk.altin)
    "gunes" -> rotate(d.value * 360, Offset(20f, 20f)) { drawCircle(Rk.altin, 8f, Offset(20f, 20f)); drawPath(yol("M20 2v6M20 32v6M2 20h6M32 20h6"), Rk.turuncu, style = Stroke(4f)) }
    "tabak" -> { drawCircle(Rk.kum, 15f, Offset(20f, 20f)); drawCircle(Rk.yesil, 8f + s.value, Offset(20f, 20f)) }
    "kemer" -> { drawPath(yol("M6 38V20Q20 -4 34 20V38Z"), Rk.yesil); drawPath(yol("M14 38V24Q20 12 26 24V38Z"), Rk.altin) }
    else -> scale(.36f, .36f, Offset.Zero) { ayCiz(Rk.bakir) } } } }

// ============================ Gezinme ============================
sealed interface Yol { data object Vakit : Yol; data object Sureler : Yol; data object Gunun : Yol; data object Ara : Yol; data class Oku(val sure: Int, val ayet: Int = 1) : Yol; data object Cuzler : Yol; data class Hadisler(val konu: String? = null, val id: String? = null) : Yol; data object Dualar : Yol; data object Takip : Yol; data object Esma : Yol; data object Tesbih : Yol; data object Kible : Yol; data object Ramazan : Yol; data object Ayar : Yol; data object Konum : Yol; data object Kayit : Yol; data object Cop : Yol; data object Kaynaklar : Yol; data object Camiler : Yol; data class Ezber(val sure: Int = 0, val ayet: Int = 0) : Yol; data object Uyku : Yol; data object Sessiz : Yol }
object Gez { val yigin = mutableStateListOf<Yol>(Yol.Vakit); val su get() = yigin.last(); fun git(y: Yol) { yigin.add(y) }; fun geri() { if (yigin.size > 1) yigin.removeAt(yigin.lastIndex) }; fun sekme(y: Yol) { yigin.clear(); yigin.add(y) } }
object Haber { var m by mutableStateOf(""); var geri by mutableStateOf<(() -> Unit)?>(null); var n by mutableIntStateOf(0); fun ver(t: String, g: (() -> Unit)? = null) { m = t; geri = g; n++ } }
object Acildi { var bitti by mutableStateOf(false) }

@Composable
fun Kok(a: androidx.activity.ComponentActivity?) = MaterialTheme(darkColorScheme(primary = Rk.altin, onPrimary = Rk.gece, background = Rk.gece, surface = Rk.gece, onSurface = Rk.krem, surfaceContainerHigh = Rk.desen, surfaceContainer = Rk.desen, onSurfaceVariant = Rk.buz, secondaryContainer = Rk.yesil)) {
    val y = Gez.su; BackHandler(Gez.yigin.size > 1 || y != Yol.Vakit) { if (Gez.yigin.size > 1) Gez.geri() else Gez.sekme(Yol.Vakit) }
    val acikUst = y is Yol.Sureler || y is Yol.Ara || y is Yol.Takip || y is Yol.Cuzler || y is Yol.Esma || y is Yol.Hadisler || y is Yol.Dualar || y is Yol.Kayit
    if (a != null) SideEffect { androidx.core.view.WindowCompat.getInsetsController(a.window, a.window.decorView).isAppearanceLightStatusBars = acikUst && Acildi.bitti }
    val tut = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    Box(Modifier.fillMaxSize().background(Rk.gece)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { AnimatedContent(y to Gez.yigin.size, contentKey = { it.toString() }, transitionSpec = { if (Depo.s.hareket) (fadeIn(tween(260)) + slideInVertically(tween(320)) { it / 16 }) togetherWith fadeOut(tween(160)) else fadeIn(snap()) togetherWith fadeOut(snap()) }, label = "g") { (e, d) -> tut.SaveableStateProvider("$e$d") { when (e) {
                Yol.Vakit -> VakitEkrani(); Yol.Sureler -> SurelerEkrani(); Yol.Gunun -> GununEkrani(); Yol.Ara -> AraEkrani(); is Yol.Oku -> OkuEkrani(e.sure, e.ayet); Yol.Cuzler -> CuzEkrani(); is Yol.Hadisler -> HadisEkrani(e.konu, e.id); Yol.Dualar -> DuaEkrani(); Yol.Takip -> TakipEkrani(); Yol.Esma -> EsmaEkrani(); Yol.Tesbih -> TesbihEkrani(); Yol.Kible -> KibleEkrani(); Yol.Ramazan -> RamazanEkrani(); Yol.Ayar -> AyarEkrani(); Yol.Konum -> KonumEkrani(); Yol.Kayit -> KayitEkrani(false); Yol.Cop -> KayitEkrani(true); Yol.Kaynaklar -> KaynakEkrani(); Yol.Camiler -> CamiEkrani(); is Yol.Ezber -> if (e.sure == 0) EzberSecEkrani() else EzberEkrani(e.sure, e.ayet); Yol.Uyku -> UykuEkrani(); Yol.Sessiz -> SessizEkrani() } } }
                Column(Modifier.align(Alignment.BottomCenter)) { HaberKutusu() } }
            if (!WindowInsets.imeAcik()) AltCubuk()
        }
        if (!Acildi.bitti) AcilisEkrani()
    }
}
@Composable private fun WindowInsets.Companion.imeAcik() = WindowInsets.ime.getBottom(LocalDensity.current) > 0
@Composable private fun HaberKutusu() { LaunchedEffect(Haber.n) { if (Haber.m.isNotEmpty()) { delay(if (Haber.geri != null) 6000 else 3000); Haber.m = ""; Haber.geri = null } }
    if (Haber.m.isNotEmpty()) Row(Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Rk.koyu).padding(18.dp, 8.dp).heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) { Yazi(Haber.m, 18, modifier = Modifier.weight(1f)); Haber.geri?.let { g -> Box(Modifier.heightIn(min = 44.dp).clickable { g(); Haber.m = "" }.padding(12.dp, 8.dp)) { Yazi("Geri al", 18, Rk.altin, true) } } } }
@Composable private fun AltCubuk() { val kok = Gez.yigin.first()
    Row(Modifier.fillMaxWidth().background(Rk.koyu).navigationBarsPadding().padding(12.dp, 8.dp)) { listOf("Vakit" to Yol.Vakit, "Kur'an" to Yol.Sureler, "Günün sayfası" to Yol.Gunun, "Ara" to Yol.Ara).forEach { (ad, y) -> val s = kok == y; Box(Modifier.weight(if (ad.length > 8) 1.5f else 1f).height(52.dp).clip(RoundedCornerShape(26.dp)).clickable(role = Role.Tab) { Gez.sekme(y) }.semantics { selected = s }, contentAlignment = Alignment.Center) { Yazi(ad, 17, if (s) Rk.altin else Rk.buz, s, satir = 1) } } } }

/** Açık zeminli sayfa başlığı ve listesi. */
@Composable fun Sayfa(ad: String, zemin: Color = Rk.krem, yazi: Color = Rk.gece, desen: Color? = null, sag: @Composable RowScope.() -> Unit = {}, ic: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize().then(if (desen != null) Modifier.desen(zemin, desen) else Modifier.background(zemin)).verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp)) { Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) { Baslik(ad, Modifier.weight(1f), renk = yazi); sag() }; Spacer(Modifier.height(14.dp)); ic() }
@Composable fun ListeSayfa(ad: String, sag: @Composable RowScope.() -> Unit = {}, ust: @Composable ColumnScope.() -> Unit = {}, durum: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(), ic: LazyListScope.() -> Unit) = LazyColumn(Modifier.fillMaxSize().background(Rk.krem), durum, contentPadding = PaddingValues(20.dp, 0.dp, 20.dp, 24.dp)) { item { Column(Modifier.statusBarsPadding().padding(top = 12.dp)) { Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) { Baslik(ad, Modifier.weight(1f), renk = Rk.gece); sag() }; Spacer(Modifier.height(12.dp)); ust() } }; ic() }

@Composable
fun AcilisEkrani() { val a = remember { Animatable(0f) }; val son = remember { Animatable(1f) }
    LaunchedEffect(Unit) { if (!Depo.s.hareket) { Acildi.bitti = true; return@LaunchedEffect }; a.animateTo(1f, tween(1900, easing = LinearEasing)); delay(200); son.animateTo(0f, tween(260)); Acildi.bitti = true }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = son.value }.background(Rk.gece).clickable(remember { MutableInteractionSource() }, null) { Acildi.bitti = true }) {
        Canvas(Modifier.fillMaxSize()) { val k = size.width / 250f; val f = CubicBezierEasing(.2f, .8f, .2f, 1f).transform((a.value * 1.9f / 1.4f).coerceAtMost(1f)); val alt = size.height / k - 500
            scale(k, k, Offset.Zero) { translate(top = alt * .5f + 230 * (1 - f)) { drawPath(yol("M150 90a62 62 0 1 0 40 100a52 52 0 1 1 -40 -100z"), Rk.altin) }; translate(top = alt * .7f) { drawPath(yol("M0 350C40 330 50 340 70 336V312Q90 280 110 312V326H122V292Q152 246 182 292V326H196V262L202 246L208 262V336C226 334 240 344 250 340V900H0Z"), Rk.koyu) } } }
        Baslik("Vakit", Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 60.dp).graphicsLayer { val g = FastOutSlowInEasing.transform(((a.value * 1.9f - 1.1f) / .7f).coerceIn(0f, 1f)); alpha = g; translationY = (1 - g) * 40.dp.toPx() }, 86) } }
