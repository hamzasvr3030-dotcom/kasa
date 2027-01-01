package com.esik.ana

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.app.KeyguardManager
import android.app.Notification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

class EsikApp : Application() {
    override fun onCreate() {
        super.onCreate(); Depo.init(this); Bilgi.init(this); Uygulamalar.init(this); Fener.init(this)
        kasa.sdk.KasaSdk.init(this, backup = { o -> o.write(Depo.json().toString().toByteArray()) }, restore = { i -> Depo.geriYukle(JSONObject(i.readBytes().decodeToString())) })
    }
}

class Acilis : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { if (i.action == Intent.ACTION_BOOT_COMPLETED || i.action == Intent.ACTION_MY_PACKAGE_REPLACED) KilitServisi.baslat(c) } }

/** Ekran kapanınca kilit sayfasını arkada hazırlar, şarjı ve maç günü golü izler. */
class KilitServisi : Service() {
    companion object {
        private const val KANAL = "esik"
        fun gerekli(a: Ayar) = a.kilit || a.golEkrani || a.sarj
        fun baslat(c: Context) { val i = Intent(c, KilitServisi::class.java); if (!gerekli(Depo.a)) { c.stopService(i); return }; runCatching { c.startForegroundService(i) } }
    }
    private val is_ = CoroutineScope(SupervisorJob() + Dispatchers.IO); private var izleme: Job? = null; private var kilitli: PowerManager.WakeLock? = null
    private val alici = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_SCREEN_OFF -> { Ekran.geri(c); if (Depo.a.kilit && !gorusmede()) ac(Intent(c, KilitActivity::class.java)) }
                Intent.ACTION_SCREEN_ON -> izle()
                Intent.ACTION_POWER_CONNECTED -> if (Depo.a.sarj && !gorusmede() && (getSystemService(KeyguardManager::class.java).isKeyguardLocked || !getSystemService(PowerManager::class.java).isInteractive)) ac(Intent(c, KilitActivity::class.java).putExtra("sarj", true))
                else -> Muzik.spotifyGeldi(i)
            }
        }
    }
    private fun gorusmede() = getSystemService(AudioManager::class.java).mode != AudioManager.MODE_NORMAL
    private fun ac(i: Intent) { runCatching { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)) } }

    override fun onBind(i: Intent?): IBinder? = null
    override fun onCreate() {
        super.onCreate(); Ekran.geri(this)
        if (!onde()) return
        val f = IntentFilter().apply { addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_POWER_CONNECTED) }
        val s = IntentFilter().apply { addAction("com.spotify.music.metadatachanged"); addAction("com.spotify.music.playbackstatechanged") }
        registerReceiver(alici, f); if (Build.VERSION.SDK_INT >= 33) registerReceiver(alici, s, RECEIVER_EXPORTED) else @Suppress("UnspecifiedRegisterReceiverFlag") registerReceiver(alici, s)
    }
    private fun onde(): Boolean {
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(KANAL, "Kilit sayfası", NotificationManager.IMPORTANCE_MIN).apply { setShowBadge(false) })
        val n = Notification.Builder(this, KANAL).setSmallIcon(R.drawable.bildirim).setContentTitle("Eşik açık").setContentText("Kilit sayfası hazır").setOngoing(true).setContentIntent(PendingIntent.getActivity(this, 1, Intent(this, AyarActivity::class.java), PendingIntent.FLAG_IMMUTABLE)).build()
        return runCatching { if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(1, n) }.onFailure { stopSelf() }.isSuccess
    }
    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int { onde(); izle(); return START_STICKY }
    override fun onDestroy() { runCatching { unregisterReceiver(alici) }; is_.cancel(); birak(); Ekran.geri(this); super.onDestroy() }
    private fun birak() { runCatching { if (kilitli?.isHeld == true) kilitli?.release() }; kilitli = null }

    /** Maç saatinde 30 saniyede bir skora bakar; başka zaman yalnız fikstürü tazeler ve sıradaki maça alarm kurar. */
    @Synchronized private fun izle() {
        if (izleme?.isActive == true) return
        izleme = is_.launch {
            Bilgi.fiksturAl(this@KilitServisi); val n = System.currentTimeMillis()
            val m = Bilgi.fikstur.filter { Maclar.izle(it, n) }
            if (m.isEmpty() || !Depo.a.golEkrani) { Bilgi.skor = null; kur(n); return@launch }
            kilitli = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "esik:mac").apply { setReferenceCounted(false); acquire(190 * 60_000L) }
            try {
                val eski = HashMap<String, Skor>(); val biten = HashSet<String>()
                while (true) {
                    val acik = m.filter { it.id !in biten && Maclar.izle(it, System.currentTimeMillis()) }; if (acik.isEmpty()) break
                    for (x in acik) { val y = Bilgi.canliAl(x) ?: continue; Bilgi.skor = y; if (Maclar.golOldu(x, eski[x.id], y)) gol(x, y); eski[x.id] = y; if (y.durum == "post") biten += x.id }
                    delay(30_000)
                }
            } finally { birak() }
            kur(System.currentTimeMillis())
        }
    }
    private fun gol(m: Mac, s: Skor) {
        if (!Depo.a.golEkrani || gorusmede()) return
        Bilgi.yerel(this); if (DersKart.suruyor(Bilgi.ders, System.currentTimeMillis()) || Bilgi.odak.son > System.currentTimeMillis() && Bilgi.odak.calisma) return
        ac(Intent(this, GolActivity::class.java).putExtra("t", m.takim).putExtra("ev", m.ev).putExtra("dep", m.dep).putExtra("a", s.ev).putExtra("b", s.dep).putExtra("y", Maclar.golYazi(Maclar.sonGol(m, s))))
    }
    private fun kur(n: Long) {
        val m = Bilgi.fikstur.filter { it.saatli && it.at - 4 * 60_000L > n }.minByOrNull { it.at }; val t = minOf(m?.let { it.at - 4 * 60_000L } ?: Long.MAX_VALUE, n + 12 * 3_600_000L)
        val p = PendingIntent.getForegroundService(this, 2, Intent(this, KilitServisi::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT); val am = getSystemService(AlarmManager::class.java)
        runCatching { if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, p) else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, p) }
    }
}

/** Şarj bilgisi: yüzde, dolma süresi, hızlı mı. */
data class SarjO(val yuzde: Int, val dolar: Long, val hizli: Boolean, val takili: Boolean)
fun sarjOku(c: Context): SarjO {
    val i = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)); val y = (i?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0) * 100 / (i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100).coerceAtLeast(1)
    val w = (i?.getIntExtra("max_charging_current", 0) ?: 0) / 1e6 * ((i?.getIntExtra("max_charging_voltage", 0) ?: 0).let { if (it > 0) it / 1e6 else 5.0 })
    val k = if (Build.VERSION.SDK_INT >= 28) runCatching { c.getSystemService(BatteryManager::class.java).computeChargeTimeRemaining() }.getOrDefault(-1) else -1
    return SarjO(y, k, w >= 15, (i?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0)
}
