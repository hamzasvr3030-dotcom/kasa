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
@Composable fun Baslik(t: String, modifier: Modifier = Modifier, boy: Int = 46, renk: Color = K.Ink) = Text(t, modifier.semantics { heading() }, color = renk, fontFamily = InterDisplay, fontWeight = FontWeight.SemiBold, fontSize = (boy * if (boy >= 60) .62f else .68f).sp, lineHeight = (boy * .88f).sp, letterSpacing = (-.02).em, maxLines = 2, overflow = TextOverflow.Ellipsis)
@Composable fun Yazi(t: String, boy: Int = 17, renk: Color = K.Ink, kalin: Boolean = false, modifier: Modifier = Modifier, satir: Int = Int.MAX_VALUE, hiza: TextAlign? = null) = Text(t, modifier, color = renk, fontFamily = Inter, fontSize = (boy * .96f).sp, lineHeight = (boy * 1.32f).sp, fontWeight = if (kalin) FontWeight.SemiBold else FontWeight.Normal, maxLines = satir, overflow = TextOverflow.Ellipsis, textAlign = hiza)
@Composable fun Dugme(t: String, modifier: Modifier = Modifier, renk: Color = K.Kehribar, yazi: Color = if (renk == K.Kehribar) K.OnAccent else K.Ink, boy: Int = 56, acik: Boolean = true, tikla: () -> Unit) = Box(modifier.heightIn(min = boy.dp).clip(RoundedCornerShape((boy / 3).coerceAtMost(20).dp)).background(if (acik) renk else K.Surface).clickable(enabled = acik, role = Role.Button, onClick = tikla).padding(16.dp, 6.dp), contentAlignment = Alignment.Center) { Yazi(t, if (boy >= 54) 17 else 15, if (acik) yazi else K.Muted, true, satir = 2, hiza = TextAlign.Center) }
@Composable fun Yuvarlak(i: ImageVector, ad: String, renk: Color = K.Surface, tint: Color = if (renk == K.Kehribar) K.OnAccent else K.Ink, tikla: () -> Unit) = Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(renk).clickable(role = Role.Button, onClickLabel = ad, onClick = tikla), contentAlignment = Alignment.Center) { Icon(i, ad, Modifier.size(24.dp), tint = tint) }
@Composable fun Levha(modifier: Modifier = Modifier, renk: Color = K.Surface, tikla: (() -> Unit)? = null, ic: @Composable ColumnScope.() -> Unit) = Column(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(renk).then(if (tikla != null) Modifier.clickable(onClick = tikla) else Modifier).padding(18.dp, 12.dp), content = ic)
/** Ekranın koyu paneli: tek büyük bilgi, altında açıklaması ve gerekirse düğmesi. */
@Composable fun BuyukBilgi(sayi: String, alt: String, modifier: Modifier = Modifier, ic: @Composable ColumnScope.() -> Unit = {}) = Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(K.Panel).padding(20.dp, 18.dp)) {
    Text(sayi, color = K.OnAccent, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 40.sp, lineHeight = 46.sp, letterSpacing = (-.03).em)
    Yazi(alt, 17, K.PanelSoluk, modifier = Modifier.padding(top = 4.dp)); ic() }
/** Satırları tek karoda toplar. */
@Composable fun Liste(modifier: Modifier = Modifier, ic: @Composable ColumnScope.() -> Unit) = Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(K.Surface).padding(vertical = 6.dp), content = ic)
/** Adı ve altında durumu olan karo. */
@Composable fun RowScope.Karo(ad: String, alt: String, tikla: () -> Unit) = Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(22.dp)).background(K.Surface).clickable(role = Role.Button, onClick = tikla).padding(18.dp, 14.dp), verticalArrangement = Arrangement.SpaceBetween) { Yazi(ad, 16, K.Muted); Yazi(alt, 19, kalin = true, modifier = Modifier.padding(top = 12.dp), satir = 2) }
@Composable fun Sayfa(ad: String, alt: String = "", sag: @Composable RowScope.() -> Unit = {}, ic: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize().background(K.Bg).verticalScroll(rememberScrollState()).statusBarsPadding().padding(16.dp, 10.dp, 16.dp, 20.dp)) { Row(Modifier.fillMaxWidth().heightIn(min = 50.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Baslik(ad, boy = 40); if (alt.isNotEmpty()) Yazi(alt, 16, K.Muted) }; sag() }; Spacer(Modifier.height(16.dp)); ic() }

