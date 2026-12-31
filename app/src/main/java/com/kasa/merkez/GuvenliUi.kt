package com.kasa.merkez

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun Pencere(bayrak: Int) { val a = LocalContext.current as? Activity; DisposableEffect(bayrak) { a?.window?.addFlags(bayrak); onDispose { a?.window?.clearFlags(bayrak) } } }

private fun belgeAdi(b: Belge) = b.ad.substringBeforeLast('.').ifBlank { b.ad }

// ============================ Güvenli bölme ============================
@Composable
fun GuvenliEkrani() { Pencere(WindowManager.LayoutParams.FLAG_SECURE); if (Guvenli.acik) GuvenliIci() else GuvenliKapi() }

@Composable
private fun GuvenliKapi() { val ctx = LocalContext.current; val g = Guvenli; val ks = Is; var parola by remember { mutableStateOf(false) }; var hata by remember { mutableStateOf("") }; var dosyaSoru by remember { mutableStateOf(false) }
    fun bagla() { g.disariCik(); g.sor(Ui.act, "Bir daha parmak izinle açılsın", { if (!g.parmakBagla()) Ui.msg = "Parmak izi bağlanamadı, bölme parolayla açılmaya devam eder." }, { if (it.isNotEmpty()) Ui.msg = it }) }
    fun parmak() { g.sor(Ui.act, "Belgelerini aç", { if (!g.parmaklaAc()) hata = "Telefonun kilidi değişmiş, parolanla aç" }, { hata = it }) }
    val al = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) ks.launch { val h = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openInputStream(u)!!.use { g.paketAc(it) } }.getOrElse { it.message ?: "Açılamadı" } }; if (h != null) Ui.msg = h else dosyaSoru = !dosyaSoru } }
    LaunchedEffect(Unit) { if (g.parmakVar && Ui.actHazir) parmak() }
    Sayfa("Güvenli bölme", "Kimlik, belge ve sertifikaların") { val kurulu = remember(dosyaSoru, g.acik) { g.kurulu }
        Column(Modifier.fillMaxWidth().gir().cam(RoundedCornerShape(30.dp)).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            MetalKadran(170.dp, false) { Icon(Icons.Rounded.Lock, "Kilitli", Modifier.size(52.dp), tint = K.Ink) }
            Spacer(Modifier.height(16.dp))
            if (kurulu) { if (g.parmakVar) { Dugme("Parmak iziyle aç", Modifier.fillMaxWidth()) { hata = ""; parmak() }; Spacer(Modifier.height(10.dp)) }; Dugme("Parolayla aç", Modifier.fillMaxWidth(), if (g.parmakVar) K.Koyu else K.Kehribar) { hata = ""; parola = true } }
            else Dugme("Bölmeyi kur", Modifier.fillMaxWidth()) { if (!g.ekranKilidiVar(ctx)) hata = "Önce telefonuna ekran kilidi koy" else parola = true }
            if (hata.isNotEmpty()) Yazi(hata, 16, K.Kehribar, true, Modifier.padding(top = 12.dp)) }
        Spacer(Modifier.height(12.dp))
        Levha { Yazi("Nasıl korunur", 19, kalin = true); Yazi("Dosyalar şifreli durur, internete çıkmaz. Ekran görüntüsü alınamaz, Kasa'dan çıkınca bölme kapanır.", 16); Spacer(Modifier.height(8.dp)); Yazi("Kurtarma parolasını unutma. Kasa'yı silersen ya da telefon bozulursa yedeğin yoksa belgeler geri gelmez.", 16, K.Warn, true) }
        if (!kurulu) { Spacer(Modifier.height(8.dp)); Levha(tikla = { al.launch(arrayOf("*/*")) }) { Yazi("Yedek dosyasından getir", 18, kalin = true); Yazi("Daha önce dışarı aldığın .kasa dosyası", 15, K.Muted) } } }
    if (parola) { val yeni = remember { !g.kurulu }; PasswordDialog(yeni, { parola = false }) { p -> ks.launch { val ok = withContext(Dispatchers.Default) { runCatching { if (yeni) { g.kur(p); true } else g.parolaylaAc(p) }.getOrDefault(false) }; parola = false; if (!ok) hata = "Parola yanlış" else if (!g.parmakVar || !yeni) bagla() } } }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GuvenliIci() { val ctx = LocalContext.current; val g = Guvenli; val ks = Is; var grup by remember { mutableStateOf("") }; val cuzdan = grup.isEmpty(); var cop by remember { mutableStateOf(false) }; val sec = remember { mutableStateListOf<String>() }; var bak by remember { mutableStateOf<Belge?>(null) }; var ekle by remember { mutableStateOf(false) }; var duzen by remember { mutableStateOf<Belge?>(null) }; var sil by remember { mutableStateOf(false) }; var hedef by remember { mutableStateOf("Kimlik") }; var ayar by remember { mutableStateOf(false) }; var parola by remember { mutableStateOf(false) }
    val copte = g.belgeler.filter { it.silindi > 0 }; val l = if (cop) copte else g.belgeler.filter { it.silindi == 0L && (cuzdan || grup == "Hepsi" || it.grup == grup) }
    fun yap(ad: String, ic: () -> Unit) = ks.launch { g.mesgul = ad; val h = withContext(Dispatchers.IO) { runCatching(ic).exceptionOrNull() }; g.mesgul = null; if (h != null) Ui.msg = h.message ?: "Olmadı" }
    val dosya = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { u -> if (u.isNotEmpty()) { yap("${u.size} dosya şifreleniyor") { u.forEach { g.ekle(ctx, it, hedef) } } } }
    val cekim = remember { mutableStateOf<java.io.File?>(null) }
    val kamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> val f = cekim.value; if (ok && f != null && f.length() > 0) yap("Fotoğraf şifreleniyor") { g.ekle("$hedef ${dayMonth(now())} ${hm(now()).replace(':', '.')}.jpg", "image/jpeg", hedef, f.inputStream()); f.delete() } else f?.delete() }
    fun cek() { val f = g.kameraDosyasi(); cekim.value = f; g.disariCik(); runCatching { kamera.launch(FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)) }.onFailure { Ui.msg = "Kamera açılamadı" } }
    val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) cek() else Ui.msg = "Kamera izni olmadan çekilemez, dosyadan ekleyebilirsin." }
    val yedek = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { u -> if (u != null) yap("Yedek yazılıyor") { ctx.contentResolver.openOutputStream(u)!!.use { g.paketle(it) } } }
    BackHandler(sec.isNotEmpty() || cop || !cuzdan) { if (sec.isNotEmpty()) sec.clear() else if (cop) cop = false else grup = "" }
    Sayfa(if (sec.isNotEmpty()) "${sec.size} seçili" else if (cop) "Silinenler" else if (cuzdan) "Kilit açık" else "Belgelerin", if (sec.isNotEmpty()) "" else if (cop) "30 gün sonra tümüyle silinir" else if (cuzdan) "Kasa'dan çıkınca kilitlenir" else "${l.size} belge", geri = if (cuzdan || cop || sec.isNotEmpty()) null else ({ grup = "" }), sag = {
        if (sec.isNotEmpty()) { Yuvarlak(Icons.Rounded.DoneAll, "Tümünü seç") { sec.clear(); sec.addAll(l.map { it.id }) }; Spacer(Modifier.width(8.dp)); if (cop) { Yuvarlak(Icons.Rounded.RestoreFromTrash, "Geri al") { val s = sec.toList(); sec.clear(); g.geriAl(s) }; Spacer(Modifier.width(8.dp)) }; Yuvarlak(Icons.Rounded.Delete, "Sil", K.Kehribar) { if (cop) sil = true else { g.copeAt(sec.toList()); sec.clear() } } }
        else if (!cop) { Yuvarlak(Icons.Rounded.MoreHoriz, "Bölme ayarları") { ayar = true }; Spacer(Modifier.width(8.dp)); if (cuzdan) Yuvarlak(Icons.Rounded.Add, "Belge ekle", K.Kehribar) { if (g.mesgul == null) { hedef = "Kimlik"; ekle = true } } else Yuvarlak(Icons.Rounded.Lock, "Kilitle") { g.kilitle() } } }) {
        g.mesgul?.let { Levha(renk = K.Secili) { Yazi(it, 17, kalin = true) }; Spacer(Modifier.height(8.dp)) }
        if (cuzdan && !cop && sec.isEmpty()) { Cuzdan(g.belgeler.filter { it.silindi == 0L }) { grup = it }
            Spacer(Modifier.height(20.dp)); Levha(tikla = { parola = true }) { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Yazi("Kurtarma parolası", 18, kalin = true); Yazi("Kaybolursa belgeler açılmaz", 15, K.Muted) }; Yazi("Değiştir", 16, K.Accent, true) } }
            if (copte.isNotEmpty()) TextButton({ cop = true }) { Yazi("Silinenler, ${copte.size}", 16, K.Ink, true) }
            Spacer(Modifier.height(20.dp)); Dugme("Şimdi kilitle", Modifier.fillMaxWidth()) { g.kilitle() }; return@Sayfa }
        if (!cop) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { (listOf("Hepsi") + Guvenli.GRUPLAR).forEach { a -> val s = a == grup; Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(30.dp)).background(if (s) K.Glow else androidx.compose.ui.graphics.SolidColor(K.Surface2)).clickable { grup = a; sec.clear() }.semantics { selected = s }.padding(16.dp, 12.dp)) { Yazi(a, 16, if (s) K.OnAccent else K.Ink, true) } } }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (l.isEmpty()) Levha { Yazi(if (cop) "Silinen belge yok" else "Burası boş", 19, kalin = true); if (!cop) Yazi("Kimliğinin fotoğrafını çek ya da telefondaki bir belgeyi ekle.", 16) }
            l.forEachIndexed { i, b -> key(b.id) { val s = b.id in sec; val y = K.Ink
                Row(Modifier.fillMaxWidth().gir(i).heightIn(min = 74.dp).cam(RoundedCornerShape(30.dp), secili = s).combinedClickable(onLongClick = { if (s) sec.remove(b.id) else sec.add(b.id) }, onLongClickLabel = "Seç") { if (sec.isNotEmpty()) { if (s) sec.remove(b.id) else sec.add(b.id) } else if (cop) sec.add(b.id) else bak = b }.semantics { selected = s }.padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (b.resim) Icons.Rounded.Image else if (b.pdf) Icons.Rounded.PictureAsPdf else Icons.Rounded.Description, null, Modifier.size(28.dp), tint = y)
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) { Yazi(belgeAdi(b), 18, y, true, satir = 2); Yazi("${b.grup}, ${dayMonth(b.eklendi)}, ${mb(b.boyut)}", 15, y) }
                    if (sec.isEmpty() && !cop) IconButton({ duzen = b }) { Icon(Icons.Rounded.Edit, "${belgeAdi(b)} düzenle", tint = y) } } } }
            if (!cop && sec.isEmpty()) { Spacer(Modifier.height(4.dp)); Dugme("Belge ekle", Modifier.fillMaxWidth(), acik = g.mesgul == null) { hedef = if (grup == "Hepsi") "Kimlik" else grup; ekle = true } }
            if (!cop && copte.isNotEmpty()) TextButton({ cop = true; sec.clear() }) { Yazi("Silinenler, ${copte.size}", 16, K.Ink, true) } } }
    if (ekle) AlertDialog({ ekle = false }, containerColor = K.Surface, title = { Baslik("Belge ekle", boy = 30) }, text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { GrupSec(hedef) { hedef = it }; Dugme("Fotoğrafını çek", Modifier.fillMaxWidth(), boy = 54) { ekle = false; izin.launch(android.Manifest.permission.CAMERA) }; Dugme("Telefondan seç", Modifier.fillMaxWidth(), K.Koyu, K.Ink, 54) { ekle = false; g.disariCik(); dosya.launch(arrayOf("*/*")) }; Yazi("Seçtiğin dosyanın şifresiz aslı telefonda kalır, istersen galeriden ya da dosyalardan sen sil.", 15, K.Muted) } }, confirmButton = { TextButton({ ekle = false }) { Text("Vazgeç") } })
    duzen?.let { b -> var ad by remember { mutableStateOf(belgeAdi(b)) }; var gr by remember { mutableStateOf(b.grup) }; AlertDialog({ duzen = null }, containerColor = K.Surface, title = { Baslik("Düzenle", boy = 30) }, text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { OutlinedTextField(ad, { ad = it }, Modifier.fillMaxWidth(), label = { Text("Ad") }); GrupSec(gr) { gr = it } } }, confirmButton = { TextButton({ val uz = b.ad.substringAfterLast('.', ""); g.degis(listOf(b.id)) { it.copy(ad = ad.trim().ifBlank { belgeAdi(b) } + if (uz.isNotEmpty() && uz != b.ad) ".$uz" else "", grup = gr) }; duzen = null }) { Text("Kaydet") } }, dismissButton = { TextButton({ duzen = null }) { Text("Vazgeç") } }) }
    if (sil) AlertDialog({ sil = false }, containerColor = K.Surface, title = { Baslik("Tümüyle silinsin mi?", boy = 28) }, text = { Yazi("${sec.size} belge silinir, geri gelmez.") }, confirmButton = { TextButton({ g.kaliciSil(sec.toList()); sec.clear(); sil = false }) { Text("Sil", color = K.Red) } }, dismissButton = { TextButton({ sil = false }) { Text("Vazgeç") } })
    if (ayar) AlertDialog({ ayar = false }, containerColor = K.Surface, title = { Baslik("Bölme ayarları", boy = 30) }, text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Dugme("Yedek dosyası al", Modifier.fillMaxWidth(), boy = 54) { ayar = false; g.disariCik(); yedek.launch("guvenli-bolme.kasa") }; Yazi("Şifreli tek dosya, yalnız kurtarma parolanla açılır.", 15, K.Muted)
        Dugme("Kurtarma parolasını değiştir", Modifier.fillMaxWidth(), K.Koyu, K.Ink, 54) { ayar = false; parola = true }
        Dugme(if (g.parmakVar) "Parmak izini yeniden bağla" else "Parmak izini bağla", Modifier.fillMaxWidth(), K.Koyu, K.Ink, 54) { ayar = false; g.disariCik(); g.sor(Ui.act, "Parmak izini bağla", { Ui.msg = if (g.parmakBagla()) "Bağlandı." else "Bağlanamadı, parolayla açılmaya devam eder." }, { if (it.isNotEmpty()) Ui.msg = it }) } } }, confirmButton = { TextButton({ ayar = false }) { Text("Kapat") } })
    if (parola) PasswordDialog(true, { parola = false }) { p -> ks.launch { val h = withContext(Dispatchers.Default) { runCatching { g.parolaDegis(p) }.exceptionOrNull() }; parola = false; Ui.msg = if (h == null) "Parola değişti. Eski yedek dosyaları eski parolayla açılır." else "Değiştirilemedi." } }
    bak?.let { b -> BelgeGoster(b) { bak = null } }
}

