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
/** Taş tasarımı: gri zemin, açık karolar, koyu panel. gece zemin ve vurgulu düğmenin yazısı, krem yazı, desen kart rengidir. */
object Rk {
    val gece = Color(0xFFD9DDDE); val koyu = Color(0xFFEFF1F1); val desen = Color(0xFFEFF1F1); val kum = Color(0xFFE1E6E7); val cizgi = Color(0xFFCFD6D8); val bos = Color(0xFFBAC3C6)
    val krem = Color(0xFF1E2326); val soluk = Color(0xFF50585C); val buz = soluk; val altin = Color(0xFF2A3034); val bakir = altin; val yesil = Color(0xFFCBD2D5); val vurguZemin = yesil; val yesilKoyu = desen; val panel = Color(0xFF2A3034); val panelYazi = Color(0xFFF1F3F3); val panelSoluk = Color(0xFFB4BCC0); val turuncu = Color(0xFF9A4F38)
}
val Aleg = FontFamily(Font(R.font.onest_regular, FontWeight.Normal), Font(R.font.onest_medium, FontWeight.Medium), Font(R.font.onest_semibold, FontWeight.SemiBold), Font(R.font.onest_bold, FontWeight.Bold))
val Amiri = FontFamily(Font(R.font.amiri_regular))

