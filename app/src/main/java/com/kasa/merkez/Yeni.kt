package com.kasa.merkez

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ============================ Ortak ============================
@Composable fun Cizim(w: Float, h: Float, modifier: Modifier = Modifier, anlat: String? = null, ciz: DrawScope.() -> Unit) = Canvas(modifier.aspectRatio(w / h).then(if (anlat != null) Modifier.semantics { contentDescription = anlat } else Modifier)) { val k = size.width / w; scale(k, k, Offset.Zero) { ciz() } }
@Composable fun dongu(ms: Int, geri: Boolean = false): State<Float> { if (Store.s.reduceMotion) return remember { mutableFloatStateOf(0f) }; return rememberInfiniteTransition(label = "d").animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = if (geri) FastOutSlowInEasing else LinearEasing), if (geri) RepeatMode.Reverse else RepeatMode.Restart), label = "d") }
fun Modifier.gir(sira: Int = 0): Modifier = composed { val a = remember { Animatable(if (Store.s.reduceMotion) 1f else 0f) }; LaunchedEffect(Unit) { a.animateTo(1f, tween(650, sira.coerceAtMost(9) * 70, CubicBezierEasing(.2f, .8f, .2f, 1f))) }; graphicsLayer { alpha = a.value; translationY = (1 - a.value) * 22.dp.toPx() } }
@Composable fun Baslik(t: String, modifier: Modifier = Modifier, boy: Int = 46, renk: Color = K.Ink) = Text(t, modifier.semantics { heading() }, color = renk, fontFamily = InterDisplay, fontWeight = FontWeight.SemiBold, fontSize = (boy * if (boy >= 60) .6f else .72f).sp, lineHeight = (boy * .88f).sp, letterSpacing = (-.025).em, maxLines = 2, overflow = TextOverflow.Ellipsis)
@Composable fun Yazi(t: String, boy: Int = 17, renk: Color = K.Ink, kalin: Boolean = false, modifier: Modifier = Modifier, satir: Int = Int.MAX_VALUE, hiza: TextAlign? = null) = Text(t, modifier, color = renk, fontFamily = Inter, fontSize = boy.sp, lineHeight = (boy * 1.38f).sp, fontWeight = if (kalin) FontWeight.SemiBold else FontWeight.Normal, maxLines = satir, overflow = TextOverflow.Ellipsis, textAlign = hiza)
/** Birincil düğme metal, ötekiler koyu. */
@Composable fun Dugme(t: String, modifier: Modifier = Modifier, renk: Color = K.Kehribar, yazi: Color = if (renk == K.Kehribar) K.OnAccent else K.Ink, boy: Int = 56, acik: Boolean = true, tikla: () -> Unit) = Box(modifier.heightIn(min = boy.dp).then(if (acik && renk == K.Kehribar) Modifier.shadow(10.dp, CircleShape) else Modifier).clip(CircleShape).background(if (acik && renk == K.Kehribar) K.Glow else SolidColor(if (acik) renk else K.Surface)).clickable(enabled = acik, role = Role.Button, onClick = tikla).padding(18.dp, 6.dp), contentAlignment = Alignment.Center) { Yazi(t, if (boy >= 54) 17 else 15, if (acik) yazi else K.Muted, true, satir = 2, hiza = TextAlign.Center) }
@Composable fun Yuvarlak(i: ImageVector, ad: String, renk: Color = K.Surface2, tint: Color = if (renk == K.Kehribar) K.OnAccent else K.Ink, tikla: () -> Unit) = Box(Modifier.size(50.dp).clip(CircleShape).background(if (renk == K.Kehribar) K.Glow else SolidColor(renk)).clickable(role = Role.Button, onClickLabel = ad, onClick = tikla), contentAlignment = Alignment.Center) { Icon(i, ad, Modifier.size(24.dp), tint = tint) }
@Composable fun Levha(modifier: Modifier = Modifier, renk: Color = K.Surface, tikla: (() -> Unit)? = null, ic: @Composable ColumnScope.() -> Unit) = Column(modifier.fillMaxWidth().cam(RoundedCornerShape(28.dp), secili = renk == K.Secili).then(if (tikla != null) Modifier.clickable(onClick = tikla) else Modifier).padding(20.dp, 15.dp), content = ic)
/** Satırları tek yüzeyde toplar. */
@Composable fun Liste(modifier: Modifier = Modifier, ic: @Composable ColumnScope.() -> Unit) = Column(modifier.fillMaxWidth().cam(RoundedCornerShape(30.dp)).padding(vertical = 6.dp), content = ic)
/** Yuvarlak zeminde simge. */
@Composable fun Hale(i: ImageVector, renk: Color = K.Accent) = Box(Modifier.size(44.dp).clip(CircleShape).background(K.Surface2), contentAlignment = Alignment.Center) { Icon(i, null, Modifier.size(22.dp), tint = renk) }
@Composable fun Satirlik(i: ImageVector?, ad: String, alt: String, sag: @Composable () -> Unit = { Icon(Icons.Rounded.ChevronRight, null, tint = K.Muted) }, bas: (@Composable () -> Unit)? = null, tikla: Modifier = Modifier) = Row(Modifier.fillMaxWidth().then(tikla).heightIn(min = 66.dp).padding(18.dp, 7.dp), verticalAlignment = Alignment.CenterVertically) { if (bas != null) bas() else if (i != null) Hale(i); Column(Modifier.weight(1f).padding(horizontal = 14.dp)) { Yazi(ad, 17, kalin = true); if (alt.isNotEmpty()) Yazi(alt, 15, K.Muted) }; sag() }