object Acildi { var bitti by mutableStateOf(false) }
/** Ad belirir, altından ince bir çizgi açılır. */
@Composable
fun AcilisEkrani() { val a = remember { Animatable(0f) }; val son = remember { Animatable(1f) }
    LaunchedEffect(Unit) { if (Store.s.reduceMotion) { Acildi.bitti = true; return@LaunchedEffect }; a.animateTo(1f, tween(900, easing = CubicBezierEasing(.2f, .8f, .2f, 1f))); delay(150); son.animateTo(0f, tween(220)); Acildi.bitti = true }
    Column(Modifier.fillMaxSize().graphicsLayer { alpha = son.value }.background(K.Bg).clickable(remember { MutableInteractionSource() }, null) { Acildi.bitti = true }, Arrangement.Center, Alignment.CenterHorizontally) {
        Baslik("Kasa", Modifier.graphicsLayer { alpha = a.value }, 80); Spacer(Modifier.height(18.dp)); Canvas(Modifier.size(120.dp, 2.dp)) { drawRect(K.Accent, size = Size(size.width * a.value, size.height)) } } }

@Composable
fun Kok() {
    val akis = Flows.current; LaunchedEffect(akis) { if (akis != null) { Ui.tab = 1; Ui.alt = null; Ui.detail = null } }
    BackHandler(Ui.detail != null || Ui.alt != null || Ui.tab != 0) { if (Ui.detail != null) Ui.detail = null else if (Ui.alt != null) Ui.alt = if (Ui.alt == "ayrinti" || Ui.alt == "sirala" || Ui.alt == "cop") "ayar" else null else Ui.tab = 0 }
    val g = LocalContext.current as? android.app.Activity
    if (g != null) SideEffect { androidx.core.view.WindowCompat.getInsetsController(g.window, g.window.decorView).isAppearanceLightStatusBars = true }
    Box(Modifier.fillMaxSize().background(K.Bg)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { AnimatedContent(Triple(Ui.detail, Ui.alt, Ui.tab), transitionSpec = { if (Store.s.reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap()) else (fadeIn(tween(240)) + slideInVertically(tween(300)) { it / 18 }) togetherWith fadeOut(tween(150)) }, label = "k") { (d, alt, t) ->
                val eski: @Composable (@Composable () -> Unit) -> Unit = { ic -> Box(Modifier.fillMaxSize().background(K.Bg).statusBarsPadding()) { ic() } }
                when { d != null -> Store.app(d)?.let { a -> eski { AppDetail(a) } } ?: LaunchedEffect(d) { Ui.detail = null }
                    alt == "ayar" -> AyarEkrani(); alt == "ayrinti" -> eski { SettingsScreen() }; alt == "gunluk" -> eski { LogScreen() }; alt == "kasa" -> eski { VaultScreen() }; alt == "saglik" -> eski { HealthScreen() }; alt == "sirala" -> SiralaEkrani(); alt == "cop" -> CopEkrani(); alt == "guvenli" -> GuvenliEkrani(); alt == "tasi" -> TasiEkrani()
                    t == 0 -> CekmeceEkrani(); t == 1 -> GuncelleEkrani(); t == 2 -> SaglikEkrani(); else -> YedekEkrani() } } }
            Row(Modifier.fillMaxWidth().background(K.Bg).navigationBarsPadding().padding(16.dp, 8.dp, 16.dp, 12.dp).clip(RoundedCornerShape(24.dp)).background(K.Panel).padding(6.dp)) { listOf("Uygulamalar", "Güncelle", "Sağlık", "Yedek").forEachIndexed { i, ad -> val s = Ui.tab == i; Box(Modifier.weight(if (i == 0) 1.4f else 1f).height(52.dp).clip(RoundedCornerShape(18.dp)).background(if (s) K.Surface else Color.Transparent).clickable(role = Role.Tab) { Ui.tab = i; Ui.alt = null; Ui.detail = null }.semantics { selected = s }, contentAlignment = Alignment.Center) { val f = androidx.compose.ui.platform.LocalDensity.current.fontScale; Yazi(ad, if (f > 1.1f) (17.6f / f).toInt() else 16, if (s) K.Ink else K.PanelSoluk, s, satir = 1) } } } }
        Ui.msg?.let { m -> AlertDialog({ Ui.msg = null }, containerColor = K.Surface, text = { Yazi(m) }, confirmButton = { TextButton({ Ui.msg = null }) { Text("Tamam") } }) }
        if (!Acildi.bitti) AcilisEkrani() }
}

