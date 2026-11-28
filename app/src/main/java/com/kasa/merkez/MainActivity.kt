package com.kasa.merkez

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

object Ui {
    var tick by mutableIntStateOf(0)
    var tab by mutableIntStateOf(0)
    var detail by mutableStateOf<String?>(null)
    var msg by mutableStateOf<String?>(null)
    var group by mutableStateOf("Tümü")
    var reorder by mutableStateOf(false)
    var updatingAll by mutableStateOf(false)
    lateinit var act: FragmentActivity
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ui.act = this
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        Store.init(this)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        Sync.schedule(this)
        handle(intent)
        setContent {
            KasaTheme {
                Box(Modifier.fillMaxSize().background(K.Bg)) {
                    Scaffold(containerColor = K.Bg, bottomBar = { BottomNav() }) { pad ->
                        Box(Modifier.padding(pad).statusBarsPadding()) {
                            val reduce = Store.s.reduceMotion
                            AnimatedContent(Ui.detail to Ui.tab, transitionSpec = { if (reduce) fadeIn(tween(0)) togetherWith fadeOut(tween(0)) else fadeIn(tween(220)) togetherWith fadeOut(tween(220)) }, label = "nav") { (d, t) ->
                                if (d != null) Store.app(d)?.let { AppDetail(it) } ?: run { Ui.detail = null }
                                else when (t) { 0 -> AppsScreen(); 1 -> VaultScreen(); 2 -> HealthScreen(); 3 -> LogScreen(); else -> SettingsScreen() }
                            }
                        }
                    }
                    Flows.current?.let { InstallSheet(it) }
                    Ui.msg?.let { m -> AlertDialog(onDismissRequest = { Ui.msg = null }, containerColor = K.Surface, text = { Text(m) }, confirmButton = { TextButton(onClick = { Ui.msg = null }) { Text("Tamam", color = K.Accent) } }) }
                }
                BackHandler(Ui.detail != null) { Ui.detail = null }
            }
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); handle(intent) }

    /** Diğer uygulamalar "beni güncelle" diye buraya yönlendirir (com.kasa.merkez.OPEN + pkg); widget "Güncelle"/"Denetle". */
    private fun handle(i: Intent?) {
        i ?: return
        i.getStringExtra("pkg")?.let { p -> Ui.tab = 0; if (Store.apps().any { it.pkg == p }) Ui.detail = p }
        when (i.action) {
            Widgets.UPDATE_ALL -> lifecycleScope.launch { updateAll(this@MainActivity) }
            "com.kasa.merkez.CHECK" -> lifecycleScope.launch { runCatching { Sync.run(this@MainActivity) }; Ui.tick++ }
        }
    }

    override fun onResume() {
        super.onResume(); Ui.tick++
        if (now() - Store.data.lastSync > 10 * 60_000L) lifecycleScope.launch { runCatching { Sync.run(this@MainActivity) }; Ui.tick++ }
    }
}

/** Biyometrik onay (ayarlanabilir) → işlem. */
fun confirmThen(title: String, action: () -> Unit) {
    if (!Store.s.bioConfirm) { action(); return }
    Auth.prompt(Ui.act, title, "Kurma, düşürme ve silme işlemleri onay ister", action)
}

/** Bekleyen bütün güncellemeleri sırayla kurar; Kasa kendisi en sonda. */
suspend fun updateAll(ctx: android.content.Context) {
    if (Ui.updatingAll) return
    val ups = Sync.pending(ctx).sortedBy { it.pkg == ctx.packageName }
    if (ups.isEmpty()) return
    Ui.updatingAll = true
    val go = kotlinx.coroutines.CompletableDeferred<Boolean>()
    confirmThen("${ups.size} güncellemeyi kur") { go.complete(true) }
    if (Store.s.bioConfirm && !Auth.available(ctx)) go.complete(true)
    kotlinx.coroutines.withTimeoutOrNull(120_000) { go.await() } ?: run { Ui.updatingAll = false; return }
    val errs = mutableListOf<String>()
    for (a in ups) {
        val r = Sync.latest(a.pkg) ?: continue
        val f = Flow(a, r, Installed.version(ctx, a.pkg)); Flows.current = f
        Sync.install(ctx, a, r, f)?.let { errs += "${a.name}: $it" }
        Ui.tick++
    }
    Ui.updatingAll = false
    if (errs.isNotEmpty()) Ui.msg = errs.joinToString("\n\n")
}

@Composable
fun BottomNav() {
    val items = listOf(Triple("Uygulamalar", Icons.Rounded.Apps, 0), Triple("Kasa", Icons.Rounded.Inventory2, 1), Triple("Sağlık", Icons.Rounded.MonitorHeart, 2), Triple("Günlük", Icons.Rounded.Timeline, 3), Triple("Ayarlar", Icons.Rounded.Tune, 4))
    Row(Modifier.fillMaxWidth().background(K.Surface).border(1.dp, K.Line).navigationBarsPadding().padding(horizontal = 6.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceAround) {
        items.forEach { (l, ic, i) -> NavItem(l, ic, Ui.tab == i && Ui.detail == null) { Ui.tab = i; Ui.detail = null } }
    }
}

@Composable
fun RowScope.NavItem(label: String, icon: ImageVector, sel: Boolean, onClick: () -> Unit) {
    Column(Modifier.weight(1f).clip(Sh.Card).clickable(onClick = onClick).padding(vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.clip(Sh.Card).background(if (sel) K.Accent.copy(alpha = 0.18f) else androidx.compose.ui.graphics.Color.Transparent).padding(horizontal = 16.dp, vertical = 4.dp)) {
            Icon(icon, label, tint = if (sel) K.Accent else K.Muted, modifier = Modifier.size(22.dp))
        }
        Text(label, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) K.Accent else K.Muted, modifier = Modifier.padding(top = 2.dp))
    }
}
