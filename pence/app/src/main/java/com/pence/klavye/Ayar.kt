package com.pence.klavye

import android.content.Context
import android.content.SharedPreferences

class Gorunum(val id: String, val ad: String, val arka: Int, val tus: Int, val koyu: Int, val yazi: Int, val soluk: Int, val vurgu: Int, val vurguYazi: Int, val perde: Int, val zemin: Int)
val GORUNUMLER = listOf(
    Gorunum("kartal", "Kartal", R.drawable.t_kartal, 0x38FFFFFF, 0x5E000000, -1, 0xFFB4B4B9.toInt(), 0xFFF4F4F5.toInt(), 0xFF0B0B0C.toInt(), 0x6B000000, 0xFF0A0A0B.toInt()),
    Gorunum("tribun", "Tribün", R.drawable.t_tribun, 0x40FFFFFF, 0x66000000, -1, 0xFFB9B9BE.toInt(), 0xFFF4F4F5.toInt(), 0xFF0B0B0C.toInt(), 0x73000000, 0xFF0A0A0B.toInt()),
    Gorunum("desen", "Desen", R.drawable.t_desen, 0x24FFFFFF, 0x4D000000, -1, 0xFFAAAAB0.toInt(), 0xFFF4F4F5.toInt(), 0xFF0B0B0C.toInt(), 0x26000000, 0xFF0C0C0D.toInt()),
    Gorunum("forma", "Forma", R.drawable.t_forma, 0xE6FFFFFF.toInt(), 0xD9CFCFD3.toInt(), 0xFF0B0B0C.toInt(), 0xFF5B5B60.toInt(), 0xFF111113.toInt(), -1, 0x00000000, 0xFFD6D6D8.toInt()),
    Gorunum("sade", "Düz koyu", 0, 0xFF3A3B3F.toInt(), 0xFF2A2B2E.toInt(), 0xFFEDEDEF.toInt(), 0xFFB6B6BB.toInt(), 0xFFEDEDEF.toInt(), 0xFF17171A.toInt(), 0, 0xFF1B1B1E.toInt()),
)
class Ayarlar(c: Context) {
    val p: SharedPreferences = c.getSharedPreferences("ayar", Context.MODE_PRIVATE)
    private fun b(k: String, v: Boolean) = p.getBoolean(k, v)
    var gorunum: String get() = p.getString("gorunum", "kartal")!!; set(v) = p.edit().putString("gorunum", v).apply()
    val g get() = GORUNUMLER.firstOrNull { it.id == gorunum } ?: GORUNUMLER[0]
    /** Yatayda ayrı ölçü tutulur. */
    var yatay = false; private val ek get() = if (yatay) "_y" else ""
    var boy: Int get() = p.getInt("boy$ek", if (yatay) 78 else 100); set(v) = p.edit().putInt("boy$ek", v.coerceIn(60, 160)).apply()
    /** Kenar boşlukları: ekran genişliğinin binde kaçı; alt boşluk dp. */
    var solB: Int get() = p.getInt("sol$ek", 0); set(v) = p.edit().putInt("sol$ek", v.coerceIn(0, 350)).apply()
    var sagB: Int get() = p.getInt("sag$ek", 0); set(v) = p.edit().putInt("sag$ek", v.coerceIn(0, 350)).apply()
    var altB: Int get() = p.getInt("alt$ek", 0); set(v) = p.edit().putInt("alt$ek", v.coerceIn(0, 120)).apply()
    fun boyutSifirla() { p.edit().remove("boy$ek").remove("sol$ek").remove("sag$ek").remove("alt$ek").apply() }
    val isaret get() = b("isaret", false); val kaydir get() = b("kaydir", true)
    var igneli: List<String> get() = p.getString("igneli", null)?.let { runCatching { val a = org.json.JSONArray(it); List(a.length()) { i -> a.getString(i) } }.getOrNull() } ?: emptyList(); set(v) = p.edit().putString("igneli", org.json.JSONArray(v.take(30)).toString()).apply()
    val rakam get() = b("rakam", false); val titre get() = b("titre", true); val ses get() = b("ses", false); val duzelt get() = b("duzelt", true); val oneri get() = b("oneri", true); val tahmin get() = b("tahmin", true); val ogren get() = b("ogren", true); val balon get() = b("balon", true); val cift get() = b("cift", true)
    fun yaz(k: String, v: Boolean) = p.edit().putBoolean(k, v).apply()
    var son: List<String> get() = p.getString("son", "")!!.split(' ').filter { it.isNotEmpty() }; set(v) = p.edit().putString("son", v.take(40).joinToString(" ")).apply()
}
