package com.esik.ana

import android.Manifest
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

val HAREKET_AD = linkedMapOf("yok" to "Hiçbiri", "ara" to "Arama", "panel" to "Bildirim paneli", "not" to "Hızlı not", "kapat" to "Ekranı kapat", "fener" to "Fener", "kamera" to "Kamera", "telefon" to "Telefon", "hesap" to "Hesap makinesi", "kilit" to "Kilit sayfası", "duzen" to "Ekranı düzenle", "ac" to "Kilidi aç")
private val EV_H = listOf("yok", "ara", "panel", "not", "kapat", "fener", "kamera", "telefon", "kilit", "duzen"); private val KILIT_H = listOf("yok", "not", "kamera", "telefon", "hesap", "fener", "kapat", "ac")
val HAREKETLER = listOf(Triple("asagi", "Aşağı kaydır", true), Triple("yukari", "Yukarı kaydır", true), Triple("cift", "İki kez dokun", true), Triple("iki", "İki parmakla aşağı", true), Triple("ksol", "Sola kaydır", false), Triple("ksag", "Sağa kaydır", false), Triple("kcift", "İki kez dokun", false))

object Izin {
    fun ev(c: Context) = runCatching { c.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == c.packageName }.getOrDefault(false)
    fun kisi(c: Context) = c.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
    fun xiaomi() = Build.MANUFACTURER.lowercase(java.util.Locale.ROOT) in listOf("xiaomi", "redmi", "poco")
    /** Xiaomi'nin kendi izinleri: null = okunamadı. 10020 kilit ekranında göster, 10021 arka planda açıl, 10008 otomatik başlat. */
    fun mi(c: Context, op: Int): Boolean? = runCatching { val o = c.getSystemService(Context.APP_OPS_SERVICE); val m = o.javaClass.getMethod("checkOpNoThrow", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, String::class.java); (m.invoke(o, op, android.os.Process.myUid(), c.packageName) as Int) == 0 }.getOrNull()
    fun kilit(c: Context): Boolean? = if (!xiaomi()) true else { val a = mi(c, 10020); val b = mi(c, 10021); if (a == null || b == null) null else a && b }
    fun oto(c: Context): Boolean? = if (!xiaomi()) true else mi(c, 10008)
    fun ac(c: Context, vararg l: Intent) { for (i in l) if (runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return }
    private fun detay(c: Context) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}"))
    fun kilitAc(c: Context) = ac(c, Intent("miui.intent.action.APP_PERM_EDITOR").setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity").putExtra("extra_pkgname", c.packageName), detay(c))
    fun otoAc(c: Context) = ac(c, Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")), detay(c))
    fun evAyari(c: Context) = ac(c, Intent(Settings.ACTION_HOME_SETTINGS), Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS), Intent(Settings.ACTION_SETTINGS))
}

@Composable
private fun Sayfa(ad: String, geri: (() -> Unit)?, alt: String? = null, ic: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize().background(Color(0xFF070707)).verticalScroll(rememberScrollState()).systemBarsPadding().imePadding().padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { if (geri != null) Yuvarlak("geri", "Geri", 46, bas = geri); Column { Yazi(ad, if (geri == null) 30 else 26, Modifier.padding(start = if (geri == null) 6.dp else 0.dp), kal = 600, sikla = -.02f); if (alt != null) Yazi(alt, 15, renk = Gri) } }; ic()
}

@Composable
fun AyarSayfasi(ilk: String, bitti: () -> Unit) {
    var s by remember { mutableStateOf(ilk) }; val a = Depo.a; val c = LocalContext.current; var iz by remember { mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { iz++; onPauseOrDispose { } }
    val geri: () -> Unit = { s = when { s.startsWith("h:") -> "hareket"; s == "macekle" -> "mac"; else -> "" } }
    BackHandler(s != "" && !(s == "kurulum" && !a.kuruldu), geri)
    when {
        s == "kurulum" -> Kurulum(iz) { Depo.ayar { it.copy(kuruldu = true) }; if (ilk == "kurulum") bitti() else s = "" }
        s == "duvar" -> DuvarSec(a, geri)
        s == "duzen" -> Sayfa("Düzen", geri, "Sütun x satır. Taşanlar kaybolmaz, sonraki sayfaya geçer.") { Kutu { listOf(4 to 6, 5 to 6, 5 to 7, 5 to 8).forEach { (k, r) -> Satir("$k x $r", secili = a.kol == k && a.sat == r) { Depo.ayar { it.copy(kol = k, sat = r) }; Depo.koy(Izgara(k, r).yeniden(Depo.oge)) } } } }
        s == "simge" -> Sayfa("Simgeler", geri) { Kutu { Satir("Tek renk", alt = "Hepsi koyu zeminde beyaz", secili = a.tekRenk) { Depo.ayar { it.copy(tekRenk = true) } }; Satir("Kendi renkleri", alt = "Uygulamanın özgün simgesi", secili = !a.tekRenk) { Depo.ayar { it.copy(tekRenk = false) } } } }
        s == "tema" -> Sayfa("Kilit arka planı", geri, "Kartlar aynı kalır, arkadaki fotoğraf değişir.") { Kutu { listOf("tribun" to "Meşaleli tribün", "kartal" to "Kartal ve tribün", "siyah" to "Siyah").forEach { (k, t) -> Satir(t, secili = a.kilitArka == k) { Depo.ayar { it.copy(kilitArka = k) } } } } }
        s == "parmak" -> ParmakYeri(a, geri)
        s == "hareket" -> Sayfa("Hareketler", geri, "Yalnız ana ekranda ve kilit sayfasında çalışır.") {
            Yazi("Ana ekran", 16, Modifier.padding(start = 6.dp), Gri); Kutu { HAREKETLER.filter { it.third }.forEach { (k, t, _) -> Satir(t, HAREKET_AD[a.h(k)] ?: "") { s = "h:$k" } } }
            Yazi("Kilit sayfası", 16, Modifier.padding(start = 6.dp), Gri); Kutu { HAREKETLER.filter { !it.third }.forEach { (k, t, _) -> Satir(t, HAREKET_AD[a.h(k)] ?: "") { s = "h:$k" } } }
            if (!Ekran.izin(c)) Kutu { Satir("Ekranı kapatma izni", "Ver", "Siyah ekran yaklaşık 10 saniyede gerçekten kapansın diye. Vermezsen telefonun kendi süresini bekler.") { Izin.ac(c, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${c.packageName}"))) } }
        }
        s.startsWith("h:") -> { val k = s.drop(2); val t = HAREKETLER.first { it.first == k }; Sayfa(t.second, geri, if (t.third) "Ana ekranda" else "Kilit sayfasında") { Kutu { (if (t.third) EV_H else KILIT_H).forEach { x -> Satir(HAREKET_AD.getValue(x), secili = a.h(k) == x) { Depo.ayar { it.copy(hareket = it.hareket + (k to x)) }; s = "hareket" } } } } }
        s == "hava" -> Sehir(a, geri)
        s == "mac" -> MacSayfa(a, geri) { s = "macekle" }
        s == "macekle" -> MacEkle(geri)
        s == "yedek" -> YedekSayfa(geri)
        else -> AnaAyar(a) { s = it }
    }
}

@Composable
private fun AnaAyar(a: Ayar, git: (String) -> Unit) {
    val c = LocalContext.current; fun d(f: (Ayar) -> Ayar) { Depo.ayar(f); KilitServisi.baslat(c) }
    Sayfa("Eşik ayarları", null) {
        Kutu { Satir("Duvar kâğıdı", if (a.duvar == "ozel") "Galeriden" else Duvar.AD[a.duvar] ?: "") { git("duvar") }; Satir("Düzen", "${a.kol} x ${a.sat}") { git("duzen") }; Satir("Simgeler", if (a.tekRenk) "Tek renk" else "Kendi renkleri") { git("simge") }; Anahtar("Simge adları", "Ana ekranda yazsın", a.adlar) { x -> d { it.copy(adlar = x) } }; Anahtar("Resmi koyult", "Yazılar daha rahat okunur", a.koyult) { x -> d { it.copy(koyult = x) } } }
        Kutu { Anahtar("Kilit sayfası", "Ekran açılınca göster", a.kilit) { x -> d { it.copy(kilit = x) } }; if (a.kilit) { Satir("Kilit arka planı", mapOf("tribun" to "Tribün", "kartal" to "Kartal", "siyah" to "Siyah")[a.kilitArka] ?: "") { git("tema") }; Anahtar("Hava durumu", a.sehir, a.hava) { x -> d { it.copy(hava = x) } }; if (a.hava) Satir("Şehir", a.sehir) { git("hava") }; Anahtar("Müzik", "Çalarken düğmeleri göster", a.muzik) { x -> d { it.copy(muzik = x) } }; Anahtar("Başucu saati", "Odakta 30 saniye sonra kısık saat", a.masaSaati) { x -> d { it.copy(masaSaati = x) } }; Satir("Parmak izi yeri", "Ayarla") { git("parmak") } }; Anahtar("Şarj ekranı", "Kilitliyken takınca halka", a.sarj) { x -> d { it.copy(sarj = x) } } }
        Kutu { Satir("Maçlar", Maclar.siradaki(Bilgi.maclar, System.currentTimeMillis())?.let { Maclar.takimAd(it.takim) } ?: "") { git("mac") }; Anahtar("Gol ekranı", "Derste, odakta ve aramada çıkmaz", a.golEkrani) { x -> d { it.copy(golEkrani = x) } }; Anahtar("Maç günü duvar kâğıdı", "O gün oynayan takım", a.macDuvar) { x -> d { it.copy(macDuvar = x) } } }
        Kutu { Satir("Hareketler") { git("hareket") }; Satir("Kurulum ve izinler") { git("kurulum") }; Satir("Yedekle ve geri yükle") { git("yedek") }; Satir("Eski ana ekrana dön") { Izin.evAyari(c) } }
    }
}

@Composable
fun Kurulum(iz: Int, bitir: () -> Unit) {
    val c = LocalContext.current; val k = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }; var bak by remember { mutableStateOf(setOf<Int>()) }; val d = remember(iz, k) { listOf<Boolean?>(Izin.ev(c), Izin.kilit(c), Izin.oto(c), Izin.kisi(c)) }
    val rol = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { }
    fun yap(i: Int) { bak = bak + i; when (i) { 0 -> { val r = if (Build.VERSION.SDK_INT >= 29) c.getSystemService(RoleManager::class.java) else null; if (r != null && Build.VERSION.SDK_INT >= 29 && r.isRoleAvailable(RoleManager.ROLE_HOME) && !r.isRoleHeld(RoleManager.ROLE_HOME) && !Izin.xiaomi()) runCatching { rol.launch(r.createRequestRoleIntent(RoleManager.ROLE_HOME)) }.onFailure { Izin.evAyari(c) } else Izin.evAyari(c) }; 1 -> Izin.kilitAc(c); 2 -> Izin.otoAc(c); 3 -> k.launch(Manifest.permission.READ_CONTACTS) } }
    val tam = { i: Int -> d[i] ?: (i in bak) }; val sira = (0..3).firstOrNull { !tam(it) && !(it == 3 && 3 in bak) }
    val l = listOf("Ana ekran yap" to "Listeden Eşik'i seç. Ev tuşuna basınca Eşik gelir.", "Kilit sayfası" to if (Izin.xiaomi()) "“Kilit ekranında göster” ve “Arka planda açılır pencere” açık olsun." else "Ek izin gerekmiyor.", "Otomatik başlat" to if (Izin.xiaomi()) "Listede Eşik'i aç, Xiaomi kapatmasın." else "Ek izin gerekmiyor.", "Kişiler" to "İsteğe bağlı, aramada çıksın diye.")
    Box(Modifier.fillMaxSize()) {
        KilitZemin(Ayar(), .6f)
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            Column(Modifier.padding(start = 6.dp, top = 24.dp, bottom = 8.dp)) { Yazi("Kurulum", 36, kal = 600, sikla = -.03f); Yazi("Dört adım, hepsini sonra değiştirebilirsin", 16, renk = Color(0xFFD6D6D6)) }
            l.forEachIndexed { i, (t, x) -> Row(Modifier.fillMaxWidth().heightIn(min = 98.dp).dokun(t) { yap(i) }.cam(32, Color(0xE01C1C1E)).padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) { Box(Modifier.size(46.dp).background(if (tam(i)) Color.White else Color.White.copy(alpha = .14f), CircleShape), contentAlignment = Alignment.Center) { if (tam(i)) Ikon("tik", 24.dp, Color(0xFF0A0A0A), 2.4f) else Yazi("${i + 1}", 19, kal = 600) }; Column(Modifier.weight(1f)) { Yazi(t, 19, kal = 600); Yazi(x, 15, renk = Color(0xFFCFCFD1)) } } }
            Spacer(Modifier.weight(1f)); Dugme(if (sira != null) "Sıradaki izni ver" else "Bitti, ana ekrana geç", Modifier.fillMaxWidth(), boy = 60) { if (sira != null) yap(sira) else bitir() }; if (sira != null) Box(Modifier.fillMaxWidth().heightIn(min = 44.dp).dokun(null, bitir), contentAlignment = Alignment.Center) { Yazi("Şimdilik geç", 16, renk = Color(0xFFE0E0E0)) }
        }
    }
}

@Composable
private fun DuvarSec(a: Ayar, geri: () -> Unit) {
    val c = LocalContext.current; val is_ = rememberCoroutineScope(); var hata by remember { mutableStateOf("") }
    val sec = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) is_.launch { if (withContext(Dispatchers.IO) { Duvar.koy(c, u) }) Depo.ayar { it.copy(duvar = "ozel") } else hata = "Resim açılamadı, başka bir resim dene." } }
    Sayfa("Duvar kâğıdı", geri) {
        Duvar.AD.toList().chunked(2).forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { r.forEach { (k, t) -> val s = RoundedCornerShape(30.dp); Column(Modifier.weight(1f).dokun(t) { Depo.ayar { it.copy(duvar = k) } }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) { Box(Modifier.fillMaxWidth().aspectRatio(.62f).clip(s).background(Color.Black).border(if (a.duvar == k) 3.dp else 1.dp, Color.White.copy(alpha = if (a.duvar == k) 1f else .2f), s)) { if (k != "siyah") Image(painterResource(when (k) { "b" -> R.drawable.g_bjk; "a" -> R.drawable.g_amed; else -> R.drawable.duvar }), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }; Yazi(t, 16, kal = if (a.duvar == k) 700 else 500) } } } }
        Kutu { Satir("Galeriden seç", secili = a.duvar == "ozel", alt = hata.ifEmpty { null }) { sec.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } }
    }
}
@Composable
private fun ParmakYeri(a: Ayar, geri: () -> Unit) = Box(Modifier.fillMaxSize()) {
    KilitZemin(a, .35f); BoxWithConstraints(Modifier.fillMaxSize()) { val h = maxHeight.value
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Yuvarlak("geri", "Geri", 46, bas = geri); Yazi("Parmak izi yeri", 26, kal = 600) }; Yazi("Simgeyi telefonun parmak okuyucusunun tam üstüne getir.", 17); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Dugme("Yukarı", Modifier.weight(1f)) { Depo.ayar { it.copy(parmakY = (it.parmakY + 4).coerceAtMost(160)) } }; Dugme("Aşağı", Modifier.weight(1f)) { Depo.ayar { it.copy(parmakY = (it.parmakY - 4).coerceAtLeast(-40)) } }; Dugme("Sıfırla", Modifier.weight(1f), false) { Depo.ayar { it.copy(parmakY = 0) } } } }
        Box(Modifier.yer(153, h - 124 - a.parmakY, 84, 84).background(Color(0xFF050505), CircleShape).border(2.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) { Ikon("parmak", 50.dp, kalin = 1.5f) }
    }
}
@Composable
private fun Alan(t: String, ip: String, mod: Modifier = Modifier, sayi: Boolean = false, bitti: () -> Unit = {}, degis: (String) -> Unit) = Box(mod.height(58.dp).cam(29, Color(0xFF1F1F21)).padding(horizontal = 20.dp), contentAlignment = Alignment.CenterStart) { BasicTextField(t, degis, Modifier.fillMaxWidth(), textStyle = TextStyle(Color.White, 18.sp, FontWeight(500), fontFamily = Hanken), singleLine = true, cursorBrush = SolidColor(Color.White), keyboardOptions = KeyboardOptions(keyboardType = if (sayi) KeyboardType.Number else KeyboardType.Text, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { bitti() })); if (t.isEmpty()) Yazi(ip, 17, renk = Color(0xFF8E8E92), satir = 1) }