private class Logo(val ust: Long, val alt: Long, val ciz: DrawScope.() -> Unit)
private fun DrawScope.yol(p: String, w: Float = 0f) = drawPath(androidx.compose.ui.graphics.vector.PathParser().parsePathString(p).toPath(), Color.White, style = if (w == 0f) Fill else Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
private val LOGOLAR = mapOf(
    "com.rota.app" to Logo(0xFF5E95F5, 0xFF2146A0) { yol("M8 22C8 14 14 9 21 9", 4f); drawCircle(Color.White, 3f, Offset(22f, 21f)) },
    "com.nusha.okuyucu" to Logo(0xFF7C8593, 0xFF3A414D) { yol("M9 8h10a3 3 0 0 1 3 3v12H12a3 3 0 0 1 -3 -3zM13 13h5", 2.5f) },
    "com.vakit.app" to Logo(0xFF4FBFAF, 0xFF175A61) { yol("M22 18A8 8 0 1 1 13 8a6.5 6.5 0 0 0 9 10z") },
    "com.esik.ana" to Logo(0xFF3C3E42, 0xFF0A0A0B) { yol("M9.5 23V14.500a6 6 0 0 1 12 0V23M6.500 23h18", 2.6f) },
    "com.pence.klavye" to Logo(0xFF3C3E42, 0xFF0A0A0B) { yol("M10.5 8C13 12 13.200 17 9.500 22C10.300 17 10 13 8.500 9.500zM15.500 7C18.500 11.500 18.800 17.500 14.800 24C15.800 18 15.500 13 13.300 8.800zM20.800 8C23.300 12 23.500 17 20 22C20.600 17 20.300 13 18.800 9.500z") },
    "com.kasa.merkez" to Logo(0xFFC6CDD7, 0xFF6C7480) { drawCircle(Color.White, 7.5f, Offset(15.5f, 15.5f), style = Stroke(2.5f)); yol("M15.5 15.5V11", 2.5f) },
    "com.hamza.cevirbak2" to Logo(0xFF2FA193, 0xFF0C3B3A) { yol("M8 11h10a4 4 0 0 1 0 9h-4l-4 3v-3a4 4 0 0 1 -2 -3.5z", 2.5f) },
    "com.perde.oynatici" to Logo(0xFF3A3F47, 0xFF0C0E10) { yol("M12 9.5v12l10 -6z") })
/** Uygulamaların ışık alan simgeleri; tanınmayan uygulamada telefondaki simge. */
@Composable fun Ikon(a: AppDef, boy: Dp = 44.dp, tick: Int = 0) { val l = LOGOLAR[a.pkg]; if (l == null) AppGlyph(a, boy, tick) else Canvas(Modifier.size(boy).shadow(boy / 9, RoundedCornerShape(boy * .29f)).clip(RoundedCornerShape(boy * .29f)).background(Brush.linearGradient(listOf(Color(l.ust), Color(l.alt)))).border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .3f), Color.Transparent)), RoundedCornerShape(boy * .29f))) { val k = size.width * .62f / 31f; val b = size.width * .19f; translate(b, b) { scale(k, k, Offset.Zero) { l.ciz(this) } } } }

/** Metal çerçeveli kadran; [don] açıkken metalin parlaklığı döner. */
@Composable fun MetalKadran(boy: Dp, don: Boolean, modifier: Modifier = Modifier, ic: @Composable () -> Unit) { val a = if (don) dongu(2600) else remember { mutableFloatStateOf(0f) }
    Box(modifier.size(boy).shadow(26.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) { val o = size.width / 2
            rotate(a.value * 360f - 70f) { drawCircle(Brush.sweepGradient(K.Metal)) }
            drawCircle(Color.White.copy(alpha = .35f), o - .5.dp.toPx(), style = Stroke(1.dp.toPx())); val i = o * .85f
            drawCircle(Brush.radialGradient(listOf(Color(0xFF444A54), Color(0xFF1B1E23)), Offset(o * .8f, o * .45f), o * 1.3f), i); drawCircle(Brush.radialGradient(.88f to Color.Transparent, 1f to Color.Black.copy(alpha = .55f), radius = i), i)
            repeat(36) { n -> val b = n % 3 == 0; rotate(n * 10f) { drawLine(Color(0xFFC9D0DA).copy(alpha = if (b) .9f else .35f), Offset(o, o - o * .8f), Offset(o, o - o * if (b) .7f else .74f), 1.4.dp.toPx(), StrokeCap.Round) } } }
        ic() } }
/** İlerleyen parlak halka. */
@Composable fun Halka(oran: Float, boy: Dp, kalin: Dp = 14.dp, modifier: Modifier = Modifier, ic: @Composable ColumnScope.() -> Unit) { val a by animateFloatAsState(oran, if (Store.s.reduceMotion) snap() else tween(800), label = "h")
    Box(modifier.size(boy), contentAlignment = Alignment.Center) { Canvas(Modifier.fillMaxSize()) { val w = kalin.toPx(); val s = Size(size.width - w, size.height - w); drawArc(Color(0x99111317), 0f, 360f, false, Offset(w / 2, w / 2), s, style = Stroke(w)); drawArc(Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFF8FC4EC))), -90f, 360f * a, false, Offset(w / 2, w / 2), s, style = Stroke(w, cap = StrokeCap.Round)) }; Column(horizontalAlignment = Alignment.CenterHorizontally, content = ic) } }

@Composable fun GeriDugmesi(tikla: () -> Unit = { geriGit() }) = Box(Modifier.padding(end = 6.dp).size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = tikla), contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Rounded.ArrowBackIos, "Geri", Modifier.padding(start = 6.dp).size(20.dp), tint = K.Ink) }
fun geriGit() { if (Ui.detail != null) Ui.detail = null else if (Ui.alt != null) Ui.alt = if (Ui.alt in setOf("ayrinti", "sirala", "cop")) "ayar" else null else Ui.tab = 0 }
/** Üst menülü ekranlarda içerik menünün altından başlar. */
val LocalMenu = compositionLocalOf { false }
@Composable fun Sayfa(ad: String, alt: String = "", geri: (() -> Unit)? = null, sag: @Composable RowScope.() -> Unit = {}, ic: @Composable ColumnScope.() -> Unit) { val menu = LocalMenu.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(start = 18.dp, end = 18.dp, top = if (menu) 92.dp else 8.dp, bottom = 26.dp)) {
        if (ad.isNotEmpty()) { Row(Modifier.fillMaxWidth().heightIn(min = 50.dp), verticalAlignment = Alignment.CenterVertically) { if (geri != null) GeriDugmesi(geri) else if (!menu) GeriDugmesi(); Column(Modifier.weight(1f)) { Baslik(ad, boy = if (menu) 40 else 32); if (alt.isNotEmpty()) Yazi(alt, 15, K.Muted) }; sag() }; Spacer(Modifier.height(16.dp)) }
        ic() } }

