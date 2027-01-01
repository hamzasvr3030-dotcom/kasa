package com.vakit.app

import android.app.*
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.*
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.time.*

class VakitApp : Application() {
    override fun onCreate() {
        super.onCreate(); Kaynak.init(this); Depo.init(this); Vakitler.init(this); Dersler.init(this)
        Depo.degisti = { Bilgi.tazele(this) }
        kasa.sdk.KasaSdk.init(this, backup = { o -> o.write(Depo.json(Depo.s).toString().toByteArray()) }, restore = { i -> val d = Depo.oku(JSONObject(i.readBytes().decodeToString())); Depo.ver { d } })
        runCatching { Alarm.kanallar(this); Alarm.kur(this) }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { Vakitler.yenile(); Dersler.yenile(); withContext(Dispatchers.Main) { runCatching { Alarm.kur(this@VakitApp); Bilgi.tazele(this@VakitApp) } } }
    }
}

/** Rota'nın okul takvimi: ders saatinde bildirimler sessiz gelir. */
object Dersler {
    private lateinit var dosya: File; private var veri: JSONObject? = null; val takvim get() = veri
    fun init(c: Context) { dosya = File(c.filesDir, "okul.json"); runCatching { if (dosya.exists()) veri = JSONObject(dosya.readText()) } }
    fun yukle(t: String) { veri = JSONObject(t) }
    fun yenile() { runCatching { if (dosya.exists() && System.currentTimeMillis() - dosya.lastModified() < 86_400_000) return; indir("https://raw.githubusercontent.com/hamzasvr3030-dotcom/rota/main/veri/okul.json")?.let { veri = JSONObject(it); dosya.writeText(it) } } }
    /** Şu an derste ya da sınavda mı? */
    fun surerMi(t: LocalDateTime): Boolean { val v = veri ?: return false; val d = t.hour * 60 + t.minute; val g = t.toLocalDate().toString()
        val sinav = v.optJSONArray("sinavlar")?.let { a -> (0 until a.length()).any { i -> listOf("final", "but").any { k -> runCatching { LocalDateTime.parse(a.getJSONObject(i).getString(k)) }.getOrNull()?.let { t >= it && t < it.plusHours(2) } == true } } } == true; if (sinav) return true
        val son = v.optString("dersSonu"); if (son.isNotBlank() && g > son) return false
        return v.optJSONArray("program")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) }.any { it.optInt("gun") == t.dayOfWeek.value && d >= it.optInt("bas") && d < it.optInt("bit") } } == true }
}