private val yolBellek = HashMap<String, Path>()
fun yol(d: String): Path = yolBellek.getOrPut(d) { PathParser().parsePathString(d).toPath() }
@Composable fun Cizim(w: Float, h: Float, modifier: Modifier = Modifier, anlat: String? = null, ciz: DrawScope.() -> Unit) = Canvas(modifier.aspectRatio(w / h).then(if (anlat != null) Modifier.semantics { contentDescription = anlat } else Modifier)) { val k = size.width / w; scale(k, k, Offset.Zero) { ciz() } }
@Composable fun dongu(ms: Int, geri: Boolean = false): State<Float> { if (!Depo.s.hareket) return remember { mutableFloatStateOf(0f) }; return rememberInfiniteTransition(label = "d").animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = if (geri) FastOutSlowInEasing else LinearEasing), if (geri) RepeatMode.Reverse else RepeatMode.Restart), label = "d") }
@Composable fun acilis(ms: Int, bekle: Int = 0, anahtar: Any? = Unit): State<Float> { val a = remember(anahtar) { Animatable(if (Depo.s.hareket) 0f else 1f) }; LaunchedEffect(anahtar) { a.animateTo(1f, tween(ms, bekle, CubicBezierEasing(.2f, .8f, .2f, 1f))) }; return a.asState() }
fun Modifier.gir(sira: Int = 0, anahtar: Any? = Unit): Modifier = composed { val a = acilis(700, sira.coerceAtMost(9) * 70, anahtar); graphicsLayer { alpha = a.value; translationY = (1 - a.value) * 22.dp.toPx() } }
@Composable fun Baslik(t: String, modifier: Modifier = Modifier, boy: Int = 38, renk: Color = Rk.krem, satir: Int = 2) = Text(t, modifier.semantics { heading() }, color = renk, fontFamily = Aleg, fontWeight = FontWeight.SemiBold, fontSize = (boy * if (boy >= 46) .7f else .78f).sp, lineHeight = (boy * .97f).sp, letterSpacing = if (boy >= 46) (-.04).em else (-.02).em, maxLines = satir, overflow = TextOverflow.Ellipsis)
@Composable fun Yazi(t: String, boy: Int = 18, renk: Color = Rk.krem, kalin: Boolean = false, modifier: Modifier = Modifier, satir: Int = Int.MAX_VALUE, hiza: TextAlign? = null) = Text(t, modifier, color = renk, fontFamily = Aleg, fontWeight = if (kalin) FontWeight.SemiBold else FontWeight.Normal, fontSize = (boy * .87f).sp, lineHeight = (boy * 1.26f).sp, maxLines = satir, overflow = TextOverflow.Ellipsis, textAlign = hiza)
@Composable fun Arapca(t: String, boy: Int = 33, renk: Color = Rk.krem, modifier: Modifier = Modifier, hiza: TextAlign = TextAlign.Right) { val b = if (Depo.s.buyukArapca) boy * 1.3f else boy.toFloat(); Text(t, modifier, color = renk, fontFamily = Amiri, fontSize = b.sp, lineHeight = (b * 1.85f).sp, textAlign = hiza, style = LocalTextStyle.current.copy(textDirection = TextDirection.Rtl, localeList = androidx.compose.ui.text.intl.LocaleList("ar"))) }
@Composable fun Dugme(t: String, modifier: Modifier = Modifier, renk: Color = Rk.altin, yazi: Color = Rk.gece, boy: Int = 56, tikla: () -> Unit) = Box(modifier.heightIn(min = boy.dp).clip(RoundedCornerShape(20.dp)).background(renk).clickable(role = Role.Button, onClick = tikla).padding(16.dp, 6.dp), contentAlignment = Alignment.Center) { Yazi(t, if (boy >= 54) 20 else 18, yazi, true, satir = 2, hiza = TextAlign.Center) }
@Composable fun Ikon(i: ImageVector, ad: String, renk: Color = Rk.desen, tint: Color = if (renk == Rk.altin) Rk.gece else Rk.krem, boy: Int = 48, tikla: () -> Unit) = Box(Modifier.size(boy.dp).clip(RoundedCornerShape((boy / 3).dp)).background(renk).clickable(role = Role.Button, onClickLabel = ad, onClick = tikla), contentAlignment = Alignment.Center) { Icon(i, ad, Modifier.size((boy * .5f).dp), tint = tint) }
@Composable fun Kutu(renk: Color, modifier: Modifier = Modifier, kose: Int = 22, tikla: (() -> Unit)? = null, ic: @Composable ColumnScope.() -> Unit) = Column(modifier.fillMaxWidth().clip(RoundedCornerShape(kose.dp)).background(renk).then(if (tikla != null) Modifier.clickable(onClick = tikla) else Modifier).padding(22.dp, 16.dp), content = ic)
@Composable fun AnahtarKart(ad: String, alt: String, acik: Boolean, modifier: Modifier = Modifier, degis: (Boolean) -> Unit) { val x by animateDpAsState(if (acik) 24.dp else 0.dp, if (Depo.s.hareket) tween(200) else snap(), label = "a")
    Row(modifier.fillMaxWidth().heightIn(min = 72.dp).clip(RoundedCornerShape(22.dp)).background(Rk.desen).toggleable(acik, role = Role.Switch, onValueChange = degis).padding(18.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Yazi(ad, 19, kalin = true); Yazi(alt, 16, Rk.buz) }; Spacer(Modifier.width(14.dp)); Box(Modifier.size(56.dp, 32.dp).clip(CircleShape).background(if (acik) Rk.altin else Color(0xFF98A2A7)).padding(4.dp)) { Box(Modifier.offset(x = x).size(24.dp).clip(CircleShape).background(Color.White)) } } }
@Composable fun SatirKart(ad: String, alt: String, modifier: Modifier = Modifier, sag: String = "", renk: Color = Rk.desen, yazi: Color = Rk.krem, tikla: () -> Unit) = Row(modifier.fillMaxWidth().heightIn(min = 72.dp).clip(RoundedCornerShape(22.dp)).background(renk).clickable(role = Role.Button, onClick = tikla).padding(18.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Yazi(ad, 19, yazi, true); if (alt.isNotEmpty()) Yazi(alt, 16, yazi.copy(alpha = .85f)) }; if (sag.isNotEmpty()) Yazi(sag, 18, yazi, true); Icon(Icons.Rounded.ChevronRight, null, tint = yazi) }

