package com.esik.ana

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

val Kirmizi = Color(0xFFD01C26); val Yesil = Color(0xFF00A04A); val Beyaz = Color(0xFFF5F5F5)
val Gri = Color(0xFFC6C6C8)
private val GOLGE = Shadow(Color.Black.copy(alpha = .9f), Offset(0f, 2f), 12f)
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val Hanken = FontFamily(listOf(400, 500, 600, 700).map { Font(R.font.hanken, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it))) })

/** Tasarım 390 birim enindedir; her telefonda aynı oran korunur. [sigdir] boyu kısa ekranda da sığdırır. */
@Composable
fun Olcek(sigdir: Boolean = false, ic: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF050505))) {
        val d = LocalDensity.current; val w = constraints.maxWidth / 390f; val s = if (sigdir) minOf(w, constraints.maxHeight / 800f) else w
        CompositionLocalProvider(LocalDensity provides Density(s, d.fontScale.coerceIn(.9f, if (sigdir) 1f else 1.12f)), content = ic)
    }
}

@Composable
fun Yazi(t: String, boy: Number, mod: Modifier = Modifier, renk: Color = Color.White, kal: Int = 500, orta: Boolean = false, sag: Boolean = false, golge: Boolean = false, satir: Int = Int.MAX_VALUE, sikla: Float = 0f, yuk: Float = 1.28f) =
    BasicText(t, if (yuk < 1.2f) mod.sikiSatir(boy.toFloat() * yuk) else mod, TextStyle(color = renk, fontSize = boy.toFloat().sp, lineHeight = (boy.toFloat() * maxOf(yuk, 1.3f).let { if (yuk < 1.2f) it else yuk }).sp, fontWeight = FontWeight(kal), fontFamily = Hanken, textAlign = if (orta) TextAlign.Center else if (sag) TextAlign.End else TextAlign.Start, letterSpacing = sikla.em, shadow = if (golge) GOLGE else null, platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false), lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.None)), overflow = TextOverflow.Ellipsis, maxLines = satir)

/** Tek satırlık büyük yazılar: satır kutusu rakam boyuna iner, yazı ortada kalır. */
private fun Modifier.sikiSatir(h: Float) = layout { m, c -> val p = m.measure(c.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity)); val y = h.sp.roundToPx(); layout(p.width, y) { p.place(0, (y - p.height) / 2) } }

private val yollar = HashMap<String, Path>()
@Composable
fun Ikon(ad: String, boy: Dp, renk: Color = Color.White, kalin: Float = 1.7f, mod: Modifier = Modifier) {
    val p = remember(ad) { yollar.getOrPut(ad) { PathParser().parsePathString(CIZGI[ad] ?: "").toPath() } }
    Canvas(mod.size(boy)) { scale(size.width / 24f, size.width / 24f, Offset.Zero) { if (ad == "simsek" || ad == "oynat") drawPath(p, renk); drawPath(p, renk, style = Stroke(kalin, cap = StrokeCap.Round, join = StrokeJoin.Round)) } }
}

/** Basınca hafifçe küçülen dokunma alanı. */
@Composable
fun Modifier.dokun(ad: String? = null, bas: () -> Unit): Modifier {
    val k = remember { MutableInteractionSource() }; val b by k.collectIsPressedAsState(); val o by animateFloatAsState(if (b) .94f else 1f, tween(110), label = "bas")
    return graphicsLayer { scaleX = o; scaleY = o }.clickable(k, null, role = Role.Button, onClick = bas).then(if (ad != null) Modifier.semantics { contentDescription = ad } else Modifier)
}
fun Modifier.yer(x: Number, y: Number, w: Number? = null, h: Number? = null) = this.offset(x.toFloat().dp, y.toFloat().dp).then(if (w != null && h != null) Modifier.size(w.toFloat().dp, h.toFloat().dp) else if (w != null) Modifier.size(w.toFloat().dp, Dp.Unspecified) else Modifier)

/** Üst kenarı ışık alan koyu cam yüzey. */
fun Modifier.cam(r: Number, renk: Color = Color(0xDC121213)) = this.clip(RoundedCornerShape(r.toFloat().dp)).background(renk).border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .2f), Color.White.copy(alpha = .03f))), RoundedCornerShape(r.toFloat().dp))

