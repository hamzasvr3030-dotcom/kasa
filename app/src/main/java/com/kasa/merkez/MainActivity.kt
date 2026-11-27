package com.kasa.merkez

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

object K {
    val Bg = Color(0xFF080A10); val Surface = Color(0xFF11141D); val Surface2 = Color(0xFF1A1F2B); val Line = Color(0xFF262C3B)
    val Ink = Color(0xFFEDEFF5); val Muted = Color(0xFF8E96AB); val Gold = Color(0xFFF5B14C); val Green = Color(0xFF4ADE80); val Red = Color(0xFFF0606B); val Blue = Color(0xFF5B8CFF)
}

object Ui {
    var tick by mutableIntStateOf(0)      // yüklü uygulamalar değişince artar
    var sheet by mutableStateOf<String?>(null)
    var tab by mutableIntStateOf(0)
    var msg by mutableStateOf<String?>(null)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        Store.init(this)
        handle(intent)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        Sync.schedule(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = K.Gold, onPrimary = Color(0xFF2A1A00), background = K.Bg, onBackground = K.Ink, surface = K.Surface, surfaceVariant = K.Surface2,
                onSurface = K.Ink, onSurfaceVariant = K.Muted, outline = K.Line, surfaceContainer = K.Surface, surfaceContainerHigh = K.Surface2, surfaceContainerHighest = K.Surface2, error = K.Red)) {
                Box(Modifier.fillMaxSize().background(K.Bg)) {
                    Scaffold(containerColor = K.Bg, bottomBar = {
                        NavigationBar(containerColor = K.Surface) {
                            listOf(Icons.Rounded.Apps to "Uygulamalar", Icons.Rounded.CloudSync to "Kasa", Icons.Rounded.Settings to "Ayarlar").forEachIndexed { i, (ic, l) ->
                                NavigationBarItem(Ui.tab == i, { Ui.tab = i }, { Icon(ic, l) }, label = { Text(l) }, colors = NavigationBarItemDefaults.colors(indicatorColor = K.Gold, selectedIconColor = Color(0xFF2A1A00), selectedTextColor = K.Gold))
                            }
                        }
                    }) { pad -> Box(Modifier.padding(pad).statusBarsPadding()) { when (Ui.tab) { 0 -> AppsScreen(); 1 -> VaultScreen(); else -> SettingsScreen() } } }
                    Ui.sheet?.let { pkg -> Store.apps().firstOrNull { it.pkg == pkg }?.let { AppSheet(it) { Ui.sheet = null } } ?: run { Ui.sheet = null } }
                    Ui.msg?.let { m -> AlertDialog(onDismissRequest = { Ui.msg = null }, text = { Text(m) }, confirmButton = { TextButton(onClick = { Ui.msg = null }) { Text("Tamam") } }) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); handle(intent) }
    /** Diğer uygulamalar "beni güncelle" diye buraya yönlendirir: com.kasa.merkez.OPEN + pkg */
    private fun handle(i: Intent?) { i?.getStringExtra("pkg")?.let { p -> Ui.tab = 0; if (Store.apps().any { it.pkg == p }) Ui.sheet = p } }

    override fun onResume() {
        super.onResume(); Ui.tick++
        if (now() - Store.data.lastSync > 10 * 60_000L) lifecycleScope.launch { runCatching { Sync.run(this@MainActivity) }; Ui.tick++ }
    }
}

// ============================ Ortak ============================
@Composable
fun Card(modifier: Modifier = Modifier, pad: Dp = 16.dp, accent: Color? = null, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val sh = RoundedCornerShape(22.dp)
    Column(modifier.clip(sh).background(if (accent != null) Brush.linearGradient(listOf(accent.copy(alpha = 0.16f), K.Surface)) else Brush.linearGradient(listOf(K.Surface, K.Surface)))
        .border(1.dp, accent?.copy(alpha = 0.3f) ?: K.Line, sh).let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(pad), content = content)
}

@Composable
fun AppIcon(a: AppDef, size: Dp = 48.dp) {
    val ctx = LocalContext.current
    val bmp = remember(a.pkg, Ui.tick) { runCatching { ctx.packageManager.getApplicationIcon(a.pkg).toBitmap(128, 128).asImageBitmap() }.getOrNull() }
    if (bmp != null) Image(bmp, null, Modifier.size(size).clip(RoundedCornerShape(size / 4)))
    else Box(Modifier.size(size).clip(RoundedCornerShape(size / 4)).background(Brush.linearGradient(listOf(Color(a.color), Color(a.color).copy(alpha = 0.5f)))), contentAlignment = Alignment.Center) {
        Text(a.name.take(1), fontWeight = FontWeight.Black, fontSize = (size.value * 0.45f).sp, color = Color.White)
    }
}

