package com.kasa.merkez

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val GB = 1024L * 1024 * 1024

@Composable
fun ScreenTitle(label: String, title: String, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.padding(top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Label(label, K.Accent); Text(title, style = T.H) }
        trailing()
    }
}

// ============================ Kasa sekmesi: depo + veri kasası + taşıma ============================
@Composable
fun VaultScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val d = Store.data
    var pass by remember { mutableStateOf(false) }
    var move by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf<String?>(null) }
    val scan = rememberLauncherForActivityResult(ScanContract()) { r -> r.contents?.let { importing = it } }
    val ready = Vault.ready()

    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp)) {
        item {
            ScreenTitle("Özel depo", "Kasa")
            // Depo kullanım göstergesi
            Hero(Modifier.fillMaxWidth()) {
                Label("${Sync.owner()}/${d.settings.repo}", K.Accent)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(mb(d.vaultBytes), style = T.H, fontSize = 30.sp)
                    Text("  / 1 GB önerilen sınır", style = T.Small, color = K.Muted, modifier = Modifier.padding(bottom = 6.dp))
                }
                val frac = (d.vaultBytes.toFloat() / GB).coerceIn(0f, 1f)
                Box(Modifier.fillMaxWidth().padding(top = 10.dp).height(10.dp).clip(Sh.Chip).background(K.Line)) {
                    Box(Modifier.fillMaxWidth(frac.coerceAtLeast(0.01f)).fillMaxHeight().clip(Sh.Chip).background(if (frac > 0.85f) androidx.compose.ui.graphics.Brush.linearGradient(listOf(K.Warn, K.Red)) else K.Glow))
                }
                val n = d.remote.sumOf { it.vault.size }
                Text("$n APK sürümü · ${d.backups.size} şifreli veri yedeği · uygulama başına en yeni 4 sürüm tutulur", style = T.Small, color = K.Muted, modifier = Modifier.padding(top = 8.dp))
                if (!Token.has) Text("Kasa bağlı değil → Ayarlar'dan GitHub anahtarını ekle", color = K.Warn, style = T.Small, modifier = Modifier.padding(top = 8.dp).clickable { Ui.tab = 4 })
            }
            // Veri kasası
            Label("Uygulama verisi yedeği", modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
            Card(Modifier.fillMaxWidth(), accent = if (ready) K.Accent else null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (ready) Icons.Rounded.LockOpen else Icons.Rounded.Lock, null, tint = if (ready) K.Accent else K.Muted)
                    Column(Modifier.padding(start = 10.dp).weight(1f)) {
                        Text(if (ready) "Veri kasası açık" else if (d.vaultSalt.isNotBlank()) "Veri kasası kilitli" else "Veri kasası kurulmadı", fontWeight = FontWeight.Bold)
                        Text("AES-256-GCM · anahtar tek parolandan Argon2id ile türetilir; GitHub dahil kimse okuyamaz.", style = T.Small, color = K.Muted)
                    }
                }
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!ready) GlowButton(if (d.vaultSalt.isBlank()) "Parola belirle" else "Kilidi aç", Modifier.weight(1f)) { pass = true }
                    else {
                        GlowButton("Hepsini yedekle", Modifier.weight(1f)) { scope.launch {
                            val errs = Store.apps().filter { Installed.hasBridge(ctx, it.pkg) }.mapNotNull { a -> Vault.backupApp(ctx, a)?.let { "${a.name}: $it" } }
                            Ui.msg = if (errs.isEmpty()) "Bütün verilerin şifreli olarak yedeklendi." else errs.joinToString("\n")
                        } }
                        GhostButton("Kilitle") { Vault.lock(); Ui.tick++ }
                    }
                }
            }
        }
        // Yedek takvimi
        item { Label("Yedek takvimi · son ${d.settings.keepBackups} yedek tutulur", modifier = Modifier.padding(top = 22.dp, bottom = 8.dp)) }
        items(Store.apps().filter { it.pkg != ctx.packageName }, key = { "bp" + it.pkg }) { a ->
            val bridge = remember(a.pkg, Ui.tick) { Installed.hasBridge(ctx, a.pkg) }
            val plan = d.settings.backupPlan[a.pkg] ?: "off"
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(Sh.Card).background(K.Surface).border(1.dp, K.Line, Sh.Card).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                AppGlyph(a, 34.dp)
                Column(Modifier.padding(start = 10.dp).weight(1f)) {
                    Line1(a.name, weight = FontWeight.SemiBold)
                    Text(if (!bridge) "Veri köprüsü yok" else d.lastBackup[a.pkg]?.let { "Son yedek ${ago(it)}" } ?: "Henüz yedek yok", style = T.Small, color = K.Muted)
                }
                if (bridge) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("off" to "Kapalı", "daily" to "Günlük", "weekly" to "Haftalık").forEach { (k, l) ->
                        Text(l, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (plan == k) K.Bg else K.Muted,
                            modifier = Modifier.clip(Sh.Chip).background(if (plan == k) K.Accent else K.Surface2).clickable {
                                Store.settings { it.copy(backupPlan = it.backupPlan + (a.pkg to k)) }; Sync.schedule(ctx)
                            }.padding(horizontal = 8.dp, vertical = 5.dp))
                    }
                }
            }
        }
        item {
            Label("Yeni telefona taşı", modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
            Card(Modifier.fillMaxWidth()) {
                Text("Eski telefonda QR'ı göster, yeni telefonda okut ve parolanı gir: bütün uygulamalar sırayla kurulur, verileri geri gelir.", style = T.Small, color = K.Muted)
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton("QR göster", Modifier.weight(1f)) { if (!ready) Ui.msg = "Önce veri kasasının kilidini aç." else confirmThen("Taşıma kodunu göster") { move = true } }
                    GhostButton("QR okut", Modifier.weight(1f)) { scan.launch(ScanOptions().setPrompt("Eski telefondaki Kasa taşıma kodunu okut").setBeepEnabled(false).setOrientationLocked(false)) }
                }
                Move.step?.let { s ->
                    Text(s, color = K.Accent, modifier = Modifier.padding(top = 10.dp))
                    LinearProgressIndicator(progress = { if (Move.total == 0) 0f else Move.doneCount.toFloat() / Move.total }, Modifier.fillMaxWidth().padding(top = 6.dp), color = K.Accent, trackColor = K.Line)
                }
            }
        }
        if (d.backups.isNotEmpty()) {
            item { Label("Son veri yedekleri", modifier = Modifier.padding(top = 22.dp, bottom = 8.dp)) }
            items(d.backups.sortedByDescending { it.at }.take(12), key = { "b" + it.assetId }) { b ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.EnhancedEncryption, null, tint = K.Cyan, modifier = Modifier.size(18.dp))
                    Text("  ${Store.app(b.pkg)?.name ?: b.pkg}", fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text("${dayMonth(b.at)} ${hm(b.at)} · ${mb(b.size)}", style = T.Small, color = K.Muted)
                }
            }
        }
    }
    if (pass) PasswordDialog(d.vaultSalt.isBlank(), { pass = false }) { pw ->
        scope.launch { val e = if (d.vaultSalt.isBlank()) Vault.setup(ctx, pw) else Vault.unlock(ctx, pw); pass = false; Ui.msg = e ?: "Veri kasası hazır."; Ui.tick++ }
    }
    if (move) {
        val payload = remember { Vault.movePayload() }
        AlertDialog(onDismissRequest = { move = false }, containerColor = K.Surface, title = { Text("Yeni telefona taşı") },
            text = { Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (payload != null) Image(remember { Vault.qr(payload, 640).asImageBitmap() }, "Taşıma QR", Modifier.size(240.dp).clip(Sh.Card))
                Text("Kod GitHub anahtarını yalnızca parolanla açılabilen şifreli biçimde taşır.", style = T.Small, color = K.Muted, modifier = Modifier.padding(top = 10.dp))
            } }, confirmButton = { TextButton(onClick = { move = false }) { Text("Kapat", color = K.Accent) } })
    }
    importing?.let { code ->
        PasswordDialog(false, { importing = null }) { pw ->
            scope.launch {
                val e = Vault.importMove(code, pw); importing = null
                if (e != null) { Ui.msg = e; return@launch }
                val errs = Move.run(ctx)
                Ui.msg = if (errs.isEmpty()) "Taşıma tamamlandı: uygulamalar kuruldu, veriler geri yüklendi." else "Taşıma bitti; sorunlar:\n" + errs.joinToString("\n")
                Ui.tick++
            }
        }
    }
}

