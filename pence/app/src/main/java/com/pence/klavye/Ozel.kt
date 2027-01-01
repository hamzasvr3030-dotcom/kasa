package com.pence.klavye

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.io.File

@Composable fun Resim(ad: String, m: Modifier) { val c = LocalContext.current; val b = remember(ad) { runCatching { cikartmaAc(c, ad).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 3 }) } }.getOrNull()?.asImageBitmap() }; if (b != null) Image(b, adi(ad), m) else Spacer(m) }

/** Fotoğrafı 512'lik, beyaz çerçeveli emojiye çevirir. [kay] ve [oran] önizleme kutusuna göredir. */
fun emojiYap(f: Bitmap, sekil: Int, oran: Float, kayX: Float, kayY: Float, kutu: Float, gri: Boolean): Bitmap {
    val o = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888); val c = Canvas(o); val y = Path(); val k = 26f
    when (sekil) { 0 -> y.addCircle(256f, 256f, 256f - k, Path.Direction.CW); 1 -> y.addRoundRect(k, k, 512f - k, 512f - k, 120f, 120f, Path.Direction.CW)
        else -> { y.moveTo(256f, 478f); y.cubicTo(40f, 330f, 8f, 200f, 72f, 106f); y.cubicTo(130f, 28f, 226f, 54f, 256f, 134f); y.cubicTo(286f, 54f, 382f, 28f, 440f, 106f); y.cubicTo(504f, 200f, 472f, 330f, 256f, 478f); y.close() } }
    val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG); p.style = Paint.Style.STROKE; p.strokeWidth = 40f; p.strokeJoin = Paint.Join.ROUND; p.color = -1; c.drawPath(y, p); p.strokeWidth = 16f; p.color = 0xFF121214.toInt(); c.drawPath(y, p); p.style = Paint.Style.FILL; c.drawPath(y, p)
    // Kesimi yumuşatmak için ayrı katmanda maske kullanılır.
    val s = c.saveLayer(0f, 0f, 512f, 512f, null); c.drawPath(y, p); val m = Matrix(); val b = 512f / kutu; val t = maxOf(kutu / f.width, kutu / f.height) * oran; m.postTranslate(-f.width / 2f, -f.height / 2f); m.postScale(t, t); m.postTranslate(kutu / 2 + kayX, kutu / 2 + kayY); m.postScale(b, b)
    p.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN); if (gri) p.colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0f) }); c.drawBitmap(f, m, p); c.restoreToCount(s); return o
}
private fun oku(c: android.content.Context, u: Uri): Bitmap? = runCatching { if (android.os.Build.VERSION.SDK_INT >= 28) android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(c.contentResolver, u)) { d, i, _ -> d.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE; val b = maxOf(i.size.width, i.size.height); if (b > 1600) d.setTargetSampleSize((b + 1599) / 1600) } else c.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 }) } }.getOrNull()
fun emojiKaydet(c: android.content.Context, b: Bitmap) { var k = 92; var y: ByteArray; do { y = java.io.ByteArrayOutputStream().also { o -> @Suppress("DEPRECATION") b.compress(if (android.os.Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP, k, o) }.toByteArray(); k -= 12 } while (y.size > 98_000 && k > 20); File(ozelKlasor(c), "o_${System.currentTimeMillis()}.webp").writeBytes(y) }

@OptIn(ExperimentalFoundationApi::class)
@Composable fun OzelBolum(yap: Boolean, yapildi: () -> Unit) {
    val c = LocalContext.current; var l by remember { mutableStateOf(benimkiler(c)) }; var foto by remember { mutableStateOf<Bitmap?>(null) }; var sil by remember { mutableStateOf<String?>(null) }
    val sec = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) { foto = oku(c, u); if (foto == null) Toast.makeText(c, "Fotoğraf açılamadı", Toast.LENGTH_SHORT).show() } }
    val ac = { sec.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    LaunchedEffect(yap) { if (yap) { ac(); yapildi() } }
    Kart { Text("Fotoğraftan emoji yap. Klavyede emoji bölümünün ilk sekmesine gelir. Klavyede basılı tutarsan küçük boy gider.", fontSize = 15.sp, lineHeight = 21.sp, color = Color(0xFFD5D5D8)); Spacer(Modifier.height(10.dp))
        l.chunked(5).forEach { s -> Row { s.forEach { ad -> Resim(ad, Modifier.weight(1f).aspectRatio(1f).padding(4.dp).combinedClickable(onLongClick = { sil = ad }) { Toast.makeText(c, "Silmek için basılı tut", Toast.LENGTH_SHORT).show() }) }; repeat(5 - s.size) { Spacer(Modifier.weight(1f)) } } }
        Button(ac, Modifier.fillMaxWidth().height(52.dp)) { Text("Fotoğraf seç", color = Color.Black, fontFamily = Aile, fontSize = 16.sp, fontWeight = FontWeight(600)) } }
    foto?.let { f -> Dialog({ foto = null }) { var o by remember { mutableFloatStateOf(1f) }; var x by remember { mutableFloatStateOf(0f) }; var y by remember { mutableFloatStateOf(0f) }; var s by remember { mutableIntStateOf(0) }; var gri by remember { mutableStateOf(false) }; var kutu by remember { mutableFloatStateOf(600f) }
        val b = remember(o, x, y, s, gri, kutu) { emojiYap(f, s, o, x, y, kutu, gri).asImageBitmap() }
        Column(Modifier.clip(RoundedCornerShape(30.dp)).background(Yuzey).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Parmaklarınla ayarla", fontSize = 18.sp, fontWeight = FontWeight(600)); Spacer(Modifier.height(14.dp))
            BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f).pointerInput(Unit) { kutu = size.width.toFloat(); detectTransformGestures { _, p, z, _ -> o = (o * z).coerceIn(.6f, 6f); x += p.x; y += p.y } }) { Image(b, "Önizleme", Modifier.fillMaxSize()) }
            Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Daire", "Kare", "Kalp").forEachIndexed { i, ad -> Cip(ad, s == i) { s = i } }; Cip("Siyah beyaz", gri) { gri = !gri } }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { TextButton({ foto = null }, Modifier.weight(1f)) { Text("Vazgeç", fontFamily = Aile) }; Button({ runCatching { emojiKaydet(c, emojiYap(f, s, o, x, y, kutu, gri)) }.onFailure { Toast.makeText(c, "Kaydedilemedi", Toast.LENGTH_SHORT).show() }; l = benimkiler(c); foto = null }, Modifier.weight(1f)) { Text("Kaydet", color = Color.Black, fontFamily = Aile, fontWeight = FontWeight(600)) } } } } }
    sil?.let { ad -> AlertDialog({ sil = null }, { TextButton({ File(ozelKlasor(c), "$ad.webp").delete(); File(c.cacheDir, "cikartma").listFiles()?.filter { it.nameWithoutExtension.removeSuffix("_minik") == ad }?.forEach { it.delete() }; l = benimkiler(c); sil = null }) { Text("Sil") } }, dismissButton = { TextButton({ sil = null }) { Text("Vazgeç") } }, title = { Text("Bu emoji silinsin mi?") }, text = { Resim(ad, Modifier.size(90.dp)) }) }
}
@Composable private fun Cip(ad: String, acik: Boolean, tik: () -> Unit) = Text(ad, Modifier.clip(CircleShape).background(if (acik) Beyaz else Color(0xFF2A2A2D)).clickable(onClick = tik).padding(13.dp, 9.dp), fontSize = 13.5.sp, color = if (acik) Color.Black else Beyaz, maxLines = 1)
