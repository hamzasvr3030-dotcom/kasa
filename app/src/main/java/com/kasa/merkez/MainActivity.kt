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
    /** Açık alt sayfa: ayar, ayrinti, gunluk, kasa, saglik, sirala, cop. */
    var alt by mutableStateOf<String?>(null)
    var sira by mutableIntStateOf(0)
    var toplam by mutableIntStateOf(0)
    var detail by mutableStateOf<String?>(null)
    var msg by mutableStateOf<String?>(null)
    var group by mutableStateOf("Tümü")
    var reorder by mutableStateOf(false)
    var updatingAll by mutableStateOf(false)
    lateinit var act: FragmentActivity
    val actHazir get() = ::act.isInitialized && act.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ui.act = this
        enableEdgeToEdge(SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT), SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT))
        Store.init(this)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        Sync.schedule(this)
        handle(intent)
        setContent {
            KasaTheme { Kok() }
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); handle(intent) }

    /** Diğer uygulamalar "beni güncelle" diye buraya yönlendirir (com.kasa.merkez.OPEN + pkg); widget "Güncelle"/"Denetle". */
    private fun handle(i: Intent?) {
        i ?: return
        i.getStringExtra("pkg")?.let { p -> Ui.tab = 0; if (Store.apps().any { it.pkg == p }) Ui.detail = p }
        when (i.action) {
            "com.kasa.merkez.SAGLIK" -> { Ui.detail = null; Ui.alt = null; Ui.tab = 2 }
            Widgets.UPDATE_ALL -> Is.launch { updateAll(this@MainActivity) }
            "com.kasa.merkez.CHECK" -> lifecycleScope.launch { runCatching { Sync.run(this@MainActivity) }; Ui.tick++ }
        }
    }

    override fun onStop() { super.onStop(); if (!isChangingConfigurations) Guvenli.arkadaKaldi() }

    override fun onResume() {
        super.onResume(); Guvenli.dondu(); Ui.tick++
        if (now() - Store.data.lastSync > 10 * 60_000L) lifecycleScope.launch { runCatching { Sync.run(this@MainActivity) }; Ui.tick++ }
    }
}

/** Ekran değişince iptal olmaması gereken işler (kurulum, yedek, geri yükleme). */
val Is = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main)

/** Biyometrik onay (ayarlanabilir) → işlem. */
fun confirmThen(title: String, vazgec: () -> Unit = {}, action: () -> Unit) {
    if (!Store.s.bioConfirm) { action(); return }
    Auth.prompt(Ui.act, title, "Kurma, düşürme ve silme işlemleri onay ister", action, vazgec)
}

/** Bekleyen bütün güncellemeleri sırayla kurar; Kasa kendisi en sonda. */
suspend fun updateAll(ctx: android.content.Context, secili: Set<String>? = null) {
    if (Ui.updatingAll) return
    val ups = Sync.pending(ctx).filter { secili == null || it.pkg in secili }.sortedBy { it.pkg == ctx.packageName }
    if (ups.isEmpty()) return
    Ui.updatingAll = true; Ui.tab = 1; Ui.alt = null; Ui.detail = null; Ui.toplam = ups.size; Ui.sira = 0
    val go = kotlinx.coroutines.CompletableDeferred<Boolean>()
    confirmThen("${ups.size} güncellemeyi kur", { go.complete(false) }) { go.complete(true) }
    if (Store.s.bioConfirm && !Auth.available(ctx)) go.complete(true)
    kotlinx.coroutines.withTimeoutOrNull(120_000) { go.await() }.let { if (it != true) { Ui.updatingAll = false; return } }
    val errs = mutableListOf<String>()
    try { for (a in ups) {
        val r = Sync.latest(a.pkg) ?: continue
        Ui.sira++
        val f = Flow(a, r, Installed.version(ctx, a.pkg)); Flows.current = f
        Sync.install(ctx, a, r, f)?.let { errs += "${a.name}: $it" }
        Ui.tick++
    } } finally { Ui.updatingAll = false }
    if (errs.isNotEmpty()) Ui.msg = errs.joinToString("\n\n")
}