// ============================ Çekmeceler ============================
fun startInstall(ctx: Context, a: AppDef, r: Rel) { Ui.sira = 1; Ui.toplam = 1; Flows.current = Flow(a, r, Installed.version(ctx, a.pkg)) }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CekmeceEkrani() { val ctx = LocalContext.current; val ks = Is; val t = Ui.tick; val d = Store.data; val l = Store.apps(); val dr = remember(t, d.remote, d.settings) { l.associate { it.pkg to Sync.state(ctx, it.pkg) } }; val bek = l.filter { dr[it.pkg] == AppState.UPDATE }
    val sec = remember { mutableStateListOf<String>() }; var dokundu by remember { mutableStateOf(false) }; var ekle by remember { mutableStateOf(false) }; var kaldir by remember { mutableStateOf(false) }; var yonet by remember { mutableStateOf(false) }
    LaunchedEffect(sec.isEmpty()) { if (sec.isEmpty()) yonet = false }
    BackHandler(yonet) { sec.clear(); dokundu = false; yonet = false }
    LaunchedEffect(bek.map { it.pkg }) { if (!dokundu) { sec.clear(); sec.addAll(bek.map { it.pkg }) } else sec.retainAll(l.map { it.pkg }.toSet()) }
    fun degis(p: String) { dokundu = true; if (p in sec) sec.remove(p) else sec.add(p) }
    Sayfa("Kasa", sag = { if (Jobs.syncing) CircularProgressIndicator(Modifier.size(48.dp).padding(12.dp), K.Muted, 2.dp) else Yuvarlak(Icons.Rounded.Refresh, "Şimdi denetle") { ks.launch { runCatching { Sync.run(ctx) }.onFailure { Ui.msg = it.message }; Ui.tick++ } }; Spacer(Modifier.width(8.dp)); Yuvarlak(Icons.Rounded.Tune, "Ayarlar") { Ui.alt = "ayar" } }) {
        val gun = sec.filter { dr[it] == AppState.UPDATE }; val diger = yonet && sec.isNotEmpty()
        BuyukBilgi(if (bek.isEmpty()) "Hepsi güncel" else "${bek.size} güncelleme", (if (Jobs.syncing) "Denetleniyor" else "Son denetim ${ago(d.lastSync)}") + if (bek.isEmpty()) "" else ", ${mb(Sync.pendingBytes(ctx))}", Modifier.gir()) {
            if (!diger) { Spacer(Modifier.height(16.dp)); val ac = !Ui.updatingAll && !Jobs.syncing && (gun.isNotEmpty() || bek.isEmpty()); Dugme(if (Ui.updatingAll) "Güncelleniyor" else if (gun.isNotEmpty()) "${gun.size} uygulamayı güncelle" else if (bek.isEmpty()) "Şimdi denetle" else "Uygulama seç", Modifier.fillMaxWidth(), if (ac) K.OnAccent else Color(0xFF444C51), if (ac) K.Panel else K.PanelSoluk, 54) { if (ac) ks.launch { if (gun.isNotEmpty()) updateAll(ctx, gun.toSet()) else { runCatching { Sync.run(ctx) }.onFailure { Ui.msg = it.message }; Ui.tick++ } } } } }
        Spacer(Modifier.height(10.dp))
        Liste { l.forEachIndexed { i, a -> val st = dr[a.pkg] ?: AppState.UNAVAILABLE; val s = a.pkg in sec; val v = Sync.latest(a.pkg)?.version
            Row(Modifier.fillMaxWidth().gir(i).heightIn(min = 62.dp).combinedClickable(onLongClick = { if (sec.none { p -> dr[p] != AppState.UPDATE }) sec.clear(); if (a.pkg !in sec) sec.add(a.pkg); yonet = true; dokundu = true }, onLongClickLabel = "Seç") { if (st == AppState.UPDATE || yonet) degis(a.pkg) else Ui.detail = a.pkg }.semantics { selected = s }.padding(18.dp, 6.dp, 8.dp, 6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (st == AppState.UPDATE || yonet) Icon(if (s) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, Modifier.padding(end = 14.dp).size(24.dp), tint = if (s) K.Accent else K.Dolap)
                Column(Modifier.weight(1f).padding(end = 12.dp)) { Yazi(a.name, 18, if (st == AppState.UPDATE) K.Accent else K.Ink, st == AppState.UPDATE, satir = 1); Yazi(Jobs.status[a.pkg] ?: Store.remote(a.pkg)?.error?.let { "Denetlenemedi: $it" } ?: when (st) { AppState.UPDATE -> "Yeni sürüm hazır, $v"; AppState.CURRENT -> if (a.pkg in EMEKLI) "Rota'ya taşındı, silebilirsin" else "Güncel, ${Installed.version(ctx, a.pkg)}"; AppState.NOT_INSTALLED -> "Yüklü değil, ${a.desc}"; AppState.BACKUP_ONLY -> "Yalnızca yedeği var"; else -> "Henüz sürüm yok" }, 15, K.Muted, satir = 2) }
                if (st == AppState.NOT_INSTALLED) Dugme("Yükle", renk = K.Surface2, boy = 44) { Sync.latest(a.pkg)?.let { startInstall(ctx, a, it) } } else Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClickLabel = "Ayrıntılar") { Ui.detail = a.pkg }.semantics { contentDescription = "${a.name} ayrıntıları" }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.ChevronRight, null, tint = K.Muted) } } } }
        Spacer(Modifier.height(10.dp))
        if (diger) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Dugme("${sec.size} yedekle", Modifier.weight(1f)) { val p = sec.toList(); sec.clear(); dokundu = false; ks.launch { val h = l.filter { it.pkg in p }.mapNotNull { a -> Sync.backupNow(ctx, a)?.let { "${a.name}: $it" } }; Ui.msg = if (h.isEmpty()) "Yedeklendi." else h.joinToString("\n") } }; Dugme("Çıkar", Modifier.weight(1f), K.Koyu, K.Ink) { kaldir = true }; Yuvarlak(Icons.Rounded.Close, "Seçimi bırak") { sec.clear(); dokundu = false } }
        else { val son = d.backups.maxOfOrNull { it.at }; Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) { Karo("Güvenli bölme", if (Guvenli.kurulu) "Kilitli" else "Kurulmadı") { Ui.alt = "guvenli" }; Karo("Son yedek", son?.let { ago(it).replaceFirstChar { c -> c.uppercase() } } ?: "Henüz yok") { Ui.tab = 3 } } }
        TextButton({ ekle = true }, Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp)) { Yazi("Uygulama ekle", 16, K.Ink, true) } }
    if (ekle) AddDialog { ekle = false }
    if (kaldir) AlertDialog({ kaldir = false }, containerColor = K.Surface, title = { Baslik("Listeden çıkar", boy = 28) }, text = { Yazi(sec.mapNotNull { p -> l.firstOrNull { it.pkg == p }?.name }.joinToString() + ": telefondan silinmez, yalnızca Kasa listesinden çıkar. Ayarlar'daki çöp kutusundan geri gelir.") }, confirmButton = { TextButton({ sec.filter { it != ctx.packageName }.forEach { Store.remove(it) }; sec.clear(); dokundu = false; kaldir = false; Ui.tick++ }) { Text("Çıkar") } }, dismissButton = { TextButton({ kaldir = false }) { Text("Vazgeç") } })
}

