package com.vakit.app

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import java.time.LocalDate
import java.time.ZoneId

/** Eşik kilit ekranına üç günün vakitlerini verir. Yalnız aynı imzalı uygulamalar çağırabilir. */
class EsikKapi : ContentProvider() {
    override fun onCreate() = true
    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val c = context ?: return null
        if (!kasa.sdk.KasaSdk.trusted(c, callingPackage)) throw SecurityException("Ekosistem dışı uygulama")
        if (method != "vakit") return null
        val ad = ArrayList<String>(); val at = ArrayList<Long>()
        for (g in 0L..2L) { val d = LocalDate.now().plusDays(g); Vakitler.gun(d).forEachIndexed { i, dk -> ad += VAKITLER[i]; at += d.atStartOfDay().plusMinutes(dk.toLong()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() } }
        return Bundle().apply { putStringArrayList("ad", ad); putLongArray("at", at.toLongArray()) }
    }
    /** Kilit ekranı teması için: bugünün altı vakti ve yarının imsağı, gece yarısından dakika olarak. Kişisel bilgi vermez. */
    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = if (uri.lastPathSegment == "kilit") kilit(LocalDate.now()) else null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0

    companion object {
        val KILIT: Uri = Uri.parse("content://com.vakit.app.eco/kilit")
        fun kilit(d: LocalDate): Cursor = MatrixCursor(Array(7) { "v$it" }).apply { addRow(Vakitler.gun(d).take(6) + (Vakitler.gun(d.plusDays(1))[0] + 1440)) }
    }
}
