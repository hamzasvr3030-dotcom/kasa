package com.pence.klavye

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

val CIKARTMALAR = listOf("01_kartal" to "🦅", "02_arma" to "🖤", "03_gunaydin" to "☀️", "04_iyigeceler" to "🌙", "05_gol" to "⚽", "06_tamam" to "👍", "07_geliyorum" to "🏃", "08_ders" to "📚", "09_eyvallah" to "🤝", "10_cuma" to "🤲", "11_caylar" to "☕", "12_yokartik" to "😳", "13_acim" to "🍽️", "14_kazandik" to "🏆", "15_sakin" to "😌", "16_uyudum" to "😴")
/** Kendi çizdiğimiz siyah beyaz emojiler. */
val OZEL1 = listOf("e_mutlu" to "😊", "e_kahkaha" to "😂", "e_goz_kirp" to "😉", "e_asik" to "😍", "e_havali" to "😎", "e_dusunen" to "🤔", "e_saskin" to "😮", "e_kizgin" to "😠", "e_uzgun" to "😟", "e_aglayan" to "😭", "e_uykulu" to "😴", "e_gol" to "⚽", "e_sampiyon" to "👑", "e_muhendis" to "👷", "e_ders" to "🤓", "e_cay" to "☕", "e_taraftar" to "😀", "e_forma" to "👕", "e_cubuklu_kalp" to "🖤", "e_bayrak" to "🏁", "e_atki" to "🧣", "e_arma_rozet" to "🛡️", "e_bin9yuz3" to "🏴", "e_mesale" to "🔥", "e_davul" to "🥁", "e_megafon" to "📣", "e_uc_yildiz" to "⭐", "e_pence" to "🐾", "e_kupa" to "🏆", "e_top" to "⚽")
val OZEL2 = listOf("e_mesaleli" to "🔥", "e_bayrakli" to "🏁", "e_davulcu" to "🥁", "e_megafonlu" to "📣", "e_kalpli" to "🖤", "e_kupali" to "🏆", "e_opucuk" to "😘", "e_utangac" to "😊", "e_parti" to "🥳", "e_dua" to "🤲", "e_alkis" to "👏", "e_selam" to "👋", "e_tamam" to "👍", "e_hayir" to "🚫", "e_usudum" to "🥶", "e_terledim" to "😅", "e_oyun" to "🎮", "e_muzik" to "🎧", "e_gol_balon" to "💬", "e_hadi" to "💬", "e_skor" to "📋", "e_saat1903" to "⏰", "e_kirmizi_kart" to "🟥", "e_duduk" to "📣", "e_siyah_beyaz_kalp" to "🤍", "e_balon" to "🎈", "e_stadyum" to "🏟️", "e_kanat" to "🦅", "e_pasta" to "🎂", "e_taraftarlar" to "👥")
class CikartmaPaketi(val id: String, val ad: String, val simge: String, val l: List<Pair<String, String>>)
const val KAPI = "com.pence.klavye.cikartma"
const val PAKET = "kartal1903"
val PAKETLER = listOf(CikartmaPaketi(PAKET, "Kartal 1903", "tepsi.png", CIKARTMALAR), CikartmaPaketi("kartalcik1", "Kartalcık 1", "tepsi2.png", OZEL1), CikartmaPaketi("kartalcik2", "Kartalcık 2", "tepsi3.png", OZEL2))
fun adi(s: String) = s.substringAfter('_').replace('_', ' ')