object Acildi { var bitti by mutableStateOf(false) }
/** Logo parlayarak belirir, altında ad. */
@Composable
fun AcilisEkrani() { val a = remember { Animatable(0f) }; val son = remember { Animatable(1f) }
    LaunchedEffect(Unit) { if (Store.s.reduceMotion) { Acildi.bitti = true; return@LaunchedEffect }; a.animateTo(1f, tween(800, easing = CubicBezierEasing(.2f, .8f, .2f, 1f))); delay(150); son.animateTo(0f, tween(220)); Acildi.bitti = true }
    Column(Modifier.fillMaxSize().graphicsLayer { alpha = son.value }.zemin().clickable(remember { MutableInteractionSource() }, null) { Acildi.bitti = true }, Arrangement.Center, Alignment.CenterHorizontally) {
        Box(Modifier.graphicsLayer { alpha = a.value; scaleX = .86f + .14f * a.value; scaleY = scaleX }) { Ikon(CATALOG[0], 124.dp) }; Spacer(Modifier.height(24.dp)); Baslik("Kasa", Modifier.graphicsLayer { alpha = a.value; translationY = (1 - a.value) * 14.dp.toPx() }, 74) } }

@Composable
private fun UstMenu(modifier: Modifier) = Row(modifier.fillMaxWidth().padding(16.dp, 8.dp).clip(CircleShape).background(Color(0xE60E1013)).padding(4.dp)) { listOf("Uygulamalar", "Güncelle", "Sağlık", "Yedek").forEachIndexed { i, ad -> val s = Ui.tab == i; Box(Modifier.weight(if (i == 0) 1.35f else 1f).height(48.dp).clip(CircleShape).background(if (s) K.Glow else SolidColor(Color.Transparent)).clickable(role = Role.Tab) { Ui.tab = i; Ui.alt = null; Ui.detail = null }.semantics { selected = s }, contentAlignment = Alignment.Center) { val f = androidx.compose.ui.platform.LocalDensity.current.fontScale; Yazi(ad, if (f > 1.05f) (15.8f / f).toInt() else 15, if (s) K.OnAccent else K.Muted, s, satir = 1) } } }

@Composable
fun Kok() {
    val akis = Flows.current; LaunchedEffect(akis) { if (akis != null) { Ui.tab = 1; Ui.alt = null; Ui.detail = null } }
    BackHandler(Ui.detail != null || Ui.alt != null || Ui.tab != 0) { geriGit() }
    val g = LocalContext.current as? android.app.Activity
    if (g != null) SideEffect { androidx.core.view.WindowCompat.getInsetsController(g.window, g.window.decorView).isAppearanceLightStatusBars = false }
    Box(Modifier.fillMaxSize().zemin()) {
        AnimatedContent(Triple(Ui.detail, Ui.alt, Ui.tab), Modifier.fillMaxSize(), transitionSpec = { if (Store.s.reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap()) else (fadeIn(tween(240, 60)) + slideInVertically(tween(300)) { it / 24 }) togetherWith fadeOut(tween(110)) }, label = "k") { (d, alt, t) ->
            val eski: @Composable (@Composable () -> Unit) -> Unit = { ic -> Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) { ic() } }
            CompositionLocalProvider(LocalMenu provides (d == null && alt == null)) {
                when { d != null -> Store.app(d)?.let { a -> eski { AppDetail(a) } } ?: LaunchedEffect(d) { Ui.detail = null }
                    alt == "ayar" -> AyarEkrani(); alt == "ayrinti" -> eski { SettingsScreen() }; alt == "gunluk" -> eski { LogScreen() }; alt == "kasa" -> eski { VaultScreen() }; alt == "saglik" -> eski { HealthScreen() }; alt == "sirala" -> SiralaEkrani(); alt == "cop" -> CopEkrani(); alt == "guvenli" -> GuvenliEkrani(); alt == "tasi" -> TasiEkrani()
                    t == 0 -> CekmeceEkrani(); t == 1 -> GuncelleEkrani(); t == 2 -> SaglikEkrani(); else -> YedekEkrani() } } }
        AnimatedVisibility(Ui.detail == null && Ui.alt == null, enter = fadeIn(tween(200)), exit = fadeOut(tween(110))) { Box(Modifier.background(Brush.verticalGradient(0f to Color(0xF01E2126), .7f to Color(0xC01E2126), 1f to Color.Transparent)).statusBarsPadding().padding(bottom = 14.dp)) { UstMenu(Modifier) } }
        Ui.msg?.let { m -> AlertDialog({ Ui.msg = null }, containerColor = K.Surface, text = { Yazi(m) }, confirmButton = { TextButton({ Ui.msg = null }) { Text("Tamam") } }) }
        if (!Acildi.bitti) AcilisEkrani() }
}

