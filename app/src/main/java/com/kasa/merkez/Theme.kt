package com.kasa.merkez

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap

/** Kasa 3.0 paleti: çelik çekmece, lacivert kapak, kehribar kulp. */
object K {
    val Bg = Color(0xFFC4CCD2); val Surface = Color(0xFFEEF1F3); val Surface2 = Color(0xFFDDE3E7); val Line = Color(0xFFB3BDC5)
    val Ink = Color(0xFF1B252D); val Muted = Color(0xFF3F4E59); val Accent = Color(0xFF8A5200); val Cyan = Color(0xFF1F5F8B)
    val Warn = Color(0xFF9A4B00); val Red = Color(0xFFB3261E); val Blue = Color(0xFF1F5F8B)
    val Koyu = Color(0xFF20303C); val Kehribar = Color(0xFFFFB547); val Dolap = Color(0xFF8E9BA5); val Kulp = Color(0xFF9AA6AF); val Yesil = Color(0xFF1E8A5A); val YesilAcik = Color(0xFF5FD3A0); val Turuncu = Color(0xFFE08A00)
    val Glow = Brush.linearGradient(listOf(Kehribar, Kehribar))
}

/** Ortak köşe ölçeği: çip 8 · kart 14 · büyük kart 18 · alt sayfa 26. */
object Sh { val Chip = RoundedCornerShape(8.dp); val Card = RoundedCornerShape(14.dp); val Big = RoundedCornerShape(18.dp); val Sheet = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp) }

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun saira(w: Int) = Font(R.font.saira, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
val Inter = FontFamily(saira(400), saira(500), saira(600), saira(700))
val InterDisplay = FontFamily(Font(R.font.sairacond_bold, FontWeight.Bold))

/** Yazı ölçeği: başlık 21 · kart başlığı 13 · gövde 10-11 · etiket 7.5 BÜYÜK HARF (pt) → telefon için sp karşılıkları. */
object T {
    val H = TextStyle(fontFamily = InterDisplay, fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, letterSpacing = 0.sp)
    val Title = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
    val Body = TextStyle(fontFamily = Inter, fontSize = 16.sp, lineHeight = 22.sp)
    val Small = TextStyle(fontFamily = Inter, fontSize = 14.sp, lineHeight = 19.sp)
    val Label = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    val Num = TextStyle(fontFamily = InterDisplay, fontWeight = FontWeight.Black, fontSize = 44.sp, letterSpacing = (-1).sp)
}

val Motion = tween<Float>(220, easing = FastOutSlowInEasing)

@Composable
fun KasaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(primary = K.Accent, onPrimary = Color.White, secondary = K.Cyan, background = K.Bg, onBackground = K.Ink, surface = K.Surface, onSurface = K.Ink,
            surfaceVariant = K.Surface2, onSurfaceVariant = K.Muted, outline = K.Line, surfaceContainer = K.Surface, surfaceContainerHigh = K.Surface2, surfaceContainerHighest = K.Surface2,
            surfaceContainerLow = K.Surface, error = K.Red),
        typography = Typography().let { t -> t.copy(bodyLarge = t.bodyLarge.copy(fontFamily = Inter), bodyMedium = t.bodyMedium.copy(fontFamily = Inter), labelLarge = t.labelLarge.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
            titleLarge = t.titleLarge.copy(fontFamily = InterDisplay), headlineSmall = t.headlineSmall.copy(fontFamily = InterDisplay)) },
    ) { CompositionLocalProvider(LocalContentColor provides K.Ink, LocalTextStyle provides T.Body, content = content) }
}

@Composable
fun Label(text: String, color: Color = K.Muted, modifier: Modifier = Modifier) = Text(text, style = T.Label, color = color, modifier = modifier)

@Composable
fun Card(modifier: Modifier = Modifier, pad: Dp = 16.dp, accent: Color? = null, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.clip(Sh.Card).background(if (accent != null) Brush.linearGradient(listOf(accent.copy(alpha = 0.14f), K.Surface)) else Brush.linearGradient(listOf(K.Surface, K.Surface)))
        .border(1.dp, accent?.copy(alpha = 0.35f) ?: K.Line, Sh.Card).let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(pad), content = content)
}

