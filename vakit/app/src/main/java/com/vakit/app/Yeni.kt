package com.vakit.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.*
import android.app.*
import android.content.*
import android.location.*
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlin.math.*

// ============================ Camide sessiz ============================
/** Vakit girince telefonu susturur, süre dolunca eski hâline getirir. */
object CamiSessiz {
    data class Aralik(val bas: LocalDateTime, val bit: LocalDateTime)
    /** Cuma öğle: 10 dakika önce başlar, 60 dakika sürer. Sabah namazı dışarıda kalır. */
    fun araliklar(d: LocalDate, s: Durum = Depo.s): List<Aralik> { if (!s.cami) return emptyList(); val v = Vakitler.gun(d); fun an(dk: Int) = d.atStartOfDay().plusMinutes(dk.toLong())
 val cuma = d.dayOfWeek == DayOfWeek.FRIDAY
        return listOf(2, 3, 4, 5).mapNotNull { i -> if (cuma && i == 2) Aralik(an(v[2] - 10), an(v[2] + 50)) else if (s.camiCuma) null else Aralik(an(v[i]), an(v[i] + s.camiDk)) } }
    fun simdi(t: LocalDateTime, s: Durum = Depo.s) = araliklar(t.toLocalDate(), s).firstOrNull { t >= it.bas && t < it.bit }
    /** Sıradaki değişim anı: susma ya da açılma. */
    fun sirada(t: LocalDateTime, s: Durum = Depo.s): LocalDateTime? = (0L..7L).asSequence().flatMap { araliklar(t.toLocalDate().plusDays(it), s).asSequence() }.flatMap { sequenceOf(it.bas, it.bit) }.filter { it > t }.minOrNull()
    fun izin(c: Context) = c.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
    /** Aynı aralıkta bir kez susturur: kullanıcı sesi elle açarsa karışmaz. */
    fun uygula(c: Context, t: LocalDateTime = LocalDateTime.now()) { val p = c.getSharedPreferences("cami", 0); val am = c.getSystemService(AudioManager::class.java); val a = simdi(t); val koydugum = p.getInt("koy", -1)
        runCatching { if (a != null) { val k = a.bas.toString(); if (p.getString("k", "") != k) { val hedef = if (Depo.s.camiTam && izin(c)) AudioManager.RINGER_MODE_SILENT else AudioManager.RINGER_MODE_VIBRATE; val e = p.edit().putString("k", k); if (am.ringerMode == AudioManager.RINGER_MODE_NORMAL) { am.ringerMode = hedef; e.putInt("koy", hedef) }; e.apply() } }
        else if (koydugum >= 0) { if (am.ringerMode == koydugum) am.ringerMode = AudioManager.RINGER_MODE_NORMAL; p.edit().remove("koy").apply() } } }
}

