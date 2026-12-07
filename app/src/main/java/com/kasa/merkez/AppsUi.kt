package com.kasa.merkez

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// ============================ 01 Uygulamalar — ana ekran ============================
@Composable
fun AppsScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val t = Ui.tick
    val d = Store.data
    val apps = Store.apps()
    val states = remember(t, d.remote, d.settings) { apps.associate { it.pkg to Sync.state(ctx, it.pkg) } }
    val ups = apps.filter { states[it.pkg] == AppState.UPDATE }
    val installed = apps.count { states[it.pkg] == AppState.CURRENT || states[it.pkg] == AppState.UPDATE }
    val current = apps.count { states[it.pkg] == AppState.CURRENT }
    var add by remember { mutableStateOf(false) }
    val shown = when (Ui.group) { "Tümü" -> apps; "Güncelleme" -> ups; else -> apps.filter { Store.group(it) == Ui.group } }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)) {
            item {
                Row(Modifier.padding(top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Label(Store.s.userName.trim().takeIf { it.isNotEmpty() }?.let { "Merhaba, $it" } ?: "Kasa", K.Accent); Text("Ekosistem", style = T.H) }
                    IconButton(onClick = { scope.launch { runCatching { Sync.run(ctx) }.onFailure { Ui.msg = it.message }; Ui.tick++ } }, enabled = !Jobs.syncing) {
                        if (Jobs.syncing) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = K.Accent) else Icon(Icons.Rounded.Refresh, "Şimdi denetle", tint = K.Muted)
                    }
                }
                // Kahraman kart
                Hero(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Label(if (ups.isEmpty()) "Güncel" else "Hazır", K.Accent)
                            Text(if (ups.isEmpty()) "Her şey güncel" else "${ups.size} güncelleme", style = T.H, fontSize = 30.sp)
                            Text(if (ups.isEmpty()) "Son eşitleme ${ago(d.lastSync)}" else "Toplam ${mb(Sync.pendingBytes(ctx))}" + if (d.settings.nightInstall) " · şarjda + Wi-Fi'de kurulacak" else "", style = T.Small, color = K.Muted, modifier = Modifier.padding(top = 4.dp))
                        }
                        Ring(if (installed == 0) 0f else current.toFloat() / installed, 76.dp, 9.dp) { Text("$current/$installed", fontFamily = InterDisplay, fontWeight = FontWeight.Black, fontSize = 17.sp) }
                    }
                    Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlowButton(if (Ui.updatingAll) "Kuruluyor…" else "Tümünü güncelle", Modifier.weight(1f), enabled = ups.isNotEmpty() && !Ui.updatingAll, icon = { Icon(Icons.Rounded.SystemUpdate, null) }) { scope.launch { updateAll(ctx) } }
                        val night = d.settings.nightInstall
                        Row(Modifier.height(50.dp).clip(Sh.Card).background(if (night) K.Accent.copy(alpha = 0.16f) else K.Surface).border(1.dp, if (night) K.Accent else K.Line, Sh.Card)
                            .clickable { Store.settings { it.copy(nightInstall = !night) }; Sync.schedule(ctx) }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Bedtime, null, tint = if (night) K.Accent else K.Muted, modifier = Modifier.size(18.dp))
                            Text(" " + Sync.nightLabel(), fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = if (night) K.Accent else K.Ink)
                        }
                    }
                    if (!Token.has) Text("Özel kasa bağlı değil → Ayarlar", style = T.Small, color = K.Warn, modifier = Modifier.padding(top = 10.dp).clickable { Ui.tab = 4 })
                }
                // Grup çipleri
                Row(Modifier.padding(top = 16.dp, bottom = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Chip("Tümü", Ui.group == "Tümü", apps.size) { Ui.group = "Tümü" }
                    Chip("Güncelleme", Ui.group == "Güncelleme", ups.size) { Ui.group = "Güncelleme" }
                    GROUPS.forEach { g -> Chip(g, Ui.group == g, apps.count { Store.group(it) == g }) { Ui.group = g } }
                    Chip(if (Ui.reorder) "Bitti" else "Sırala", Ui.reorder) { Ui.reorder = !Ui.reorder; Ui.group = "Tümü" }
                }
            }
            if (Ui.reorder) item { ReorderList(apps) }
            else items(shown, key = { it.pkg }) { a -> AppRow(a, states[a.pkg] ?: AppState.UNAVAILABLE) }
            item {
                val n = d.remote.sumOf { it.vault.size }
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, null, tint = K.Muted, modifier = Modifier.size(13.dp))
                    Text(" ${d.settings.repo} · $n sürüm · son eşitleme ${if (d.lastSync == 0L) "—" else hm(d.lastSync)}", style = T.Small, color = K.Muted)
                }
            }
        }
        // Yüzen eylem düğmesi: yalnızca "yeni ekle"
        Box(Modifier.align(Alignment.BottomEnd).padding(18.dp).size(56.dp).clip(Sh.Big).background(K.Glow).clickable { add = true }, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Add, "Uygulama ekle", tint = K.Bg, modifier = Modifier.size(28.dp))
        }
    }
    if (add) AddDialog { add = false }
}

