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
import androidx.compose.ui.draw.drawBehind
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

/** Sürükle-bırak sıralama ve grup değiştirme. */
@Composable
fun ReorderList(apps: List<AppDef>) {
    val list = remember { mutableStateListOf<AppDef>().apply { addAll(apps) } }
    var dragging by remember { mutableStateOf<String?>(null) }
    var dy by remember { mutableFloatStateOf(0f) }
    val rowPx = with(LocalDensity.current) { 64.dp.toPx() }
    Column {
        list.forEach { a ->
            val me = dragging == a.pkg
            Row(Modifier.fillMaxWidth().height(64.dp).zIndex(if (me) 1f else 0f).graphicsLayer { translationY = if (me) dy else 0f; scaleX = if (me) 1.02f else 1f; scaleY = if (me) 1.02f else 1f }
                .padding(vertical = 3.dp).clip(Sh.Card).background(if (me) K.Surface2 else K.Surface).border(1.dp, if (me) K.Accent else K.Line, Sh.Card).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Ikon(a, 40.dp)
                Text(a.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp).weight(1f))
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

// ============================ 02 Uygulama ayrıntısı ve sürüm çizelgesi ============================
@Composable
fun AppDetail(a: AppDef) {
    val ctx = LocalContext.current
    val scope = Is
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
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) { GeriDugmesi(); Spacer(Modifier.weight(1f)); IconButton(onClick = { share = true }) { Icon(Icons.Rounded.QrCode2, "APK paylaş", tint = K.Ink) } }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Ikon(a, 112.dp, t); Text(a.name, style = T.H, fontSize = 32.sp, modifier = Modifier.padding(top = 14.dp))
                Yazi(if (iv == null) (if (top != null) "${top.version} hazır" else "Yüklü değil") else if (top != null && newer(top.version, iv)) "$iv yüklü, ${top.version} hazır" else "$iv yüklü, en yenisi bu", 17, K.Accent)
                Yazi(listOfNotNull(if (size > 0) mb(size) else null, if (cert != null) (if (cert in TRUSTED) "imza eşleşiyor" else "farklı imza") else null).joinToString(), 15, if (cert != null && cert !in TRUSTED) K.Warn else K.Muted)
            }
            if (top != null && (iv == null || newer(top.version, iv))) GlowButton("${top.version}'${if (top.version.last().isDigit() && top.version.last() in "13450") "i" else "ı"} ${if (iv == null) "yükle" else "kur"} · ${mb(top.size)}", Modifier.fillMaxWidth().padding(top = 16.dp), icon = { Icon(Icons.Rounded.Download, null) }) { startInstall(ctx, a, top) }
            else if (iv != null && a.pkg != ctx.packageName) GlowButton("Aç", Modifier.fillMaxWidth().padding(top = 16.dp)) { ctx.packageManager.getLaunchIntentForPackage(a.pkg)?.let { ctx.startActivity(it) } }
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
            val sira = rels.indexOf(r)
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).drawBehind { val x = 11.dp.toPx(); if (sira < rels.lastIndex) drawLine(K.Line, androidx.compose.ui.geometry.Offset(x, 22.dp.toPx()), androidx.compose.ui.geometry.Offset(x, this.size.height + 14.dp.toPx()), 2.dp.toPx()) }, verticalAlignment = Alignment.Top) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(22.dp).padding(top = 4.dp)) {
                    Dot(if (isIn) K.Kehribar else if (iv != null && newer(r.version, iv)) K.Accent else K.Dolap, 16.dp)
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
            Card(Modifier.fillMaxWidth().padding(top = 14.dp)) {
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
