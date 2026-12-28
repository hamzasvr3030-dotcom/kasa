package com.kasa.merkez

import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ============================ Ekosistem haritası ============================

/** Uygulamalar arası bir bağ: [from] → [to]; her iki tarafın en az bu sürümde olması gerekir. */
data class EcoLink(val from: String, val fromMin: String, val to: String, val toMin: String, val title: String, val desc: String)

object EcoMap {
    const val KASA = "com.kasa.merkez"; const val IZ = "com.iz.gunluk"; const val KADRAJ = "com.perde.oynatici"; const val NUSHA = "com.nusha.okuyucu"
    const val DEFTER = "com.acikdefter.app"; const val ROTA = "com.rota.app"; const val SEYIR = "com.seyir.ekran"; const val CEVIR = "com.hamza.cevirbak2"

    val LINKS = listOf(
        EcoLink(ROTA, "2.1.1", DEFTER, "2.2.0", "Görevler", "Rota'ya eklenen görev Açık Defter'e anında düşer, defterdekiler Rota'ya gider"),
        EcoLink(DEFTER, "2.3.0", SEYIR, "2.3.0", "Çalışma bloğu → odak", "Açık Defter'deki blok başlayınca Seyir dikkat dağıtanları kilitler"),
        EcoLink(ROTA, "2.2.0", DEFTER, "2.3.0", "Odak → blok yapıldı", "Rota'da bloğun yarısından fazlası odakta geçerse blok işaretlenir"),
        EcoLink(SEYIR, "2.3.0", DEFTER, "2.3.0", "Seyir odağı → blok yapıldı", "Seyir odak oturumu çalışma bloğunu işaretler"),
        EcoLink(NUSHA, "2.2.0", DEFTER, "2.4.0", "Okuma süresi → blok yapıldı", "Nüsha'da o derse ait okuma süresi bloğu işaretler"),
        EcoLink(NUSHA, "2.1.0", DEFTER, "2.3.0", "Sınavlar → final modu", "Sınava 10 gün kala çalışma blokları o derse döner"),
        EcoLink(DEFTER, "2.4.0", IZ, "2.2.0", "Akşam çalışma özeti", "Günün çalışma blokları İz'de günlüğe özet olarak düşer"),
        EcoLink(IZ, "2.0.0", DEFTER, "2.2.0", "Ruh hâli", "Bugün kartında İz'deki ruh hâli ve seri"),
        EcoLink(SEYIR, "2.1.0", ROTA, "2.1.0", "Adım alışkanlığı", "Seyir'in adım sayısı Rota'daki adım alışkanlığını doldurur"),
        EcoLink(NUSHA, "2.0.0", CEVIR, "2.0.0", "Ortak kelime listesi", "Çevir Bak'ta kaydedilen kelime Nüsha'nın kartlarına girer"),
        EcoLink(KADRAJ, "3.0.0", IZ, "2.0.0", "Günün şarkısı", "En çok dinlediğin şarkı İz'de güne eklenir"),
        EcoLink(KADRAJ, "3.0.0", SEYIR, "2.0.0", "İzleme dengesi", "Kadraj'da eğlence/ders izleme süresi Seyir raporunda"),
    )

    enum class St(val label: String) { OK("çalışıyor"), MISSING("kurulu değil"), OLD("güncelle"), KEY("imza tanınmıyor") }

    fun status(ctx: Context, l: EcoLink): Pair<St, String> {
        for ((pkg, min) in listOf(l.from to l.fromMin, l.to to l.toMin)) {
            val n = Store.app(pkg)?.name ?: pkg
            val pi = Installed.info(ctx, pkg) ?: return St.MISSING to "$n kurulu değil"
            if (Installed.certs(pi).none { it in TRUSTED }) return St.KEY to "$n ekosistem imzasıyla imzalı değil"
            val v = pi.versionName ?: "0"
            if (cmpVer(v, min) < 0) return St.OLD to "$n en az $min olmalı (yüklü $v)"
        }
        return St.OK to "çalışıyor"
    }
}

@Composable
fun EcoMapSection() {
    val ctx = LocalContext.current
    val t = Ui.tick
    val rows = remember(t) { EcoMap.LINKS.map { it to EcoMap.status(ctx, it) } }
    val ok = rows.count { it.second.first == EcoMap.St.OK }
    Label("Ekosistem haritası · $ok/${rows.size} bağ çalışıyor", modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
    Card(Modifier.fillMaxWidth(), pad = 12.dp) {
        rows.forEach { (l, s) ->
            val c = when (s.first) { EcoMap.St.OK -> K.Accent; EcoMap.St.OLD -> K.Warn; else -> K.Red }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 5.dp)) { Dot(c, 10.dp) }
                Column(Modifier.padding(start = 10.dp).weight(1f)) {
                    Text("${Store.app(l.from)?.name ?: l.from} → ${Store.app(l.to)?.name ?: l.to} · ${l.title}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(if (s.first == EcoMap.St.OK) l.desc else s.second, style = T.Small, color = if (s.first == EcoMap.St.OK) K.Muted else c)
                }
            }
        }
    }
}