// ============================ Uygulamalar ============================
fun startInstall(ctx: Context, a: AppDef, r: Rel) { Ui.sira = 1; Ui.toplam = 1; Flows.current = Flow(a, r, Installed.version(ctx, a.pkg)) }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CekmeceEkrani() { val ctx = LocalContext.current; val ks = Is; val t = Ui.tick; val d = Store.data; val l = Store.apps(); val dr = remember(t, d.remote, d.settings) { l.associate { it.pkg to Sync.state(ctx, it.pkg) } }; val bek = l.filter { dr[it.pkg] == AppState.UPDATE }
    val sec = remember { mutableStateListOf<String>() }; var ekle by remember { mutableStateOf(false) }; var kaldir by remember { mutableStateOf(false) }
    BackHandler(sec.isNotEmpty()) { sec.clear() }; LaunchedEffect(l.size) { sec.retainAll(l.map { it.pkg }.toSet()) }
    fun degis(p: String) { if (p in sec) sec.remove(p) else sec.add(p) }
    fun denetle() { if (!Jobs.syncing) ks.launch { runCatching { Sync.run(ctx) }.onFailure { Ui.msg = it.message }; Ui.tick++ } }
    Sayfa("") {
        MetalKadran(240.dp, Jobs.syncing || Ui.updatingAll, Modifier.align(Alignment.CenterHorizontally).gir().clip(CircleShape).clickable(onClickLabel = "Şimdi denetle") { denetle() }) { Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (bek.isEmpty()) Icon(Icons.Rounded.Check, null, Modifier.size(72.dp), tint = K.Ink) else Text("${bek.size}", color = K.Ink, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 76.sp, lineHeight = 78.sp, letterSpacing = (-.04).em)
            Yazi(if (Jobs.syncing) "denetleniyor" else if (bek.isEmpty()) "hepsi güncel" else "yeni sürüm", 17, K.Muted) } }
        Spacer(Modifier.height(20.dp)); val gun = sec.filter { dr[it] == AppState.UPDATE }
        if (sec.isEmpty()) { Dugme(if (Ui.updatingAll) "Güncelleniyor" else if (bek.isEmpty()) "Şimdi denetle" else if (bek.size == 1) "${bek[0].name} güncelle" else if (bek.size == 2) "İkisini de kur" else "${bek.size} uygulamayı güncelle", Modifier.fillMaxWidth().gir(1), boy = 54, acik = !Ui.updatingAll && !Jobs.syncing) { if (bek.isEmpty()) denetle() else ks.launch { updateAll(ctx) } }
            val son = d.backups.maxOfOrNull { it.at }; Yazi(listOfNotNull(if (bek.isEmpty()) "Son denetim ${ago(d.lastSync)}" else mb(Sync.pendingBytes(ctx)), son?.let { "son yedek ${ago(it)}" }).joinToString(), 15, K.Muted, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), hiza = TextAlign.Center) }
        else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (gun.isNotEmpty()) Dugme("${gun.size} güncelle", Modifier.fillMaxWidth(), boy = 54, acik = !Ui.updatingAll) { val p = gun.toSet(); sec.clear(); ks.launch { updateAll(ctx, p) } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { Dugme("${sec.size} yedekle", Modifier.weight(1f), K.Koyu, boy = 50) { val p = sec.toList(); sec.clear(); ks.launch { val h = l.filter { it.pkg in p }.mapNotNull { a -> Sync.backupNow(ctx, a)?.let { "${a.name}: $it" } }; Ui.msg = if (h.isEmpty()) "Yedeklendi." else h.joinToString("\n") } }; Dugme("Çıkar", Modifier.weight(1f), K.Koyu, boy = 50) { kaldir = true }; Yuvarlak(Icons.Rounded.Close, "Seçimi bırak") { sec.clear() } } }
        Spacer(Modifier.height(18.dp))
        Column(Modifier.fillMaxWidth().gir(2).cam(RoundedCornerShape(34.dp)).padding(8.dp, 20.dp, 8.dp, 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { l.chunked(3).forEach { s3 -> Row(Modifier.fillMaxWidth()) { s3.forEach { a -> val st = dr[a.pkg] ?: AppState.UNAVAILABLE; val s = a.pkg in sec; val v = Sync.latest(a.pkg)?.version; val yok = st != AppState.UPDATE && st != AppState.CURRENT
            Column(Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).combinedClickable(onLongClick = { degis(a.pkg) }, onLongClickLabel = "Seç") { if (sec.isNotEmpty()) degis(a.pkg) else Ui.detail = a.pkg }.semantics { selected = s }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.padding(horizontal = 6.dp)) { Box(Modifier.padding(top = 5.dp).graphicsLayer { alpha = if (yok) .45f else 1f }) { Ikon(a, 70.dp, t) }
                    if (sec.isNotEmpty()) Box(Modifier.align(Alignment.TopEnd).offset(6.dp).size(26.dp).clip(CircleShape).background(K.Cam1).padding(3.dp).clip(CircleShape).background(if (s) K.Accent else K.Dolap), contentAlignment = Alignment.Center) { if (s) Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = K.OnAccent) }
                    else if (st == AppState.UPDATE) Box(Modifier.align(Alignment.TopEnd).offset(6.dp).size(22.dp).clip(CircleShape).background(K.Cam1).padding(3.dp).clip(CircleShape).background(K.Accent)) }
                Yazi(a.name, 16, kalin = true, modifier = Modifier.padding(top = 8.dp), satir = 1)
                Yazi(Jobs.status[a.pkg] ?: if (Store.remote(a.pkg)?.error != null) "Denetlenemedi" else when (st) { AppState.UPDATE -> "$v hazır"; AppState.CURRENT -> if (a.pkg in EMEKLI) "Rota'ya taşındı" else Installed.version(ctx, a.pkg) ?: ""; AppState.NOT_INSTALLED -> "Yüklü değil"; AppState.BACKUP_ONLY -> "Yedeği var"; else -> "Sürüm yok" }, 14, if (st == AppState.UPDATE) K.Accent else K.Muted, satir = 1, hiza = TextAlign.Center) } }; repeat(3 - s3.size) { Spacer(Modifier.weight(1f)) } } } }
        Spacer(Modifier.height(14.dp)); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Dugme("Uygulama ekle", Modifier.weight(1f), K.Koyu, boy = 50) { ekle = true }; Dugme("Ayarlar", Modifier.weight(1f), K.Koyu, boy = 50) { Ui.alt = "ayar" } } }
    if (ekle) AddDialog { ekle = false }
    if (kaldir) AlertDialog({ kaldir = false }, containerColor = K.Surface, title = { Baslik("Listeden çıkar", boy = 28) }, text = { Yazi(sec.mapNotNull { p -> l.firstOrNull { it.pkg == p }?.name }.joinToString() + ": telefondan silinmez, yalnızca Kasa listesinden çıkar. Ayarlar'daki çöp kutusundan geri gelir.") }, confirmButton = { TextButton({ sec.filter { it != ctx.packageName }.forEach { Store.remove(it) }; sec.clear(); kaldir = false; Ui.tick++ }) { Text("Çıkar") } }, dismissButton = { TextButton({ kaldir = false }) { Text("Vazgeç") } })
}