// ============================ Güncelle ============================
/** Kurulumun yüzdesi: indirme 70, denetim 80, kurulum 92, açılış testi 100. */
fun yuzde(f: Flow): Int { val s = f.steps.map { it.state == StepState.OK || it.state == StepState.SKIP }; return when { f.done && f.error == null -> 100; s[3] -> 92; s[2] -> 80; s[0] -> 72; else -> (f.progress * 70).toInt() } }
@Composable
private fun Kadran(p: Int, don: Boolean) { val a by animateFloatAsState(p / 100f, if (Store.s.reduceMotion) snap() else tween(700), label = "p"); val d = dongu(1600, true)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(K.Panel).padding(20.dp, 18.dp).semantics(true) { contentDescription = "Yüzde $p tamamlandı" }) { Text("%$p", color = K.OnAccent, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 72.sp, lineHeight = 78.sp, letterSpacing = (-.04).em, maxLines = 1, softWrap = false); Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color(0xFF444C51))) { Box(Modifier.fillMaxWidth(a).fillMaxHeight().graphicsLayer { alpha = if (don) 1 - .45f * d.value else 1f }.background(K.OnAccent)) } } }

@Composable
fun GuncelleEkrani() { val ctx = LocalContext.current; val ks = Is; val f = Flows.current; val t = Ui.tick; val bek = remember(t, Store.data.remote) { Sync.pending(ctx) }; var basla by remember(f) { mutableStateOf(Ui.updatingAll) }
    fun git() { basla = true; f?.let { ks.launch { Sync.install(ctx, it.app, it.rel, it); Ui.tick++ } } }
    LaunchedEffect(f) { if (f != null && !Store.s.bioConfirm && !basla && !f.done) git() }
    Column(Modifier.fillMaxSize().background(K.Bg).verticalScroll(rememberScrollState()).statusBarsPadding().padding(16.dp, 10.dp, 16.dp, 20.dp)) {
        if (f == null) { Baslik(if (bek.isEmpty()) "Her şey güncel" else "${bek.size} güncelleme", boy = 40, renk = K.Ink); Yazi(if (bek.isEmpty()) "Son denetim ${ago(Store.data.lastSync)}" else "Toplam ${mb(Sync.pendingBytes(ctx))}", 17, K.Muted); Spacer(Modifier.height(18.dp)); 
            bek.forEachIndexed { i, a -> Row(Modifier.fillMaxWidth().gir(i).heightIn(min = 66.dp).clickable { Ui.detail = a.pkg }, verticalAlignment = Alignment.CenterVertically) { AppGlyph(a, 42.dp, t); Column(Modifier.weight(1f).padding(start = 16.dp)) { Yazi(a.name, 19, K.Ink, true); Yazi("${Installed.version(ctx, a.pkg)} yerine ${Sync.latest(a.pkg)?.version}, ${mb(Sync.latest(a.pkg)?.size ?: 0)}", 15, K.Muted) } } }
            Spacer(Modifier.height(16.dp)); Dugme(if (bek.isNotEmpty()) "Hepsini güncelle" else if (Jobs.syncing) "Denetleniyor" else "Şimdi denetle", Modifier.fillMaxWidth(), acik = !Jobs.syncing && !Ui.updatingAll) { ks.launch { if (bek.isNotEmpty()) updateAll(ctx) else { runCatching { Sync.run(ctx) }.onFailure { Ui.msg = it.message }; Ui.tick++ } } }
            val g = Store.s.nightInstall; Spacer(Modifier.height(14.dp)); Yazi(if (g) "Gece güncelleme açık: şarjda ve wifi'de kendisi kurar." else "Gece güncellemeyi Ayarlar'dan açabilirsin.", 15, K.Muted) }
        else { Baslik(if (f.rolledBack) "Eskisine dönüldü" else if (f.done && f.error == null) "${f.app.name} hazır" else if (f.done) "${f.app.name} kurulamadı" else if (!basla) "${f.app.name} ${f.rel.version}" else "${f.app.name} açılıyor", boy = 42, renk = K.Ink); Yazi(if (Ui.toplam > 1) "${Ui.sira} / ${Ui.toplam} uygulama" else f.from?.let { "$it yerine ${f.rel.version}" } ?: "Yeni kurulum, ${mb(f.rel.size)}", 17, K.Muted); Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Kadran(yuzde(f), basla && !f.done) }; Spacer(Modifier.height(18.dp))
            listOf(Triple(listOf(0, 1), "İndirildi" to "İndiriliyor", "Dosya sağlam"), Triple(listOf(2), "İmza doğrulandı" to "İmza denetleniyor", "Eskisiyle aynı anahtar"), Triple(listOf(3), "Kuruldu" to "Kuruluyor", "Verilerin yerinde kalıyor"), Triple(listOf(4), "Açılış testi" to "Açılış testi", "Açılmazsa eski sürüme döner")).forEach { (ix, ad, alt) -> val s = ix.map { f.steps[it] }; val hata = s.firstOrNull { it.state == StepState.FAIL }; val ok = s.all { it.state == StepState.OK }; val gec = s.all { it.state == StepState.SKIP }; val sur = !ok && hata == null && s.any { it.state == StepState.RUN || it.state == StepState.OK }
                Row(Modifier.fillMaxWidth().heightIn(min = 66.dp), verticalAlignment = Alignment.CenterVertically) { val r = if (hata != null) K.Red else if (ok) K.YesilAcik else if (sur) K.Kehribar else K.Dolap; Box(Modifier.size(34.dp).border(1.5.dp, r, CircleShape), contentAlignment = Alignment.Center) { if (ok) Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), tint = r) else if (hata != null) Icon(Icons.Rounded.Close, null, Modifier.size(20.dp), tint = r) }
                    Column(Modifier.padding(start = 16.dp)) { Yazi(if (ok) ad.first else ad.second, 19, K.Ink, true); Yazi(hata?.detail ?: if (gec) s[0].detail else if (sur && 0 in ix) "%${(f.progress * 100).toInt()}, ${mb(f.rel.size)}" else alt, 15, if (hata != null) K.Red else K.Muted) } } }
            f.log.lastOrNull()?.let { Yazi(it, 15, K.Muted) }; Spacer(Modifier.height(14.dp))
            when { !basla && !f.done -> { Dugme(if (Store.s.bioConfirm && Auth.available(ctx)) "Parmak izinle onayla" else "Kur", Modifier.fillMaxWidth()) { confirmThen("${f.app.name} ${f.rel.version} kur") { git() } }; Spacer(Modifier.height(10.dp)); Dugme("Vazgeç", Modifier.fillMaxWidth(), K.Koyu, K.Ink, 52) { Flows.current = null } }
                f.done && f.error != null && f.rollback != null && !f.rolledBack -> Dugme("${f.rollback} sürümüne dön", Modifier.fillMaxWidth()) { confirmThen("${f.app.name} ${f.rollback} sürümüne dön") { ks.launch { Rollback.restore(ctx, f.app, f.rollback!!, f)?.let { Ui.msg = it }; Ui.tick++ } } }
                f.done && !Ui.updatingAll -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Dugme("Bitti", Modifier.weight(1f), K.Koyu, K.Ink) { Flows.current = null; Ui.tab = 0; Ui.tick++ }; if (f.error == null && f.app.pkg != ctx.packageName) Dugme("Aç", Modifier.weight(1f)) { ctx.packageManager.getLaunchIntentForPackage(f.app.pkg)?.let { ctx.startActivity(it) } } } } }
    }
}

