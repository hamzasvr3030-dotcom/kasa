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
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.layout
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
/** Derinliği olan sayfada mıyız: başlığa geri düğmesi gelir. */
val LocalDerin = compositionLocalOf { false }
val Turkuaz = Brush.verticalGradient(listOf(Color(0xFFA5F0E3), Color(0xFF58C6B6)))
val Cukur = Color(0xFF25506E)

@Composable fun Hale(i: ImageVector, acik: Boolean = false, boy: Int = 42, ad: String? = null) = Box(Modifier.size(boy.dp).clip(CircleShape).background(if (acik) Turkuaz else SolidColor(Cukur)), contentAlignment = Alignment.Center) { Icon(i, ad, Modifier.size((boy * .5f).dp), tint = if (acik) Rk.gece else Rk.altin) }
@Composable fun Geri(tikla: () -> Unit = { Gez.geri() }) = Icon(Icons.Rounded.ArrowBackIosNew, "Geri", Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = tikla).padding(14.dp), tint = Rk.krem)
/** Liste satırı: simge, ad, altı, sağda bilgi. */
@Composable fun Satirlik(ad: String, alt: String = "", ikon: ImageVector? = null, sag: String = "", modifier: Modifier = Modifier, bas: (@Composable () -> Unit)? = null, tikla: () -> Unit) = Row(modifier.fillMaxWidth().clickable(role = Role.Button, onClick = tikla).heightIn(min = 64.dp).padding(18.dp, 7.dp), verticalAlignment = Alignment.CenterVertically) { if (bas != null) bas() else if (ikon != null) Hale(ikon)
    Column(Modifier.weight(1f).padding(start = if (bas != null || ikon != null) 14.dp else 0.dp, end = 10.dp)) { Yazi(ad, 19, kalin = true, satir = 2); if (alt.isNotBlank()) Yazi(alt, 17, Rk.soluk, satir = 2) }; if (sag.isNotBlank()) Yazi(sag, 18, Rk.altin, true, satir = 1); Icon(Icons.Rounded.ChevronRight, null, tint = Rk.soluk) }
/** Uzun listede satırları tek yüzey gibi gösterir. */
fun Modifier.grup(i: Int, n: Int): Modifier { val u = if (i == 0) 30.dp else 0.dp; val a = if (i == n - 1) 30.dp else 0.dp; return fillMaxWidth().clip(RoundedCornerShape(u, u, a, a)).background(Color(0xFF17354E)) }
@Composable fun Cubuk(oran: Float, modifier: Modifier = Modifier, boy: Int = 6) = Box(modifier.fillMaxWidth().height(boy.dp).clip(CircleShape).background(Rk.bos)) { Box(Modifier.fillMaxWidth(oran.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(Turkuaz)) }
@Composable fun Halka(oran: Float, boy: Int, kalin: Int, ic: @Composable ColumnScope.() -> Unit) { val a = acilis(1000); Box(Modifier.size(boy.dp), contentAlignment = Alignment.Center) { Canvas(Modifier.fillMaxSize()) { val w = kalin.dp.toPx(); val s = Size(size.width - w, size.height - w); drawArc(Color(0xFF23465F), 0f, 360f, false, Offset(w / 2, w / 2), s, style = Stroke(w)); if (oran > 0) drawArc(Turkuaz, -90f, 360 * oran * a.value, false, Offset(w / 2, w / 2), s, style = Stroke(w, cap = StrokeCap.Round)) }; Column(horizontalAlignment = Alignment.CenterHorizontally, content = ic) } }

const val AY = "M320 166A27 27 0 1 1 298 121A21 21 0 0 0 320 166Z"
const val CAMI = "M150 118V96C150 72 172 60 195 50C218 60 240 72 240 96V118ZM112 118V34L116 22L120 34V118ZM270 118V34L274 22L278 34V118ZM128 118V100C128 90 150 90 150 100V118ZM240 118V100C240 90 262 90 262 100V118Z"
private val YILDIZ = kotlin.random.Random(9).let { r -> List(70) { floatArrayOf(8 + r.nextFloat() * 374, 10 + r.nextFloat() * 320, listOf(.8f, 1f, 1.3f)[r.nextInt(3)], listOf(.35f, .55f, .8f)[r.nextInt(3)]) }.filter { !(it[0] < 230 && it[1] in 100f..320f) } }
/** Gökyüzü vakte göre değişir: gece ay ve yıldızlar, gündüz güneş. [sirada] sıradaki vaktin numarası. */
@Composable
fun Gokyuzu(sirada: Int) { val p = dongu(3600, true); val gunduz = sirada in 2..4; val alaca = sirada == 1 || sirada == 5
    val r = if (gunduz) listOf(0xFF0B2F52, 0xFF1A587F, 0xFF3C88A2, 0xFF86B9BA) else if (alaca) listOf(0xFF0A1A38, 0xFF22416A, 0xFF4F7493, 0xFF9DB6BA) else listOf(0xFF071226, 0xFF0F2C4C, 0xFF2C6078, 0xFF6FA3A6)
    Cizim(390f, 600f, Modifier.fillMaxWidth()) { drawRect(Brush.verticalGradient(r.map { Color(it) }, 0f, 600f), size = Size(390f, 600f))
        if (!gunduz) YILDIZ.forEachIndexed { i, y -> drawCircle(Color.White.copy(alpha = y[3] * (if (alaca) .45f else 1f) * (if (i % 3 == 0) 1 - .6f * p.value else 1f)), y[2], Offset(y[0], y[1])) }
        val m = Offset(306f, 92f); drawCircle(Brush.radialGradient(listOf(Color(0xFFDDEBF7).copy(alpha = .34f + .06f * p.value), Color.Transparent), m, 80f), 80f, m)
        if (gunduz) drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFD8F1EC)), m, 28f), 26f, m) else translate(4f, -56f) { rotate(-14f, Offset(302f, 148f)) { drawPath(yol(AY), Brush.verticalGradient(listOf(Color.White, Color(0xFFC9DCEB)), 118f, 178f)) } }
        drawPath(yol("M0 470C70 420 130 440 200 452C270 464 330 420 390 440V600H0Z"), Color(0xFF1F4A5C)); translate(0f, 388f) { drawPath(yol(CAMI), Color(0xFF081521)); drawPath(yol(CAMI + "M194 50V36"), Color(0xFF081521), style = Stroke(2f)) }
        drawPath(yol("M0 520C90 486 200 512 270 506C320 502 360 492 390 500V601H0Z"), Color(0xFF081521)) } }
/** Otuz üç boncuk. */
@Composable
fun Boncuklar(dolu: Int, modifier: Modifier = Modifier) = Cizim(340f, 340f, modifier) { for (i in 0 until 33) { val a = Math.toRadians(i * 360 / 33.0 - 90); val o = Offset(170 + 138 * kotlin.math.cos(a).toFloat(), 170 + 138 * kotlin.math.sin(a).toFloat()); drawCircle(Brush.radialGradient(if (i < dolu) listOf(Color(0xFFD9FFF8), Color(0xFF58C6B6), Color(0xFF1B6A62)) else listOf(Color(0xFF5C7F99), Color(0xFF1C3A54)), o - Offset(3.5f, 4f), 16f), 11.5f, o) }; drawLine(Rk.altin, Offset(170f, 46f), Offset(170f, 60f), 3f, StrokeCap.Round) }