// ============================ Bildirimler ============================
object Alarm {
    data class Olay(val at: LocalDateTime, val baslik: String, val metin: String, val tur: String)
    private const val VAKIT = "vakit"; private const val SESSIZ = "sessiz"; private const val SAHUR = "sahur"
    fun kanallar(c: Context) { val m = c.getSystemService(NotificationManager::class.java)
        m.createNotificationChannel(NotificationChannel(VAKIT, "Vakitler", NotificationManager.IMPORTANCE_HIGH).apply { enableVibration(true) }); m.createNotificationChannel(NotificationChannel(SESSIZ, "Ders saatinde sessiz", NotificationManager.IMPORTANCE_LOW).apply { setSound(null, null) })
        m.createNotificationChannel(NotificationChannel(SAHUR, "Sahur", NotificationManager.IMPORTANCE_HIGH).apply { enableVibration(true); vibrationPattern = longArrayOf(0, 700, 400, 700, 400, 700, 400, 700); setSound(android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI, android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ALARM).build()) }) }
    /** Bir günün bildirimleri. */
    fun olaylar(d: LocalDate, s: Durum = Depo.s): List<Olay> { val v = Vakitler.gun(d); fun an(dk: Int) = d.atStartOfDay().plusMinutes(dk.toLong())
 val r = Gunler.ramazandaMi(d); val l = ArrayList<Olay>()
        if (s.ezan) listOf(0, 2, 3, 4, 5).forEach { i -> l += when { r && i == 4 -> Olay(an(v[4]), "İftar vakti", IFTAR_TR + " Ebû Dâvûd 2357", "vakit"); r && i == 0 -> Olay(an(v[0]), "İmsak, sahur bitti", "Sabah namazı vakti girdi. Orucun kolay olsun.", "vakit"); else -> Olay(an(v[i]), if (i == 0) "İmsak" else "${VAKITLER[i]} vakti", if (i == 0) "Sabah namazı vakti girdi, güneş ${saat(v[1])}" else "${s.ilce}, ${saat(v[i])}", "vakit") } }
        if (s.once15) listOf(1 to "Sabah", 3 to "Öğle", 4 to "İkindi", 5 to "Akşam").forEach { (i, ad) -> l += Olay(an(v[i] - 15), "$ad vakti çıkıyor", "15 dakika kaldı", "once") }
        if (r && s.sahur) l += Olay(an(v[0] - 30), "Sahur", "İmsaka 30 dakika var, ${saat(v[0])}", "sahur"); return l.sortedBy { it.at } }
    fun sirada(t: LocalDateTime = LocalDateTime.now()): Olay? = (0L..2L).flatMap { olaylar(t.toLocalDate().plusDays(it)) }.firstOrNull { it.at > t }
    private fun ni(c: Context, i: Intent, n: Int) = PendingIntent.getBroadcast(c, n, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    fun kur(c: Context) { val m = c.getSystemService(AlarmManager::class.java); fun ms(t: LocalDateTime) = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
 val o = sirada(); val p = ni(c, Intent(c, AlarmAlici::class.java).setAction("OLAY").putExtra("b", o?.baslik).putExtra("m", o?.metin).putExtra("t", o?.tur).putExtra("at", o?.let { ms(it.at) } ?: 0), 1)
        if (o == null) m.cancel(p) else runCatching { m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms(o.at), p) }.onFailure { m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms(o.at), p) }
        // Widget sıradaki vakitte ve gece yarısı tazelenir.
        val w = minOf(Vakitler.sirada().second, LocalDate.now().plusDays(1).atStartOfDay()).plusSeconds(1); runCatching { m.setExactAndAllowWhileIdle(AlarmManager.RTC, ms(w), ni(c, Intent(c, AlarmAlici::class.java).setAction("TAZELE"), 2)) }.onFailure { m.setAndAllowWhileIdle(AlarmManager.RTC, ms(w), ni(c, Intent(c, AlarmAlici::class.java).setAction("TAZELE"), 2)) }
        CamiSessiz.uygula(c); val q = CamiSessiz.sirada(LocalDateTime.now()); val r = ni(c, Intent(c, AlarmAlici::class.java).setAction("CAMI"), 4)
        if (q == null) m.cancel(r) else runCatching { m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms(q) + 500, r) }.onFailure { m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms(q) + 500, r) } }
    fun goster(c: Context, b: String, m: String, t: String) { kanallar(c); val k = when { t == "sahur" -> SAHUR; Depo.s.dersSessiz && Dersler.surerMi(LocalDateTime.now()) -> SESSIZ; else -> VAKIT }
        val n = Notification.Builder(c, k).setSmallIcon(R.drawable.ic_notif).setColor(0xFF2B7A78.toInt()).setContentTitle(b).setContentText(m).setStyle(Notification.BigTextStyle().bigText(m)).setAutoCancel(true).setCategory(if (t == "sahur") Notification.CATEGORY_ALARM else Notification.CATEGORY_REMINDER).setTimeoutAfter(3 * 3600_000L).setContentIntent(PendingIntent.getActivity(c, 3, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)).build()
        if (Build.VERSION.SDK_INT < 33 || c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == 0) c.getSystemService(NotificationManager::class.java).notify(if (t == "once") 11 else 10, n) }
}
class AlarmAlici : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) {
    if (i.action == "OLAY") { val b = i.getStringExtra("b"); if (b != null && System.currentTimeMillis() - i.getLongExtra("at", 0) < 20 * 60_000) Alarm.goster(c, b, i.getStringExtra("m") ?: "", i.getStringExtra("t") ?: "") }
    Alarm.kur(c); Bilgi.tazele(c) } }

