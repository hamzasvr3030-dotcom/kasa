package com.pence.klavye

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.io.File

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
internal val Aile = FontFamily(listOf(400, 500, 600, 700).map { Font(R.font.hanken, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it))) })
internal val Yuzey = Color(0xFF151517); internal val Soluk = Color(0xFFA2A2A8); internal val Beyaz = Color(0xFFF4F4F5)

class AyarActivity : ComponentActivity() {
    private var odak by mutableIntStateOf(0); private var yap by mutableStateOf(false)
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); if (i.getBooleanExtra("yap", false)) yap = true }
    override fun onCreate(b: Bundle?) { super.onCreate(b); enableEdgeToEdge(androidx.activity.SystemBarStyle.dark(0), androidx.activity.SystemBarStyle.dark(0)); if (b == null && intent.getBooleanExtra("yap", false)) yap = true; setContent { MaterialTheme(darkColorScheme(primary = Beyaz, onPrimary = Color.Black, background = Color.Black, surface = Yuzey, onSurface = Beyaz, secondaryContainer = Color(0xFF3A3A3E), onSecondaryContainer = Beyaz, surfaceContainerHigh = Color(0xFF1C1C1F), surfaceContainerHighest = Color(0xFF2A2A2D), outline = Color(0xFF6E6E74), onSurfaceVariant = Color(0xFFB9B9BE)), typography = Typography().let { t -> t.copy(bodyLarge = t.bodyLarge.copy(fontFamily = Aile)) }) { CompositionLocalProvider(LocalTextStyle provides TextStyle(fontFamily = Aile, color = Beyaz)) { AyarSayfasi(odak, yap) { yap = false } } } } }
    // Klavye seçme penceresi kapanınca durum yeniden okunur.
    override fun onWindowFocusChanged(f: Boolean) { super.onWindowFocusChanged(f); if (f) odak++ }
}

@Composable internal fun Kart(m: Modifier = Modifier, ic: @Composable ColumnScope.() -> Unit) = Column(m.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Yuzey).padding(20.dp), content = ic)
@Composable private fun Baslik(s: String) = Text(s, Modifier.padding(start = 6.dp, top = 26.dp, bottom = 10.dp), fontSize = 18.sp, fontWeight = FontWeight(600))
@Composable private fun Adim(no: String, ad: String, alt: String, oldu: Boolean, tikla: () -> Unit) = Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClick = tikla).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(42.dp).clip(CircleShape).background(if (oldu) Beyaz else Color(0xFF2A2A2D)), contentAlignment = Alignment.Center) { if (oldu) Icon(painterResource(R.drawable.i_bitti), null, Modifier.size(20.dp), tint = Color.Black) else Text(no, fontWeight = FontWeight(600)) }
    Column(Modifier.padding(start = 14.dp).weight(1f)) { Text(ad, fontSize = 16.sp, fontWeight = FontWeight(600)); Text(alt, fontSize = 14.sp, color = Soluk) }
}