/** Üst üste duran kartlar: her grup bir kart, en öndeki açık durur. */
@Composable
private fun Cuzdan(b: List<Belge>, ac: (String) -> Unit) { val g = Guvenli.GRUPLAR.reversed(); val r = listOf(Color(0xFF4A515C) to Color(0xFF2B3037), Color(0xFF3F7F86) to Color(0xFF1C4249), Color(0xFF4B79C9) to Color(0xFF1F3B78))
    Box(Modifier.fillMaxWidth().height((64 * g.lastIndex + 222).dp)) { g.forEachIndexed { i, ad -> val on = i == g.lastIndex; val l = b.filter { it.grup == ad }; val y = if (on) K.OnAccent else Color.White; val sekil = RoundedCornerShape(28.dp)
        Column(Modifier.fillMaxWidth().padding(top = (64 * i).dp).gir(i).height(if (on) 222.dp else 150.dp).then(if (on) Modifier.shadow(18.dp, sekil).clip(sekil).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFF0F3F7), Color(0xFFA9B2BE), Color(0xFFD5DBE3)))) else Modifier.cam(sekil, r[i % 3].first, r[i % 3].second, 14.dp)).clickable(onClickLabel = "$ad belgelerini aç") { ac(ad) }.padding(22.dp, 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Yazi(if (ad == "Diğer") "Diğer belgeler" else ad, if (on) 24 else 21, y, true, Modifier.weight(1f)); Yazi(if (on) "${l.size} belge" else "${l.size}", 16, y, true) }
            if (on) { Spacer(Modifier.weight(1f)); Row(verticalAlignment = Alignment.Bottom) { Column(Modifier.weight(1f)) { if (l.isEmpty()) Yazi("Henüz belge yok", 17, y) else l.take(2).forEach { Yazi(belgeAdi(it), 18, y, true, satir = 1) } }; Icon(Icons.Rounded.LockOpen, null, Modifier.size(32.dp), tint = y) } } } } } }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GrupSec(sec: String, degis: (String) -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Guvenli.GRUPLAR.forEach { a -> FilterChip(a == sec, { degis(a) }, { Text(a) }) } }