/** Sayfanın koyu paneli: tek önemli bilgi burada durur. */
@Composable fun Panel(modifier: Modifier = Modifier, ic: @Composable ColumnScope.() -> Unit) = Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Rk.panel).padding(20.dp, 18.dp), content = ic)
/** Rakamlar eşit genişlikte durur, saniye değişince sayaç oynamaz. */
@Composable fun SayacYazi(sn: Long, anlat: String, boy: Int = 66, saatli: Boolean = true) { val y = if (saatli) "%d:%02d:%02d".format(sn / 3600, sn / 60 % 60, sn % 60) else "%02d:%02d".format(sn / 60, sn % 60)
    BoxWithConstraints { val birim = y.sumOf { (if (it == ':') .28 else .62) }.toFloat(); val b = minOf(boy.toFloat(), maxWidth.value / birim); val olcek = LocalDensity.current.fontScale
        Row(Modifier.clearAndSetSemantics { contentDescription = anlat }) { y.forEach { c -> Box(Modifier.width((b * if (c == ':') .28f else .62f).dp), contentAlignment = Alignment.Center) { Text("$c", color = Rk.panelYazi, fontFamily = Aleg, fontWeight = FontWeight.SemiBold, fontSize = (b / olcek).sp, lineHeight = (b * 1.1f / olcek).sp, maxLines = 1, softWrap = false) } } } } }
/** Satırları tek karoda toplar. */
@Composable fun Liste(modifier: Modifier = Modifier, ic: @Composable ColumnScope.() -> Unit) = Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Rk.desen).padding(vertical = 6.dp), content = ic)
/** Liste satırı. */
@Composable fun CizgiSatir(ad: String, sag: String, modifier: Modifier = Modifier, tikla: () -> Unit) = Row(modifier.clickable(role = Role.Button, onClick = tikla).fillMaxWidth().heightIn(min = 54.dp).padding(18.dp, 6.dp), verticalAlignment = Alignment.CenterVertically) { Yazi(ad, 19, modifier = Modifier.weight(1f)); if (sag.isNotBlank()) Yazi(sag, 17, Rk.soluk, modifier = Modifier.padding(start = 14.dp), satir = 1) }
/** Vakit karosu. */
@Composable fun RowScope.VakitKaro(ad: String, saat: String, sirada: Boolean, gecti: Boolean) = Column(Modifier.weight(1f).semantics(true) {}.clip(RoundedCornerShape(22.dp)).background(if (sirada) Rk.vurguZemin else Rk.desen).padding(18.dp, 14.dp)) { Yazi(ad + if (sirada) ", sırada" else "", 17, Rk.soluk, sirada); Baslik(saat, Modifier.padding(top = 10.dp), 34, if (gecti) Rk.soluk else Rk.krem) }

// ============================ Gezinme ============================
sealed interface Yol { data object Vakit : Yol; data object Sureler : Yol; data object Gunun : Yol; data object Ara : Yol; data class Oku(val sure: Int, val ayet: Int = 1) : Yol; data object Cuzler : Yol; data class Hadisler(val konu: String? = null, val id: String? = null) : Yol; data object Dualar : Yol; data object Takip : Yol; data object Esma : Yol; data object Tesbih : Yol; data object Kible : Yol; data object Ramazan : Yol; data object Ayar : Yol; data object Konum : Yol; data object Kayit : Yol; data object Cop : Yol; data object Kaynaklar : Yol; data object Camiler : Yol; data class Ezber(val sure: Int = 0, val ayet: Int = 0) : Yol; data object Uyku : Yol; data object Sessiz : Yol }
object Gez { val yigin = mutableStateListOf<Yol>(Yol.Vakit); val su get() = yigin.last(); fun git(y: Yol) { yigin.add(y) }; fun geri() { if (yigin.size > 1) yigin.removeAt(yigin.lastIndex) }; fun sekme(y: Yol) { yigin.clear(); yigin.add(y) } }
object Haber { var m by mutableStateOf(""); var geri by mutableStateOf<(() -> Unit)?>(null); var n by mutableIntStateOf(0); fun ver(t: String, g: (() -> Unit)? = null) { m = t; geri = g; n++ } }
object Acildi { var bitti by mutableStateOf(false) }

