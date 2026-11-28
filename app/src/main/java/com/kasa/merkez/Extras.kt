package com.kasa.merkez

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.RemoteViews
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.net.Inet4Address
import java.security.SecureRandom

// ============================ Ana ekran widget'ı ============================
class KasaWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) { Store.init(ctx); Widgets.render(ctx, mgr, ids) }
}

object Widgets {
    const val UPDATE_ALL = "com.kasa.merkez.UPDATE_ALL"

    fun refresh(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, KasaWidget::class.java))
        if (ids.isNotEmpty()) render(ctx, mgr, ids)
        if (Build.VERSION.SDK_INT >= 24) runCatching { TileService.requestListeningState(ctx, ComponentName(ctx, KasaTile::class.java)) }
    }

    fun render(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        val ups = Sync.pending(ctx)
        val v = RemoteViews(ctx.packageName, R.layout.widget)
        v.setTextViewText(R.id.w_title, if (ups.isEmpty()) "Her şey güncel" else "${ups.size} güncelleme hazır")
        v.setTextViewText(R.id.w_sub, if (ups.isEmpty()) "Son kontrol ${ago(Store.data.lastSync)}" else "${ups.joinToString { it.name }} · ${mb(Sync.pendingBytes(ctx))}")
        v.setTextViewText(R.id.w_btn, if (ups.isEmpty()) "Denetle" else "Güncelle")
        val open = PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
        val act = PendingIntent.getActivity(ctx, 2, Intent(ctx, MainActivity::class.java).setAction(if (ups.isEmpty()) "com.kasa.merkez.CHECK" else UPDATE_ALL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
        v.setOnClickPendingIntent(R.id.w_root, open); v.setOnClickPendingIntent(R.id.w_btn, act)
        mgr.updateAppWidget(ids, v)
    }
}

// ============================ Hızlı ayar kutucuğu ============================
class KasaTile : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onStartListening() { Store.init(this); show() }

    private fun show(label: String? = null) {
        val t = qsTile ?: return
        val n = Sync.pending(this).size
        t.label = "Kasa"
        if (Build.VERSION.SDK_INT >= 29) t.subtitle = label ?: if (n == 0) "Güncel" else "$n güncelleme"
        t.state = if (n > 0) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.updateTile()
    }

    override fun onClick() {
        Store.init(this)
        show("Denetleniyor…")
        scope.launch { runCatching { Sync.run(applicationContext) }; show() }
    }
}

// ============================ APK paylaşımı (geçici Wi-Fi bağlantısı) ============================
/** Aynı Wi-Fi'deki bir arkadaşa APK'yi geçici bir adresten sunar; sayfa kapanınca ya da 15 dk sonra kapanır. */
class ShareServer(private val file: File, private val name: String, port: Int) : NanoHTTPD(port) {
    val token: String = ByteArray(6).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
    var hits = 0; private set
    val started = now()

    override fun serve(s: IHTTPSession): Response {
        if (now() - started > 15 * 60_000L) return newFixedLengthResponse(Response.Status.GONE, "text/plain; charset=utf-8", "Bağlantının süresi doldu")
        if (s.uri.trim('/') != "$token/$name") return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain; charset=utf-8", "Bulunamadı")
        hits++
        return newFixedLengthResponse(Response.Status.OK, "application/vnd.android.package-archive", file.inputStream(), file.length()).apply {
            addHeader("Content-Disposition", "attachment; filename=\"$name\"")
        }
    }

    companion object {
        fun wifiIp(ctx: Context): String? {
            val cm = ctx.getSystemService(ConnectivityManager::class.java)
            return cm.getLinkProperties(cm.activeNetwork)?.linkAddresses?.map { it.address }?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }?.hostAddress
        }
        fun start(ctx: Context, f: File, name: String): Pair<ShareServer, String>? {
            val ip = wifiIp(ctx) ?: return null
            for (p in 8730..8760) {
                val s = ShareServer(f, name, p)
                if (runCatching { s.start(SOCKET_READ_TIMEOUT, true) }.isSuccess) return s to "http://$ip:$p/${s.token}/$name"
            }
            return null
        }
    }
}