@Composable
fun AppRow(a: AppDef, st: AppState) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val iv = remember(a.pkg, Ui.tick) { Installed.version(ctx, a.pkg) }
    val l = Sync.latest(a.pkg)
    val job = Jobs.status[a.pkg]; val prog = Jobs.progress[a.pkg]
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(Sh.Card).background(K.Surface).border(1.dp, K.Line, Sh.Card).clickable { Ui.detail = a.pkg }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        AppGlyph(a, 44.dp, Ui.tick)
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Line1(a.name, weight = FontWeight.SemiBold, size = 16.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                when (st) {
                    AppState.UPDATE -> { Text(iv ?: "", style = T.Small, color = K.Muted); Text("  →  ", style = T.Small, color = K.Muted); Text(l?.version ?: "", style = T.Small, color = K.Accent, fontWeight = FontWeight.Bold) }
                    AppState.CURRENT -> Text("$iv · güncel", style = T.Small, color = K.Muted)
                    AppState.BACKUP_ONLY -> Text("${iv ?: l?.version} · yalnızca yedek", style = T.Small, color = K.Muted)
                    AppState.NOT_INSTALLED -> Text("${l?.version} · ${mb(l?.size ?: 0)} · yüklü değil", style = T.Small, color = K.Muted)
                    AppState.UNAVAILABLE -> Text("Henüz yayın ya da yedek yok", style = T.Small, color = K.Muted)
                }
                if (Store.channel(a.pkg) != Channel.STABLE) { Spacer(Modifier.width(6.dp)); Badge(Store.channel(a.pkg).label, K.Cyan) }
            }
            Store.remote(a.pkg)?.error?.let { Line1("⚠ $it", T.Small, K.Red) }
        }
        // Satır sağında tek bir durum
        if (job != null) Column(horizontalAlignment = Alignment.End) { Text(job, style = T.Small, color = K.Accent); prog?.let { LinearProgressIndicator(progress = { it }, Modifier.width(72.dp).padding(top = 4.dp), color = K.Accent, trackColor = K.Line) } }
        else when (st) {
            AppState.UPDATE, AppState.NOT_INSTALLED -> Box(Modifier.clip(Sh.Card).background(K.Glow).clickable { startInstall(ctx, a, l!!) }.padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text(if (st == AppState.UPDATE) "Güncelle" else "Yükle", fontWeight = FontWeight.Bold, color = K.Bg, fontSize = 14.sp)
            }
            AppState.CURRENT -> Box(Modifier.size(30.dp).clip(CircleShape).background(K.Accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Check, "Güncel", tint = K.Accent, modifier = Modifier.size(18.dp)) }
            AppState.BACKUP_ONLY -> Icon(Icons.Rounded.CloudDone, "Yalnızca yedek", tint = K.Cyan)
            else -> {}
        }
    }
}