/** Fotoğraflı kart: resim kesilmeden ortalanır, üstüne okunurluk için gölge iner. */
@Composable
fun Foto(res: Int, mod: Modifier, r: Number, golge: Brush? = null, cizgi: Boolean = true, ic: @Composable BoxScope.() -> Unit = {}) {
    val s = RoundedCornerShape(r.toFloat().dp)
    Box(mod.shadow(14.dp, s, clip = false).clip(s).then(if (cizgi) Modifier.border(1.dp, Color.White.copy(alpha = .1f), s) else Modifier)) {
        Image(painterResource(res), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop); if (golge != null) Box(Modifier.fillMaxSize().background(golge)); ic()
    }
}
@Composable fun Yuvarlak(ikon: String, ad: String, boy: Number, zemin: Color = Color.White.copy(alpha = .16f), renk: Color = Color.White, ikonBoy: Number = boy.toFloat() * .43f, mod: Modifier = Modifier, bas: () -> Unit) =
    Box(mod.size(boy.toFloat().dp).dokun(ad, bas).clip(CircleShape).background(zemin), contentAlignment = Alignment.Center) { Ikon(ikon, ikonBoy.toFloat().dp, renk) }
@Composable fun Dugme(t: String, mod: Modifier = Modifier, dolu: Boolean = true, boy: Number = 56, bas: () -> Unit) =
    Box(mod.heightIn(min = boy.toFloat().dp).dokun(null, bas).clip(RoundedCornerShape(50)).background(if (dolu) Color.White else Color.White.copy(alpha = .16f)).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) { Yazi(t, 17, renk = if (dolu) Color(0xFF0A0A0A) else Color.White, kal = 600, satir = 1) }

// ------------------------------ Ayar sayfası parçaları
@Composable fun Kutu(mod: Modifier = Modifier, ic: @Composable ColumnScope.() -> Unit) = Column(mod.fillMaxWidth().cam(32, Color(0xFF1B1B1D)).padding(horizontal = 20.dp, vertical = 8.dp), content = ic)
@Composable fun Satir(a: String, b: String = "", alt: String? = null, secili: Boolean? = null, bas: () -> Unit) =
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).dokun(null, bas).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Yazi(a, 17, kal = 600); if (alt != null) Yazi(alt, 14, renk = Color(0xFFBEBEC0)) }
        if (b.isNotEmpty()) Yazi(b, 16, renk = Color(0xFFD0D0D2), satir = 1); if (secili == true) Ikon("tik", 24.dp, kalin = 2.2f)
    }
@Composable fun Anahtar(a: String, alt: String, acik: Boolean, degis: (Boolean) -> Unit) {
    val x by animateFloatAsState(if (acik) 1f else 0f, tween(180), label = "anahtar")
    Row(Modifier.fillMaxWidth().heightIn(min = 66.dp).dokun("$a, ${if (acik) "açık" else "kapalı"}") { degis(!acik) }.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Yazi(a, 17, kal = 600); Yazi(alt, 14, renk = Color(0xFFBEBEC0)) }
        Box(Modifier.size(54.dp, 32.dp).clip(CircleShape).background(if (acik) Color(0xFF1F8A4C) else Color(0xFF47474B))) { Box(Modifier.offset((3 + 22 * x).dp, 3.dp).size(26.dp).clip(CircleShape).background(Color.White)) }
    }
}
/** Üç renkli halka: yeşil, beyaz, kırmızı; [oran] kadarı dolar. */
@Composable fun Halka(oran: Float, mod: Modifier, kalin: Float, isik: Boolean = false) = Canvas(mod.drawBehind { }) {
    val k = kalin.dp.toPx(); val b = size.minDimension - k; val sol = Offset((size.width - b) / 2, (size.height - b) / 2); val boy = androidx.compose.ui.geometry.Size(b, b)
    drawArc(Color.White.copy(alpha = .13f), 0f, 360f, false, sol, boy, style = Stroke(k)); val o = oran.coerceIn(0f, 1f) * 360f
    listOf(Yesil, Beyaz, Kirmizi).forEachIndexed { i, c ->
        val a = i * 120f + 3f; val son = minOf(o, (i + 1) * 120f - 3f); if (son <= a) return@forEachIndexed
        if (isik) for (g in 3 downTo 1) drawArc(c.copy(alpha = .10f), a - 90, son - a, false, sol, boy, style = Stroke(k * (1 + g * .9f), cap = StrokeCap.Round))
        drawArc(c, a - 90, son - a, false, sol, boy, style = Stroke(k, cap = StrokeCap.Round))
    }
}