@Composable
fun PasswordDialog(create: Boolean, dismiss: () -> Unit, done: (CharArray) -> Unit) {
    var p1 by remember { mutableStateOf("") }; var p2 by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val ok = p1.length >= 8 && (!create || p1 == p2)
    AlertDialog(onDismissRequest = { if (!busy) dismiss() }, containerColor = K.Surface, title = { Text(if (create) "Tek parola belirle" else "Kasa parolası") },
        text = { Column {
            if (create) Text("Bu parola unutulursa yedekler açılamaz. En az 8 karakter.", style = T.Small, color = K.Warn)
            OutlinedTextField(p1, { p1 = it }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Parola") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
            if (create) OutlinedTextField(p2, { p2 = it }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Tekrar") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
            if (busy) Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = K.Accent); Text("  Argon2id anahtar türetiliyor…", style = T.Small) }
        } },
        confirmButton = { TextButton(enabled = ok && !busy, onClick = { busy = true; done(p1.toCharArray()) }) { Text("Tamam", color = if (ok) K.Accent else K.Muted) } },
        dismissButton = { TextButton(enabled = !busy, onClick = dismiss) { Text("Vazgeç") } })
}

// ============================ 03 Sağlık paneli ============================
@Composable
fun HealthScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val t = Ui.tick
    val d = Store.data
    val sc = remember(t, d) { Eco.score(ctx) }
    var crash by remember { mutableStateOf<Crash?>(null) }
    var crashApp by remember { mutableStateOf<String?>(null) }
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp)) {
        item {
            ScreenTitle("Ekosistem", "Sağlık")
            Hero(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Ring(sc.value / 100f, 104.dp, 11.dp, color = if (sc.value >= 80) K.Glow else androidx.compose.ui.graphics.Brush.linearGradient(listOf(K.Warn, K.Red))) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("${sc.value}", style = T.Num, fontSize = 36.sp); Text("/ 100", style = T.Small, color = K.Muted) }
                    }
                    Column(Modifier.padding(start = 16.dp)) {
                        Label("Sağlık puanı", K.Accent)
                        Text(when { sc.value >= 90 -> "Mükemmel"; sc.value >= 75 -> "İyi"; sc.value >= 50 -> "Dikkat"; else -> "Sorunlu" }, style = T.Title, fontSize = 20.sp)
                        Text("${sc.okApps}/${sc.installed} uygulama sorunsuz", style = T.Small, color = K.Muted)
                        if (d.scoreHistory.size >= 2) Spark(d.scoreHistory, Modifier.padding(top = 8.dp).width(130.dp).height(28.dp))
                    }
                }
            }
            // Kutucuklar
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val diff = sc.crashes7 - sc.crashesPrev7
                Tile("Çökme · 7 gün", "${sc.crashes7}", if (diff < 0) "${-diff} azaldı" else if (diff > 0) "$diff arttı" else "değişmedi", if (sc.crashes7 == 0) K.Accent else K.Red, Modifier.weight(1f))
                Tile("Depo", mb(d.vaultBytes), "%${(d.vaultBytes * 100 / GB)} dolu", K.Cyan, Modifier.weight(1f))
            }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val last = d.lastBackup.values.maxOrNull() ?: 0
                Tile("Veri yedeği", if (last == 0L) "—" else ago(last), if (sc.staleBackups > 0) "${sc.staleBackups} gecikmiş" else "zamanında", if (sc.staleBackups > 0) K.Warn else K.Accent, Modifier.weight(1f))
                val ok = d.builds.count { it.conclusion == "success" }
                Tile("Derlemeler", if (d.builds.isEmpty()) "—" else "$ok/${d.builds.size}", if (d.builds.any { it.conclusion == "failure" }) "başarısız var" else "yeşil", if (d.builds.any { it.conclusion == "failure" }) K.Red else K.Accent, Modifier.weight(1f))
            }
            // Dikkat isteyenler
            val attention = sc.perms.size + (if (sc.outdated > 0) 1 else 0)
            Label("Dikkat isteyenler · $attention", modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
            if (attention == 0) Card(Modifier.fillMaxWidth(), pad = 12.dp) { Text("✓ Bütün izinler yerinde, uygulamalar güncel.", color = K.Accent) }
            if (sc.outdated > 0) Fix(Icons.Rounded.SystemUpdate, "${sc.outdated} uygulama güncel değil", "Eski sürümler puanı düşürür", "Güncelle") { scope.launch { updateAll(ctx) } }
        }
        items(sc.perms, key = { it.pkg + it.title }) { p -> Fix(Icons.Rounded.Warning, "${p.app} · ${p.title}", p.why, "Düzelt") { runCatching { ctx.startActivity(p.fix.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } } }
        item {
            Label("Çökme raporları", modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
            if (d.crashes.isEmpty()) Text("Hiç çökme yok. Kasa SDK'lı uygulamalar çöktüğünde rapor burada toplanır" + if (d.settings.crashIssues) " ve özel depoda issue olarak açılır." else ".", style = T.Small, color = K.Muted)
        }
        if (d.crashes.isNotEmpty()) item {
            val byApp = d.crashes.groupBy { it.pkg }.toList().sortedByDescending { (_, l) -> l.sumOf { it.count } }
            androidx.compose.foundation.layout.FlowRow(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("Tümü · ${d.crashes.sumOf { it.count }}", crashApp == null) { crashApp = null }
                byApp.forEach { (p, l) -> Chip("${Store.app(p)?.name ?: p.substringAfterLast('.')} · ${l.sumOf { it.count }}", crashApp == p) { crashApp = if (crashApp == p) null else p } }
            }
            crashApp?.let { p ->
                val l = d.crashes.filter { it.pkg == p }
                val last = l.maxOf { it.at }
                Text("${l.size} farklı hata · son çökme ${ago(last)} · en çok: ${l.maxByOrNull { it.count }?.let { Eco.signature(it.trace) } ?: "-"}", style = T.Small, color = K.Muted, modifier = Modifier.padding(bottom = 6.dp))
            }
        }
        items(d.crashes.filter { crashApp == null || it.pkg == crashApp }.take(50), key = { "c" + it.id }) { c ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(Sh.Card).background(K.Surface).border(1.dp, K.Line, Sh.Card).clickable { crash = c }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.BugReport, null, tint = K.Red)
                Column(Modifier.padding(start = 10.dp).weight(1f)) {
                    Line1("${Store.app(c.pkg)?.name ?: c.pkg} ${c.ver}${if (c.count > 1) " · ${c.count}×" else ""}", weight = FontWeight.SemiBold)
                    Line1(Eco.signature(c.trace), T.Small, K.Muted)
                }
                Text(if (c.issue > 0) "#${c.issue}" else ago(c.at), style = T.Small, color = if (c.issue > 0) K.Accent else K.Muted)
            }
        }
        item { EcoMapSection(); KopruSection(); StorageSummary() }
        item {
            Label("GitHub Actions", modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
            if (d.builds.isEmpty()) Text("Depolarda henüz derleme iş akışı çalışmadı.", style = T.Small, color = K.Muted)
        }
        items(d.builds, key = { "ci" + it.repo }) { b ->
            Row(Modifier.fillMaxWidth().clip(Sh.Card).clickable { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(b.url))) }.padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Dot(when { b.status != "completed" -> K.Cyan; b.conclusion == "success" -> K.Accent; else -> K.Red }, 10.dp)
                Text("  ${b.repo}", fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                Text(when { b.status != "completed" -> "çalışıyor"; b.conclusion == "success" -> "başarılı · ${b.seconds / 60} dk ${b.seconds % 60} sn"; else -> b.conclusion }, style = T.Small, color = K.Muted)
            }
        }
    }
    crash?.let { c ->
        AlertDialog(onDismissRequest = { crash = null }, containerColor = K.Surface, title = { Text("${Store.app(c.pkg)?.name ?: c.pkg} ${c.ver}") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("${dayMonth(c.at)} ${hm(c.at)} · ${c.thread} · ${c.count} kez", style = T.Small, color = K.Muted)
                Text(c.trace, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()))
            } },
            confirmButton = { if (c.issueUrl.isNotBlank()) TextButton(onClick = { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(c.issueUrl))) }) { Text("Issue #${c.issue}", color = K.Accent) }
                else TextButton(onClick = { scope.launch { withContext(Dispatchers.IO) { Eco.pushCrashes(ctx) }; crash = null } }) { Text("Issue aç", color = K.Accent) } },
            dismissButton = { TextButton(onClick = { Store.update { d -> d.copy(crashes = d.crashes.filter { it.id != c.id }) }; crash = null }) { Text("Sil", color = K.Red) } })
    }
}