/** Sürükle-bırak sıralama ve grup değiştirme. */
@Composable
fun ReorderList(apps: List<AppDef>) {
    val list = remember { mutableStateListOf<AppDef>().apply { addAll(apps) } }
    var dragging by remember { mutableStateOf<String?>(null) }
    var dy by remember { mutableFloatStateOf(0f) }
    val rowPx = with(LocalDensity.current) { 64.dp.toPx() }
    Column {
        Text("Tutamaçtan sürükleyerek sırala; gruba dokunarak grubunu değiştir.", style = T.Small, color = K.Muted, modifier = Modifier.padding(vertical = 6.dp))
        list.forEach { a ->
            val me = dragging == a.pkg
            Row(Modifier.fillMaxWidth().height(64.dp).zIndex(if (me) 1f else 0f).graphicsLayer { translationY = if (me) dy else 0f; scaleX = if (me) 1.02f else 1f; scaleY = if (me) 1.02f else 1f }
                .padding(vertical = 3.dp).clip(Sh.Card).background(if (me) K.Surface2 else K.Surface).border(1.dp, if (me) K.Accent else K.Line, Sh.Card).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                AppGlyph(a, 36.dp)
                Text(a.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp).weight(1f))
                val g = Store.group(a)
                Badge(g, K.Accent).let { }
                Text(g, style = T.Small, color = K.Accent, modifier = Modifier.clip(Sh.Chip).clickable {
                    val nx = GROUPS[(GROUPS.indexOf(g) + 1) % GROUPS.size]; Store.settings { it.copy(groupOf = it.groupOf + (a.pkg to nx)) }
                }.padding(8.dp))
                Icon(Icons.Rounded.DragIndicator, "Sürükle", tint = K.Muted, modifier = Modifier.size(28.dp).pointerInput(a.pkg) {
                    detectDragGestures(onDragStart = { dragging = a.pkg; dy = 0f }, onDragEnd = {
                        dragging = null; dy = 0f; Store.settings { s -> s.copy(order = list.map { it.pkg }) }
                    }, onDragCancel = { dragging = null; dy = 0f }) { ch, d ->
                        ch.consume(); dy += d.y
                        val i = list.indexOfFirst { it.pkg == a.pkg }
                        if (dy > rowPx * 0.6f && i < list.lastIndex) { list.add(i + 1, list.removeAt(i)); dy -= rowPx }
                        if (dy < -rowPx * 0.6f && i > 0) { list.add(i - 1, list.removeAt(i)); dy += rowPx }
                    }
                })
            }
        }
    }
}

/** Kurulum akışını alt sayfada başlatır (biyometrik onay sayfada istenir). */
fun startInstall(ctx: android.content.Context, a: AppDef, r: Rel) { Flows.current = Flow(a, r, Installed.version(ctx, a.pkg)) }