// ============================ Güncelle ============================
/** Kurulumun yüzdesi: indirme 70, denetim 80, kurulum 92, açılış testi 100. */
fun yuzde(f: Flow): Int { val s = f.steps.map { it.state == StepState.OK || it.state == StepState.SKIP }; return when { f.done && f.error == null -> 100; s[3] -> 92; s[2] -> 80; s[0] -> 72; else -> (f.progress * 70).toInt() } }

@Composable
fun GuncelleEkrani() { val ctx = LocalContext.current; val ks = Is; val f = Flows.current; val t = Ui.tick; val bek = remember(t, Store.data.remote) { Sync.pending(ctx) }; var basla by remember(f) { mutableStateOf(Ui.updatingAll) }
    fun git() { basla = true; f?.let { ks.launch { Sync.install(ctx, it.app, it.rel, it); Ui.tick++ } } }
    LaunchedEffect(f) { if (f != null && !Store.s.bioConfirm && !basla && !f.done) git() }
    Sayfa("") { val orta = Modifier.align(Alignment.CenterHorizontally)
        if (f == null) { Halka(if (bek.isEmpty()) 1f else .04f, 250.dp, modifier = orta) { if (bek.isEmpty()) Icon(Icons.Rounded.Check, null, Modifier.size(84.dp), tint = K.Ink) else { Text("${bek.size}", color = K.Ink, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 76.sp, lineHeight = 78.sp); Yazi("bekliyor", 17, K.Muted) } }
            Baslik(if (bek.isEmpty()) "Her şey güncel" else "${bek.size} güncelleme", orta.padding(top = 18.dp), 38); Yazi(if (bek.isEmpty()) "Son denetim ${ago(Store.data.lastSync)}" else "Toplam ${mb(Sync.pendingBytes(ctx))}", 16, K.Muted, modifier = orta); Spacer(Modifier.height(18.dp))
            if (bek.isNotEmpty()) { Liste { bek.forEach { a -> Satirlik(null, a.name, "${Installed.version(ctx, a.pkg)} yerine ${Sync.latest(a.pkg)?.version}", { Yazi(mb(Sync.latest(a.pkg)?.size ?: 0), 15, K.Muted) }, { Ikon(a, 46.dp, t) }, Modifier.clickable { Ui.detail = a.pkg }) } }; Spacer(Modifier.height(16.dp)) }
            Dugme(if (bek.isNotEmpty()) "Hepsini güncelle" else if (Jobs.syncing) "Denetleniyor" else "Şimdi denetle", Modifier.fillMaxWidth(), acik = !Jobs.syncing && !Ui.updatingAll) { ks.launch { if (bek.isNotEmpty()) updateAll(ctx) else { runCatching { Sync.run(ctx) }.onFailure { Ui.msg = it.message }; Ui.tick++ } } }
            Yazi(if (Store.s.nightInstall) "Gece güncelleme açık: şarjda ve wifi'de kendisi kurar." else "Gece güncellemeyi Ayarlar'dan açabilirsin.", 15, K.Muted, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), hiza = TextAlign.Center) }
        else { val p = yuzde(f); val d = dongu(1600, true)
            Halka(p / 100f, 250.dp, modifier = orta.semantics(true) { contentDescription = "Yüzde $p tamamlandı" }) { Box(Modifier.graphicsLayer { alpha = if (basla && !f.done) 1 - .25f * d.value else 1f }) { Ikon(f.app, 92.dp, t) }; Text("%$p", Modifier.padding(top = 10.dp), color = K.Ink, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-.03).em) }
            Baslik(if (f.rolledBack) "Eskisine dönüldü" else if (f.done && f.error == null) "${f.app.name} hazır" else if (f.done) "${f.app.name} kurulamadı" else "${f.app.name} ${f.rel.version}", orta.padding(top = 18.dp), 38); Yazi(if (Ui.toplam > 1) "${Ui.sira} / ${Ui.toplam} uygulama" else f.from?.let { "$it yerine ${f.rel.version}" } ?: "Yeni kurulum, ${mb(f.rel.size)}", 16, K.Muted, modifier = orta); Spacer(Modifier.height(18.dp))
            Liste { listOf(Triple(listOf(0, 1), "İndirildi" to "İndiriliyor", "dosya sağlam"), Triple(listOf(2), "İmza doğrulandı" to "İmza denetimi", "aynı anahtar"), Triple(listOf(3), "Kuruldu" to "Kurulum", "veriler kalır"), Triple(listOf(4), "Açılış testi" to "Açılış testi", "açılmazsa geri döner")).forEach { (ix, ad, alt) -> val s = ix.map { f.steps[it] }; val hata = s.firstOrNull { it.state == StepState.FAIL }; val ok = s.all { it.state == StepState.OK }; val gec = s.all { it.state == StepState.SKIP }; val sur = !ok && hata == null && s.any { it.state == StepState.RUN || it.state == StepState.OK }
                Column(Modifier.fillMaxWidth().padding(22.dp, 11.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(28.dp).clip(CircleShape).then(if (ok) Modifier.background(K.Glow) else Modifier.border(3.dp, if (hata != null) K.Red else if (sur) K.Accent else K.Dolap, CircleShape)), contentAlignment = Alignment.Center) { if (ok) Icon(Icons.Rounded.Check, null, Modifier.size(18.dp), tint = K.OnAccent) else if (hata != null) Icon(Icons.Rounded.Close, null, Modifier.size(16.dp), tint = K.Red) }
                    Yazi(if (ok) ad.first else ad.second, 18, if (ok || sur || hata != null) K.Ink else K.Muted, sur || hata != null, Modifier.weight(1f).padding(horizontal = 14.dp)); if (hata == null && !gec) Yazi(if (sur && 0 in ix) "%${(f.progress * 100).toInt()}" else alt, 15, K.Muted) }
                    if (hata != null || gec) Yazi(hata?.detail ?: s[0].detail, 15, if (hata != null) K.Red else K.Muted, modifier = Modifier.padding(start = 42.dp)) } } }
            f.log.lastOrNull()?.let { Yazi(it, 15, K.Muted, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), hiza = TextAlign.Center) }; Spacer(Modifier.height(16.dp))
            when { !basla && !f.done -> { Dugme(if (Store.s.bioConfirm && Auth.available(ctx)) "Parmak izinle onayla" else "Kur", Modifier.fillMaxWidth()) { confirmThen("${f.app.name} ${f.rel.version} kur") { git() } }; Spacer(Modifier.height(10.dp)); Dugme("Vazgeç", Modifier.fillMaxWidth(), K.Koyu, K.Ink, 54) { Flows.current = null } }
                f.done && f.error != null && f.rollback != null && !f.rolledBack -> Dugme("${f.rollback} sürümüne dön", Modifier.fillMaxWidth()) { confirmThen("${f.app.name} ${f.rollback} sürümüne dön") { ks.launch { Rollback.restore(ctx, f.app, f.rollback!!, f)?.let { Ui.msg = it }; Ui.tick++ } } }
                f.done && !Ui.updatingAll -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { val ac = f.error == null && f.app.pkg != ctx.packageName; Dugme("Bitti", Modifier.weight(1f), if (ac) K.Koyu else K.Kehribar) { Flows.current = null; Ui.tab = 0; Ui.tick++ }; if (ac) Dugme("Aç", Modifier.weight(1f)) { ctx.packageManager.getLaunchIntentForPackage(f.app.pkg)?.let { ctx.startActivity(it) } } } } }
    }
}

