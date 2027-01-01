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
const val KAPI = "com.pence.klavye.cikartma"
const val PAKET = "kartal1903"

/** WhatsApp'ın çıkartma paketi kapısı. Yalnız WhatsApp'ın okuma izniyle açılır. */
class CikartmaKapi : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? { val y = uri.pathSegments
        return when (y.firstOrNull()) {
            "metadata" -> MatrixCursor(arrayOf("sticker_pack_identifier", "sticker_pack_name", "sticker_pack_publisher", "sticker_pack_icon", "android_play_store_link", "ios_app_download_link", "sticker_pack_publisher_email", "sticker_pack_publisher_website", "sticker_pack_privacy_policy_website", "sticker_pack_license_agreement_website", "image_data_version", "whatsapp_will_not_cache_stickers", "animated_sticker_pack")).apply { if (y.size == 1 || y[1] == PAKET) addRow(arrayOf<Any?>(PAKET, "Kartal 1903", "Pençe", "tepsi.png", "", "", "", "", "", "", "1", 0, 0)) }
            "stickers" -> MatrixCursor(arrayOf("sticker_file_name", "sticker_emoji", "sticker_accessibility_text")).apply { if (y.getOrNull(1) == PAKET) CIKARTMALAR.forEach { (ad, e) -> addRow(arrayOf("$ad.webp", e, ad.drop(3))) } }
            else -> null } }
    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? { val y = uri.pathSegments; if (y.size != 3 || y[0] != "stickers_asset" || y[1] != PAKET) return null; val ad = y[2]; if (ad != "tepsi.png" && CIKARTMALAR.none { "${it.first}.webp" == ad }) return null; return context!!.assets.openFd("cikartma/$ad") }
    override fun getType(uri: Uri): String? { val y = uri.pathSegments; return when (y.firstOrNull()) { "metadata" -> if (y.size == 1) "vnd.android.cursor.dir/vnd.$KAPI.metadata" else "vnd.android.cursor.item/vnd.$KAPI.metadata"; "stickers" -> "vnd.android.cursor.dir/vnd.$KAPI.stickers"; "stickers_asset" -> if (y.last().endsWith("png")) "image/png" else "image/webp"; else -> null } }
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
}
fun whatsappNiyeti() = Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK").putExtra("sticker_pack_id", PAKET).putExtra("sticker_pack_authority", KAPI).putExtra("sticker_pack_name", "Kartal 1903")
/** Çıkartmayı klavyeden göndermek için paylaşılabilir adres. [tur]: image/png ise saydam PNG'ye çevrilir. */
fun cikartmaUri(c: Context, ad: String, png: Boolean): Uri {
    val d = File(c.cacheDir, "cikartma").apply { mkdirs() }; val f = File(d, ad + if (png) ".png" else ".webp")
    if (!f.exists()) { val g = File(d, f.name + ".yeni"); c.assets.open("cikartma/$ad.webp").use { i -> g.outputStream().use { o -> if (png) android.graphics.BitmapFactory.decodeStream(i).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o) else i.copyTo(o) } }; g.renameTo(f) }
    return FileProvider.getUriForFile(c, "com.pence.klavye.dosya", f)
}