private fun resimAc(b: Belge): Bitmap? { val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; val h = Guvenli.ac(b).use { it.readBytes() }; BitmapFactory.decodeByteArray(h, 0, h.size, o); var k = 1; while (maxOf(o.outWidth, o.outHeight) / k > 3000) k *= 2
    val r = BitmapFactory.decodeByteArray(h, 0, h.size, BitmapFactory.Options().apply { inSampleSize = k }) ?: return null
    val d = runCatching { when (android.media.ExifInterface(h.inputStream()).getAttributeInt("Orientation", 1)) { 3 -> 180f; 6 -> 90f; 8 -> 270f; else -> 0f } }.getOrDefault(0f)
    return if (d == 0f) r else Bitmap.createBitmap(r, 0, 0, r.width, r.height, android.graphics.Matrix().apply { postRotate(d) }, true) }

private fun pdfAc(b: Belge): List<Bitmap> { val f = Guvenli.acikKopya(b); try { ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY).use { fd -> PdfRenderer(fd).use { p -> return List(minOf(p.pageCount, 30)) { i -> p.openPage(i).use { s -> val g = 1200; Bitmap.createBitmap(g, (g.toFloat() * s.height / s.width).toInt().coerceIn(1, 4000), Bitmap.Config.ARGB_8888).also { it.eraseColor(-1); s.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) } } } } } } finally { f.delete() } }