// ============================ Sağlık ============================
@Composable
fun SaglikEkrani() { val ctx = LocalContext.current; val t = Ui.tick; var h by remember { mutableStateOf<KopruHealth.H?>(null) }; LaunchedEffect(t) { h = KopruHealth.check() }; val d = Store.data; val puan = remember(t, d) { runCatching { Eco.score(ctx) }.getOrNull() }; val izin = puan?.perms ?: emptyList()
    val yuk = Store.apps().filter { it.pkg != ctx.packageName && it.pkg !in EMEKLI && Installed.version(ctx, it.pkg) != null }.take(6); val anah = mapOf("com.rota.app" to "rota", "com.nusha.okuyucu" to "nusha", "com.perde.oynatici" to "kadraj"); val an = now()
    fun durum(a: AppDef): Pair<Int, String> { val c = d.crashes.count { it.pkg == a.pkg && an - it.at < 7 * 86_400_000L }; if (c > 0) return 2 to "Bu hafta $c kez çöktü"; izin.firstOrNull { it.pkg == a.pkg }?.let { return 1 to it.title }; val k = anah[a.pkg] ?: return 0 to "Sorunsuz"; val x = h ?: return 0 to "Denetleniyor"; if (!x.ok) return 1 to "Köprü'ye ulaşılamıyor"; val e = x.apps.firstOrNull { it.first == k } ?: return 1 to "Henüz eşitlenmedi"; return if (e.third) 2 to "Son eşitleme hata verdi" else if (an - e.second > 2 * 86_400_000L) 1 to "Son eşitleme ${ago(e.second)}" else 0 to "${ago(e.second).replaceFirstChar { it.uppercase() }} eşitlendi" }
    val l = yuk.map { it to durum(it) }; val s = l.count { it.second.first > 0 }; val c = d.crashes.count { an - it.at < 7 * 86_400_000L }; val sayi = puan?.value ?: 0
    Sayfa("") {
        Halka(sayi / 100f, 224.dp, 16.dp, Modifier.align(Alignment.CenterHorizontally).clip(CircleShape).clickable(onClickLabel = "Yeniden denetle") { Ui.tick++ }) { Text("$sayi", color = K.Ink, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 66.sp, lineHeight = 68.sp, letterSpacing = (-.05).em); Yazi(if (h == null) "denetleniyor" else if (s == 0) "her şey yolunda" else "$s uygulamaya bak", 16, K.Muted) }
        Spacer(Modifier.height(18.dp)); Liste { l.sortedByDescending { it.second.first }.forEach { (a, du) -> Satirlik(null, a.name, du.second, { if (du.first > 0) Yazi("Düzelt", 16, K.Accent, true, Modifier.padding(end = 10.dp)); Box(Modifier.size(12.dp).clip(CircleShape).background(if (du.first == 0) K.Yesil else if (du.first == 1) K.Accent else K.Red)) }, { Ikon(a, 46.dp, t) }, if (du.first > 0) Modifier.clickable { val iz = izin.firstOrNull { it.pkg == a.pkg }; if (d.crashes.any { it.pkg == a.pkg && an - it.at < 7 * 86_400_000L }) Ui.alt = "saglik" else runCatching { ctx.startActivity(iz?.fix ?: ctx.packageManager.getLaunchIntentForPackage(a.pkg)!!) } } else Modifier.clickable { Ui.detail = a.pkg }) }; if (l.isEmpty()) Yazi("Yüklü uygulama yok", 17, K.Muted, modifier = Modifier.padding(20.dp, 10.dp)) }
        Spacer(Modifier.height(12.dp)); Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { listOf("$c" to "çökme, bu hafta", (if (h == null) "…" else if (h?.ok == true) "Açık" else "Kopuk") to "Köprü bağlantısı").forEach { (a, b) -> Column(Modifier.weight(1f).cam(RoundedCornerShape(28.dp)).clickable { Ui.alt = "saglik" }.padding(20.dp, 14.dp)) { Baslik(a, boy = 38); Yazi(b, 15, K.Muted) } } }
        Spacer(Modifier.height(12.dp)); Liste { Satirlik(Icons.Rounded.MonitorHeart, "Sağlık ayrıntısı", "Çökme, izin, derleme ve depolama", tikla = Modifier.clickable { Ui.alt = "saglik" }); Satirlik(Icons.Rounded.History, "Kayıtlar", d.log.firstOrNull()?.text ?: "Kayıt yok", tikla = Modifier.clickable { Ui.alt = "gunluk" }) } }
}