@Composable
fun Tile(label: String, value: String, sub: String, color: Color, modifier: Modifier) {
    Card(modifier, pad = 14.dp) {
        Label(label)
        Text(value, fontFamily = InterDisplay, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        Text(sub, style = T.Small, color = color)
    }
}

@Composable
fun Fix(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(Sh.Card).background(K.Surface).border(1.dp, K.Warn.copy(alpha = 0.3f), Sh.Card).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = K.Warn)
        Column(Modifier.padding(start = 10.dp).weight(1f)) { Text(title, fontWeight = FontWeight.SemiBold); Text(sub, style = T.Small, color = K.Muted) }
        Text(action, fontWeight = FontWeight.Bold, color = K.Bg, modifier = Modifier.clip(Sh.Chip).background(K.Accent).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp))
    }
}

@Composable
fun Spark(v: List<Int>, modifier: Modifier) {
    Canvas(modifier) {
        val mx = 100f; val mn = (v.min() - 5).coerceAtLeast(0).toFloat()
        val pts = v.mapIndexed { i, x -> Offset(i * size.width / (v.size - 1), size.height - (x - mn) / (mx - mn).coerceAtLeast(1f) * size.height) }
        for (i in 1 until pts.size) drawLine(K.Accent, pts[i - 1], pts[i], 2.5.dp.toPx(), StrokeCap.Round)
    }
}