@Composable
fun Kok(a: androidx.activity.ComponentActivity?) = MaterialTheme(lightColorScheme(primary = Rk.altin, onPrimary = Rk.gece, background = Rk.gece, surface = Rk.gece, onSurface = Rk.krem, surfaceContainerHigh = Rk.desen, surfaceContainer = Rk.desen, onSurfaceVariant = Rk.buz, secondaryContainer = Rk.yesil, outline = Rk.bos)) {
    val y = Gez.su; BackHandler(Gez.yigin.size > 1 || y != Yol.Vakit) { if (Gez.yigin.size > 1) Gez.geri() else Gez.sekme(Yol.Vakit) }
    if (a != null) SideEffect { androidx.core.view.WindowCompat.getInsetsController(a.window, a.window.decorView).isAppearanceLightStatusBars = true }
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
    if (Haber.m.isNotEmpty()) Row(Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Rk.panel).padding(18.dp, 8.dp).heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) { Yazi(Haber.m, 18, Rk.panelYazi, modifier = Modifier.weight(1f)); Haber.geri?.let { g -> Box(Modifier.heightIn(min = 44.dp).clickable { g(); Haber.m = "" }.padding(12.dp, 8.dp)) { Yazi("Geri al", 18, Rk.panelYazi, true) } } } }
@Composable private fun AltCubuk() { val kok = Gez.yigin.first()
    Column { Row(Modifier.fillMaxWidth().background(Rk.gece).navigationBarsPadding().padding(16.dp, 8.dp, 16.dp, 12.dp).clip(RoundedCornerShape(24.dp)).background(Rk.panel).padding(6.dp)) { listOf("Vakit" to Yol.Vakit, "Kur'an" to Yol.Sureler, "Günün sayfası" to Yol.Gunun, "Ara" to Yol.Ara).forEach { (ad, y) -> val s = kok == y; Box(Modifier.weight(if (ad.length > 8) 1.5f else 1f).height(52.dp).clip(RoundedCornerShape(18.dp)).background(if (s) Rk.desen else Color.Transparent).clickable(role = Role.Tab) { Gez.sekme(y) }.semantics { selected = s }, contentAlignment = Alignment.Center) { Yazi(ad, (16 / LocalDensity.current.fontScale.coerceIn(1f, 1.3f)).toInt().coerceAtLeast(13), if (s) Rk.krem else Rk.panelSoluk, s, satir = 1) } } } } }

/** Açık zeminli sayfa başlığı ve listesi. */
@Composable fun Sayfa(ad: String, zemin: Color = Rk.gece, yazi: Color = Rk.krem, sag: @Composable RowScope.() -> Unit = {}, ic: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize().background(zemin).verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp)) { Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) { Baslik(ad, Modifier.weight(1f), renk = yazi); sag() }; Spacer(Modifier.height(14.dp)); ic() }
@Composable fun ListeSayfa(ad: String, sag: @Composable RowScope.() -> Unit = {}, ust: @Composable ColumnScope.() -> Unit = {}, durum: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(), ic: LazyListScope.() -> Unit) = LazyColumn(Modifier.fillMaxSize().background(Rk.gece), durum, contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp)) { item { Column(Modifier.statusBarsPadding().padding(top = 12.dp)) { Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) { Baslik(ad, Modifier.weight(1f), renk = Rk.krem); sag() }; Spacer(Modifier.height(12.dp)); ust() } }; ic() }

/** Ad belirir, altından ince bir çizgi açılır. */
@Composable
fun AcilisEkrani() { val a = remember { Animatable(0f) }; val son = remember { Animatable(1f) }
    LaunchedEffect(Unit) { if (!Depo.s.hareket) { Acildi.bitti = true; return@LaunchedEffect }; a.animateTo(1f, tween(900, easing = CubicBezierEasing(.2f, .8f, .2f, 1f))); delay(150); son.animateTo(0f, tween(220)); Acildi.bitti = true }
    Column(Modifier.fillMaxSize().graphicsLayer { alpha = son.value }.background(Rk.gece).clickable(remember { MutableInteractionSource() }, null) { Acildi.bitti = true }, Arrangement.Center, Alignment.CenterHorizontally) {
        Baslik("Vakit", Modifier.graphicsLayer { alpha = a.value }, 68); Spacer(Modifier.height(18.dp)); Canvas(Modifier.size(120.dp, 2.dp)) { drawRect(Rk.altin, size = Size(size.width * a.value, size.height)) } } }