/** WhatsApp'ın çıkartma paketi kapısı. Yalnız WhatsApp'ın okuma izniyle açılır. */
class CikartmaKapi : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? { val y = uri.pathSegments
        return when (y.firstOrNull()) {
            "metadata" -> MatrixCursor(arrayOf("sticker_pack_identifier", "sticker_pack_name", "sticker_pack_publisher", "sticker_pack_icon", "android_play_store_link", "ios_app_download_link", "sticker_pack_publisher_email", "sticker_pack_publisher_website", "sticker_pack_privacy_policy_website", "sticker_pack_license_agreement_website", "image_data_version", "whatsapp_will_not_cache_stickers", "animated_sticker_pack")).apply { PAKETLER.filter { y.size == 1 || y[1] == it.id }.forEach { k -> addRow(arrayOf<Any?>(k.id, k.ad, "Pençe", k.simge, "", "", "", "", "", "", "1", 0, 0)) } }
            "stickers" -> MatrixCursor(arrayOf("sticker_file_name", "sticker_emoji", "sticker_accessibility_text")).apply { PAKETLER.firstOrNull { it.id == y.getOrNull(1) }?.l?.forEach { (ad, e) -> addRow(arrayOf("$ad.webp", e, adi(ad))) } }
            else -> null } }
    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? { val y = uri.pathSegments; if (y.size != 3 || y[0] != "stickers_asset") return null; val k = PAKETLER.firstOrNull { it.id == y[1] } ?: return null; val ad = y[2]; if (ad != k.simge && k.l.none { "${it.first}.webp" == ad }) return null; return context!!.assets.openFd("cikartma/$ad") }
    override fun getType(uri: Uri): String? { val y = uri.pathSegments; return when (y.firstOrNull()) { "metadata" -> if (y.size == 1) "vnd.android.cursor.dir/vnd.$KAPI.metadata" else "vnd.android.cursor.item/vnd.$KAPI.metadata"; "stickers" -> "vnd.android.cursor.dir/vnd.$KAPI.stickers"; "stickers_asset" -> if (y.last().endsWith("png")) "image/png" else "image/webp"; else -> null } }
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
}
fun whatsappNiyeti(k: CikartmaPaketi) = Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK").putExtra("sticker_pack_id", k.id).putExtra("sticker_pack_authority", KAPI).putExtra("sticker_pack_name", k.ad)
/** Kullanıcının fotoğraftan yaptığı emojiler: files/ozel/o_zaman.webp */
fun ozelKlasor(c: Context) = File(c.filesDir, "ozel").apply { mkdirs() }
fun benimkiler(c: Context) = ozelKlasor(c).listFiles { f -> f.name.endsWith(".webp") }.orEmpty().sortedByDescending { it.name }.map { it.nameWithoutExtension }
fun cikartmaAc(c: Context, ad: String): java.io.InputStream = if (ad.startsWith("o_")) File(ozelKlasor(c), "$ad.webp").inputStream() else c.assets.open("cikartma/$ad.webp")
/** Çıkartmayı klavyeden göndermek için paylaşılabilir adres. [tur]: image/png ise saydam PNG'ye çevrilir. */
fun cikartmaUri(c: Context, ad: String, png: Boolean, minik: Boolean = false): Uri {
    val d = File(c.cacheDir, "cikartma").apply { mkdirs() }; val f = File(d, ad + (if (minik) "_minik" else "") + if (png) ".png" else ".webp")
    if (!f.exists()) { val g = File(d, f.name + ".yeni"); cikartmaAc(c, ad).use { i -> g.outputStream().use { o -> if (minik) { val b = android.graphics.BitmapFactory.decodeStream(i); val y = android.graphics.Bitmap.createBitmap(512, 512, android.graphics.Bitmap.Config.ARGB_8888); android.graphics.Canvas(y).drawBitmap(b, null, android.graphics.RectF(156f, 156f, 356f, 356f), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG or android.graphics.Paint.ANTI_ALIAS_FLAG)); @Suppress("DEPRECATION") y.compress(if (png) android.graphics.Bitmap.CompressFormat.PNG else android.graphics.Bitmap.CompressFormat.WEBP, 92, o) }
        else if (png) android.graphics.BitmapFactory.decodeStream(i).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o) else i.copyTo(o) } }; g.renameTo(f) }
    return FileProvider.getUriForFile(c, "com.pence.klavye.dosya", f)
}