// ============================ Günlük — değişiklik akışı ============================
@Composable
fun LogScreen() {
    var filter by remember { mutableStateOf<String?>(null) }
    val d = Store.data
    val log = d.log.filter { filter == null || it.pkg == filter }
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp)) {
        item {
            ScreenTitle("Değişiklik akışı", "Günlük") { if (d.log.isNotEmpty()) TextButton(onClick = { Store.update { it.copy(log = emptyList()) } }) { Text("Temizle", color = K.Muted) } }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Tümü", filter == null) { filter = null }
                Store.apps().filter { a -> d.log.any { it.pkg == a.pkg } }.forEach { a -> Chip(a.name, filter == a.pkg) { filter = a.pkg } }
            }
            // Sürüm notları akışı: son yayımlanan sürümler
            val feed = Store.apps().mapNotNull { a -> Store.remote(a.pkg)?.all?.firstOrNull()?.let { a to it } }.filter { filter == null || it.first.pkg == filter }.sortedByDescending { it.second.date }.take(6)
            if (feed.isNotEmpty()) {
                Label("Yeni sürümler", modifier = Modifier.padding(top = 6.dp, bottom = 8.dp))
                feed.forEach { (a, r) ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), pad = 12.dp, onClick = { Ui.detail = a.pkg }) {
                        Row(verticalAlignment = Alignment.CenterVertically) { AppGlyph(a, 28.dp); Text("  ${a.name} ${r.version}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); Text(fmtDate(r.date), style = T.Small, color = K.Muted) }
                        val notes = r.notes.lines().map { it.trim().trimStart('-', '*', '•', '#', ' ') }.filter { it.isNotBlank() && !it.contains("SHA-256") }.take(3)
                        notes.forEach { Text("• $it", style = T.Small, color = K.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
                Label("Olaylar", modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
            }
            if (log.isEmpty()) Text("Henüz kayıt yok.", color = K.Muted)
        }
        items(log.take(300), key = { it.at.toString() + it.text.hashCode() }) { e ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(18.dp).padding(top = 5.dp)) { Dot(if (e.ok) K.Accent else K.Red, 8.dp) }
                Column(Modifier.weight(1f)) {
                    Text(e.text, fontSize = 14.sp)
                    Text("${dayMonth(e.at)} ${hm(e.at)}", style = T.Small, color = K.Muted)
                }
            }
        }
    }
}

// ============================ Ayarlar ============================
@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = Store.s
    var tok by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 40.dp)) {
        ScreenTitle("Kasa 2.0", "Ayarlar")
        Label("Sen", modifier = Modifier.padding(bottom = 8.dp))
        Card(Modifier.fillMaxWidth()) {
            var nm by remember { mutableStateOf(s.userName) }
            Text("Adın bütün uygulamalarda görünür (Rota, Nüsha, Seyir, İz, Kadraj, Çevir Bak).", style = T.Small, color = K.Muted)
            OutlinedTextField(nm, { v -> nm = v.take(24); Store.settings { it.copy(userName = nm.trim()) } }, Modifier.fillMaxWidth().padding(top = 8.dp),
                placeholder = { Text("Adın") }, singleLine = true)
        }
        Label("GitHub kasası", modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
        Card(Modifier.fillMaxWidth()) {
            if (Token.has) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VerifiedUser, null, tint = K.Accent)
                    Column(Modifier.padding(start = 10.dp).weight(1f)) { Text("Bağlı: ${Token.login ?: "denetleniyor…"}", fontWeight = FontWeight.Bold); Text("Özel depo: ${s.repo}", style = T.Small, color = K.Muted) }
                    TextButton(onClick = { confirmThen("GitHub bağlantısını kaldır") { Token.set(null); Ui.tick++ } }) { Text("Çıkış", color = K.Red) }
                }
            } else {
                Text("repo yetkili bir \"classic\" kişisel erişim anahtarı yapıştır. Anahtar telefonda Android Keystore ile şifreli saklanır.", style = T.Small, color = K.Muted)
                OutlinedTextField(tok, { tok = it.trim() }, Modifier.fillMaxWidth().padding(top = 8.dp), placeholder = { Text("ghp_…") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlowButton(if (busy) "Bağlanıyor…" else "Bağla", Modifier.weight(1f), enabled = tok.length > 20 && !busy) {
                        busy = true; Token.set(tok)
                        scope.launch { runCatching { withContext(Dispatchers.IO) { Sync.connect() } }.onFailure { Token.set(null); Ui.msg = it.message }.onSuccess { tok = ""; Ui.msg = "Kasa bağlandı: $it"; runCatching { Sync.run(ctx) } }; busy = false; Ui.tick++ }
                    }
                    GhostButton("Anahtar oluştur") { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/settings/tokens/new?scopes=repo&description=Kasa%20telefon"))) }
                }
            }
        }
        Label("Akıllı kurulum", modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
        Card(Modifier.fillMaxWidth(), pad = 0.dp) {
            Toggle("Otomatik kurulum", "${Sync.nightLabel()} · şarjda ve Wi-Fi'de, onay gerekmeyenler sessizce", s.nightInstall) { v -> Store.settings { it.copy(nightInstall = v) }; Sync.schedule(ctx) }
            if (s.nightInstall) Row(Modifier.padding(horizontal = 14.dp).padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("Hemen", s.nightHour == 0) { Store.settings { it.copy(nightHour = 0) }; Sync.schedule(ctx) }
                listOf(1, 2, 3, 4).forEach { h -> Chip("%02d:00".format(h), s.nightHour == h) { Store.settings { it.copy(nightHour = h) }; Sync.schedule(ctx) } }
            }
            Toggle("Biyometrik kurulum onayı", "Kurma, düşürme ve silme parmak izi ister", s.bioConfirm) { v -> Store.settings { it.copy(bioConfirm = v) } }
            Toggle("Açılış testi", "Kurulumdan sonra uygulamanın sorunsuz açıldığı denetlenir", s.healthTest) { v -> Store.settings { it.copy(healthTest = v) } }
            Toggle("Otomatik geri dönüş", "Açılış testi başarısızsa önceki sürüm ve verileri geri gelir", s.autoRollback) { v -> Store.settings { it.copy(autoRollback = v) } }
        }
        Label("Eşitleme", modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
        Card(Modifier.fillMaxWidth(), pad = 0.dp) {
            Toggle("Arka planda denetle", "3 saatte bir", s.autoSync) { v -> Store.settings { it.copy(autoSync = v) }; Sync.schedule(ctx) }
            Toggle("Yeni sürümleri kasaya kopyala", "Herkese açık sürümler özel depoda da saklanır", s.autoMirror) { v -> Store.settings { it.copy(autoMirror = v) } }
            Toggle("Yüklü sürümleri yedekle", "Telefondaki APK kasada yoksa yüklenir", s.backupInstalled) { v -> Store.settings { it.copy(backupInstalled = v) } }
            Toggle("Yalnızca Wi-Fi", null, s.wifiOnly) { v -> Store.settings { it.copy(wifiOnly = v) } }
            Toggle("Güncelleme bildirimi", null, s.notifyUpdates) { v -> Store.settings { it.copy(notifyUpdates = v) } }
            Toggle("Çökmeleri issue yap", "Özel depoda otomatik GitHub issue açılır", s.crashIssues) { v -> Store.settings { it.copy(crashIssues = v) } }
            Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Tutulacak veri yedeği", modifier = Modifier.weight(1f))
                listOf(3, 7, 14).forEach { n -> Spacer(Modifier.width(6.dp)); Chip("$n", s.keepBackups == n) { Store.settings { it.copy(keepBackups = n) } } }
            }
        }
        Label("Ekosistem", modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
        Card(Modifier.fillMaxWidth(), pad = 0.dp) {
            Toggle("Ekosistem teması", "Bütün uygulamalar aynı açık/koyu modu ve vurgu rengini kullanır", s.ecoTheme) { v -> Store.settings { it.copy(ecoTheme = v) } }
            if (s.ecoTheme) {
                Row(Modifier.padding(horizontal = 14.dp).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("system" to "Sistem", "dark" to "Koyu", "light" to "Açık").forEach { (k, l) -> Chip(l, s.ecoMode == k) { Store.settings { it.copy(ecoMode = k) } } }
                }
                Row(Modifier.padding(horizontal = 14.dp).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(0L, 0xFF34D399, 0xFF38BDF8, 0xFFA78BFA, 0xFFF7955F, 0xFFFF7A45, 0xFF4F46E5).forEach { c ->
                        Box(Modifier.size(30.dp).clip(Sh.Chip).background(if (c == 0L) K.Surface2 else Color(c)).border(2.dp, if (s.ecoAccent == c) K.Ink else Color.Transparent, Sh.Chip).clickable { Store.settings { it.copy(ecoAccent = c) } }, contentAlignment = Alignment.Center) {
                            if (c == 0L) Text("A", fontSize = 12.sp, color = K.Muted)
                        }
                    }
                }
                Text("\"A\" = her uygulama kendi rengini korur.", style = T.Small, color = K.Muted, modifier = Modifier.padding(horizontal = 14.dp).padding(bottom = 10.dp))
            }
            Toggle("Kasa Kimlik · ortak kilit", if (Auth.available(ctx)) "Kilitli uygulamalar tek parmak iziyle Kasa üzerinden açılır" else "Bu telefonda biyometri ya da ekran kilidi yok", s.kimlik) { v ->
                if (v) Auth.prompt(Ui.act, "Kasa Kimlik'i aç", "Ortak kilit", { Store.settings { it.copy(kimlik = true) } }) else Store.settings { it.copy(kimlik = false) }
            }
        }
        Label("Görünüm ve erişilebilirlik", modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
        Card(Modifier.fillMaxWidth(), pad = 0.dp) {
            Toggle("Azaltılmış hareket", "Geçiş animasyonları kapanır", s.reduceMotion) { v -> Store.settings { it.copy(reduceMotion = v) } }
        }
        Label("Hakkında", modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
        Card(Modifier.fillMaxWidth()) {
            Text("Kasa ${Installed.version(ctx, ctx.packageName)}", fontWeight = FontWeight.Bold)
            Text("Uygulamalarımın güncelleme merkezi, özel APK kasası ve ekosistem sağlığı. Ana ekrana widget ve hızlı ayarlara \"Kasa\" kutucuğu eklenebilir.", style = T.Small, color = K.Muted)
        }
    }
}