@Composable
private fun Sehir(a: Ayar, geri: () -> Unit) {
    val c = LocalContext.current; var q by remember { mutableStateOf("") }; var l by remember { mutableStateOf<List<Triple<String, Double, Double>>?>(null) }; val is_ = rememberCoroutineScope(); fun ara() { if (q.length > 1) is_.launch { l = withContext(Dispatchers.IO) { Bilgi.sehirAra(q.trim()) } } }
    Sayfa("Şehir", geri, "Şu an ${a.sehir}") { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Alan(q, "Şehir ya da ilçe", Modifier.weight(1f), bitti = ::ara) { q = it.take(40) }; Dugme("Ara", boy = 58, bas = ::ara) }; l?.let { s -> if (s.isEmpty()) Yazi("Bulunamadı. İnternetini ve yazımı kontrol et.", 16, renk = Gri) else Kutu { s.forEach { (ad, e, b) -> Satir(ad) { Depo.ayar { it.copy(sehir = ad.substringBefore(','), lat = e, lon = b) }; is_.launch(Dispatchers.IO) { Bilgi.havaAl(c, true) }; geri() } } } } }
}
@Composable
private fun MacSayfa(a: Ayar, geri: () -> Unit, ekle: () -> Unit) {
    val c = LocalContext.current; val is_ = rememberCoroutineScope(); var d by remember { mutableStateOf("") }; val n = System.currentTimeMillis(); val l = Bilgi.maclar.filter { it.at + 2 * 3_600_000 > n }.sortedBy { it.at }.take(14)
    Sayfa("Maçlar", geri, "Lig ve Avrupa maçları kendiliğinden gelir. Türkiye Kupası listede olmayabilir, onu elle ekle.") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Dugme("Maç ekle", Modifier.weight(1f), bas = ekle); Dugme("Yenile", Modifier.weight(1f), false) { d = "Bakılıyor"; is_.launch { d = if (withContext(Dispatchers.IO) { Bilgi.fiksturAl(c, true) }) "Güncellendi" else "Alınamadı, internetini kontrol et" } } }; if (d.isNotEmpty()) Yazi(d, 16, renk = Gri)
        if (l.isEmpty()) Yazi("Şimdilik maç yok", 17, renk = Gri) else Kutu { l.forEach { m -> Satir("${m.ev} - ${m.dep}", if (m.lig.isEmpty()) "Sil" else "", Maclar.kalan(m, n) + if (m.lig.isEmpty()) ", elle eklendi" else "") { if (m.lig.isEmpty()) Depo.ayar { it.copy(maclar = it.maclar.filter { x -> x.id != m.id }) } } } }
        Kutu { Satir("Gol ekranını dene") { c.startActivity(Intent(c, GolActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("t", "a").putExtra("ev", "Amedspor").putExtra("dep", "Örnek rakip").putExtra("a", 1).putExtra("b", 0).putExtra("y", "Deneme")) } }
    }
}
@Composable
private fun MacEkle(geri: () -> Unit) {
    var t by remember { mutableStateOf("a") }; var r by remember { mutableStateOf("") }; var ic by remember { mutableStateOf(true) }; var g by remember { mutableStateOf("") }; var s by remember { mutableStateOf("") }; var h by remember { mutableStateOf("") }
    Sayfa("Maç ekle", geri, "Elle eklenen maçta gol ekranı çalışmaz, geri sayım ve duvar kâğıdı çalışır.") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Dugme("Amedspor", Modifier.weight(1f), t == "a") { t = "a" }; Dugme("Beşiktaş", Modifier.weight(1f), t == "b") { t = "b" } }; Alan(r, "Rakip", Modifier.fillMaxWidth()) { r = it.take(30) }; Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Dugme("Ev sahibi", Modifier.weight(1f), ic) { ic = true }; Dugme("Deplasman", Modifier.weight(1f), !ic) { ic = false } }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Alan(g, "Gün.Ay (12.01)", Modifier.weight(1f)) { g = it.take(10) }; Alan(s, "Saat (18.00)", Modifier.weight(1f)) { s = it.take(5) } }; if (h.isNotEmpty()) Yazi(h, 16, renk = Color(0xFFFF9A9A))
        Dugme("Kaydet", Modifier.fillMaxWidth()) { val at = macAni(g, s, LocalDate.now()); if (r.isBlank()) h = "Rakibin adını yaz" else if (at == null) h = "Tarihi 12.01, saati 18.00 gibi yaz" else { val b = Maclar.takimAd(t); Depo.ayar { it.copy(maclar = it.maclar + Mac("elle${System.currentTimeMillis()}", "", t, if (ic) b else r.trim(), if (ic) r.trim() else b, at)) }; geri() } }
    }
}
/** "12.01" ve "18.00": geçmiş bir gün yazılırsa gelecek yıl sayılır. */
fun macAni(g: String, s: String, bugun: LocalDate, z: ZoneId = ZoneId.systemDefault()): Long? = runCatching {
    val d = g.trim().split('.', '/', '-', ' ').filter { it.isNotBlank() }.map { it.toInt() }; val t = s.trim().split('.', ':', ' ').filter { it.isNotBlank() }.map { it.toInt() }; var x = LocalDate.of(d.getOrNull(2)?.let { if (it < 100) 2000 + it else it } ?: bugun.year, d[1], d[0]); if (d.size < 3 && x < bugun) x = x.plusYears(1)
    LocalDateTime.of(x, java.time.LocalTime.of(t[0], t.getOrElse(1) { 0 })).atZone(z).toInstant().toEpochMilli()
}.getOrNull()
@Composable
private fun YedekSayfa(geri: () -> Unit) {
    val c = LocalContext.current; var d by remember { mutableStateOf("") }
    val yaz = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u -> if (u != null) d = if (runCatching { c.contentResolver.openOutputStream(u, "wt")!!.use { it.write(Depo.json().toString().toByteArray()) } }.isSuccess) "Yedek kaydedildi" else "Yedek yazılamadı" }
    val oku = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) d = if (runCatching { Depo.geriYukle(JSONObject(c.contentResolver.openInputStream(u)!!.use { it.readBytes().decodeToString() })); Uygulamalar.tara() }.isSuccess) "Geri yüklendi" else "Bu dosya Eşik yedeği değil, hiçbir şey değişmedi" }
    Sayfa("Yedek", geri, "Yerleşim, klasörler, kartlar ve ayarlar. Kasa da bunu kendi yedeğine alır.") { Kutu { Satir("Yedekle") { yaz.launch("esik-yedek.json") }; Satir("Geri yükle") { oku.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) } }; if (d.isNotEmpty()) Yazi(d, 16, renk = Gri) }
}

class AyarActivity : ComponentActivity() {
    private var s by mutableStateOf(""); private var no by mutableIntStateOf(0)
    private fun sec(i: Intent?) = i?.getStringExtra("sayfa") ?: if (Depo.a.kuruldu) "" else "kurulum"
    override fun onCreate(b: Bundle?) { super.onCreate(b); enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0)); s = sec(intent); KilitServisi.baslat(this); setContent { Olcek { key(no) { AyarSayfasi(s) { startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); finish() } } } } }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); s = sec(i); no++ }
}