// ============================ Yakındaki camiler ============================
data class Cami(val ad: String, val lat: Double, val lon: Double, val m: Int, val aci: Double) { /** Sokaklar dolandığı için kuş uçuşu yüzde 30 uzatılır, dakikada 80 metre. */ val dk get() = max(1, ceil(m * 1.3 / 80).toInt()); val yazi get() = if (m < 1000) "${(m + 5) / 10 * 10} m" else "%.1f km".format(java.util.Locale("tr"), m / 1000.0) }
object Camiler {
    var l by mutableStateOf<List<Cami>>(emptyList()); var hata by mutableStateOf(""); var is_ by mutableStateOf(false); var yer by mutableStateOf<Pair<Double, Double>?>(null)
    private val sunucu = listOf("https://overpass.private.coffee/api/interpreter", "https://overpass-api.de/api/interpreter", "https://overpass.kumi.systems/api/interpreter")
    fun uzak(a: Double, b: Double, c: Double, d: Double): Double { val r = PI / 180; val x = sin((c - a) * r / 2).pow(2) + cos(a * r) * cos(c * r) * sin((d - b) * r / 2).pow(2); return 12_742_000 * asin(sqrt(x)) }
    fun aci(a: Double, b: Double, c: Double, d: Double): Double { val r = PI / 180; return (atan2(sin((d - b) * r) * cos(c * r), cos(a * r) * sin(c * r) - sin(a * r) * cos(c * r) * cos((d - b) * r)) / r + 360) % 360 }
    /** OpenStreetMap yanıtı; aynı yapının iki kaydı teke iner. */
    fun coz(t: String, lat: Double, lon: Double): List<Cami> { val a = JSONObject(t).getJSONArray("elements"); val c = (0 until a.length()).mapNotNull { i -> val e = a.getJSONObject(i); val p = if (e.has("lat")) e else e.optJSONObject("center") ?: return@mapNotNull null; val g = e.optJSONObject("tags"); val la = p.getDouble("lat"); val lo = p.getDouble("lon"); Cami(g?.optString("name:tr")?.ifBlank { null } ?: g?.optString("name")?.ifBlank { null } ?: "Adsız cami", la, lo, uzak(lat, lon, la, lo).roundToInt(), aci(lat, lon, la, lo)) }.sortedBy { it.m }
        val o = ArrayList<Cami>(); c.sortedBy { it.ad == "Adsız cami" }.forEach { x -> if (o.none { uzak(it.lat, it.lon, x.lat, x.lon) < 45 }) o += x }; return o.sortedBy { it.m }.take(40) }
    private fun sor(u: String, q: String): String? = runCatching { val c = URL(u).openConnection() as HttpURLConnection; try { c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 10_000; c.readTimeout = 30_000; c.setRequestProperty("User-Agent", "Vakit (Android)"); c.outputStream.use { it.write(("data=" + java.net.URLEncoder.encode(q, "UTF-8")).toByteArray()) }; if (c.responseCode == 200) c.inputStream.bufferedReader().readText() else null } finally { c.disconnect() } }.getOrNull()
    suspend fun bul(c: Context, lat: Double, lon: Double) { if (is_) return; is_ = true; hata = ""; val f = File(c.filesDir, "camiler.json")
        val r = withContext(Dispatchers.IO) { val e = runCatching { JSONObject(f.readText()) }.getOrNull(); if (e != null && uzak(e.getDouble("a"), e.getDouble("o"), lat, lon) < 400 && System.currentTimeMillis() - e.getLong("t") < 30L * 86_400_000) return@withContext runCatching { coz(e.getString("j"), lat, lon) }.getOrNull()
            for (y in listOf(2500, 8000)) { val q = "[out:json][timeout:25];nwr(around:$y,$lat,$lon)[\"amenity\"=\"place_of_worship\"][\"religion\"=\"muslim\"];out center tags 150;"; for (u in sunucu) { val t = sor(u, q) ?: continue; val x = runCatching { coz(t, lat, lon) }.getOrNull() ?: continue; if (x.size >= 3 || y == 8000) { runCatching { f.writeText(JSONObject().put("a", lat).put("o", lon).put("t", System.currentTimeMillis()).put("j", t).toString()) }; return@withContext x }; break } }; null }
        yer = lat to lon; if (r == null) hata = "Cami listesi alınamadı. İnternetini kontrol edip yine dene." else { l = r; if (r.isEmpty()) hata = "Yakında haritaya işlenmiş cami bulunamadı." }; is_ = false }
    @android.annotation.SuppressLint("MissingPermission")
    suspend fun konum(c: Context): Pair<Double, Double>? { val m = c.getSystemService(LocationManager::class.java) ?: return null; val p = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER).filter { runCatching { m.isProviderEnabled(it) }.getOrDefault(false) }
        p.mapNotNull { runCatching { m.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }?.takeIf { System.currentTimeMillis() - it.time < 120_000 }?.let { return it.latitude to it.longitude }
        if (Build.VERSION.SDK_INT >= 30) for (x in p) withTimeoutOrNull(12_000) { suspendCancellableCoroutine<Location?> { k -> runCatching { m.getCurrentLocation(x, null, c.mainExecutor) { k.resume(it) } }.onFailure { k.resume(null) } } }?.let { return it.latitude to it.longitude }
        return p.mapNotNull { runCatching { m.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }?.let { it.latitude to it.longitude } }
}
private fun yolTarifi(c: Context, x: Cami) { val a = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${x.lat},${x.lon}&mode=w")); runCatching { c.startActivity(a) }.recoverCatching { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${x.lat},${x.lon}(${Uri.encode(x.ad)})"))) }.onFailure { Haber.ver("Harita uygulaması bulunamadı") } }

