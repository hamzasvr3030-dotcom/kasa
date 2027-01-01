package com.vakit.app

import android.graphics.*

/** Widget resimleri: gökyüzü ve boncuklar. */
object WidgetCiz {
    private fun yol(d: String) = androidx.core.graphics.PathParser.createPathFromPathData(d)!!
    fun gok(sirada: Int): Bitmap { val b = Bitmap.createBitmap(720, 520, Bitmap.Config.ARGB_8888); val c = Canvas(b); c.scale(2f, 2f); val p = Paint(Paint.ANTI_ALIAS_FLAG); val gunduz = sirada in 2..4
        p.shader = LinearGradient(0f, 0f, 0f, 260f, if (gunduz) intArrayOf(0xFF2A2A2D.toInt(), 0xFF4C4C50.toInt(), 0xFF8C8C90.toInt()) else intArrayOf(0xFF0C0C0D.toInt(), 0xFF262628.toInt(), 0xFF55555A.toInt()), null, Shader.TileMode.CLAMP); c.drawRect(0f, 0f, 360f, 260f, p)
        p.shader = RadialGradient(316f, 44f, 56f, 0x57F0F0F1, 0x00F0F0F1, Shader.TileMode.CLAMP); c.drawCircle(316f, 44f, 56f, p); p.shader = null; p.color = 0xFFF4F4F5.toInt()
        if (gunduz) c.drawCircle(316f, 44f, 16f, p) else { c.save(); c.translate(135f, -45f); c.scale(.6f, .6f); c.drawPath(yol(AY), p); c.restore() }
        p.color = 0xFF070708.toInt(); c.drawPath(yol("M0 156C80 134 150 154 220 150C280 146 320 134 360 140V260H0Z"), p); c.save(); c.translate(110f, 74f); c.scale(.68f, .68f); c.drawPath(yol(CAMI), p); c.restore(); return b }
    fun boncuk(dolu: Int): Bitmap { val b = Bitmap.createBitmap(340, 340, Bitmap.Config.ARGB_8888); val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG); for (i in 0 until 33) { val a = Math.toRadians(i * 360 / 33.0 - 90); val x = 170 + 150 * Math.cos(a).toFloat(); val y = 170 + 150 * Math.sin(a).toFloat(); p.shader = RadialGradient(x - 3.5f, y - 4, 17f, if (i < dolu) intArrayOf(0xFFFFFFFF.toInt(), 0xFFD0D0D3.toInt(), 0xFF77777B.toInt()) else intArrayOf(0xFF6A6A6F.toInt(), 0xFF3A3A3D.toInt(), 0xFF1C1C1E.toInt()), null, Shader.TileMode.CLAMP); c.drawCircle(x, y, 12.5f, p) }; return b }
}