// ============================ Sağlık ============================
@Composable
fun SaglikEkrani() { val ctx = LocalContext.current; val t = Ui.tick; var h by remember { mutableStateOf<KopruHealth.H?>(null) }; LaunchedEffect(t) { h = KopruHealth.check() }; val d = Store.data; val izin = remember(t) { runCatching { Eco.permissions(ctx) }.getOrDefault(emptyList()) }
    val yuk = Store.apps().filter { it.pkg != ctx.packageName && it.pkg !in EMEKLI && Installed.version(ctx, it.pkg) != null }.take(6); val anah = mapOf("com.rota.app" to "rota", "com.nusha.okuyucu" to "nusha", "com.perde.oynatici" to "kadraj"); val an = now()
    fun durum(a: AppDef): Pair<Int, String> { val c = d.crashes.count { it.pkg == a.pkg && an - it.at < 7 * 86_400_000L }; if (c > 0) return 2 to "Bu hafta $c kez çöktü"; izin.firstOrNull { it.pkg == a.pkg }?.let { return 1 to it.title }; val k = anah[a.pkg] ?: return 0 to "Sorunsuz"; val x = h ?: return 0 to "Denetleniyor"; if (!x.ok) return 1 to "Köprü'ye ulaşılamıyor"; val e = x.apps.firstOrNull { it.first == k } ?: return 1 to "Henüz eşitlenmedi"; return if (e.third) 2 to "Son eşitleme hata verdi" else if (an - e.second > 2 * 86_400_000L) 1 to "Son eşitleme ${ago(e.second)}" else 0 to "${ago(e.second).replaceFirstChar { it.uppercase() }} eşitlendi" }
    val l = yuk.map { it to durum(it) }; val s = l.count { it.second.first > 0 }
    Sayfa("Sağlık") {
        BuyukBilgi(if (h == null) "Denetleniyor" else if (h?.ok != true) "Kopuk" else if (s == 0) "Sorunsuz" else "$s uygulama", if (h == null) "Köprü'den yanıt bekleniyor" else if (h?.ok != true) "Köprü yanıt vermiyor" else if (s == 0) "Köprü ve uygulamalar çalışıyor" else "İlgi istiyor", Modifier.gir().clip(RoundedCornerShape(24.dp)).clickable(onClickLabel = "Yeniden denetle") { Ui.tick++ }); Spacer(Modifier.height(10.dp))
        Spacer(Modifier.height(14.dp)); Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { l.sortedByDescending { it.second.first }.forEachIndexed { i, (a, du) -> Levha(Modifier.gir(i)) { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(10.dp).clip(CircleShape).background(if (du.first == 0) K.Yesil else if (du.first == 1) K.Turuncu else K.Red)); Column(Modifier.weight(1f).padding(horizontal = 14.dp)) { Yazi(a.name, 19, kalin = true); Yazi(du.second, 15) }; if (du.first > 0) Dugme("Düzelt", renk = K.Surface2, boy = 44) { val iz = izin.firstOrNull { it.pkg == a.pkg }; if (d.crashes.any { it.pkg == a.pkg && an - it.at < 7 * 86_400_000L }) Ui.alt = "saglik" else runCatching { ctx.startActivity(iz?.fix ?: ctx.packageManager.getLaunchIntentForPackage(a.pkg)!!) } } } } }
            val c = d.crashes.count { an - it.at < 7 * 86_400_000L }; Levha(tikla = { Ui.alt = "saglik" }) { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(10.dp).clip(CircleShape).background(if (c == 0) K.Yesil else K.Turuncu)); Column(Modifier.weight(1f).padding(horizontal = 14.dp)) { Yazi("Çökme kaydı", 19, kalin = true); Yazi(if (c == 0) "Bu hafta hata yok" else "Bu hafta $c hata", 15) }; Icon(Icons.Rounded.ChevronRight, "Ayrıntı", tint = K.Ink) } }
            Levha(tikla = { Ui.alt = "gunluk" }) { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Yazi("Kasa günlüğü", 19, kalin = true); Yazi(d.log.firstOrNull()?.text ?: "Kayıt yok", 15, satir = 1) }; Icon(Icons.Rounded.ChevronRight, "Aç", tint = K.Ink) } } } }
}