@Composable
fun CamiEkrani() {
    val c = LocalContext.current; val s = Depo.s; val kapsam = rememberCoroutineScope(); var merkez by remember { mutableStateOf(false) }; var sec by rememberSaveable { mutableIntStateOf(0) }; val o = rememberTextMeasurer(); val t = simdi(20_000)
    fun ara(izinli: Boolean) { kapsam.launch { val k = if (izinli) { Camiler.is_ = true; Camiler.konum(c).also { Camiler.is_ = false } } else null; merkez = k == null; sec = 0; val (a, b) = k ?: (s.lat to s.lon); Camiler.bul(c, a, b) } }
    val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { m -> ara(m.values.any { it }) }
    LaunchedEffect(Unit) { if (Camiler.l.isEmpty()) { if (c.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == 0) ara(true) else izin.launch(arrayOf(android.Manifest.permission.ACCESS_COARSE_LOCATION, android.Manifest.permission.ACCESS_FINE_LOCATION)) } }
    val l = Camiler.l; val x = l.getOrNull(sec); val (vi, vz) = Vakitler.sirada(t)
    ListeSayfa("Camiler", sag = { Ikon(Icons.Rounded.MyLocation, "Konumu yenile") { izin.launch(arrayOf(android.Manifest.permission.ACCESS_COARSE_LOCATION, android.Manifest.permission.ACCESS_FINE_LOCATION)) } }, ust = {
        if (merkez && l.isNotEmpty()) Yazi("Konumun alınamadı, ${s.ilce} merkezine göre gösteriliyor.", 16, Rk.soluk, modifier = Modifier.padding(4.dp, 0.dp, 4.dp, 10.dp)) }) {
        item { val nab = dongu(2600); val menzil = (l.take(14).lastOrNull()?.m ?: 1000).coerceIn(300, 8000) * 1.12f
            Column(Modifier.fillMaxWidth().cam(RoundedCornerShape(28.dp)).padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Cizim(342f, 300f, Modifier.fillMaxWidth(), "Çevrendeki camiler, kuzey yukarıda") { val m = Offset(171f, 158f); val y = 128f; for (k in 1..3) drawCircle(Color(0xFF2A5470), y * k / 3, m, style = Stroke(1.6f)); drawCircle(Rk.altin.copy(alpha = .35f * (1 - nab.value)), y * nab.value, m, style = Stroke(3f)); drawPath(yol("M171 10l8 14h-16z"), Rk.krem)
                    l.take(14).asReversed().forEach { q -> val r = y * (q.m / menzil).coerceAtMost(1f); val a = (q.aci - 90) * PI / 180; val p = m + Offset((r * cos(a)).toFloat(), (r * sin(a)).toFloat()); val se = q === x; if (se) drawLine(Rk.altin, m, p, 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 6f), -nab.value * 26)); translate(p.x - 11, p.y - 18) { drawPath(yol("M11 24C1 13 3 1 11 1S21 13 11 24Z"), if (se) Color(0xFFA5F0E3) else Color(0xFF6E93AC)); drawCircle(Rk.gece, 3.2f, Offset(11f, 9f)) } }
                    drawCircle(Brush.radialGradient(listOf(Color(0x807CE0D0), Color.Transparent), m, 40f), 40f, m); drawCircle(Color.White, 8f, m); val b = o.measure(if (menzil < 1000) "${(menzil / 10).toInt() * 10} m" else "%.1f km".format(java.util.Locale("tr"), menzil / 1000), TextStyle(Rk.buz, 14.sp / density / fontScale, fontFamily = Aleg)); drawText(b, topLeft = Offset(m.x - b.size.width / 2f, m.y + y - 17)) }
                if (Camiler.is_) Yazi("Camiler aranıyor", 19, Rk.altin, true) else if (x != null) { Baslik(x.ad, Modifier.padding(horizontal = 20.dp), 27); Yazi("${x.yazi}, yürüyerek ${x.dk} dakika", 19, Rk.altin, true)
                    val kalan = Duration.between(t, vz).toMinutes(); if (vi in 2..5 && kalan < 120) Yazi(if (kalan > x.dk) "${VAKITLER[vi]} ${saat(vz.hour * 60 + vz.minute)}, en geç ${vz.minusMinutes(x.dk.toLong()).let { saat(it.hour * 60 + it.minute) }} gibi çık" else "${VAKITLER[vi]} ezanına yetişmek için şimdi çık", 17, Rk.buz)
                    Spacer(Modifier.height(12.dp)); Dugme("Yol tarifi", Modifier.fillMaxWidth().padding(horizontal = 20.dp)) { yolTarifi(c, x) } } }
            Spacer(Modifier.height(10.dp)); if (Camiler.hata.isNotEmpty()) { Yazi(Camiler.hata, 18, Rk.krem); Spacer(Modifier.height(10.dp)); Dugme("Yine dene", Modifier.fillMaxWidth(), Rk.desen, Rk.krem) { ara(c.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == 0) } } }
        itemsIndexed(l) { i, q -> Row(Modifier.grup(i, l.size).background(if (i == sec) Rk.kum else Color.Transparent).clickable { sec = i }.heightIn(min = 66.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) { Hale(Icons.Rounded.Place, i == sec); Column(Modifier.weight(1f).padding(horizontal = 14.dp)) { Yazi(q.ad, 20, Rk.krem, true, satir = 1); Yazi("${q.yazi}, ${Hesap.yon(q.aci)}", 16, Rk.soluk) }; Yazi("${q.dk} dk", 19, Rk.altin, true) } }
        if (l.isNotEmpty()) item { Yazi("Harita verisi: © OpenStreetMap katkıcıları. Cami girişi ve ibadete açık olduğu yerinde farklı olabilir.", 14, Rk.soluk, modifier = Modifier.padding(4.dp, 14.dp)) }
    }
}