fun ago(t: Long): String { if (t == 0L) return "hiç"; val m = (now() - t) / 60_000; return when { m < 1 -> "az önce"; m < 60 -> "$m dk önce"; m < 1440 -> "${m / 60} sa önce"; else -> "${m / 1440} gün önce" } }
fun mb(b: Long) = if (b <= 0) "" else "%.1f MB".format(b / 1048576.0)

// ============================ Uygulamalar ============================
@Composable
fun AppsScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val t = Ui.tick
    val apps = Store.apps()
    val d = Store.data
    val states = remember(t, d.remote) { apps.associate { it.pkg to Sync.state(ctx, it.pkg) } }
    val ups = apps.filter { states[it.pkg] == AppState.UPDATE }
    var busyAll by remember { mutableStateOf(false) }
    var add by remember { mutableStateOf(false) }
    LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 30.dp)) {
        item {
            Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Kasa", fontWeight = FontWeight.Black, fontSize = 30.sp)
                    Text(if (Jobs.syncing) "Eşitleniyor…" else "Son kontrol ${ago(d.lastSync)}", color = K.Muted, fontSize = 13.sp)
                }
                IconButton(onClick = { scope.launch { runCatching { Sync.run(ctx) }.onFailure { Ui.msg = it.message }; Ui.tick++ } }, enabled = !Jobs.syncing) {
                    if (Jobs.syncing) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) else Icon(Icons.Rounded.Refresh, "Şimdi denetle")
                }
            }
            Spacer(Modifier.height(12.dp))
            val inst = apps.count { states[it.pkg] == AppState.CURRENT || states[it.pkg] == AppState.UPDATE }
            Card(Modifier.fillMaxWidth(), accent = if (ups.isNotEmpty()) K.Gold else K.Green) {
                Text(if (ups.isEmpty()) "Her şey güncel ✓" else "${ups.size} güncelleme hazır", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("$inst/${apps.size} uygulama bağlı · " + (if (Token.has) "özel kasa: ${Store.s.repo}" else "özel kasa bağlı değil"), color = K.Muted, fontSize = 13.sp)
                if (ups.isNotEmpty()) Button(onClick = {
                    busyAll = true
                    scope.launch {
                        val errs = mutableListOf<String>()
                        // Kasa'nın kendisi en sona: kurulunca uygulama yeniden başlar
                        ups.sortedBy { it.pkg == ctx.packageName }.forEach { a -> Sync.latest(a.pkg)?.let { r -> Sync.install(ctx, a, r)?.let { errs += "${a.name}: $it" } }; Ui.tick++ }
                        busyAll = false; Ui.tick++
                        if (errs.isNotEmpty()) Ui.msg = errs.joinToString("\n\n")
                    }
                }, enabled = !busyAll, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(48.dp), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Rounded.SystemUpdate, null); Text("  Tümünü güncelle", fontWeight = FontWeight.Bold)
                }
                if (!Token.has) TextButton(onClick = { Ui.tab = 2 }) { Text("Özel kasayı bağla →") }
            }
            Text("Bağlı uygulamalar", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
        }
        items(apps.sortedBy { listOf(AppState.UPDATE, AppState.CURRENT, AppState.NOT_INSTALLED, AppState.UNAVAILABLE).indexOf(states[it.pkg]) }, key = { it.pkg }) { a -> AppRow(a, states[a.pkg] ?: AppState.UNAVAILABLE) }
        item { OutlinedButton(onClick = { add = true }, Modifier.fillMaxWidth().padding(top = 10.dp), shape = RoundedCornerShape(16.dp)) { Icon(Icons.Rounded.Add, null); Text("  Yüklü bir uygulamayı kasaya ekle") } }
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
    Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), pad = 12.dp, onClick = { Ui.sheet = a.pkg }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(a)
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(a.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text(when (st) {
                    AppState.UPDATE -> "$iv → ${l?.version}"; AppState.CURRENT -> "Sürüm $iv"
                    AppState.NOT_INSTALLED -> "Kasada ${l?.version} · ${mb(l?.size ?: 0)}"; AppState.UNAVAILABLE -> "Henüz yayın ya da yedek yok"
                }, color = K.Muted, fontSize = 13.sp)
                val vc = Store.remote(a.pkg)?.vault?.size ?: 0
                if (vc > 0) Text("☁ kasada $vc sürüm", color = K.Gold, fontSize = 12.sp)
            }
            if (job != null) Column(horizontalAlignment = Alignment.End) { Text(job, fontSize = 12.sp, color = K.Gold); prog?.let { LinearProgressIndicator(progress = { it }, Modifier.width(80.dp).padding(top = 4.dp)) } ?: CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) }
            else when (st) {
                AppState.UPDATE, AppState.NOT_INSTALLED -> Button(onClick = { scope.launch { Sync.install(ctx, a, l!!)?.let { Ui.msg = it }; Ui.tick++ } }, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 14.dp)) {
                    Text(if (st == AppState.UPDATE) "Güncelle" else "Yükle", fontWeight = FontWeight.Bold)
                }
                AppState.CURRENT -> if (a.pkg != ctx.packageName) TextButton(onClick = { ctx.packageManager.getLaunchIntentForPackage(a.pkg)?.let { ctx.startActivity(it) } }) { Text("Aç") }
                else -> {}
            }
        }
        Store.remote(a.pkg)?.error?.let { Text("⚠ $it", color = K.Red, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(a: AppDef, dismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val rem = Store.remote(a.pkg)
    val iv = remember(a.pkg, Ui.tick) { Installed.version(ctx, a.pkg) }
    var confirmOld by remember { mutableStateOf<Rel?>(null) }
    ModalBottomSheet(onDismissRequest = dismiss, containerColor = K.Surface) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 30.dp).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(a, 60.dp)
                Column(Modifier.padding(start = 14.dp)) {
                    Text(a.name, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                    Text(a.desc.ifBlank { a.pkg }, color = K.Muted, fontSize = 13.sp)
                    Text(if (iv != null) "Yüklü: $iv" else "Yüklü değil", color = if (iv != null) K.Green else K.Muted, fontSize = 13.sp)
                }
            }
            Jobs.status[a.pkg]?.let { Text(it, color = K.Gold, modifier = Modifier.padding(top = 10.dp)); Jobs.progress[a.pkg]?.let { p -> LinearProgressIndicator(progress = { p }, Modifier.fillMaxWidth().padding(top = 4.dp)) } }
            rem?.pub?.let { p ->
                Text("Yayımlanan son sürüm", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp, bottom = 6.dp))
                Card(Modifier.fillMaxWidth(), pad = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(p.version, fontWeight = FontWeight.SemiBold); Text(listOf(p.date, mb(p.size)).filter { it.isNotBlank() }.joinToString(" · "), color = K.Muted, fontSize = 12.sp) }
                        if (iv == null || newer(p.version, iv)) Button(onClick = { scope.launch { Sync.install(ctx, a, p)?.let { Ui.msg = it }; Ui.tick++ } }) { Text(if (iv == null) "Yükle" else "Güncelle") }
                    }
                    if (p.notes.isNotBlank()) Text(p.notes.trim().take(1200), color = K.Ink.copy(alpha = 0.8f), fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                }
            }
            Text("Kasadaki sürümler", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp, bottom = 6.dp))
            if (!Token.has) Text("Özel kasa bağlı değil. Ayarlar'dan GitHub anahtarını ekleyince her sürüm otomatik olarak kasaya kopyalanır.", color = K.Muted, fontSize = 13.sp)
            else if (rem?.vault.isNullOrEmpty()) Text("Kasada henüz yedek yok.", color = K.Muted, fontSize = 13.sp)
            rem?.vault?.forEach { v ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Inventory2, null, tint = K.Gold, modifier = Modifier.size(20.dp))
                    Column(Modifier.padding(start = 10.dp).weight(1f)) { Text(v.version + if (v.version == iv) "  (yüklü)" else "", fontWeight = FontWeight.Medium); Text(listOf(v.date, mb(v.size)).filter { it.isNotBlank() }.joinToString(" · "), color = K.Muted, fontSize = 12.sp) }
                    if (v.version != iv) TextButton(onClick = { if (iv != null && newer(iv, v.version)) confirmOld = v else scope.launch { Sync.install(ctx, a, v)?.let { Ui.msg = it }; Ui.tick++ } }) { Text(if (iv == null) "Yükle" else if (newer(v.version, iv)) "Güncelle" else "Geri dön") }
                }
            }
            Spacer(Modifier.height(14.dp))
            if (iv != null) OutlinedButton(onClick = { scope.launch { Sync.backupNow(ctx, a)?.let { Ui.msg = it } ?: run { Ui.msg = "${a.name} $iv kasaya kaydedildi ☁" } } }, Modifier.fillMaxWidth()) { Icon(Icons.Rounded.CloudUpload, null); Text("  Yüklü sürümü şimdi kasaya kaydet") }
            Row(Modifier.padding(top = 6.dp)) {
                if (iv != null && a.pkg != ctx.packageName) TextButton(onClick = { ctx.packageManager.getLaunchIntentForPackage(a.pkg)?.let { ctx.startActivity(it) } }) { Text("Aç") }
                if (iv != null) TextButton(onClick = { ctx.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${a.pkg}"))) }) { Text("Uygulama bilgisi") }
                a.repo?.let { r -> TextButton(onClick = { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/$OWNER/$r/releases"))) }) { Text("Sürüm sayfası") } }
            }
            if (a.pkg != ctx.packageName) TextButton(onClick = { Store.remove(a.pkg); dismiss() }) { Text("Kasa listesinden çıkar", color = K.Red) }
        }
    }
    confirmOld?.let { v ->
        AlertDialog(onDismissRequest = { confirmOld = null }, title = { Text("Eski sürüme dön?") },
            text = { Text("Android eski sürümün üstüne kurmaya izin vermez. ${a.name} ${v.version} için önce mevcut sürümü kaldırman gerekir — uygulamanın verileri silinir. Önce uygulamanın kendi yedeğini al.") },
            confirmButton = { TextButton(onClick = { confirmOld = null; ctx.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${a.pkg}"))) }) { Text("Kaldırma ekranını aç", color = K.Red) } },
            dismissButton = { TextButton(onClick = { confirmOld = null }) { Text("Vazgeç") } })
    }
}

@Composable
fun AddDialog(dismiss: () -> Unit) {
    val ctx = LocalContext.current
    var q by remember { mutableStateOf("") }
    val known = Store.apps().map { it.pkg }.toSet()
    val list = remember { Installed.userApps(ctx).filter { it.first !in known } }
    AlertDialog(onDismissRequest = dismiss, title = { Text("Kasaya uygulama ekle") },
        text = { Column {
            Text("Deposu olmayan uygulamalar (ör. Çevir Bak) telefondaki APK'leri yedeklenerek kasada tutulur.", color = K.Muted, fontSize = 13.sp)
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(vertical = 8.dp), placeholder = { Text("Ara") }, singleLine = true)
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(list.filter { q.isBlank() || it.second.contains(q, true) || it.first.contains(q, true) }) { (pkg, label) ->
                    Column(Modifier.fillMaxWidth().clickable { Store.addCustom(AppDef(pkg, label, null, 0xFF8E96AB, pkg, custom = true)); dismiss(); Ui.tick++ }.padding(vertical = 8.dp)) {
                        Text(label, fontWeight = FontWeight.Medium); Text(pkg, color = K.Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        } },
        confirmButton = { TextButton(onClick = dismiss) { Text("Kapat") } })
}

// ============================ Kasa (bulut) ============================
@Composable
fun VaultScreen() {
    val d = Store.data
    val total = d.remote.sumOf { it.vault.size }; val bytes = d.remote.sumOf { r -> r.vault.sumOf { it.size } }
    LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 30.dp)) {
        item {
            Text("Özel bulut", fontWeight = FontWeight.Black, fontSize = 30.sp, modifier = Modifier.padding(top = 14.dp))
            Text("Uygulamalarının APK'leri GitHub'daki özel deponda. Yeni sürüm çıkınca anında buraya kopyalanır; telefon değişse de hepsi tek dokunuşla geri gelir.", color = K.Muted, fontSize = 14.sp)
            Spacer(Modifier.height(14.dp))
            Card(Modifier.fillMaxWidth(), accent = if (Token.has) K.Gold else K.Red) {
                if (Token.has) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Cloud, null, tint = K.Gold, modifier = Modifier.size(36.dp))
                        Column(Modifier.padding(start = 12.dp)) { Text("${Token.login ?: OWNER}/${Store.s.repo}", fontWeight = FontWeight.Bold); Text("özel depo · $total APK · ${mb(bytes)}", color = K.Muted, fontSize = 13.sp) }
                    }
                } else { Text("Kasa bağlı değil", fontWeight = FontWeight.Bold); Text("Ayarlar → GitHub kasası", color = K.Muted, fontSize = 13.sp) }
            }
            Text("Etkinlik", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
            if (d.log.isEmpty()) Text("Henüz kayıt yok.", color = K.Muted)
        }
        items(d.log) { l ->
            Row(Modifier.padding(vertical = 6.dp)) {
                Icon(if (l.ok) Icons.Rounded.CheckCircle else Icons.Rounded.Error, null, tint = if (l.ok) K.Green else K.Red, modifier = Modifier.size(18.dp))
                Column(Modifier.padding(start = 10.dp)) { Text(l.text, fontSize = 14.sp); Text(ago(l.at), color = K.Muted, fontSize = 11.sp) }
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
    var repo by remember { mutableStateOf(s.repo) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 30.dp)) {
        Text("Ayarlar", fontWeight = FontWeight.Black, fontSize = 30.sp, modifier = Modifier.padding(top = 14.dp))
        Text("GitHub kasası", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
        Card(Modifier.fillMaxWidth()) {
            if (Token.has) {
                Text("✓ Bağlı: ${Token.login ?: "denetleniyor…"}", fontWeight = FontWeight.SemiBold, color = K.Green)
                LaunchedEffect(Unit) { if (Token.login == null) runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Sync.connect() } } }
                TextButton(onClick = { Token.set(null) }) { Text("Bağlantıyı kaldır", color = K.Red) }
            } else {
                Text("1. github.com → Settings → Developer settings → Personal access tokens → Tokens (classic) → Generate new token\n2. Kapsam olarak yalnızca \"repo\" seç\n3. Oluşan anahtarı buraya yapıştır", color = K.Muted, fontSize = 13.sp)
                TextButton(onClick = { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/settings/tokens/new?scopes=repo&description=Kasa"))) }) { Text("Anahtar oluşturma sayfasını aç") }
                OutlinedTextField(tok, { tok = it.trim() }, Modifier.fillMaxWidth(), label = { Text("GitHub anahtarı") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                Button(onClick = {
                    busy = true
                    scope.launch {
                        Token.set(tok)
                        val r = runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Sync.connect() } }
                        busy = false
                        r.onSuccess { tok = ""; Store.log("Kasa bağlandı: $it/${Store.s.repo}"); runCatching { Sync.run(ctx) } }.onFailure { Token.set(null); Ui.msg = "Bağlanılamadı: ${it.message}" }
                    }
                }, enabled = tok.length > 20 && !busy, modifier = Modifier.padding(top = 10.dp)) { Text(if (busy) "Bağlanıyor…" else "Bağla") }
            }
            OutlinedTextField(repo, { repo = it.filter { c -> c.isLetterOrDigit() || c == '-' || c == '_' } }, Modifier.fillMaxWidth().padding(top = 10.dp), label = { Text("Özel depo adı") }, singleLine = true)
            if (repo != s.repo && repo.isNotBlank()) TextButton(onClick = { Store.settings { it.copy(repo = repo) } }) { Text("Depo adını kaydet") }
            Text("Anahtar telefonda Android Keystore ile şifrelenir; yalnızca GitHub'a gönderilir.", color = K.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Text("Otomatik", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
        Card(Modifier.fillMaxWidth(), pad = 4.dp) {
            Tog("Arka planda denetle", "3 saatte bir ve uygulama açılınca", s.autoSync) { v -> Store.settings { it.copy(autoSync = v) }; Sync.schedule(ctx) }
            Tog("Yeni sürümleri anında kasaya kopyala", "Yayımlanan her APK özel depoya kaydedilir", s.autoMirror) { v -> Store.settings { it.copy(autoMirror = v) } }
            Tog("Yüklü uygulamaları yedekle", "Kasada olmayan yüklü sürümü telefondan yükler", s.backupInstalled) { v -> Store.settings { it.copy(backupInstalled = v) } }
            Tog("Yalnızca Wi-Fi", null, s.wifiOnly) { v -> Store.settings { it.copy(wifiOnly = v) } }
            Tog("Güncelleme bildirimi", null, s.notifyUpdates) { v -> Store.settings { it.copy(notifyUpdates = v) } }
        }
        Text("İzinler", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
        Card(Modifier.fillMaxWidth(), onClick = { Installer.askPermission(ctx) }) {
            val ok = remember(Ui.tick) { Installer.canInstall(ctx) }
            Text("Uygulama yükleme izni: " + if (ok) "verildi ✓" else "gerekli →", fontWeight = FontWeight.SemiBold, color = if (ok) K.Green else K.Gold)
            Text("Kasa'nın diğer uygulamaları kurup güncelleyebilmesi için.", color = K.Muted, fontSize = 13.sp)
        }
        Text("Kasa ${Installed.version(ctx, ctx.packageName)} · kendi güncellemesi de bu listeden yapılır.", color = K.Muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(20.dp))
    }
}

@Composable
fun Tog(title: String, sub: String?, v: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!v) }.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, fontWeight = FontWeight.Medium); if (sub != null) Text(sub, color = K.Muted, fontSize = 12.sp) }
        Switch(v, onChange)
    }
}
