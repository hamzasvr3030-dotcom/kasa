package com.kasa.merkez

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val Kenar = Brush.verticalGradient(0f to Color.White.copy(alpha = .15f), .4f to Color.White.copy(alpha = .03f), 1f to Color.Transparent)

/** Derinliği olan yuvarlak yüzey: üst kenarı ışık alır, altına yumuşak gölge düşer. */
fun Modifier.cam(sekil: Shape = RoundedCornerShape(28.dp), ust: Color = K.Cam1, alt: Color = K.Cam2, golge: Dp = 8.dp, secili: Boolean = false) =
    shadow(golge, sekil, clip = false, ambientColor = Color.Black, spotColor = Color.Black).clip(sekil)
        .background(Brush.verticalGradient(if (secili) listOf(K.Sec1, K.Sec2) else listOf(ust, alt))).border(1.dp, Kenar, sekil)

/** Ekran zemini: yukarıdan gelen tek ışık. */
fun Modifier.zemin() = drawBehind {
    drawRect(K.Bg); drawRect(Brush.radialGradient(0f to K.Isik, .5f to K.Isik2, 1f to K.Bg, center = Offset(size.width / 2, size.height * K.isikY), radius = size.height * .66f))
}