// ============================ Ezber ============================
object Ezber {
    /** Durak işaretleri tek başına kelime sayılmaz, öncekine yapışır. */
    fun kelimeler(t: String): List<String> { val o = ArrayList<String>(); t.trim().split(Regex("\\s+")).forEach { k -> if (k.none { it in '\u0621'..'\u064A' || it == '\u0671' } && o.isNotEmpty()) o[o.lastIndex] = o.last() + " " + k else o += k }; return o }
    /** 0: hepsi açık, 1: üçte biri, 2: üçte ikisi kapalı, 3: yalnız ilk kelime açık. */
    fun kapali(n: Int, seviye: Int): Set<Int> = when (seviye) { 0 -> emptySet(); 1 -> (0 until n).filter { it % 3 == 2 || (n < 3 && it == n - 1) }.toSet(); 2 -> (0 until n).filter { it % 3 != 0 }.toSet().ifEmpty { setOf(n - 1) }; else -> (1 until n).toSet().ifEmpty { setOf(0) } }
    fun seviye(s: Int, a: Int, d: Durum = Depo.s) = d.ezber["$s:$a"] ?: 0
    fun yaz(s: Int, a: Int, v: Int) = Depo.ver { it.copy(ezber = if (v <= 0) it.ezber - "$s:$a" else it.ezber + ("$s:$a" to v.coerceAtMost(4))) }
    fun biten(s: Int, d: Durum = Depo.s) = d.ezber.count { it.key.startsWith("$s:") && it.value >= 4 }
    val kisa = listOf(1, 114, 113, 112, 111, 110, 109, 108, 107, 106, 105, 104, 103, 102, 101, 100, 99, 97, 95, 94, 93)
}
@Composable
fun EzberSecEkrani() { val d = Depo.s; val suren = d.ezber.keys.map { it.substringBefore(':').toInt() }.distinct().sortedBy { Ezber.biten(it) == Kaynak.sureler[it - 1].ayet }; val l = (suren + Ezber.kisa).distinct()
    ListeSayfa("Ezber", ust = { Yazi("Bir sure seç. Kelimeler azar azar kapanır, sonunda ezberden okursun.", 18, Rk.krem, modifier = Modifier.padding(horizontal = 4.dp)); Spacer(Modifier.height(12.dp)) }) {
        itemsIndexed(l, key = { _, x -> x }) { i, no -> val s = Kaynak.sureler[no - 1]; val b = Ezber.biten(no); Row(Modifier.padding(bottom = 10.dp).then(if (i < 8) Modifier.gir(i) else Modifier).fillMaxWidth().heightIn(min = 76.dp).cam(RoundedCornerShape(28.dp), secili = b == s.ayet || no in suren, golge = 4.dp).clickable { Gez.git(Yol.Ezber(no)) }.padding(18.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) { val r = if (b == s.ayet || no in suren) Rk.krem else Rk.krem; Column(Modifier.weight(1f)) { Yazi(s.ad, 21, r, true); Yazi(if (b == s.ayet) "Ezberlendi" else if (no in suren) "$b / ${s.ayet} ayet" else "${s.ayet} ayet", 16, r) }; Text(s.arapca, color = Rk.altin, fontFamily = Amiri, fontSize = 27.sp) } }
        item { Dugme("Bütün sureler", Modifier.fillMaxWidth(), Rk.desen, Rk.krem) { Haber.ver("Sureyi aç, üstteki ezber düğmesine bas"); Gez.sekme(Yol.Sureler) } } }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EzberEkrani(no: Int, bas: Int) {
    val s = Kaynak.sureler[no - 1]; val l = Kaynak.ayetler[no]!!; val c = LocalContext.current; var i by rememberSaveable { mutableIntStateOf(if (bas > 0) bas - 1 else l.indexOfFirst { Ezber.seviye(no, it.no) < 4 }.coerceAtLeast(0)) }; val a = l[i]; val v = Ezber.seviye(no, a.no); val kel = remember(a) { Ezber.kelimeler(Kaynak.ayir(a).second) }; val acilan = remember(a, v) { mutableStateListOf<Int>() }; val kapali = Ezber.kapali(kel.size, if (v >= 4) 3 else v); var meal by rememberSaveable { mutableStateOf(true) }; val cal = Dinle.sure == no && Dinle.ayet == a.no
    DisposableEffect(Unit) { onDispose { Dinle.dur() } }; fun git(k: Int) { Dinle.dur(); i = k.coerceIn(0, l.lastIndex) }
    Sayfa(s.ad) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { l.forEachIndexed { k, x -> val w = Ezber.seviye(no, x.no); Box(Modifier.size(44.dp).clip(CircleShape).background(when { k == i -> Rk.altin; w >= 4 -> Rk.yesil; w > 0 -> Rk.bos; else -> Cukur }).clickable { git(k) }.semantics { contentDescription = "${x.no}. ayet, ${if (w >= 4) "ezberlendi" else "$w. adım"}" }, contentAlignment = Alignment.Center) { Yazi("${x.no}", 17, if (k == i) Rk.gece else Rk.krem, true) } } }
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth().cam(RoundedCornerShape(28.dp)).padding(18.dp, 20.dp)) {
            CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides LayoutDirection.Rtl) { FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(2.dp)) { kel.forEachIndexed { k, w -> val g = k in kapali && k !in acilan
                Box(Modifier.then(if (g) Modifier.padding(vertical = 12.dp).clip(RoundedCornerShape(16.dp)).background(Color(0x477CE0D0)).clickable(onClickLabel = "Kelimeyi aç") { acilan += k } else Modifier).semantics { if (g) contentDescription = "Kapalı kelime" }) { Arapca(w, 40, if (g) Color.Transparent else if (k in kapali) Rk.altin else Rk.krem, Modifier.then(if (g) Modifier.heightIn(max = 50.dp) else Modifier)) } } } }
            if (meal) { Spacer(Modifier.height(8.dp)); Yazi(a.tr, 20, Color(0xFFE3EEF7), modifier = Modifier.fillMaxWidth(), hiza = TextAlign.Center) } }
        Spacer(Modifier.height(12.dp)); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Dugme(if (cal) "Durdur" else "3 kez dinle", Modifier.weight(1f), Rk.desen, Rk.krem, 50) { if (cal) Dinle.dur() else Dinle.bas(no, a.no, 3) }; Dugme(if (meal) "Meali gizle" else "Meali göster", Modifier.weight(1f), Rk.desen, Rk.krem, 50) { meal = !meal } }
        Spacer(Modifier.height(20.dp)); Yazi(when { v >= 4 -> "Bu ayeti ezberledin. Arada bir yine yokla."; v == 0 -> "Dinle, bakarak üç kez oku. Hazırsan ilerle."; v == 3 -> "Yalnız ilk kelime açık. Ezberden oku, sonra kontrol et."; else -> "Kapalı kelimeleri aklından tamamla. Takılırsan üstüne dokun." }, 18, Rk.buz)
        Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { repeat(4) { k -> Box(Modifier.weight(1f).height(9.dp).clip(CircleShape).background(if (k < v) Rk.altin else Rk.bos)) } }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { if (v > 0) Dugme("Takıldım", Modifier.weight(1f), Rk.desen, Rk.krem, 60) { titret(c, 15); acilan.clear(); Ezber.yaz(no, a.no, minOf(v, 4) - if (v >= 4) 2 else 1) }
            Dugme(if (v >= 4) "Sonraki ayet" else if (v == 0) "Okudum, kapat" else "Bildim", Modifier.weight(1f), boy = 60) { titret(c, 15); if (v < 4) Ezber.yaz(no, a.no, v + 1); if (v >= 3) { if (Ezber.biten(no) == s.ayet) Haber.ver("${s.ad} suresi ezberlendi") else l.indices.firstOrNull { it > i && Ezber.seviye(no, l[it].no) < 4 }?.let(::git) ?: l.indices.firstOrNull { Ezber.seviye(no, l[it].no) < 4 }?.let(::git) } } }
        Yazi("${Ezber.biten(no)} / ${s.ayet} ayet ezberlendi", 17, Rk.altin, true, Modifier.padding(top = 16.dp)) }
}

