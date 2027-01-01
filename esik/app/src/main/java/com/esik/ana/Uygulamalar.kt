package com.esik.ana

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** anahtar: "paket/sınıf" ya da ikinci kullanıcıda (çift uygulama) "paket/sınıf#seri". */
data class Uyg(val k: String, val ad: String, val pkg: String, val b: LauncherActivityInfo? = null)

object Uygulamalar {
    var hepsi by mutableStateOf<Map<String, Uyg>>(emptyMap())
    private val is_ = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var c: Context
    private val la get() = c.getSystemService(LauncherApps::class.java)

    private val CIZ = mapOf(
        "com.rota.app" to "rota", "com.nusha.okuyucu" to "nus", "com.vakit.app" to "vak", "com.perde.oynatici" to "kad", "com.hamza.cevirbak2" to "dil", "com.kasa.merkez" to "kas", "com.esik.ana" to "esik",
        "com.google.android.dialer" to "tel", "com.android.dialer" to "tel", "com.samsung.android.dialer" to "tel", "com.android.contacts" to "kisi", "com.google.android.contacts" to "kisi", "com.android.mms" to "mesaj", "com.google.android.apps.messaging" to "mesaj",
        "com.android.camera" to "kam", "com.google.android.GoogleCamera" to "kam", "com.android.chrome" to "web", "com.mi.globalbrowser" to "web", "com.android.browser" to "web", "org.mozilla.firefox" to "web", "com.miui.gallery" to "gal", "com.google.android.apps.photos" to "gal",
        "com.android.settings" to "ayar", "com.google.android.apps.maps" to "har", "com.android.deskclock" to "saat", "com.google.android.deskclock" to "saat", "com.xiaomi.calendar" to "tak", "com.android.calendar" to "tak", "com.google.android.calendar" to "tak",
        "com.miui.calculator" to "hes", "com.google.android.calculator" to "hes", "com.mi.android.globalFileexplorer" to "dos", "com.android.fileexplorer" to "dos", "com.google.android.documentsui" to "dos", "com.google.android.apps.nbu.files" to "dos", "com.miui.notes" to "not", "com.google.android.keep" to "not",
        "com.miui.player" to "muz", "com.google.android.apps.youtube.music" to "muz", "com.google.android.gm" to "posta", "com.miui.weather2" to "hava", "com.android.soundrecorder" to "ses", "com.miui.videoplayer" to "video", "com.miui.mediaeditor" to "gal", "com.google.android.googlequicksearchbox" to "ara", "com.xiaomi.mipicks" to "pazar", "com.android.vending" to "pazar", "com.miui.cleanmaster" to "cop",
    )
    /** İlk ekranda duracaklar, sırasıyla. */
    private val ILK = listOf("rota", "nus", "vak", "kad", "dil", "kas", "tel", "mesaj", "kam", "gal")
    fun cizgi(k: String): String? { val p = k.substringBefore('/'); return if (p == "com.android.contacts" && "TwelveKey" in k || p == "com.android.contacts" && "Dial" in k) "tel" else CIZ[p] }

    fun init(x: Context) {
        c = x.applicationContext; tara()
        runCatching { la.registerCallback(object : LauncherApps.Callback() {
            override fun onPackageAdded(p: String, u: UserHandle) = tara(); override fun onPackageRemoved(p: String, u: UserHandle) = tara(); override fun onPackageChanged(p: String, u: UserHandle) { simgeler.evictAll(); tara() }
            override fun onPackagesAvailable(p: Array<out String>?, u: UserHandle?, r: Boolean) = tara(); override fun onPackagesUnavailable(p: Array<out String>?, u: UserHandle?, r: Boolean) {}
        }, Handler(Looper.getMainLooper())) }
    }
    fun tara() { is_.launch { runCatching { val m = oku(); if (m.isNotEmpty()) kotlinx.coroutines.withContext(Dispatchers.Main) { hepsi = m; yerlestir(m) } } } }
    private fun oku(): Map<String, Uyg> {
        val um = c.getSystemService(UserManager::class.java); val ben = Process.myUserHandle()
        return la.profiles.flatMap { u -> runCatching { la.getActivityList(null, u) }.getOrDefault(emptyList()).map { b -> val k = b.componentName.flattenToString() + if (u == ben) "" else "#" + um.getSerialNumberForUser(u); Uyg(k, b.label?.toString().orEmpty().ifBlank { b.componentName.packageName }, b.componentName.packageName, b) } }.associateBy { it.k }
    }
    /** İlk kurulumda herkes yerleşir; sonra yalnız yeni kurulan eklenir, silinen kalkar. Elle kaldırılan geri gelmez. */
    fun yerlestir(m: Map<String, Uyg>) {
        val g = Izgara(Depo.a.kol, Depo.a.sat); var l = Depo.oge; val sira = m.values.sortedBy { sade(it.ad) }
        if (Depo.bilinen.isEmpty()) {
            val ilk = ILK.mapNotNull { z -> sira.firstOrNull { cizgi(it.k) == z } }.distinct(); val bas = (Depo.a.sat - 3).coerceAtLeast(0) * Depo.a.kol
            l = l + ilk.mapIndexed { i, u -> Oge(Depo.yeniId(), Oge.UYG, 0, (bas + i) % Depo.a.kol, (bas + i) / Depo.a.kol, k = u.k) }
            (sira - ilk.toSet()).forEachIndexed { i, u -> val h = Depo.a.kol * Depo.a.sat; l = l + Oge(Depo.yeniId(), Oge.UYG, 1 + i / h, i % h % Depo.a.kol, i % h / Depo.a.kol, k = u.k) }
        } else {
            val var_ = l.flatMap { if (it.tur == Oge.KLASOR) it.ic else listOf(it.k) }.toSet()
            (l.filter { it.tur == Oge.UYG && it.k !in m }).forEach { e -> l = l.filter { it.id != e.id } }
            l.filter { it.tur == Oge.KLASOR }.forEach { f -> f.ic.filter { it !in m }.forEach { k -> l = g.cikar(l, f.id, k, false) { Depo.yeniId() } } }
            sira.filter { it.k !in Depo.bilinen && it.k !in var_ }.forEach { u -> val (s, x, y) = g.sona(l); l = l + Oge(Depo.yeniId(), Oge.UYG, s, x, y, k = u.k) }
            l = g.sikistir(l)
        }
        if (l != Depo.oge || m.keys != Depo.bilinen) Depo.koy(l, m.keys.toSet())
    }
    fun ekle(k: String) { val g = Izgara(Depo.a.kol, Depo.a.sat); val (s, x, y) = g.sona(Depo.oge); Depo.koy(Depo.oge + Oge(Depo.yeniId(), Oge.UYG, s, x, y, k = k)) }