@Composable
private fun BelgeGoster(b: Belge, kapat: () -> Unit) { val ctx = LocalContext.current; var soru by remember { mutableStateOf(false) }
    val r by produceState<Result<List<Bitmap>>?>(null, b.id) { value = withContext(Dispatchers.IO) { runCatching { if (b.resim) listOfNotNull(resimAc(b)) else if (b.pdf) pdfAc(b) else emptyList() } } }
    Dialog(kapat, DialogProperties(usePlatformDefaultWidth = false, securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn)) {
        Column(Modifier.fillMaxSize().zemin().systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) { Yuvarlak(Icons.Rounded.Close, "Kapat", tikla = kapat); Yazi(belgeAdi(b), 18, K.Ink, true, Modifier.weight(1f).padding(horizontal = 12.dp), 1); Yuvarlak(Icons.Rounded.Share, "Paylaş") { soru = true } }
            var o by remember { mutableFloatStateOf(1f) }; var k by remember { mutableStateOf(Offset.Zero) }
            Box(Modifier.weight(1f).fillMaxWidth().clipToBoundsX(), contentAlignment = Alignment.Center) { val l = r?.getOrNull()
                when { r == null -> CircularProgressIndicator(color = K.Accent); r!!.isFailure -> Yazi("Açılamadı: ${r!!.exceptionOrNull()?.message}", 17, K.Ink, modifier = Modifier.padding(24.dp)); l.isNullOrEmpty() -> Yazi("Bu dosya türü burada gösterilemiyor. Paylaş ile başka uygulamada açabilirsin.", 17, K.Ink, modifier = Modifier.padding(24.dp))
                    l.size == 1 -> Image(l[0].asImageBitmap(), belgeAdi(b), Modifier.fillMaxSize().pointerInput(Unit) { detectTransformGestures { _, p, z, _ -> o = (o * z).coerceIn(1f, 6f); k = if (o == 1f) Offset.Zero else k + p } }.graphicsLayer { scaleX = o; scaleY = o; translationX = k.x; translationY = k.y }, contentScale = ContentScale.Fit)
                    else -> LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) { items(l.size) { i -> Image(l[i].asImageBitmap(), "Sayfa ${i + 1}", Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth) } } } } }
        if (soru) AlertDialog({ soru = false }, containerColor = K.Surface, title = { Baslik("Şifresiz paylaşılsın mı?", boy = 28) }, text = { Yazi("Gönderdiğin kişi ya da uygulama belgeyi açık haliyle alır.") }, confirmButton = { TextButton({ soru = false; Is.launch { val f = withContext(Dispatchers.IO) { runCatching { Guvenli.acikKopya(b) }.getOrNull() } ?: return@launch; Guvenli.disariCik(); val u: Uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
            runCatching { Ui.act.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType(b.tur).putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Belgeyi paylaş")) } } }) { Text("Paylaş") } }, dismissButton = { TextButton({ soru = false }) { Text("Vazgeç") } }) }
}
private fun Modifier.clipToBoundsX() = this.clip(RoundedCornerShape(0.dp))

// ============================ Yeni telefona geç ============================
@Composable
fun TasiEkrani() { val ctx = LocalContext.current; val a = Aktar; val ks = Is; Pencere(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); var baglaniyor by remember { mutableStateOf(false) }; var kasaKodu by remember { mutableStateOf(false) }
    val sec = remember(a.uygulamalar) { mutableStateListOf<String>().apply { addAll(a.uygulamalar.map { it.pkg }) } }; var gb by remember(a.karsiGuvenli) { mutableStateOf(a.karsiGuvenli) }; var ay by remember { mutableStateOf(true) }
    val okut = rememberLauncherForActivityResult(ScanContract()) { r -> r.contents?.let { c -> baglaniyor = true; ks.launch { a.baglan(c)?.let { Ui.msg = it }; baglaniyor = false } } }
    DisposableEffect(Unit) { onDispose { a.dur() } }
    BackHandler(a.kod != null || a.karsi != null || a.adim != null) { if (a.kod != null) a.dur() else if (a.adim == null) a.sifirla() }
    Sayfa(if (a.karsi != null) "Neler gelsin" else if (a.kod != null) "Kodu okut" else "Yeni telefona geç", a.karsi ?: if (a.kod != null) "Yeni telefondaki Kasa ile" else "İnternet ve hesap gerekmez") { val k = a.kod
        when {
            k != null -> { Column(Modifier.fillMaxWidth().cam(RoundedCornerShape(30.dp)).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (a.bitti) Icon(Icons.Rounded.CheckCircle, null, Modifier.size(120.dp), tint = K.YesilAcik) else Image(remember(k) { Vault.qr(k.yaz(), 720).asImageBitmap() }, "Taşıma kodu", Modifier.fillMaxWidth(.86f).aspectRatio(1f).clip(RoundedCornerShape(36.dp)))
                    Spacer(Modifier.height(14.dp)); Yazi(a.durum, 20, K.Ink, true) }
                Spacer(Modifier.height(10.dp)); Levha { Yazi("Bu ekran açık kalsın", 18, kalin = true); Yazi("Kodu yalnız kendi yeni telefonunla okut, okutan bütün verilerini alır. Ekrandan çıkınca kod geçersiz olur.", 16) }
                Spacer(Modifier.height(10.dp)); Dugme(if (a.bitti) "Bitti" else "Durdur", Modifier.fillMaxWidth(), K.Koyu, K.Ink) { a.dur() } }
            a.adim != null || a.sonuc != null -> { Column(Modifier.fillMaxWidth().cam(RoundedCornerShape(30.dp)).padding(20.dp)) { Yazi(a.adim ?: a.sonuc!!, 21, K.Ink, true); Spacer(Modifier.height(14.dp)); val o by animateFloatAsState(a.oran, label = "o"); Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(K.Dolap)) { Box(Modifier.fillMaxWidth(o).fillMaxHeight().background(K.Kehribar)) } }
                if (a.sorunlar.isNotEmpty()) { Spacer(Modifier.height(10.dp)); Levha { a.sorunlar.forEach { Yazi(it, 16, K.Warn, true) } } }
                if (a.adim == null) { Spacer(Modifier.height(10.dp)); if (a.sorunlar.isNotEmpty()) { Dugme("Yeniden dene", Modifier.fillMaxWidth()) { a.sonuc = null }; Spacer(Modifier.height(8.dp)) }; Dugme("Tamam", Modifier.fillMaxWidth(), if (a.sorunlar.isEmpty()) K.Kehribar else K.Koyu) { a.sifirla(); Ui.alt = null; Ui.tick++ } } }
            a.karsi != null -> { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { val s: @Composable (String, String, Boolean, () -> Unit) -> Unit = { ad, alt, acik, f -> Row(Modifier.fillMaxWidth().heightIn(min = 66.dp).cam(RoundedCornerShape(30.dp), secili = acik).clickable(onClick = f).semantics { selected = acik }.padding(16.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) { val y = K.Ink; Column(Modifier.weight(1f)) { Yazi(ad, 18, y, true); Yazi(alt, 15, y) }; if (acik) Icon(Icons.Rounded.Check, null, tint = K.Kehribar) } }
                    a.uygulamalar.forEach { u -> s(u.ad, "${u.surum}, ${mb(u.boyut)}${if (u.veri) ", verileriyle" else ""}", u.pkg in sec) { if (u.pkg in sec) sec.remove(u.pkg) else sec.add(u.pkg) } }
                    if (a.karsiGuvenli) s("Güvenli bölme", "Kurtarma parolanla açılır", gb) { gb = !gb }; s("Kasa ayarları", "GitHub bağlantısı ve veri kasası dahil", ay) { ay = !ay }
                    Levha(renk = K.Surface2) { Yazi("Seçtiğin uygulamaların bu telefondaki verisi eski telefondakiyle değişir.", 16, K.Warn, true); Yazi("Filmler, müzikler, PDF ve ses dosyaları gelmez. Gemini anahtarını ve uygulama izinlerini yeniden vermen gerekir.", 16) }
                    Dugme("Taşımayı başlat", Modifier.fillMaxWidth(), acik = sec.isNotEmpty() || gb || ay) { if (!Installer.canInstall(ctx)) { Ui.msg = "Önce Kasa'ya uygulama yükleme izni ver, sonra tekrar dokun."; Installer.askPermission(ctx) } else { val l = sec.toSet(); ks.launch { a.tasi(ctx, l, gb, ay); Ui.tick++ } } } } }
            else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.fillMaxWidth().gir().cam(RoundedCornerShape(30.dp)).padding(20.dp)) { Yazi("Bu eski telefon", 20, K.Ink, true); Yazi("Bir kod gösterir, yeni telefon onu okutur.", 17, K.Muted); Spacer(Modifier.height(12.dp)); Dugme("Kodu göster", Modifier.fillMaxWidth(), boy = 56) { Auth.prompt(Ui.act, "Taşıma kodunu göster", "Kodu okutan telefon verilerini alır", { a.baslat(ctx)?.let { Ui.msg = it } }) } }
                Levha(Modifier.gir(1)) { Yazi("Bu yeni telefon", 20, kalin = true); Yazi("Eski telefondaki kodu okut, uygulamalar ve veriler sırayla gelsin.", 17); Spacer(Modifier.height(12.dp)); Dugme(if (baglaniyor) "Bağlanıyor" else "Kodu okut", Modifier.fillMaxWidth(), boy = 56, acik = !baglaniyor) { okut.launch(ScanOptions().setPrompt("Eski telefondaki kodu okut").setBeepEnabled(false).setOrientationLocked(false)) } }
                Levha(Modifier.gir(2)) { Yazi("İki telefon aynı Wi-Fi'de olmalı", 18, kalin = true); Yazi("Yurt Wi-Fi'si telefonları birbirine göstermeyebilir. O zaman eski telefonun erişim noktasını aç, yeni telefonu ona bağla. Mobil verin harcanmaz.", 16) }
                Sync.latest(ctx.packageName)?.takeIf { !it.private && it.url.startsWith("https://") }?.let { r -> Levha(Modifier.gir(3), tikla = { kasaKodu = !kasaKodu }) { Yazi("Yeni telefonda Kasa yok mu?", 18, kalin = true); Yazi(if (kasaKodu) "Telefonun kamerasıyla okut, Kasa'yı indir ve kur" else "İndirme kodunu göster", 16); if (kasaKodu) Image(remember { Vault.qr(r.url, 600).asImageBitmap() }, "Kasa indirme kodu", Modifier.padding(top = 10.dp).size(220.dp)) } }
                Levha(Modifier.gir(4), tikla = { Ui.alt = "kasa" }) { Yazi("Eski telefon elinde değilse", 18, kalin = true); Yazi("Buluttaki şifreli yedekten taşı", 16) } } } }
}