// ============================ Dinlerken uyu ============================
object Uyku { var sure by mutableIntStateOf(0); var ayet by mutableIntStateOf(0); var bitis by mutableLongStateOf(0L)
    /** Son dakikada yavaşça kısılır. */
    fun ses(kalan: Long) = if (kalan >= 60_000) .85f else (.85f * kalan / 60_000f).coerceIn(0f, .85f)
    /** Çalınacak sıra: Fâtiha ve Tevbe dışında önce besmele; biten sure başa döner. */
    fun sonraki(s: Int, a: Int): Int = if (a >= Kaynak.sureler[s - 1].ayet) 1 else a + 1
    fun basla(c: Context, s: Int, dk: Int) { Dinle.dur(); c.startForegroundService(Intent(c, UykuServisi::class.java).putExtra("s", s).putExtra("dk", dk)) }
    fun dur(c: Context) { c.stopService(Intent(c, UykuServisi::class.java)) }
}
class UykuServisi : Service() {
    private var p: android.media.MediaPlayer? = null; private val el = android.os.Handler(android.os.Looper.getMainLooper()); private val is_ = java.util.concurrent.Executors.newSingleThreadExecutor(); private var hata = 0; private var kapandi = false; private var odak: android.media.AudioFocusRequest? = null
    override fun onBind(i: Intent?) = null
    private fun dosya(s: Int, a: Int) = File(File(cacheDir, "ses").apply { mkdirs() }, "%03d%03d.mp3".format(s, a))
    private fun indirSes(s: Int, a: Int): File? { val f = dosya(s, a); if (f.length() > 1000) return f; return runCatching { val c = URL("https://everyayah.com/data/Alafasy_64kbps/${f.name}").openConnection() as HttpURLConnection; c.connectTimeout = 10_000; c.readTimeout = 20_000; try { if (c.responseCode != 200) return null; val t = File(f.path + ".t"); c.inputStream.use { g -> t.outputStream().use { g.copyTo(it) } }; t.renameTo(f); f } finally { c.disconnect() } }.getOrNull() }
    override fun onStartCommand(i: Intent?, fl: Int, id: Int): Int {
        if (i == null || i.action == "DUR") { stopSelf(); return START_NOT_STICKY }
        val s = i.getIntExtra("s", 67); val dk = i.getIntExtra("dk", 20); val nm = getSystemService(NotificationManager::class.java); nm.createNotificationChannel(NotificationChannel("uyku", "Dinlerken uyu", NotificationManager.IMPORTANCE_LOW))
        Uyku.sure = s; Uyku.bitis = System.currentTimeMillis() + dk * 60_000L
        val n = Notification.Builder(this, "uyku").setSmallIcon(R.drawable.ic_notif).setColor(0xFF2B7A78.toInt()).setContentTitle("${Kaynak.sureler[s - 1].ad} suresi").setContentText("${LocalDateTime.now().plusMinutes(dk.toLong()).let { saat(it.hour * 60 + it.minute) }} gibi kendiliğinden kapanır").setOngoing(true).setContentIntent(PendingIntent.getActivity(this, 61, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .addAction(Notification.Action.Builder(null, "Durdur", PendingIntent.getService(this, 62, Intent(this, UykuServisi::class.java).setAction("DUR"), PendingIntent.FLAG_IMMUTABLE)).build()).build()
        runCatching { if (Build.VERSION.SDK_INT >= 29) startForeground(61, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(61, n) }.onFailure { stopSelf(); return START_NOT_STICKY }
        val am = getSystemService(AudioManager::class.java); odak?.let { am.abandonAudioFocusRequest(it) }; odak = android.media.AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(oz).setOnAudioFocusChangeListener { if (it == AudioManager.AUDIOFOCUS_LOSS || it == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) stopSelf() }.build().also { am.requestAudioFocus(it) }
        el.removeCallbacksAndMessages(null); el.post(object : Runnable { override fun run() { val k = Uyku.bitis - System.currentTimeMillis(); if (k <= 0) { stopSelf(); return }; runCatching { p?.setVolume(Uyku.ses(k), Uyku.ses(k)) }; el.postDelayed(this, 1000) } }); hata = 0
        if (s == 1 || s == 9) cal(s, 1) else cal(1, 1, s); return START_NOT_STICKY }
    private val oz = android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build()
    /** asil > 0: besmele çalıyor, ardından asıl surenin ilk ayeti gelir. */
    private fun cal(s: Int, a: Int, asil: Int = 0) { if (kapandi) return; val (s2, a2) = if (asil > 0) asil to 1 else s to Uyku.sonraki(s, a); is_.execute { val f = indirSes(s, a); el.post { if (kapandi) return@post
        if (f == null) { if (++hata > 3) { Haber.ver("Ses için internet gerekiyor"); stopSelf() } else el.postDelayed({ cal(s, a, asil) }, 4000); return@post }; hata = 0; p?.release(); if (asil == 0) Uyku.ayet = a
        p = runCatching { android.media.MediaPlayer().apply { setAudioAttributes(oz); setWakeMode(this@UykuServisi, android.os.PowerManager.PARTIAL_WAKE_LOCK); setDataSource(f.path); setOnCompletionListener { cal(s2, a2) }; prepare(); val v = Uyku.ses(Uyku.bitis - System.currentTimeMillis()); setVolume(v, v); start() } }.getOrElse { f.delete(); if (++hata <= 3) cal(s2, a2) else stopSelf(); null } }; indirSes(s2, a2) } }
    override fun onDestroy() { kapandi = true; el.removeCallbacksAndMessages(null); p?.release(); p = null; is_.shutdownNow(); odak?.let { getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) }; Uyku.sure = 0; Uyku.ayet = 0; Uyku.bitis = 0
        runCatching { val d = File(cacheDir, "ses").listFiles().orEmpty().sortedBy { it.lastModified() }; var b = d.sumOf { it.length() }; d.forEach { if (b > 60_000_000) { b -= it.length(); it.delete() } } }; super.onDestroy() }
}
@Composable
fun UykuEkrani() {
    val c = LocalContext.current; val d = Depo.s; val acik = Uyku.sure > 0; var t by remember { mutableLongStateOf(System.currentTimeMillis()) }; LaunchedEffect(acik) { while (acik) { t = System.currentTimeMillis(); delay(500) } }; var hepsi by remember { mutableStateOf(false) }
    Sayfa("Dinle, uyu") {
        val p = dongu(4200, true); Cizim(358f, if (acik) 340f else 230f, Modifier.fillMaxWidth()) { val m = Offset(179f, if (acik) 170f else 112f); val o = if (acik) 1f else .62f; drawCircle(Brush.radialGradient(listOf(Color(0x4DDDEBF7), Color.Transparent), m, 170f * o), 170f * o, m); listOf(110f to .5f, 140f to .3f, 168f to .16f).forEach { (r, a) -> drawCircle(Color(0xFFA9D8DE).copy(alpha = a), (r + 4 * p.value) * o, m, style = Stroke(1.5f)) }; translate(m.x - 302, m.y - 148) { scale(2.6f * o, 2.6f * o, Offset(302f, 148f)) { rotate(-8f, Offset(302f, 148f)) { drawPath(yol(AY), Color(0xFFE8F1F8)) } } } }
        if (acik) { val k = ((Uyku.bitis - t) / 1000).coerceAtLeast(0); Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { Baslik("${Kaynak.sureler[Uyku.sure - 1].ad} suresi", boy = 33); if (Uyku.ayet > 0) Yazi("${Uyku.ayet}. ayet", 18, Rk.soluk); SayacYazi(k, "${k / 60} dakika ${k % 60} saniye kaldı", 72, false); Yazi("Son dakikada yavaşça kısılır, sonra kapanır. Ekranı kapatabilirsin.", 18, Rk.soluk, modifier = Modifier.padding(16.dp, 6.dp, 16.dp, 18.dp), hiza = TextAlign.Center); Ikon(Icons.Rounded.Stop, "Durdur", Rk.altin, boy = 84) { Uyku.dur(c) } } }
        else { Yazi("Ne dinleyeceksin?", 19, kalin = true); Spacer(Modifier.height(10.dp)); val one = listOf(67, 36, 55, 56, 32, 1); val l = if (hepsi) (1..114).toList() else (listOf(d.uykuSure) + one).distinct().take(6)
            l.chunked(2).forEach { s -> Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { s.forEach { n -> val e = n == d.uykuSure; Box(Modifier.weight(1f).heightIn(min = 56.dp).clip(CircleShape).background(if (e) Turkuaz else SolidColor(Cukur)).clickable(role = Role.RadioButton) { Depo.ver { it.copy(uykuSure = n) } }.semantics { selected = e }.padding(12.dp), contentAlignment = Alignment.Center) { Yazi(Kaynak.sureler[n - 1].ad, 19, if (e) Rk.gece else Rk.krem, true, satir = 1) } }; if (s.size == 1) Spacer(Modifier.weight(1f)) } }
            if (!hepsi) Box(Modifier.heightIn(min = 48.dp).clickable { hepsi = true }, contentAlignment = Alignment.CenterStart) { Yazi("Bütün sureler", 18, Rk.altin, true) }
            Spacer(Modifier.height(10.dp)); Yazi("Kaç dakika sonra kapansın?", 19, kalin = true); Spacer(Modifier.height(10.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(10, 20, 30, 45, 60).forEach { x -> val e = x == d.uykuDk; Dugme("$x", Modifier.weight(1f), if (e) Rk.altin else Rk.desen, if (e) Rk.gece else Rk.krem, 54) { Depo.ver { it.copy(uykuDk = x) } } } }
            Spacer(Modifier.height(22.dp)); Dugme("Başlat", Modifier.fillMaxWidth(), boy = 62) { Uyku.basla(c, d.uykuSure, d.uykuDk) }; Yazi("Mişari Râşid el-Afâsî okur. İlk dinleyişte ${d.uykuDk / 2} MB kadar internet harcar, sonra telefondan çalar.", 16, Rk.buz, modifier = Modifier.padding(top = 12.dp)) }
    }
}

@Composable
fun SessizEkrani() { val s = Depo.s; val c = LocalContext.current; var izinli by remember { mutableStateOf(CamiSessiz.izin(c)) }; fun kur(f: (Durum) -> Durum) { Depo.ver(f); runCatching { Alarm.kur(c) } }
    val git = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { izinli = CamiSessiz.izin(c); if (izinli) kur { it.copy(camiTam = true) } }
    Sayfa("Camide sessiz") { Cizim(358f, 236f, Modifier.fillMaxWidth()) { translate(64f, 0f) { val m = Offset(115f, 118f); drawCircle(Brush.radialGradient(listOf(Color(0xFF2E6A83), Color(0xFF0B1E33)), Offset(90f, 60f), 190f), 104f, m); drawCircle(Rk.altin.copy(alpha = if (s.cami) .8f else .3f), 112f, m, style = Stroke(2f)); drawPath(yol("M78 146V108a37 37 0 0 1 74 0v38l10 14H68zM103 172h24"), Color(0xFFE3EEF7), style = Stroke(6f, cap = StrokeCap.Round, join = StrokeJoin.Round)); if (s.cami) drawLine(Rk.altin, Offset(66f, 66f), Offset(166f, 170f), 7f, StrokeCap.Round) } }
        Yazi("Vakit girince telefon susar, süre dolunca eski hâline döner. Sesi elle açarsan karışmaz.", 19, Rk.buz, modifier = Modifier.padding(14.dp, 12.dp), hiza = TextAlign.Center); Liste { AnahtarKart("Kendiliğinden sustur", if (s.cami) CamiSessiz.sirada(LocalDateTime.now())?.let { "Sıradaki değişim ${saat(it.hour * 60 + it.minute)}" } ?: "" else "Kapalı", s.cami) { v -> kur { it.copy(cami = v) } }
            if (s.cami) { AnahtarKart("Yalnız cuma namazı", "Ezandan 10 dakika önce, 60 dakika", s.camiCuma) { v -> kur { it.copy(camiCuma = v) } }
                if (!s.camiCuma) Column(Modifier.padding(18.dp, 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { Yazi("Her vakitte kaç dakika?", 19, kalin = true); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(15, 20, 30, 45, 60).forEach { x -> val e = x == s.camiDk; Dugme("$x", Modifier.weight(1f), if (e) Rk.altin else Rk.desen, if (e) Rk.gece else Rk.krem, 54) { kur { it.copy(camiDk = x) } } } }; Yazi("Öğle, ikindi, akşam ve yatsıda çalışır.", 16, Rk.soluk) }
                AnahtarKart("Titreşim de olmasın", if (izinli) "Tam sessiz" else "Rahatsız Etme izni ister", s.camiTam && izinli) { v -> if (v && !izinli) runCatching { git.launch(Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) } else kur { it.copy(camiTam = v) } } } } }
}