    private fun kim(k: String): UserHandle = k.substringAfter('#', "").toLongOrNull()?.let { c.getSystemService(UserManager::class.java).getUserForSerialNumber(it) } ?: Process.myUserHandle()
    private fun bilesen(k: String) = ComponentName.unflattenFromString(k.substringBefore('#'))
    fun ac(k: String): Boolean = runCatching { la.startMainActivity(bilesen(k), kim(k), null, null); true }.getOrDefault(false)
    fun bilgi(k: String) { runCatching { la.startAppDetailsActivity(bilesen(k), kim(k), null, null) } }
    fun sil(x: Context, k: String) { runCatching { x.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:" + k.substringBefore('/'))).putExtra(Intent.EXTRA_USER, kim(k)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    fun kisayollar(k: String): List<ShortcutInfo> = runCatching { if (!la.hasShortcutHostPermission()) return emptyList(); la.getShortcuts(LauncherApps.ShortcutQuery().setActivity(bilesen(k)).setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST), kim(k)).orEmpty().filter { it.isEnabled }.sortedBy { it.rank }.take(4) }.getOrDefault(emptyList())
    fun kisayolAc(s: ShortcutInfo) { runCatching { la.startShortcut(s, null, null) } }

    private val simgeler = LruCache<String, Bitmap>(300)
    fun hazir(k: String, tek: Boolean): Bitmap? = simgeler.get(k + tek)
    /** Arka planda çağrılır. Tek renk: telefonun tek renkli simgesi varsa o, yoksa simgenin griye çevrilmiş hâli. */
    fun simge(k: String, tek: Boolean): Bitmap? = hazir(k, tek) ?: runCatching {
        val b = hepsi[k]?.b ?: return null; val d = b.getIcon(c.resources.displayMetrics.densityDpi) ?: return null
        (if (tek) tekRenk(d) else ozgun(d)).also { simgeler.put(k + tek, it) }
    }.getOrNull()
    private const val B = 160
    private fun ozgun(d: Drawable): Bitmap { val o = Bitmap.createBitmap(B, B, Bitmap.Config.ARGB_8888); val cv = Canvas(o); if (d is AdaptiveIconDrawable) { val t = B / 4; listOfNotNull(d.background, d.foreground).forEach { it.setBounds(-t, -t, B + t, B + t); it.draw(cv) } } else { d.setBounds(0, 0, B, B); d.draw(cv) }; return o }
    private fun tekRenk(d: Drawable): Bitmap {
        val o = Bitmap.createBitmap(B, B, Bitmap.Config.ARGB_8888); val cv = Canvas(o); val t = B / 4
        if (d is AdaptiveIconDrawable) {
            val m = if (Build.VERSION.SDK_INT >= 33) d.monochrome else null
            if (m != null) { m.mutate(); m.setTint(Color.WHITE); m.setBounds(-t, -t, B + t, B + t); m.draw(cv); return o }
            d.foreground?.let { it.setBounds(-t, -t, B + t, B + t); it.draw(cv) }
        } else { val p = B / 6; d.setBounds(p, p, B - p, B - p); d.draw(cv) }
        return griye(o)
    }
    /** Açık kısımları beyaza, koyuları griye çeker; tamamı koyu simge ters çevrilir ki koyu zeminde görünsün. */
    fun griye(o: Bitmap): Bitmap {
        val w = o.width; val p = IntArray(w * o.height); o.getPixels(p, 0, w, 0, 0, w, o.height); val say = IntArray(256); var top = 0
        for (x in p) { if (Color.alpha(x) < 90) continue; say[(Color.red(x) * 30 + Color.green(x) * 59 + Color.blue(x) * 11) / 100]++; top++ }
        if (top == 0) return o
        fun dilim(f: Float): Int { var t = 0; for (i in 0..255) { t += say[i]; if (t >= top * f) return i }; return 255 }
        val alt = dilim(.04f); val ust = dilim(.96f); val ters = ust < 110; val acik = (ust - alt).coerceAtLeast(1)
        for (i in p.indices) { val x = p[i]; val a = Color.alpha(x); if (a == 0) continue; val l = (Color.red(x) * 30 + Color.green(x) * 59 + Color.blue(x) * 11) / 100; var f = if (ust - alt < 30) 1f else ((l - alt).toFloat() / acik).coerceIn(0f, 1f); if (ters && ust - alt >= 30) f = 1 - f; val g = (70 + 185 * f).toInt(); p[i] = Color.argb(a, g, g, g) }
        o.setPixels(p, 0, w, 0, 0, w, o.height); return o
    }
}