// ============================ Yedek ============================
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun YedekEkrani() { val ctx = LocalContext.current; val ks = Is; val d = Store.data; val hazir = Vault.ready(); val gr = d.backups.sortedByDescending { it.at }.groupBy { java.time.Instant.ofEpochMilli(it.at).atZone(java.time.ZoneId.systemDefault()).toLocalDate() }; val sec = remember { mutableStateListOf<String>() }; var geri by remember { mutableStateOf<List<DataBackup>?>(null) }; var is_ by remember { mutableStateOf("") }; var sil by remember { mutableStateOf(false) }
    BackHandler(sec.isNotEmpty()) { sec.clear() }
    fun gunAdi(g: java.time.LocalDate, at: Long): String { val f = java.time.temporal.ChronoUnit.DAYS.between(g, java.time.LocalDate.now()); return (if (f == 0L) "Bugün" else if (f == 1L) "Dün" else dayMonth(at)) + " " + hm(at).replace(':', '.') }
    Sayfa(if (sec.isEmpty()) "" else "${sec.size} seçili", sag = { if (sec.isNotEmpty()) { Yuvarlak(Icons.Rounded.DoneAll, "Tümünü seç") { sec.clear(); sec.addAll(gr.keys.map { "$it" }) }; Spacer(Modifier.width(8.dp)); Yuvarlak(Icons.Rounded.Delete, "Sil", K.Kehribar) { sil = true } } }) {
        val son = gr.entries.firstOrNull(); val sekil = RoundedCornerShape(32.dp)
        Column(Modifier.fillMaxWidth().gir().shadow(16.dp, sekil).clip(sekil).background(Brush.linearGradient(listOf(Color(0xFFF0F3F7), Color(0xFFAEB7C3)))).padding(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Baslik(if (!hazir) (if (d.vaultSalt.isBlank()) "Yedek kapalı" else "Kasa kilitli") else son?.let { gunAdi(it.key, it.value[0].at) } ?: "Henüz yedek yok", boy = 40, renk = K.OnAccent); Yazi(if (!hazir) "Notların parolanla şifrelenip saklanır" else son?.let { (_, b) -> "${b.map { it.pkg }.distinct().size} uygulama, ${mb(b.sumOf { it.size })}, şifreli" } ?: "Notların ve kayıtların şifreli saklanır", 16, Color(0xFF3A414B)) }; Icon(if (hazir) Icons.Rounded.LockOpen else Icons.Rounded.Lock, null, Modifier.size(34.dp), tint = K.OnAccent) }
            Spacer(Modifier.height(18.dp)); val koyu = Color(0xFF1B1F25)
            Dugme(if (!hazir) (if (d.vaultSalt.isBlank()) "Parola belirle" else "Kilidi aç") else is_.ifEmpty { "Şimdi yedekle" }, Modifier.fillMaxWidth(), koyu, Color.White, 52, is_.isEmpty()) { if (!hazir) Ui.alt = "kasa" else { is_ = "Yedekleniyor"; ks.launch { val h = Store.apps().filter { Installed.hasBridge(ctx, it.pkg) }.mapNotNull { a -> Vault.backupApp(ctx, a)?.let { "${a.name}: $it" } }; is_ = ""; Ui.msg = if (h.isEmpty()) "Bütün veriler şifreli olarak yedeklendi." else h.joinToString("\n") } } } }
        Spacer(Modifier.height(12.dp)); Liste(Modifier.gir(1)) {
            Satirlik(Icons.Rounded.Lock, "Güvenli bölme", if (Guvenli.kurulu) "Kimlik ve belgelerin kilitli" else "Kimlik, belge ve sertifikalarını kilitle", tikla = Modifier.clickable { Ui.alt = "guvenli" })
            Satirlik(Icons.Rounded.PhoneAndroid, "Yeni telefona geç", Move.step ?: "Uygulamalar ve veriler tek kodla", tikla = Modifier.clickable { Ui.alt = "tasi" })
            Satirlik(Icons.Rounded.CalendarMonth, "Yedek takvimi", "${d.remote.sumOf { it.vault.size }} uygulama sürümü, ${mb(d.vaultBytes)}", tikla = Modifier.clickable { Ui.alt = "kasa" }) }
        if (gr.isNotEmpty()) { Yazi("Önceki yedekler", 18, kalin = true, modifier = Modifier.padding(6.dp, 16.dp, 6.dp, 10.dp)); Liste(Modifier.gir(2)) { gr.entries.take(14).forEach { (g, b) -> val s = "$g" in sec
            Row(Modifier.fillMaxWidth().background(if (s) K.Secili else Color.Transparent).combinedClickable(onLongClick = { if (s) sec.remove("$g") else sec.add("$g") }, onLongClickLabel = "Seç") { if (sec.isNotEmpty()) { if (s) sec.remove("$g") else sec.add("$g") } }.semantics { selected = s }.heightIn(min = 66.dp).padding(start = 18.dp, end = 8.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) { Hale(if (s) Icons.Rounded.Check else Icons.Rounded.History); Column(Modifier.weight(1f).padding(horizontal = 14.dp)) { Yazi(gunAdi(g, b[0].at), 17, kalin = true); Yazi("${b.map { it.pkg }.distinct().size} uygulama, ${mb(b.sumOf { it.size })}", 15, K.Muted) }
                if (sec.isEmpty()) TextButton({ geri = b.distinctBy { it.pkg } }) { Yazi("Geri yükle", 16, K.Accent, true) } } } } } }
    geri?.let { b -> AlertDialog({ geri = null }, containerColor = K.Surface, title = { Baslik("Geri yüklensin mi?", boy = 28) }, text = { Yazi("${b.mapNotNull { Store.app(it.pkg)?.name }.joinToString()} verileri ${dayMonth(b[0].at)} gününe döner. Sonradan eklediklerin silinir.") }, confirmButton = { TextButton({ geri = null; confirmThen("Verileri geri yükle") { ks.launch { val h = b.mapNotNull { x -> Store.app(x.pkg)?.let { a -> Vault.restoreApp(ctx, a, x)?.let { "${a.name}: $it" } } }; Ui.msg = if (h.isEmpty()) "Veriler geri yüklendi." else h.joinToString("\n") } } }) { Text("Geri yükle") } }, dismissButton = { TextButton({ geri = null }) { Text("Vazgeç") } }) }
    if (sil) AlertDialog({ sil = false }, containerColor = K.Surface, title = { Baslik("Yedekler silinsin mi?", boy = 28) }, text = { Yazi("${sec.size} günün yedeği buluttan tümüyle silinir, geri gelmez.") }, confirmButton = { TextButton({ sil = false; val x = gr.filterKeys { "$it" in sec }.values.flatten(); sec.clear(); confirmThen("Yedekleri sil") { ks.launch { val h = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { x.mapNotNull { b -> runCatching { GitHub.deleteAsset(Sync.owner(), Store.s.repo, b.assetId) }.exceptionOrNull()?.message }.also { runCatching { Vault.refreshList() } } }; if (h.isNotEmpty()) Ui.msg = h.first() } } }) { Text("Sil", color = K.Red) } }, dismissButton = { TextButton({ sil = false }) { Text("Vazgeç") } })
}