// ============================ Yedek ============================
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun YedekEkrani() { val ctx = LocalContext.current; val ks = Is; val d = Store.data; val hazir = Vault.ready(); val gr = d.backups.sortedByDescending { it.at }.groupBy { java.time.Instant.ofEpochMilli(it.at).atZone(java.time.ZoneId.systemDefault()).toLocalDate() }; val sec = remember { mutableStateListOf<String>() }; var geri by remember { mutableStateOf<List<DataBackup>?>(null) }; var is_ by remember { mutableStateOf("") }; var sil by remember { mutableStateOf(false) }
    BackHandler(sec.isNotEmpty()) { sec.clear() }
    Sayfa(if (sec.isEmpty()) "Yedek" else "${sec.size} seçili", sag = { if (sec.isEmpty()) Yuvarlak(Icons.Rounded.Tune, "Ayarlar") { Ui.alt = "ayar" } else { Yuvarlak(Icons.Rounded.DoneAll, "Tümünü seç") { sec.clear(); sec.addAll(gr.keys.map { "$it" }) }; Spacer(Modifier.width(8.dp)); Yuvarlak(Icons.Rounded.Delete, "Sil", K.Kehribar) { sil = true } } }) {
        Column(Modifier.fillMaxWidth().gir().clip(RoundedCornerShape(22.dp)).background(K.Surface).padding(20.dp)) { Yazi("Yeni telefona geç", 20, K.Ink, true); Yazi(Move.step ?: "Uygulamalar, veriler ve ayarlar tek kodla geçer", 17, K.Muted); Spacer(Modifier.height(12.dp)); Dugme("Taşımayı başlat", Modifier.fillMaxWidth(), boy = 56) { Ui.alt = "tasi" } }
        Spacer(Modifier.height(8.dp)); Levha(Modifier.gir(1), tikla = { Ui.alt = "guvenli" }) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.Fingerprint, null, Modifier.size(34.dp), tint = K.Ink); Column(Modifier.weight(1f).padding(horizontal = 14.dp)) { Yazi("Güvenli bölme", 20, kalin = true); Yazi(if (Guvenli.kurulu) "Kimlik ve belgelerin kilitli" else "Kimlik, belge ve sertifikalarını kilitle", 15) }; Icon(Icons.Rounded.ChevronRight, "Aç", tint = K.Ink) } }
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!hazir) Levha { Yazi(if (d.vaultSalt.isBlank()) "Veri yedeği kapalı" else "Veri kasası kilitli", 19, kalin = true); Yazi("Notların ve kayıtların parolanla şifrelenip yedeklenir. Parolayı senden başkası bilmez.", 16); Spacer(Modifier.height(10.dp)); Dugme(if (d.vaultSalt.isBlank()) "Parola belirle" else "Kilidi aç", boy = 48) { Ui.alt = "kasa" } }
            else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Dugme(is_.ifEmpty { "Şimdi yedekle" }, Modifier.weight(1f), boy = 54, acik = is_.isEmpty()) { is_ = "Yedekleniyor"; ks.launch { val h = Store.apps().filter { Installed.hasBridge(ctx, it.pkg) }.mapNotNull { a -> Vault.backupApp(ctx, a)?.let { "${a.name}: $it" } }; is_ = ""; Ui.msg = if (h.isEmpty()) "Bütün veriler şifreli olarak yedeklendi." else h.joinToString("\n") } }; Dugme("Takvim", Modifier.weight(1f), K.Koyu, K.Ink, 54) { Ui.alt = "kasa" } }
            gr.entries.take(14).forEachIndexed { i, (g, b) -> val s = "$g" in sec; Row(Modifier.fillMaxWidth().gir(i).clip(RoundedCornerShape(22.dp)).background(if (s) K.Secili else K.Surface).combinedClickable(onLongClick = { if (s) sec.remove("$g") else sec.add("$g") }) { if (sec.isNotEmpty()) { if (s) sec.remove("$g") else sec.add("$g") } }.semantics { selected = s }.padding(18.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) { val f = java.time.temporal.ChronoUnit.DAYS.between(g, java.time.LocalDate.now()); val c = K.Ink; Column(Modifier.weight(1f)) { Yazi((if (f == 0L) "Bugün" else if (f == 1L) "Dün" else dayMonth(b[0].at)) + " " + hm(b[0].at).replace(':', '.'), 18, c, true); Yazi("${b.map { it.pkg }.distinct().size} uygulama, ${mb(b.sumOf { it.size })}", 15, c) }; if (sec.isEmpty()) Dugme("Geri yükle", renk = K.Koyu, yazi = K.Ink, boy = 44) { geri = b.distinctBy { it.pkg } } } }
            if (hazir && gr.isEmpty()) Levha { Yazi("Henüz veri yedeği yok", 18, kalin = true) }
            Levha(tikla = { Ui.alt = "kasa" }) { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Yazi("Uygulama yedekleri", 19, kalin = true); Yazi("${d.remote.sumOf { it.vault.size }} sürüm, ${mb(d.vaultBytes)}", 15) }; Icon(Icons.Rounded.ChevronRight, "Aç", tint = K.Ink) } } } }
    geri?.let { b -> AlertDialog({ geri = null }, containerColor = K.Surface, title = { Baslik("Geri yüklensin mi?", boy = 28) }, text = { Yazi("${b.mapNotNull { Store.app(it.pkg)?.name }.joinToString()} verileri ${dayMonth(b[0].at)} gününe döner. Sonradan eklediklerin silinir.") }, confirmButton = { TextButton({ geri = null; confirmThen("Verileri geri yükle") { ks.launch { val h = b.mapNotNull { x -> Store.app(x.pkg)?.let { a -> Vault.restoreApp(ctx, a, x)?.let { "${a.name}: $it" } } }; Ui.msg = if (h.isEmpty()) "Veriler geri yüklendi." else h.joinToString("\n") } } }) { Text("Geri yükle") } }, dismissButton = { TextButton({ geri = null }) { Text("Vazgeç") } }) }
    if (sil) AlertDialog({ sil = false }, containerColor = K.Surface, title = { Baslik("Yedekler silinsin mi?", boy = 28) }, text = { Yazi("${sec.size} günün yedeği buluttan tümüyle silinir, geri gelmez.") }, confirmButton = { TextButton({ sil = false; val x = gr.filterKeys { "$it" in sec }.values.flatten(); sec.clear(); confirmThen("Yedekleri sil") { ks.launch { val h = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { x.mapNotNull { b -> runCatching { GitHub.deleteAsset(Sync.owner(), Store.s.repo, b.assetId) }.exceptionOrNull()?.message }.also { runCatching { Vault.refreshList() } } }; if (h.isNotEmpty()) Ui.msg = h.first() } } }) { Text("Sil", color = K.Red) } }, dismissButton = { TextButton({ sil = false }) { Text("Vazgeç") } })
}