@Composable fun AyarSayfasi(odak: Int = 0, yap: Boolean = false, yapildi: () -> Unit = {}) {
    val c = LocalContext.current; val a = remember { Ayarlar(c) }; var tik by remember { mutableIntStateOf(0) }; var dene by remember { mutableStateOf("") }; var silSor by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) { tik++; onPauseOrDispose {} }
    val im = remember { c.getSystemService(InputMethodManager::class.java) }
    val acik = remember(tik, odak) { runCatching { im.enabledInputMethodList.any { it.packageName == c.packageName } }.getOrDefault(false) }
    val secili = remember(tik, odak) { runCatching { Settings.Secure.getString(c.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.startsWith(c.packageName + "/") == true }.getOrDefault(false) }
    val wa = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { it.data?.getStringExtra("validation_error")?.let { h -> Toast.makeText(c, h, Toast.LENGTH_LONG).show() } }
    Column(Modifier.fillMaxSize().background(Color.Black).verticalScroll(rememberScrollState()).imePadding()) {
        Box(Modifier.fillMaxWidth().height(300.dp)) {
            Image(painterResource(R.drawable.t_kartal), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x66000000), .45f to Color.Transparent, 1f to Color.Black)))
            Column(Modifier.align(Alignment.BottomStart).padding(22.dp, 0.dp)) { Text("Pençe", fontSize = 44.sp, fontWeight = FontWeight(700), letterSpacing = (-1).sp); Text(if (acik && secili) "Klavyen hazır" else "İki adımda klavyen hazır", fontSize = 16.sp, color = Color(0xFFD5D5D8)) }
        }
        Column(Modifier.padding(horizontal = 16.dp).navigationBarsPadding()) {
            Spacer(Modifier.height(18.dp))
            Kart { Adim("1", "Klavyeyi aç", if (acik) "Açık" else "Listeden Pençe'yi aç, çıkan uyarıda Tamam de", acik) { runCatching { c.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) } }; Adim("2", "Pençe'yi seç", if (secili) "Şu an kullanılıyor" else "Açılan pencereden Pençe'ye dokun", secili) { if (acik) im.showInputMethodPicker() else Toast.makeText(c, "Önce birinci adımı yap", Toast.LENGTH_SHORT).show() } }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(dene, { dene = it }, Modifier.fillMaxWidth(), placeholder = { Text("Burada dene", color = Soluk) }, shape = RoundedCornerShape(24.dp), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Yuzey, focusedContainerColor = Yuzey, unfocusedBorderColor = Color.Transparent, focusedBorderColor = Soluk))

            Baslik("Görünüm")
            var g by remember { mutableStateOf(a.gorunum) }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) { GORUNUMLER.forEach { x -> Column(Modifier.clip(RoundedCornerShape(24.dp)).clickable { g = x.id; a.gorunum = x.id }, horizontalAlignment = Alignment.CenterHorizontally) { MiniKlavye(x, g == x.id); Text(x.ad, Modifier.padding(8.dp), fontSize = 14.sp, fontWeight = FontWeight(if (g == x.id) 600 else 400), color = if (g == x.id) Beyaz else Soluk) } } }
            Spacer(Modifier.height(8.dp))
            Kart { var b by remember { mutableFloatStateOf(a.boy.toFloat()) }; Row { Text("Klavye boyu", Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight(500)); Text("%${b.toInt()}", color = Soluk) }; Slider(b, { b = it }, onValueChangeFinished = { a.boy = b.toInt() }, valueRange = 60f..160f, steps = 19); Text("Klavyedeyken Araçlar, Boyut'a dokunup kenarlarından da çekebilirsin.", fontSize = 14.sp, color = Soluk, lineHeight = 20.sp, modifier = Modifier.padding(bottom = 6.dp)); Dugme(a, "rakam", "Rakam satırı", "En üstte hep dursun", false); Dugme(a, "isaret", "Tuşlarda işaretler", "Basılı tutunca çıkan işareti köşede göster", false); Dugme(a, "balon", "Tuş balonu", "Bastığın harfi büyük göster", true) }

            Baslik("Yazma")
            Kart { Dugme(a, "kaydir", "Kaydırarak yazma", "Parmağını kaldırmadan harflerin üstünden geç", true); Dugme(a, "duzelt", "Otomatik düzeltme", "Yanlış düzeltirse sil, yazdığın ilk sırada çıkar", true); Dugme(a, "oneri", "Kelime önerisi", "110 bin kelimelik Türkçe sözlük", true); Dugme(a, "tahmin", "Sıradaki kelime", "Boşluktan sonra devamını önerir", true); Dugme(a, "ogren", "Kelimelerimi öğren", "Önerilmesini istemediğine uzun bas", true); Dugme(a, "cift", "Çift boşlukla nokta", "Arka arkaya iki boşluk", true); Dugme(a, "titre", "Titreşim", "", true); Dugme(a, "ses", "Tuş sesi", "", false) }

            Baslik("Kendi çıkartman")
            OzelBolum(yap, yapildi)

            Baslik("Çıkartmalar")
            PAKETLER.forEach { k -> Kart(Modifier.padding(bottom = 12.dp)) { Text(k.ad, fontSize = 16.sp, fontWeight = FontWeight(600)); Spacer(Modifier.height(8.dp)); val kol = if (k.l.size > 20) 6 else 4
                k.l.chunked(kol).forEach { s -> Row { s.forEach { (ad, _) -> Resim(ad, Modifier.weight(1f).aspectRatio(1f).padding(4.dp)) }; repeat(kol - s.size) { Spacer(Modifier.weight(1f)) } } }
                Spacer(Modifier.height(12.dp)); Button({ runCatching { wa.launch(whatsappNiyeti(k)) }.onFailure { Toast.makeText(c, "WhatsApp bulunamadı", Toast.LENGTH_SHORT).show() } }, Modifier.fillMaxWidth().height(52.dp)) { Text("WhatsApp'a ekle", color = Color.Black, fontFamily = Aile, fontSize = 16.sp, fontWeight = FontWeight(600)) } } }

            Baslik("Gizlilik")
            Kart { Text("Pençe'nin internet izni yok. Yazdıkların telefondan çıkamaz. Parola kutularında öneri ve öğrenme kapanır.", fontSize = 15.sp, lineHeight = 22.sp, color = Color(0xFFD5D5D8)); TextButton({ silSor = true }, contentPadding = PaddingValues(0.dp)) { Text("Öğrendiği kelimeleri sil", fontFamily = Aile, fontWeight = FontWeight(600)) } }
            Text("Sözlük: FrequencyWords, OpenSubtitles 2018 (CC BY-SA 4.0), düzenlenerek kullanıldı. Simgeler: Lucide (ISC). Yazı tipi: Hanken Grotesk (OFL).", Modifier.padding(6.dp, 20.dp), fontSize = 12.sp, color = Color(0xFF85858A), lineHeight = 18.sp)
        }
    }
    if (silSor) AlertDialog({ silSor = false }, { TextButton({ Servis.hafiza.sil(); Servis.hafiza.degisti = false; File(c.filesDir, "hafiza.txt").delete(); silSor = false; Toast.makeText(c, "Silindi", Toast.LENGTH_SHORT).show() }) { Text("Sil") } }, dismissButton = { TextButton({ silSor = false }) { Text("Vazgeç") } }, title = { Text("Öğrenilen kelimeler silinsin mi?") }, text = { Text("Kendi kelimelerin ve sıradaki kelime önerileri sıfırlanır.") })
}
@Composable private fun Dugme(a: Ayarlar, k: String, ad: String, alt: String, ilk: Boolean) { var v by remember { mutableStateOf(a.p.getBoolean(k, ilk)) }; Row(Modifier.fillMaxWidth().clickable { v = !v; a.yaz(k, v) }.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f).padding(end = 12.dp)) { Text(ad, fontSize = 16.sp, fontWeight = FontWeight(500)); if (alt.isNotEmpty()) Text(alt, fontSize = 14.sp, color = Soluk) }; Switch(v, { v = it; a.yaz(k, it) }) } }
@Composable private fun MiniKlavye(g: Gorunum, secili: Boolean) = Box(Modifier.size(150.dp, 104.dp).clip(RoundedCornerShape(24.dp)).background(Color(g.zemin)).then(if (secili) Modifier.border(2.5.dp, Beyaz, RoundedCornerShape(24.dp)) else Modifier)) {
    if (g.arka != 0) Image(painterResource(g.arka), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop); Box(Modifier.fillMaxSize().background(Color(g.perde)))
    Column(Modifier.fillMaxSize().padding(10.dp, 14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) { listOf(9, 8, 7).forEach { n -> Row(Modifier.weight(1f).padding(horizontal = ((9 - n) * 4).dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) { repeat(n) { Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(Color(g.tus))) } } }; Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) { Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(Color(g.koyu))); Box(Modifier.weight(4f).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(Color(g.tus))); Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(Color(g.vurgu))) } }
}