// ============================ Depolama ============================

object AppStorage {
    data class Use(val app: Long, val data: Long, val cache: Long) { val total get() = app + data }

    fun granted(ctx: Context): Boolean {
        val ao = ctx.getSystemService(AppOpsManager::class.java)
        val m = if (Build.VERSION.SDK_INT >= 29) ao.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        else @Suppress("DEPRECATION") ao.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        return m == AppOpsManager.MODE_ALLOWED
    }

    fun of(ctx: Context, pkg: String): Use? = runCatching {
        val s = ctx.getSystemService(StorageStatsManager::class.java).queryStatsForPackage(StorageManager.UUID_DEFAULT, pkg, Process.myUserHandle())
        Use(s.appBytes, s.dataBytes, s.cacheBytes)
    }.getOrNull()

    fun askAccess(ctx: Context) = runCatching {
        ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.recoverCatching { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

    fun openInfo(ctx: Context, pkg: String) = runCatching {
        ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Uygulama ayrıntısında: uygulama / veri / önbellek boyutu. */
@Composable
fun StorageCard(pkg: String) {
    val ctx = LocalContext.current
    val t = Ui.tick
    var granted by remember { mutableStateOf(AppStorage.granted(ctx)) }
    var use by remember { mutableStateOf<AppStorage.Use?>(null) }
    LaunchedEffect(pkg, t, granted) { if (granted) use = withContext(Dispatchers.IO) { AppStorage.of(ctx, pkg) } }
    // ayarlardan dönünce izni yeniden kontrol et
    LaunchedEffect(Unit) { while (!granted) { kotlinx.coroutines.delay(1500); granted = AppStorage.granted(ctx) } }
    Label("Depolama", modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
    Card(Modifier.fillMaxWidth(), pad = 12.dp) {
        if (!granted) {
            Text("Uygulamaların veri ve önbellek boyutunu görmek için Kasa'ya \"Kullanım erişimi\" ver.", style = T.Small, color = K.Muted)
            Text("İzin ver", color = K.Accent, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp).clickable { AppStorage.askAccess(ctx) })
            return@Card
        }
        val u = use
        if (u == null) { Text("Uygulama kurulu değil ya da boyut okunamadı.", style = T.Small, color = K.Muted); return@Card }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile("Uygulama", mb(u.app), "", K.Cyan, Modifier.weight(1f))
            Tile("Veri", mb(u.data - u.cache), "", K.Accent, Modifier.weight(1f))
            Tile("Önbellek", mb(u.cache), "", K.Warn, Modifier.weight(1f))
        }
        Text("Önbelleği temizle / depolama ayarları", color = K.Accent, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp).clickable { AppStorage.openInfo(ctx, pkg) })
    }
}

/** Sağlık ekranında: bütün uygulamaların toplam kapladığı yer. */
@Composable
fun StorageSummary() {
    val ctx = LocalContext.current
    val t = Ui.tick
    if (!AppStorage.granted(ctx)) return
    val list by produceState(emptyList<Pair<AppDef, AppStorage.Use>>(), t) {
        value = withContext(Dispatchers.IO) { Store.apps().mapNotNull { a -> AppStorage.of(ctx, a.pkg)?.let { a to it } }.sortedByDescending { it.second.total } }
    }
    if (list.isEmpty()) return
    Label("Depolama · toplam ${mb(list.sumOf { it.second.total })}", modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
    Card(Modifier.fillMaxWidth(), pad = 12.dp) {
        val max = list.first().second.total.coerceAtLeast(1)
        list.forEach { (a, u) ->
            Row(Modifier.fillMaxWidth().clickable { Ui.detail = a.pkg }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(a.name, modifier = Modifier.width(96.dp), fontSize = 14.sp)
                Box(Modifier.weight(1f).height(8.dp)) {
                    Box(Modifier.fillMaxWidth((u.total.toFloat() / max).coerceIn(0.02f, 1f)).fillMaxHeight().background(androidx.compose.ui.graphics.Color(a.color), Sh.Chip))
                }
                Text(mb(u.total), style = T.Small, color = K.Muted, modifier = Modifier.padding(start = 8.dp).width(64.dp))
            }
        }
    }
}

/** Yüklü sürümle en yeni sürüm arasındaki bütün sürüm notları (eskiden yeniye). */
fun changesSince(rels: List<Rel>, installed: String?, top: Rel): List<Rel> =
    rels.filter { cmpVer(it.version, top.version) <= 0 && (installed == null || cmpVer(it.version, installed) > 0) }
        .distinctBy { it.version }.sortedWith { x, y -> cmpVer(x.version, y.version) }.let { if (installed == null) it.takeLast(1) else it }

@Composable
fun ChangesCard(rels: List<Rel>, installed: String?, top: Rel) {
    val list = remember(rels, installed, top) { changesSince(rels, installed, top) }.filter { it.notes.isNotBlank() }
    if (list.isEmpty()) return
    Card(Modifier.fillMaxWidth().padding(top = 12.dp), pad = 12.dp, accent = K.Accent) {
        Text(if (installed == null) "Bu sürümde neler var" else "$installed → ${top.version}: neler değişti", fontWeight = FontWeight.Bold)
        list.takeLast(5).reversed().forEach { r ->
            Text(r.version, color = K.Accent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            r.notes.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("SHA") }.take(8).forEach { line ->
                Text("• " + line.removePrefix("- ").removePrefix("* "), style = T.Small)
            }
        }
        if (list.size > 5) Text("+${list.size - 5} eski sürüm daha", style = T.Small, color = K.Muted, modifier = Modifier.padding(top = 6.dp))
    }
}

// ============================ Köprü sunucusu (Claude) ============================
/** Herkese açık /health: sunucu ve veritabanı ayakta mı, son yedek, uygulamaların son eşitlemesi (veri içermez). */
object KopruHealth {
    const val URL = "https://kopru.hamzasvr3030.workers.dev/health"
    val NAMES = mapOf("iz" to "İz", "rota" to "Rota", "defter" to "Açık Defter", "nusha" to "Nüsha", "seyir" to "Seyir", "kadraj" to "Kadraj")
    data class H(val ok: Boolean, val ms: Long, val backup: String?, val apps: List<Triple<String, Long, Boolean>>, val error: String?)

    /** Son denetimin sonucu; durum widget'ı ağa çıkmadan bunu gösterir. */
    fun son(ctx: android.content.Context): Boolean? = ctx.getSharedPreferences("kopru", 0).let { if (it.contains("ok")) it.getBoolean("ok", false) else null }

    suspend fun check(): H = bak().also { runCatching { Store.ctx.getSharedPreferences("kopru", 0).edit().putBoolean("ok", it.ok).apply() } }

    private suspend fun bak(): H = withContext(Dispatchers.IO) {
        val t0 = System.currentTimeMillis()
        runCatching {
            val c = java.net.URL(URL).openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 10_000; c.readTimeout = 15_000
            val code = c.responseCode
            val o = org.json.JSONObject(c.inputStream.bufferedReader().use { it.readText() }); c.disconnect()
            val a = o.optJSONObject("apps") ?: org.json.JSONObject()
            val apps = a.keys().asSequence().map { k -> val x = a.getJSONObject(k); Triple(k, x.optLong("lastOk"), x.optBoolean("error")) }.sortedBy { it.first }.toList()
            H(code == 200 && o.optBoolean("ok"), System.currentTimeMillis() - t0, o.optString("lastBackup").takeIf { it.isNotBlank() && it != "null" }, apps, null)
        }.getOrElse { H(false, System.currentTimeMillis() - t0, null, emptyList(), it.javaClass.simpleName + (it.message?.let { m -> ": " + m.take(60) } ?: "")) }
    }
}

@Composable
fun KopruSection() {
    val t = Ui.tick
    var h by remember { mutableStateOf<KopruHealth.H?>(null) }
    LaunchedEffect(t) { h = KopruHealth.check() }
    Label("Köprü · Claude sunucusu", modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
    Card(Modifier.fillMaxWidth(), pad = 12.dp) {
        val x = h
        if (x == null) { Text("Denetleniyor…", style = T.Small, color = K.Muted); return@Card }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(if (x.ok) K.Accent else K.Red, 10.dp)
            Text(if (x.ok) "Çalışıyor · ${x.ms} ms" else "Ulaşılamıyor${x.error?.let { " · $it" } ?: ""}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(start = 10.dp))
        }
        Text("Son yedek: ${x.backup ?: "henüz yok"}", style = T.Small, color = K.Muted, modifier = Modifier.padding(top = 6.dp))
        val now = System.currentTimeMillis()
        x.apps.forEach { (k, last, err) ->
            val age = if (last > 0) now - last else Long.MAX_VALUE
            val c = when { err -> K.Red; age > 2 * 86_400_000L -> K.Warn; else -> K.Accent }
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Dot(c, 8.dp)
                Text("${KopruHealth.NAMES[k] ?: k} · " + (if (last > 0) "son eşitleme ${ago(last)}" else "hiç eşitlenmedi") + (if (err) " · son denemede hata" else ""),
                    style = T.Small, color = if (err) K.Red else K.Muted, modifier = Modifier.padding(start = 8.dp))
            }
        }
        if (x.ok && x.apps.isEmpty()) Text("Henüz hiçbir uygulama durum bildirmedi (yeni sürümleri kurunca görünür).", style = T.Small, color = K.Muted, modifier = Modifier.padding(top = 6.dp))
    }
}