// ============================ Ayarlar ============================
@Composable private fun Anahtar(ad: String, alt: String, acik: Boolean, sira: Int, degis: (Boolean) -> Unit) { val x by animateDpAsState(if (acik) 24.dp else 0.dp, if (Store.s.reduceMotion) snap() else tween(200), label = "a")
    Row(Modifier.fillMaxWidth().gir(sira).heightIn(min = 72.dp).clip(RoundedCornerShape(22.dp)).background(K.Surface).toggleable(acik, role = Role.Switch, onValueChange = degis).padding(18.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Yazi(ad, 18, kalin = true); Yazi(alt, 15, K.Muted) }; Spacer(Modifier.width(14.dp)); Box(Modifier.size(56.dp, 32.dp).clip(CircleShape).background(if (acik) K.Accent else Color(0xFF98A2A7)).padding(4.dp)) { Box(Modifier.offset(x = x).size(24.dp).clip(CircleShape).background(Color(0xFFFFFFFF))) } } }
@Composable private fun Satir(ad: String, alt: String, sira: Int, sag: String = "", tikla: () -> Unit) = Row(Modifier.fillMaxWidth().gir(sira).heightIn(min = 72.dp).clip(RoundedCornerShape(22.dp)).background(K.Surface).clickable(role = Role.Button, onClick = tikla).padding(18.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Yazi(ad, 18, kalin = true); Yazi(alt, 15, K.Muted) }; if (sag.isNotEmpty()) Yazi(sag, 17, kalin = true); Icon(Icons.Rounded.ChevronRight, null, tint = K.Ink) }
@Composable
fun AyarEkrani() { val s = Store.s; val ctx = LocalContext.current; fun ver(f: (Settings) -> Settings) { Store.settings(f); Sync.schedule(ctx) }
    Sayfa("Ayarlar", "Kasa ${Installed.version(ctx, ctx.packageName) ?: ""}") { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Anahtar("Gece güncelle", "Şarjda ve wifi'de", s.nightInstall, 0) { v -> ver { it.copy(nightInstall = v) } }; Anahtar("Sorun olursa geri dön", "Eski sürüm saklanır", s.autoRollback, 1) { v -> ver { it.copy(autoRollback = v, healthTest = v || it.healthTest) } }; Anahtar("Kurulum onayı", "Parmak izi", s.bioConfirm, 2) { v -> if (v) ver { it.copy(bioConfirm = true) } else confirmThen("Kurulum onayını kapat") { ver { it.copy(bioConfirm = false) } } }
        Anahtar("Mobil veriyle güncelle", "Kapalıyken yalnız wifi", !s.wifiOnly, 3) { v -> ver { it.copy(wifiOnly = !v) } }; Anahtar("Güncelleme bildirimi", "Yeni sürüm gelince", s.notifyUpdates, 4) { v -> ver { it.copy(notifyUpdates = v) } }; Anahtar("Hareketli arayüz", "Kapatınca ekran sabit kalır", !s.reduceMotion, 5) { v -> ver { it.copy(reduceMotion = !v) } }
        Satir("Çöp kutusu", "Listeden çıkardığın uygulamalar", 6, if (Store.data.hidden.isEmpty()) "" else "${Store.data.hidden.size}") { Ui.alt = "cop" }; Satir("Uygulama sırası", "Sürükleyerek değiştir", 7) { Ui.alt = "sirala" }; Satir("Ayrıntılar", if (Token.has) "GitHub kasası bağlı" else "GitHub kasası, ortak kilit, tema", 8) { Ui.alt = "ayrinti" } } } }
@Composable fun SiralaEkrani() = Sayfa("Sıra", "Sağdaki tutamaçtan sürükle") { ReorderList(Store.apps()) }
@Composable
fun CopEkrani() { val sec = remember { mutableStateListOf<String>() }; val l = Store.data.hidden.mapNotNull { p -> CATALOG.firstOrNull { it.pkg == p } }; Sayfa(if (sec.isEmpty()) "Çöp kutusu" else "${sec.size} seçili", if (l.isEmpty()) "Boş" else "Dokunup seç, listeye geri al") { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { l.forEach { a -> val s = a.pkg in sec; Levha(renk = if (s) K.Secili else K.Surface, tikla = { if (s) sec.remove(a.pkg) else sec.add(a.pkg) }) { Yazi(a.name, 19, K.Ink, true); Yazi(a.desc, 15, K.Ink) } }; if (sec.isNotEmpty()) Dugme("Geri al", Modifier.fillMaxWidth()) { Store.update { d -> d.copy(hidden = d.hidden - sec.toSet()) }; sec.clear(); Ui.tick++ } } } }