/** Kahraman kart: ekranın en önemli bilgisi; gradyan zemin, büyük rakam, tek birincil eylem. */
@Composable
fun Hero(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.clip(Sh.Big).background(K.Surface).padding(20.dp), content = content)
}

/** Halka: bugün/oran. */
@Composable
fun Ring(frac: Float, size: Dp, stroke: Dp = 10.dp, color: Brush = K.Glow, track: Color = K.Line, content: @Composable BoxScope.() -> Unit = {}) {
    val f by animateFloatAsState(frac.coerceIn(0f, 1f), Motion, label = "ring")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx(); val d = this.size.minDimension - s
            drawArc(track, 0f, 360f, false, Offset(s / 2, s / 2), Size(d, d), style = Stroke(s))
            drawArc(color, -90f, 360f * f, false, Offset(s / 2, s / 2), Size(d, d), style = Stroke(s, cap = StrokeCap.Round))
        }
        content()
    }
}

/** Çip: seçili olan vurgu rengiyle dolar. */
@Composable
fun Chip(text: String, selected: Boolean, count: Int? = null, onClick: () -> Unit) {
    Row(Modifier.clip(Sh.Chip).background(if (selected) K.Koyu else K.Surface).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = T.Small, fontWeight = FontWeight.SemiBold, color = if (selected) Color.White else K.Ink)
        if (count != null) Text(" $count", style = T.Small, color = if (selected) K.Kehribar else K.Muted)
    }
}

@Composable
fun Badge(text: String, color: Color) {
    Text(text, style = T.Small, fontWeight = FontWeight.SemiBold, color = color, modifier = Modifier.clip(Sh.Chip).background(color.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 3.dp))
}

@Composable
fun GlowButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, icon: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    Row(modifier.height(50.dp).clip(Sh.Card).background(if (enabled) K.Glow else Brush.linearGradient(listOf(K.Line, K.Line))).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        CompositionLocalProvider(LocalContentColor provides K.Ink) { icon?.invoke(); if (icon != null) Spacer(Modifier.width(8.dp)) }
        Text(text, fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = if (enabled) K.Ink else K.Muted)
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, color: Color = K.Ink, onClick: () -> Unit) {
    Box(modifier.height(44.dp).clip(Sh.Card).border(1.dp, K.Line, Sh.Card).clickable(onClick = onClick).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
        Text(text, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = color)
    }
}

/** Uygulama simgesi: yüklüyse gerçek simge, değilse harfli renkli kare. */
@Composable
fun AppGlyph(a: AppDef, size: Dp = 44.dp, tick: Int = 0) {
    val ctx = LocalContext.current
    val bmp = remember(a.pkg, tick) { runCatching { ctx.packageManager.getApplicationIcon(a.pkg).toBitmap(128, 128).asImageBitmap() }.getOrNull() }
    if (bmp != null) Image(bmp, null, Modifier.size(size).clip(RoundedCornerShape(size / 4)))
    else Box(Modifier.size(size).clip(RoundedCornerShape(size / 4)).background(Brush.linearGradient(listOf(Color(a.color), Color(a.color).copy(alpha = 0.45f)))), contentAlignment = Alignment.Center) {
        Text(a.name.take(1), fontFamily = InterDisplay, fontWeight = FontWeight.Black, fontSize = (size.value * 0.42f).sp, color = Color.White)
    }
}

@Composable
fun Dot(color: Color, size: Dp = 8.dp) = Box(Modifier.size(size).clip(CircleShape).background(color))

@Composable
fun Line1(text: String, style: TextStyle = T.Body, color: Color = K.Ink, size: TextUnit = TextUnit.Unspecified, weight: FontWeight? = null, modifier: Modifier = Modifier) =
    Text(text, style = style, color = color, fontSize = size, fontWeight = weight, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)

@Composable
fun Toggle(title: String, sub: String?, v: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!v) }.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, fontWeight = FontWeight.Medium); if (sub != null) Text(sub, style = T.Small, color = K.Muted) }
        Switch(v, onChange, colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFFB06A00), checkedThumbColor = Color.White, uncheckedTrackColor = K.Surface2, uncheckedBorderColor = K.Line))
    }
}
