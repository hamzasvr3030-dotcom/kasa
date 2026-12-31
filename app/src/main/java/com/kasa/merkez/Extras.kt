package com.kasa.merkez

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.*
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
        v.setImageViewBitmap(R.id.w_kadran, kadran(ups.size)); v.setTextViewText(R.id.w_title, if (ups.isEmpty()) "Her şey güncel" else "Yeni sürüm var")
        v.setTextViewText(R.id.w_sub, if (ups.isEmpty()) "Son denetim ${ago(Store.data.lastSync)}" else ups.joinToString { it.name })
        v.setTextViewText(R.id.w_btn, if (ups.isEmpty()) "Şimdi denetle" else if (ups.size == 1) "Güncelle" else if (ups.size == 2) "İkisini de kur" else "Hepsini kur")
        v.setOnClickPendingIntent(R.id.w_root, ac(ctx, 1, null)); v.setOnClickPendingIntent(R.id.w_btn, ac(ctx, 2, if (ups.isEmpty()) "com.kasa.merkez.CHECK" else UPDATE_ALL))
        return v
    }

    /** Metal çerçeveli kadran, ortasında bekleyen sürüm sayısı (yoksa onay işareti). */
    fun kadran(n: Int, b: Int = 320): Bitmap = Bitmap.createBitmap(b, b, Bitmap.Config.ARGB_8888).also { bm -> val c = Canvas(bm); val o = b / 2f; val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val renk = longArrayOf(0xFFF1F4F8, 0xFF8A929E, 0xFFDCE1E8, 0xFF717984, 0xFFE9EDF2, 0xFF949CA8, 0xFFCED4DC, 0xFF6C747F, 0xFFF1F4F8).map { it.toInt() }.toIntArray()
        p.shader = SweepGradient(o, o, renk, null).apply { setLocalMatrix(Matrix().apply { setRotate(-70f, o, o) }) }; c.drawCircle(o, o, o - 2, p)
        p.shader = RadialGradient(o * .8f, o * .4f, o * 1.3f, 0xFF444A54.toInt(), 0xFF1B1E23.toInt(), Shader.TileMode.CLAMP); c.drawCircle(o, o, o * .85f, p); p.shader = null
        p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = b * .009f; repeat(36) { val a = it % 3 == 0; p.color = if (a) 0xE6C9D0DA.toInt() else 0x59C9D0DA; c.drawLine(o, o * .2f, o, o * if (a) .3f else .26f, p); c.rotate(10f, o, o) }
        p.color = 0xFFF6F8FA.toInt()
        if (n == 0) { p.style = Paint.Style.STROKE; p.strokeWidth = b * .05f; p.strokeJoin = Paint.Join.ROUND; c.drawPath(Path().apply { moveTo(o * .74f, o * 1.02f); lineTo(o * .93f, o * 1.2f); lineTo(o * 1.28f, o * .82f) }, p) }
        else { p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); p.textSize = b * .36f; c.drawText("$n", o, o - (p.ascent() + p.descent()) / 2, p) } }

    private val CIZIM = mapOf("com.rota.app" to Triple(0xFF5E95F5, 0xFF2146A0, "M8 22C8 14 14 9 21 9;4|M19 21a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z;0"), "com.nusha.okuyucu" to Triple(0xFF7C8593, 0xFF3A414D, "M9 8h10a3 3 0 0 1 3 3v12H12a3 3 0 0 1 -3 -3zM13 13h5;2.5"), "com.vakit.app" to Triple(0xFF4FBFAF, 0xFF175A61, "M22 18A8 8 0 1 1 13 8a6.5 6.5 0 0 0 9 10z;0"),
        "com.hamza.cevirbak2" to Triple(0xFF2FA193, 0xFF0C3B3A, "M8 11h10a4 4 0 0 1 0 9h-4l-4 3v-3a4 4 0 0 1 -2 -3.5z;2.5"), "com.perde.oynatici" to Triple(0xFF3A3F47, 0xFF0C0E10, "M12 9.5v12l10 -6z;0"), "com.kasa.merkez" to Triple(0xFFC6CDD7, 0xFF6C7480, "M8 15.5a7.5 7.5 0 1 0 15 0a7.5 7.5 0 1 0 -15 0zM15.5 15.5V11;2.5"))
    /** Uygulama simgeleri yan yana, köşelerinde durum noktası. */
    fun simgeler(l: List<Pair<String, Int>>, b: Int = 132): Bitmap { val ara = 26; val bm = Bitmap.createBitmap((b + ara) * l.size.coerceAtLeast(1), b + 12, Bitmap.Config.ARGB_8888); val c = Canvas(bm); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        l.forEachIndexed { i, (pkg, durum) -> val x = i * (b + ara).toFloat(); val z = CIZIM[pkg] ?: return@forEachIndexed
            p.style = Paint.Style.FILL; p.shader = LinearGradient(x, 0f, x + b, b.toFloat(), z.first.toInt(), z.second.toInt(), Shader.TileMode.CLAMP); c.drawRoundRect(x, 0f, x + b, b.toFloat(), b * .29f, b * .29f, p); p.shader = null; p.color = -1
            c.save(); c.translate(x + b * .19f, b * .19f); c.scale(b * .02f, b * .02f); z.third.split('|').forEach { s -> val (yol, w) = s.split(';'); p.style = if (w == "0") Paint.Style.FILL else Paint.Style.STROKE; p.strokeWidth = w.toFloat(); p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND; c.drawPath(androidx.core.graphics.PathParser.createPathFromPathData(yol), p) }; c.restore()
            p.style = Paint.Style.FILL; p.color = 0xFF25282E.toInt(); c.drawCircle(x + b - 10, b - 10f, 22f, p); p.color = durum; c.drawCircle(x + b - 10, b - 10f, 14f, p) }; return bm }

    /** Uygulamalar: turkuaz sorunsuz, mavi yeni sürüm bekliyor, pembe çökme. */
    fun durum(ctx: Context): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.widget_durum); val hafta = now() - 7 * 86_400_000L; var not: String? = null; var yeni = 0
        val l = Store.apps().filter { it.pkg in CIZIM && Installed.version(ctx, it.pkg) != null }.take(6).map { a ->
            val cok = Store.data.crashes.any { it.pkg == a.pkg && it.at > hafta }; val gun = Sync.state(ctx, a.pkg) == AppState.UPDATE; if (gun) yeni++; if (cok) not = "${a.name} çöktü"
            a.pkg to if (cok) 0xFFF0A094.toInt() else if (gun) 0xFF8FC4EC.toInt() else 0xFF7ED6C6.toInt() }
        if (KopruHealth.son(ctx) == false && not == null) not = "Köprü yanıt vermedi"
        val son = Store.data.backups.maxOfOrNull { it.at }
        v.setImageViewBitmap(R.id.d_simge, simgeler(l)); v.setTextViewText(R.id.d_ad, not ?: "Her şey yolunda"); v.setTextViewText(R.id.d_alt, if (not != null) "Dokun ve bak" else if (son != null) "Yedek ${ago(son)}" else "Son denetim ${ago(Store.data.lastSync)}"); v.setTextViewText(R.id.d_yeni, if (yeni == 0) "" else "$yeni yeni sürüm")
        v.setOnClickPendingIntent(R.id.d_root, ac(ctx, 3, "com.kasa.merkez.SAGLIK")); return v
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