// ============================ Widget'lar ============================
object Bilgi {
    fun tazele(c: Context) { runCatching { c.contentResolver.notifyChange(EsikKapi.KILIT, null) }; runCatching { val m = AppWidgetManager.getInstance(c) ?: return; listOf(SeritWidget::class.java to ::serit, VakitWidget::class.java to ::vakit, HadisWidget::class.java to ::hadis, TesbihWidget::class.java to ::tesbih, BugunWidget::class.java to ::bugun).forEach { (k, f) -> val ids = m.getAppWidgetIds(ComponentName(c, k)); if (ids.isNotEmpty()) m.updateAppWidget(ids, f(c)) } } }
    private fun ac(c: Context, git: String, n: Int) = PendingIntent.getActivity(c, n, Intent(c, MainActivity::class.java).putExtra("git", git).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    fun vakit(c: Context): RemoteViews { val v = RemoteViews(c.packageName, R.layout.w_vakit); val (i, z) = Vakitler.sirada(); val g = Vakitler.gun(z.toLocalDate()); val kalan = Duration.between(LocalDateTime.now(), z).toMillis()
        v.setTextViewText(R.id.yer, Depo.s.ilce); v.setTextViewText(R.id.kalan, kalanAdi(i)); v.setChronometerCountDown(R.id.sayac, true); v.setChronometer(R.id.sayac, SystemClock.elapsedRealtime() + kalan, null, true)
        listOf(R.id.v0, R.id.v1, R.id.v2, R.id.v3, R.id.v4, R.id.v5).forEachIndexed { k, id -> v.setTextViewText(id, saat(g[k])); v.setTextColor(id, if (k == i) 0xFF0B0B0C.toInt() else 0xFFF7F7F8.toInt()); v.setTextColor(listOf(R.id.a0, R.id.a1, R.id.a2, R.id.a3, R.id.a4, R.id.a5)[k], if (k == i) 0xFF0B0B0C.toInt() else 0xFFBDBDC1.toInt()); v.setInt(listOf(R.id.s0, R.id.s1, R.id.s2, R.id.s3, R.id.s4, R.id.s5)[k], "setBackgroundResource", if (k == i) R.drawable.w_sira else 0) }; v.setImageViewBitmap(R.id.gok, WidgetCiz.gok(i)); v.setOnClickPendingIntent(R.id.kok, ac(c, "vakit", 21)); return v }
    private fun ayar(c: Context) = c.getSharedPreferences("serit", 0)
    private fun geri(c: Context) = PendingIntent.getBroadcast(c, 26, Intent(c, SeritWidget::class.java).setAction("BUGUN"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    /** Vakitlere dokununca sonraki gün açılır; yedi günün sonunda ya da iki dakika sonra başa döner. */
    fun gunCevir(c: Context) { ayar(c).edit().putInt("ek", (seritEk(c) + 1) % 7).putLong("at", System.currentTimeMillis()).apply(); runCatching { c.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC, System.currentTimeMillis() + 121_000, geri(c)) }; tazele(c) }
    fun seritEk(c: Context): Int = ayar(c).let { if (System.currentTimeMillis() - it.getLong("at", 0) in 0..120_000) it.getInt("ek", 0) else 0 }
    fun serit(c: Context): RemoteViews = seritKur(c, LocalDateTime.now(), seritEk(c))
    /** Tek satır: solda sıradaki vakte geri sayım, sağda günün altı vakti. Yatsıdan sonra yarının vakitleri görünür. */
    fun seritKur(c: Context, n: LocalDateTime, ek: Int): RemoteViews { val v = RemoteViews(c.packageName, R.layout.w_serit); val (i, z) = Vakitler.sirada(n); val d = z.toLocalDate().plusDays(ek.toLong()); val g = Vakitler.gun(d); val b = n.toLocalDate()
        v.setTextViewText(R.id.kalan, kalanAdi(i)); v.setChronometerCountDown(R.id.sayac, true); v.setChronometer(R.id.sayac, SystemClock.elapsedRealtime() + Duration.between(n, z).toMillis(), null, true)
        v.setTextViewText(R.id.tarih, (when (d) { b -> "Bugün, "; b.plusDays(1) -> "Yarın, "; else -> "" }) + tarih(d) + " " + d.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, TR) + "  ›")
        val ad = listOf(R.id.a0, R.id.a1, R.id.a2, R.id.a3, R.id.a4, R.id.a5); val kutu = listOf(R.id.s0, R.id.s1, R.id.s2, R.id.s3, R.id.s4, R.id.s5)
        listOf(R.id.v0, R.id.v1, R.id.v2, R.id.v3, R.id.v4, R.id.v5).forEachIndexed { k, id -> val sira = ek == 0 && k == i; val gecti = d == b && k < i
            v.setTextViewText(id, saat(g[k])); v.setTextColor(id, (if (sira) 0xFF0B0B0C else if (gecti) 0xFF98989D else 0xFFF7F7F8).toInt()); v.setTextColor(ad[k], (if (sira) 0xFF0B0B0C else 0xFFBDBDC1).toInt()); v.setInt(kutu[k], "setBackgroundResource", if (sira) R.drawable.w_sira else 0) }
        v.setOnClickPendingIntent(R.id.sol, ac(c, "vakit", 25)); v.setOnClickPendingIntent(R.id.gunler, PendingIntent.getBroadcast(c, 27, Intent(c, SeritWidget::class.java).setAction("CEVIR"), PendingIntent.FLAG_IMMUTABLE)); return v }
    fun hadis(c: Context): RemoteViews { val v = RemoteViews(c.packageName, R.layout.w_hadis); val h = Gunun.hadis(); v.setTextViewText(R.id.metin, h.kisa); v.setTextViewText(R.id.kaynak, h.kaynak); v.setOnClickPendingIntent(R.id.kok, ac(c, "gunun", 22)); return v }
    fun tesbih(c: Context): RemoteViews { val v = RemoteViews(c.packageName, R.layout.w_tesbih); val z = ZIKIRLER[Depo.s.zikir]; v.setTextViewText(R.id.ad, z.ad); v.setTextViewText(R.id.sayi, "${Depo.s.tesbih}"); v.setTextViewText(R.id.hedef, "hedef ${z.hedef}"); v.setImageViewBitmap(R.id.boncuk, WidgetCiz.boncuk(Depo.s.tesbih * 33 / z.hedef)); v.setOnClickPendingIntent(R.id.kok, PendingIntent.getBroadcast(c, 23, Intent(c, TesbihWidget::class.java).setAction("CEK"), PendingIntent.FLAG_IMMUTABLE)); return v }
    fun bugun(c: Context): RemoteViews { val v = RemoteViews(c.packageName, R.layout.w_bugun); val k = Depo.s.kilinan(); v.setTextViewText(R.id.kac, "${k.size} / 5 vakit"); listOf(R.id.k0, R.id.k1, R.id.k2, R.id.k3, R.id.k4).forEachIndexed { i, id -> v.setImageViewResource(id, if (i in k) R.drawable.w_kemer1 else R.drawable.w_kemer0); v.setOnClickPendingIntent(id, PendingIntent.getBroadcast(c, 30 + i, Intent(c, BugunWidget::class.java).setAction("KIL").putExtra("i", i), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)) }; v.setOnClickPendingIntent(R.id.kok, ac(c, "takip", 24)); return v }
}
fun kalanAdi(i: Int): String = if (i == 4 && Gunler.ramazandaMi()) "İftara kalan" else "${VAKTE[i]} kalan"
open class TemelWidget : AppWidgetProvider() { override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { Bilgi.tazele(c); runCatching { Alarm.kur(c) } } }
class VakitWidget : TemelWidget()
class SeritWidget : TemelWidget() { override fun onReceive(c: Context, i: Intent) { when (i.action) { "CEVIR" -> Bilgi.gunCevir(c); "BUGUN" -> Bilgi.tazele(c); else -> super.onReceive(c, i) } } }
class HadisWidget : TemelWidget()
class TesbihWidget : TemelWidget() { override fun onReceive(c: Context, i: Intent) { if (i.action == "CEK") { Depo.cek(); titret(c, if (Depo.s.tesbih == ZIKIRLER[Depo.s.zikir].hedef) 220 else 18) } else super.onReceive(c, i) } }
class BugunWidget : TemelWidget() { override fun onReceive(c: Context, i: Intent) { if (i.action == "KIL") Depo.namaz(i.getIntExtra("i", 0)) else super.onReceive(c, i) } }
@Suppress("DEPRECATION")
fun titret(c: Context, ms: Long) { runCatching { c.getSystemService(android.os.Vibrator::class.java)?.vibrate(android.os.VibrationEffect.createOneShot(ms, android.os.VibrationEffect.DEFAULT_AMPLITUDE)) } }

class MainActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0)); if (b == null) git(intent)
        if (Build.VERSION.SDK_INT >= 33 && Depo.s.ezan && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != 0) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        setContent { Kok(this) } }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); git(i) }
    private fun git(i: Intent?) { when (i?.getStringExtra("git")) { "gunun" -> Gez.sekme(Yol.Gunun); "takip" -> { Gez.sekme(Yol.Gunun); Gez.git(Yol.Takip) }; "vakit" -> Gez.sekme(Yol.Vakit); "sarj" -> { Gez.sekme(Yol.Vakit); Gez.git(Yol.Sarj) }; else -> return }; Acildi.bitti = true }
    override fun onStop() { super.onStop(); Dinle.arkada() }
}