// ============================ 04 Güvenli kurulum akışı (alt sayfa) ============================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstallSheet(f: Flow) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var started by remember(f) { mutableStateOf(Ui.updatingAll) }
    fun go() { started = true; scope.launch { Sync.install(ctx, f.app, f.rel, f); Ui.tick++ } }
    LaunchedEffect(f) { if (!Store.s.bioConfirm && !started) go() }
    ModalBottomSheet(onDismissRequest = { if (f.done || !started) Flows.current = null }, containerColor = K.Surface, shape = Sh.Sheet, scrimColor = Color.Black.copy(alpha = 0.6f)) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppGlyph(f.app, 48.dp)
                Column(Modifier.padding(start = 12.dp)) {
                    Text("${f.app.name} ${f.rel.version} ${if (f.done) (if (f.error == null) "kuruldu" else "kurulamadı") else "kuruluyor"}", style = T.Title, fontSize = 18.sp)
                    Text(if (f.from != null) "${f.from}'den ${if (newer(f.rel.version, f.from)) "yükseltme" else "geçiş"} · verilerin korunur" else "Yeni kurulum · ${mb(f.rel.size)}", style = T.Small, color = K.Muted)
                }
            }
            Spacer(Modifier.height(16.dp))
            f.steps.forEachIndexed { i, s ->
                Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                        when (s.state) {
                            StepState.OK -> Box(Modifier.size(26.dp).clip(CircleShape).background(K.Accent), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Check, null, tint = K.Bg, modifier = Modifier.size(16.dp)) }
                            StepState.RUN -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp, color = K.Cyan)
                            StepState.FAIL -> Box(Modifier.size(26.dp).clip(CircleShape).background(K.Red), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Close, null, tint = K.Bg, modifier = Modifier.size(16.dp)) }
                            StepState.SKIP -> Box(Modifier.size(26.dp).clip(CircleShape).border(1.5.dp, K.Muted, CircleShape), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Remove, null, tint = K.Muted, modifier = Modifier.size(14.dp)) }
                            StepState.WAIT -> Box(Modifier.size(22.dp).clip(CircleShape).border(1.5.dp, K.Line, CircleShape))
                        }
                    }
                    Column(Modifier.padding(start = 12.dp).weight(1f)) {
                        Text(listOf("İndirildi", "SHA-256 doğrulandı", "İmza eşleşiyor", "Kuruluyor", "Açılış testi")[i].let { if (s.state == StepState.WAIT || s.state == StepState.RUN) s.title else it }, fontWeight = FontWeight.SemiBold,
                            color = if (s.state == StepState.WAIT) K.Muted else K.Ink)
                        if (s.detail.isNotBlank()) Text(s.detail, style = T.Small, color = if (s.state == StepState.FAIL) K.Red else K.Muted, fontFamily = if (i == 1) FontFamily.Monospace else null)
                    }
                    if (s.state == StepState.RUN && i == 0) Text("%${(f.progress * 100).toInt()}", fontWeight = FontWeight.Bold, color = K.Cyan)
                }
            }
            f.log.forEach { Text("• $it", style = T.Small, color = K.Muted) }
            Spacer(Modifier.height(14.dp))
            when {
                !started -> GlowButton(if (Store.s.bioConfirm && Auth.available(ctx)) "Parmak izinle onayla" else "Kur", Modifier.fillMaxWidth(), icon = { Icon(Icons.Rounded.Fingerprint, null) }) {
                    confirmThen("${f.app.name} ${f.rel.version} kur") { go() }
                }
                f.done && f.error != null && f.rollback != null && !f.rolledBack -> GlowButton("${f.rollback}'e dön", Modifier.fillMaxWidth()) {
                    confirmThen("${f.app.name} ${f.rollback} sürümüne dön") { scope.launch { Rollback.restore(ctx, f.app, f.rollback!!, f)?.let { Ui.msg = it }; Ui.tick++ } }
                }
                f.done -> GhostButton("Kapat", Modifier.fillMaxWidth()) { Flows.current = null }
            }
            if (!started) Text("Kurulumlar biyometrik onay ister (ayarlanabilir)", style = T.Small, color = K.Muted, modifier = Modifier.padding(top = 8.dp).align(Alignment.CenterHorizontally))
            if (f.from != null) Row(Modifier.padding(top = 10.dp).align(Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Shield, null, tint = K.Accent, modifier = Modifier.size(14.dp))
                Text(if (f.rolledBack) " ${f.from} sürümüne geri dönüldü" else " Sorun çıkarsa ${f.from}'e tek dokunuşla dönülür", style = T.Small, color = K.Accent)
            }
        }
    }
}