// ============================ Ayarlar ============================
@Composable private fun Salter(acik: Boolean) { val x by animateDpAsState(if (acik) 22.dp else 0.dp, if (Store.s.reduceMotion) snap() else tween(200), label = "a"); Box(Modifier.size(54.dp, 32.dp).clip(CircleShape).background(if (acik) K.Glow else SolidColor(Color(0xFF4A5160))).padding(3.dp)) { Box(Modifier.offset(x = x).size(26.dp).clip(CircleShape).background(if (acik) K.OnAccent else Color.White)) } }
@Composable private fun Anahtar(i: ImageVector, ad: String, alt: String, acik: Boolean, degis: (Boolean) -> Unit) = Satirlik(i, ad, alt, { Salter(acik) }, tikla = Modifier.toggleable(acik, role = Role.Switch, onValueChange = degis))
@Composable
fun AyarEkrani() { val s = Store.s; val ctx = LocalContext.current; fun ver(f: (Settings) -> Settings) { Store.settings(f); Sync.schedule(ctx) }
    Sayfa("Ayarlar") {
        Liste(Modifier.gir()) { Anahtar(Icons.Rounded.Bedtime, "Gece güncelle", "Şarjda ve Wi-Fi'de", s.nightInstall) { v -> ver { it.copy(nightInstall = v) } }; Anahtar(Icons.Rounded.History, "Sorun olursa geri dön", "Eski sürüm saklanır", s.autoRollback) { v -> ver { it.copy(autoRollback = v, healthTest = v || it.healthTest) } }; Anahtar(Icons.Rounded.Fingerprint, "Kurulum onayı", "Parmak izi", s.bioConfirm) { v -> if (v) ver { it.copy(bioConfirm = true) } else confirmThen("Kurulum onayını kapat") { ver { it.copy(bioConfirm = false) } } }
            Anahtar(Icons.Rounded.PhoneAndroid, "Mobil veriyle güncelle", "", !s.wifiOnly) { v -> ver { it.copy(wifiOnly = !v) } }; Anahtar(Icons.Rounded.Notifications, "Güncelleme bildirimi", "", s.notifyUpdates) { v -> ver { it.copy(notifyUpdates = v) } }; Anahtar(Icons.Rounded.Animation, "Hareketli arayüz", "", !s.reduceMotion) { v -> ver { it.copy(reduceMotion = !v) } } }
        Spacer(Modifier.height(12.dp)); val c = Store.data.hidden.size
        Liste(Modifier.gir(1)) { Satirlik(Icons.Rounded.GridView, "Uygulama sırası", "Sürükleyerek değiştir", tikla = Modifier.clickable { Ui.alt = "sirala" }); Satirlik(Icons.Rounded.Link, "GitHub ve ayrıntılar", if (Token.has) "Bağlı" else "Bağlı değil", tikla = Modifier.clickable { Ui.alt = "ayrinti" }); Satirlik(Icons.AutoMirrored.Rounded.Notes, "Kayıtlar", "", tikla = Modifier.clickable { Ui.alt = "gunluk" }); Satirlik(Icons.Rounded.Delete, "Çöp kutusu", if (c == 0) "Boş" else "$c uygulama", tikla = Modifier.clickable { Ui.alt = "cop" }) }
        Yazi("Kasa ${Installed.version(ctx, ctx.packageName) ?: ""}", 15, K.Muted, modifier = Modifier.fillMaxWidth().padding(top = 16.dp), hiza = TextAlign.Center) } }
@Composable fun SiralaEkrani() = Sayfa("Sıra", "Sağdaki tutamaçtan sürükle") { ReorderList(Store.apps()) }
@Composable
fun CopEkrani() { val sec = remember { mutableStateListOf<String>() }; val l = Store.data.hidden.mapNotNull { p -> CATALOG.firstOrNull { it.pkg == p } }; Sayfa(if (sec.isEmpty()) "Çöp kutusu" else "${sec.size} seçili", if (l.isEmpty()) "Boş" else "Dokunup seç, listeye geri al") { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { l.forEach { a -> val s = a.pkg in sec; Levha(renk = if (s) K.Secili else K.Surface, tikla = { if (s) sec.remove(a.pkg) else sec.add(a.pkg) }) { Yazi(a.name, 19, K.Ink, true); Yazi(a.desc, 15, K.Ink) } }; if (sec.isNotEmpty()) Dugme("Geri al", Modifier.fillMaxWidth()) { Store.update { d -> d.copy(hidden = d.hidden - sec.toSet()) }; sec.clear(); Ui.tick++ } } } }
