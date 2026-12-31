package com.vakit.app

import android.graphics.*

/** Widget resimleri: gökyüzü ve boncuklar. */
object WidgetCiz {
    private fun yol(d: String) = androidx.core.graphics.PathParser.createPathFromPathData(d)!!
    fun gok(sirada: Int): Bitmap { val b = Bitmap.createBitmap(720, 520, Bitmap.Config.ARGB_8888); val c = Canvas(b); c.scale(2f, 2f); val p = Paint(Paint.ANTI_ALIAS_FLAG); val gunduz = sirada in 2..4
        p.shader = LinearGradient(0f, 0f, 0f, 260f, if (gunduz) intArrayOf(0xFF0E3557.toInt(), 0xFF22658A.toInt(), 0xFF5C9FAF.toInt()) else intArrayOf(0xFF0A1B36.toInt(), 0xFF1C4461.toInt(), 0xFF4F8791.toInt()), null, Shader.TileMode.CLAMP); c.drawRect(0f, 0f, 360f, 260f, p)
        p.shader = RadialGradient(316f, 44f, 56f, 0x57DDEBF7, 0x00DDEBF7, Shader.TileMode.CLAMP); c.drawCircle(316f, 44f, 56f, p); p.shader = null; p.color = 0xFFEAF3FA.toInt()
        if (gunduz) c.drawCircle(316f, 44f, 16f, p) else { c.save(); c.translate(135f, -45f); c.scale(.6f, .6f); c.drawPath(yol(AY), p); c.restore() }
        p.color = 0xFF081521.toInt(); c.drawPath(yol("M0 156C80 134 150 154 220 150C280 146 320 134 360 140V260H0Z"), p); c.save(); c.translate(110f, 74f); c.scale(.68f, .68f); c.drawPath(yol(CAMI), p); c.restore(); return b }
    fun boncuk(dolu: Int): Bitmap { val b = Bitmap.createBitmap(340, 340, Bitmap.Config.ARGB_8888); val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG); for (i in 0 until 33) { val a = Math.toRadians(i * 360 / 33.0 - 90); val x = 170 + 150 * Math.cos(a).toFloat(); val y = 170 + 150 * Math.sin(a).toFloat(); p.shader = RadialGradient(x - 3.5f, y - 4, 17f, if (i < dolu) intArrayOf(0xFFD9FFF8.toInt(), 0xFF58C6B6.toInt(), 0xFF1B6A62.toInt()) else intArrayOf(0xFF6D90AA.toInt(), 0xFF35586F.toInt(), 0xFF1C3A54.toInt()), null, Shader.TileMode.CLAMP); c.drawCircle(x, y, 12.5f, p) }; return b }
}
