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

class DurumWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) { Store.init(ctx); mgr.updateAppWidget(ids, Widgets.durum(ctx)) }
}

object Widgets {
    const val UPDATE_ALL = "com.kasa.merkez.UPDATE_ALL"

    fun refresh(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, KasaWidget::class.java))
        if (ids.isNotEmpty()) render(ctx, mgr, ids)
        val di = mgr.getAppWidgetIds(ComponentName(ctx, DurumWidget::class.java))
        if (di.isNotEmpty()) mgr.updateAppWidget(di, durum(ctx))
        if (Build.VERSION.SDK_INT >= 24) runCatching { TileService.requestListeningState(ctx, ComponentName(ctx, KasaTile::class.java)) }
    }

    fun render(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = mgr.updateAppWidget(ids, guncel(ctx))

    private fun ac(ctx: Context, no: Int, eylem: String?) = PendingIntent.getActivity(ctx, no, Intent(ctx, MainActivity::class.java).setAction(eylem).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)

    fun guncel(ctx: Context): RemoteViews {
        val ups = Sync.pending(ctx)
        val v = RemoteViews(ctx.packageName, R.layout.widget)
        v.setTextViewText(R.id.w_title, if (ups.isEmpty()) "Her şey güncel" else "${ups.size} güncelleme")
        v.setTextViewText(R.id.w_sub, if (ups.isEmpty()) "Son denetim ${ago(Store.data.lastSync)}" else ups.joinToString { it.name })
        v.setTextViewText(R.id.w_btn, if (ups.isEmpty()) "Şimdi denetle" else if (ups.size == 1) "Güncelle" else "Hepsini güncelle")
        v.setOnClickPendingIntent(R.id.w_root, ac(ctx, 1, null)); v.setOnClickPendingIntent(R.id.w_btn, ac(ctx, 2, if (ups.isEmpty()) "com.kasa.merkez.CHECK" else UPDATE_ALL))
        return v
    }

    /** Beş uygulama ve Köprü: yeşil sorunsuz, kehribar güncelleme ya da eşitleme bekliyor, kırmızı çökme. */
    fun durum(ctx: Context): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.widget_durum)
        val hafta = now() - 7 * 86_400_000L; var not: String? = null
        val l = Store.apps().filter { it.pkg != ctx.packageName && it.pkg !in EMEKLI && Installed.version(ctx, it.pkg) != null }.take(5).map { a ->
            val cok = Store.data.crashes.any { it.pkg == a.pkg && it.at > hafta }; val gun = Sync.state(ctx, a.pkg) == AppState.UPDATE
            if (cok) not = "${a.name} çöktü, dokun ve bak" else if (gun && not == null) not = "${a.name} için güncelleme var"
            a.name to if (cok) 0xFFA3392C.toInt() else if (gun) 0xFF9A4F38.toInt() else 0xFF1E2326.toInt()
        }.toMutableList()
        val k = KopruHealth.son(ctx); if (k == false && not == null) not = "Köprü yanıt vermedi, dokun ve bak"
        l += "Köprü" to if (k == null) 0xFF5D666B.toInt() else if (k) 0xFF1E2326.toInt() else 0xFF9A4F38.toInt()
        listOf(R.id.d0, R.id.d1, R.id.d2, R.id.d3, R.id.d4, R.id.d5).forEachIndexed { i, id ->
            val x = l.getOrNull(i)
            v.setTextViewText(id, if (x == null) "" else android.text.SpannableString("\u25CF  ${x.first}").apply { setSpan(android.text.style.ForegroundColorSpan(x.second), 0, 1, 0) })
        }
        v.setTextViewText(R.id.d_alt, not ?: "Her şey yolunda")
        v.setOnClickPendingIntent(R.id.d_root, ac(ctx, 3, "com.kasa.merkez.SAGLIK"))
        return v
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