// ============================ 02 Uygulama ayrıntısı ve sürüm çizelgesi ============================
@Composable
fun AppDetail(a: AppDef) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val t = Ui.tick
    val rem = Store.remote(a.pkg)
    val iv = remember(a.pkg, t) { Installed.version(ctx, a.pkg) }
    val size = remember(a.pkg, t) { Installed.size(ctx, a.pkg) }
    val cert = remember(a.pkg, t) { Installed.certs(Installed.info(ctx, a.pkg)).firstOrNull() }
    val ch = Store.channel(a.pkg)
    val rels = (Sync.channelReleases(a.pkg) + (rem?.vault ?: emptyList())).distinctBy { it.version }.sortedWith { x, y -> cmpVer(y.version, x.version) }
    val top = Sync.latest(a.pkg)
    var compare by remember { mutableStateOf(false) }
    var share by remember { mutableStateOf(false) }
    var downgrade by remember { mutableStateOf<Rel?>(null) }
    val backups = Store.data.backups.filter { it.pkg == a.pkg }

    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp)) {
        item {
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { Ui.detail = null }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Geri") }
                Label("Kasa", K.Accent); Spacer(Modifier.weight(1f))
                IconButton(onClick = { share = true }) { Icon(Icons.Rounded.QrCode2, "APK paylaş", tint = K.Muted) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                AppGlyph(a, 60.dp, t)
                Column(Modifier.padding(start = 14.dp)) {
                    Text(a.name, style = T.H, fontSize = 26.sp)
                    Text("${a.pkg}${if (size > 0) " · ${mb(size)}" else ""}", style = T.Small, color = K.Muted)
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (cert != null) Badge(if (cert in TRUSTED) "İmza eşleşiyor" else "Farklı imza", if (cert in TRUSTED) K.Accent else K.Warn)
                        Badge(ch.label, K.Cyan)
                        Badge(Store.group(a), K.Muted)
                    }
                }
            }
            if (top != null && (iv == null || newer(top.version, iv))) GlowButton("${top.version}'${if (top.version.last().isDigit() && top.version.last() in "13450") "i" else "ı"} ${if (iv == null) "yükle" else "kur"} · ${mb(top.size)}", Modifier.fillMaxWidth().padding(top = 16.dp), icon = { Icon(Icons.Rounded.Download, null) }) { startInstall(ctx, a, top) }
            else if (iv != null) Card(Modifier.fillMaxWidth().padding(top = 16.dp), pad = 12.dp) { Text("✓ $iv yüklü · bu kanalda en yeni", color = K.Accent, fontWeight = FontWeight.SemiBold) }
            if (top != null && (iv == null || newer(top.version, iv))) ChangesCard(rels, iv, top)
            if (iv != null) StorageCard(a.pkg)

            Label("Sürüm kanalı", modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Channel.entries.forEach { c -> Chip(c.label, ch == c) { Store.settings { it.copy(channels = it.channels + (a.pkg to c)) }; Ui.tick++ } }
            }
            Text(when (ch) { Channel.STABLE -> "Yalnızca kararlı sürümler."; Channel.BETA -> "Yeni özellikleri ana sürümden önce dene (GitHub \"pre-release\" beta etiketleri)."; Channel.EXP -> "Bütün ön sürümler; en yeni ama en az denenmiş." }, style = T.Small, color = K.Muted, modifier = Modifier.padding(top = 6.dp))

            Row(Modifier.padding(top = 20.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Label("Sürüm zaman çizelgesi", modifier = Modifier.weight(1f))
                if (rels.size >= 2) Text("Karşılaştır", color = K.Accent, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.clip(Sh.Chip).clickable { compare = true }.padding(6.dp))
            }
            if (rels.isEmpty()) Text(if (a.repo == null) "Bu uygulamanın herkese açık deposu yok; telefondaki sürümü kasaya yedeklenir." else "Henüz sürüm bilgisi yok — yenile.", style = T.Small, color = K.Muted)
        }
        items(rels, key = { it.version + it.private }) { r ->
            val isIn = r.version == iv
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(22.dp).padding(top = 4.dp)) {
                    Dot(if (isIn) K.Accent else if (iv != null && newer(r.version, iv)) K.Cyan else K.Line, 12.dp)
                }
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(buildString { append(r.version); if (iv != null && newer(r.version, iv)) append(" · Yeni"); if (isIn) append(" · Yüklü"); if (r.pre) append(" · ön sürüm"); if (r.private) append(" · kasada"); if (r.date.isNotBlank()) append(" · ${fmtDate(r.date)}") },
                        fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    val n = r.notes.lineSequence().map { it.trim().trimStart('-', '*', '•', '#', ' ') }.firstOrNull { it.isNotBlank() && !it.startsWith("SHA") }
                    if (n != null) Text(n, style = T.Small, color = K.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                when {
                    isIn -> Text("Yüklü", style = T.Small, color = K.Accent, modifier = Modifier.padding(8.dp))
                    iv == null || newer(r.version, iv) -> Text("Kur", fontWeight = FontWeight.Bold, color = K.Accent, modifier = Modifier.clip(Sh.Chip).clickable { startInstall(ctx, a, r) }.padding(8.dp))
                    else -> Text("Dön", fontWeight = FontWeight.Bold, color = K.Warn, modifier = Modifier.clip(Sh.Chip).clickable { downgrade = r }.padding(8.dp))
                }
            }
        }
        item {
            // Akıllı kurulum özeti
            Card(Modifier.fillMaxWidth().padding(top = 14.dp), accent = K.Accent) {
                Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.AutoAwesome, null, tint = K.Accent); Text("  Akıllı kurulum", fontWeight = FontWeight.Bold) }
                val s = Store.s
                Text(listOfNotNull(if (s.nightInstall) "Wi-Fi" else null, if (s.nightInstall) "Şarj" else null, if (s.healthTest) "Açılış testi" else null, if (s.autoRollback) "Sorun olursa otomatik geri dön" else null).joinToString(" · ").ifBlank { "Kapalı — Ayarlar'dan aç" },
                    style = T.Small, color = K.Muted, modifier = Modifier.padding(top = 4.dp))
                Text(if (Installed.hasSdk(ctx, a.pkg)) "Bu sürüm açılış testini ve veri köprüsünü destekliyor." else if (iv != null) "Yüklü sürümde Kasa SDK yok; açılış testi atlanır." else "", style = T.Small, color = K.Muted)
            }
            cert?.let { Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Fingerprint, null, tint = K.Muted, modifier = Modifier.size(16.dp))
                Text("  SHA-256 ${Installed.short(it)}", style = T.Small, color = K.Muted, fontFamily = FontFamily.Monospace)
            } }
            if (backups.isNotEmpty() || Installed.hasBridge(ctx, a.pkg)) {
                Label("Veri yedekleri", modifier = Modifier.padding(top = 20.dp, bottom = 6.dp))
                if (backups.isEmpty()) Text("Henüz şifreli veri yedeği yok.", style = T.Small, color = K.Muted)
                backups.take(4).forEach { b -> Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.EnhancedEncryption, null, tint = K.Cyan, modifier = Modifier.size(18.dp))
                    Text("  ${dayMonth(b.at)} ${hm(b.at)} · ${mb(b.size)}", modifier = Modifier.weight(1f))
                    Text("Geri yükle", color = K.Accent, fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(Sh.Chip).clickable { confirmThen("${a.name} verisini geri yükle") { scope.launch { Vault.restoreApp(ctx, a, b)?.let { Ui.msg = it } ?: run { Ui.msg = "${a.name} verisi geri yüklendi" } } } }.padding(6.dp))
                } }
                if (Installed.hasBridge(ctx, a.pkg)) GhostButton(if (Vault.busy == a.pkg) "Yedekleniyor…" else "Verileri şimdi şifreli yedekle", Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    if (!Vault.ready()) Ui.msg = "Önce Kasa sekmesinden veri kasası parolanı belirle." else scope.launch { Vault.backupApp(ctx, a)?.let { Ui.msg = it } }
                }
            }
            Label("İşlemler", modifier = Modifier.padding(top = 20.dp, bottom = 6.dp))
            Card(Modifier.fillMaxWidth(), pad = 4.dp) {
                if (iv != null && a.pkg != ctx.packageName) ActionRow(Icons.AutoMirrored.Rounded.OpenInNew, "Aç") { ctx.packageManager.getLaunchIntentForPackage(a.pkg)?.let { ctx.startActivity(it) } }
                if (iv != null) ActionRow(Icons.Rounded.CloudUpload, "Yüklü sürümü kasaya kaydet") { scope.launch { Sync.backupNow(ctx, a)?.let { Ui.msg = it } ?: run { Ui.msg = "${a.name} $iv kasaya kaydedildi" } } }
                ActionRow(Icons.Rounded.QrCode2, "APK'yi paylaş (bağlantı / QR)") { share = true }
                if (iv != null) ActionRow(Icons.Rounded.Info, "Uygulama bilgisi") { ctx.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${a.pkg}"))) }
                a.repo?.let { r -> ActionRow(Icons.Rounded.Public, "GitHub sürüm sayfası") { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/$OWNER/$r/releases"))) } }
                if (iv != null && a.pkg != ctx.packageName) ActionRow(Icons.Rounded.DeleteForever, "Kaldır", K.Red) { confirmThen("${a.name} kaldır") { scope.launch { Installer.uninstall(ctx, a.pkg).second?.let { Ui.msg = it }; Ui.tick++ } } }
                if (a.pkg != ctx.packageName) ActionRow(Icons.Rounded.VisibilityOff, "Kasa listesinden çıkar", K.Red) { Store.remove(a.pkg); Ui.detail = null }
            }
        }
    }
    if (compare) CompareDialog(a, rels) { compare = false }
    if (share) ShareSheet(a) { share = false }
    downgrade?.let { r ->
        AlertDialog(onDismissRequest = { downgrade = null }, containerColor = K.Surface, title = { Text("${r.version} sürümüne dön?") },
            text = { Text("Android eski sürümün üstüne kurmaya izin vermez: ${a.name} önce kaldırılır, ${r.version} kurulur" + if (Installed.hasBridge(ctx, a.pkg)) " ve verilerin otomatik geri yüklenir." else ". Bu sürümde veri köprüsü olmadığı için uygulamanın verileri silinir — önce uygulamanın kendi yedeğini al.") },
            confirmButton = { TextButton(onClick = {
                downgrade = null
                confirmThen("${a.name} ${r.version} sürümüne düşür") { scope.launch {
                    val f = Flow(a, r, iv); Flows.current = f
                    f.steps.forEach { it.state = StepState.SKIP }; f.log.add("Önceki sürüm indiriliyor")
                    val apk = runCatching { withContext(Dispatchers.IO) { GitHub.download(r, File(Sync.cache(ctx), "${a.pkg}_${r.version}.apk")) {} } }.getOrNull()
                    if (apk == null) { f.error = "İndirilemedi"; f.done = true; return@launch }
                    withContext(Dispatchers.IO) { Rollback.snapshot(ctx, a, iv ?: "?"); apk.copyTo(Rollback.apkFile(ctx, a.pkg, r.version), true) }
                    Rollback.restore(ctx, a, r.version, f)?.let { f.error = it }
                    f.done = true; Ui.tick++
                } }
            }) { Text("Dön", color = K.Warn) } },
            dismissButton = { TextButton(onClick = { downgrade = null }) { Text("Vazgeç") } })
    }
}

fun fmtDate(iso: String): String = runCatching { java.text.SimpleDateFormat("d MMM", java.util.Locale("tr")).format(java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(iso.take(10))!!) }.getOrDefault(iso)

@Composable
fun ActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, color: Color = K.Ink, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(Sh.Card).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = if (color == K.Ink) K.Muted else color, modifier = Modifier.size(20.dp)); Text("  $text", color = color)
    }
}

/** İki sürüm seç → aradaki bütün sürüm notları birleşik. */
@Composable
fun CompareDialog(a: AppDef, rels: List<Rel>, dismiss: () -> Unit) {
    var hi by remember { mutableStateOf(rels.first()) }
    var lo by remember { mutableStateOf(rels.getOrElse(1) { rels.first() }) }
    val between = rels.filter { cmpVer(it.version, lo.version) > 0 && cmpVer(it.version, hi.version) <= 0 }
    AlertDialog(onDismissRequest = dismiss, containerColor = K.Surface, title = { Text("Sürüm karşılaştırma") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            Label("Eski"); Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { rels.forEach { r -> Chip(r.version, lo == r) { lo = r } } }
            Label("Yeni"); Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { rels.forEach { r -> Chip(r.version, hi == r) { hi = r } } }
            Text("${lo.version} → ${hi.version}: ${between.size} sürüm", fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
            if (between.isEmpty()) Text("Yeni sürüm eskiden büyük olmalı.", style = T.Small, color = K.Muted)
            between.forEach { r ->
                Text(r.version + if (r.date.isNotBlank()) " · ${fmtDate(r.date)}" else "", color = K.Accent, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                Text(r.notes.lines().filter { it.isNotBlank() && !it.contains("SHA-256") }.joinToString("\n").ifBlank { "Not yok" }, style = T.Small)
            }
        } }, confirmButton = { TextButton(onClick = dismiss) { Text("Kapat", color = K.Accent) } })
}

/** APK paylaşımı: herkese açık bağlantı + QR ya da aynı Wi-Fi'den geçici bağlantı. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSheet(a: AppDef, dismiss: () -> Unit) {
    val ctx = LocalContext.current
    val pub = Store.remote(a.pkg)?.pub
    var server by remember { mutableStateOf<ShareServer?>(null) }
    var local by remember { mutableStateOf<String?>(null) }
    var mode by remember { mutableIntStateOf(if (a.repo != null) 0 else 1) }
    val publicUrl = a.repo?.let { "https://github.com/$OWNER/$it/releases/latest" }
    DisposableEffect(Unit) { onDispose { runCatching { server?.stop() } } }
    LaunchedEffect(mode) {
        if (mode == 1 && server == null) withContext(Dispatchers.IO) {
            val f = Installed.apk(ctx, a.pkg) ?: Store.remote(a.pkg)?.vault?.firstOrNull()?.let { r -> runCatching { GitHub.download(r, File(Sync.cache(ctx), "${a.pkg}_${r.version}.apk")) {} }.getOrNull() }
            if (f != null) ShareServer.start(ctx, f, "${a.name.replace(" ", "")}.apk")?.let { (s, u) -> server = s; local = u }
        }
    }
    val url = if (mode == 0) publicUrl else local
    ModalBottomSheet(onDismissRequest = dismiss, containerColor = K.Surface, shape = Sh.Sheet) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${a.name} paylaş", style = T.Title, fontSize = 18.sp)
            Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (publicUrl != null) Chip("Kalıcı bağlantı", mode == 0) { mode = 0 }
                Chip("Wi-Fi · geçici", mode == 1) { mode = 1 }
            }
            if (url != null) {
                val bmp = remember(url) { Vault.qr(url, 600).asImageBitmap() }
                Image(bmp, "QR", Modifier.size(220.dp).clip(Sh.Card))
                Text(url, style = T.Small, color = K.Muted, modifier = Modifier.padding(top = 10.dp))
                if (mode == 1) Text("Aynı Wi-Fi'deki telefon QR'ı okutup indirir. Bu sayfa kapanınca ya da 15 dk sonra bağlantı kapanır${server?.let { " · ${it.hits} indirme" } ?: ""}.", style = T.Small, color = K.Muted, modifier = Modifier.padding(top = 6.dp))
            } else Text(if (mode == 1) "Wi-Fi bağlantısı yok ya da APK hazırlanıyor…" else "Bağlantı yok", color = K.Muted, modifier = Modifier.padding(20.dp))
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (url != null) GhostButton("Bağlantıyı paylaş") { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "${a.name}: $url"), "Paylaş")) }
                GhostButton("APK dosyası") {
                    Installed.apk(ctx, a.pkg)?.let { src ->
                        val f = File(Sync.cache(ctx), "${a.name.replace(" ", "")}.apk"); src.copyTo(f, true)
                        val u = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
                        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/vnd.android.package-archive").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "APK gönder"))
                    } ?: run { Ui.msg = "Uygulama yüklü değil" }
                }
            }
        }
    }
}

@Composable
fun AddDialog(dismiss: () -> Unit) {
    val ctx = LocalContext.current
    var q by remember { mutableStateOf("") }
    val known = Store.apps().map { it.pkg }.toSet()
    val list = remember { Installed.userApps(ctx).filter { it.first !in known } }
    AlertDialog(onDismissRequest = dismiss, containerColor = K.Surface, title = { Text("Kasaya uygulama ekle") },
        text = { Column {
            Text("Deposu olmayan uygulamalar telefondaki APK'leri yedeklenerek kasada tutulur.", style = T.Small, color = K.Muted)
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(vertical = 8.dp), placeholder = { Text("Ara") }, singleLine = true)
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(list.filter { q.isBlank() || it.second.contains(q, true) || it.first.contains(q, true) }) { (pkg, label) ->
                    Column(Modifier.fillMaxWidth().clickable { Store.addCustom(AppDef(pkg, label, null, 0xFF8FB5A6, pkg, custom = true)); dismiss(); Ui.tick++ }.padding(vertical = 8.dp)) {
                        Text(label, fontWeight = FontWeight.Medium); Line1(pkg, T.Small, K.Muted)
                    }
                }
            }
        } },
        confirmButton = { TextButton(onClick = dismiss) { Text("Kapat", color = K.Accent) } })
}
