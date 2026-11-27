package com.kasa.merkez

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class GhError(val code: Int, msg: String) : Exception(msg)

/** GitHub REST istemcisi (yalnızca gereken uçlar). */
object GitHub {
    private const val API = "https://api.github.com"

    private fun open(url: String, method: String = "GET", auth: Boolean = true, accept: String = "application/vnd.github+json"): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method; c.connectTimeout = 15000; c.readTimeout = 60000
        c.setRequestProperty("Accept", accept); c.setRequestProperty("User-Agent", "Kasa-Android"); c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        if (auth) Token.get()?.let { c.setRequestProperty("Authorization", "Bearer $it") }
        return c
    }

    private fun HttpURLConnection.body(): String = (if (responseCode < 400) inputStream else errorStream)?.bufferedReader()?.readText() ?: ""

    private fun call(url: String, method: String = "GET", json: JSONObject? = null, auth: Boolean = true): String {
        val c = open(url, method, auth)
        if (json != null) { c.doOutput = true; c.setRequestProperty("Content-Type", "application/json"); c.outputStream.use { it.write(json.toString().toByteArray()) } }
        val code = c.responseCode; val b = c.body()
        if (code >= 400) throw GhError(code, explain(code, b))
        return b
    }

    fun explain(code: Int, body: String) = when (code) {
        401 -> "GitHub anahtarı geçersiz ya da süresi dolmuş"
        403 -> if (body.contains("rate limit", true)) "GitHub istek sınırı doldu, biraz sonra dene" else "Yetki yok (anahtara 'repo' izni verilmeli)"
        404 -> "Bulunamadı"
        422 -> "GitHub isteği reddetti: " + runCatching { JSONObject(body).optString("message") }.getOrDefault("")
        else -> "GitHub hatası (HTTP $code)"
    }

    fun me(): String = JSONObject(call("$API/user")).getString("login")

    /** Özel kasa deposunu yoksa oluşturur. */
    fun ensureRepo(owner: String, repo: String) {
        try { call("$API/repos/$owner/$repo") } catch (e: GhError) {
            if (e.code != 404) throw e
            call("$API/user/repos", "POST", JSONObject().put("name", repo).put("private", true).put("auto_init", true).put("description", "Kasa: uygulamaların özel APK kasası"))
            Thread.sleep(1500)
        }
    }

    private fun relFrom(o: JSONObject, private: Boolean): List<Rel> {
        val a = o.getJSONArray("assets"); val out = ArrayList<Rel>()
        for (i in 0 until a.length()) {
            val x = a.getJSONObject(i); val n = x.getString("name")
            if (!n.endsWith(".apk")) continue
            val ver = if (private) n.removeSuffix(".apk").substringAfterLast("_") else o.getString("tag_name").removePrefix("v")
            out += Rel(ver, if (private) x.getString("url") else x.getString("browser_download_url"),
                x.optLong("size"), o.optString("body"), x.getLong("id"), private, x.optString("updated_at").take(10))
        }
        return out
    }

    /** Herkese açık depodaki son sürüm. null = sürüm yok. */
    fun latestPublic(repo: String): Rel? = try {
        relFrom(JSONObject(call("$API/repos/$OWNER/$repo/releases/latest", auth = Token.has)), false).firstOrNull()
    } catch (e: GhError) { if (e.code == 404) null else throw e }

    // ---------- kasa (özel depo): her uygulama bir sürüm (tag = paket adı), varlıklar <paket>_<sürüm>.apk ----------
    private fun vaultRelease(owner: String, repo: String, pkg: String, create: Boolean, name: String = pkg): JSONObject? = try {
        JSONObject(call("$API/repos/$owner/$repo/releases/tags/$pkg"))
    } catch (e: GhError) {
        if (e.code != 404 || !create) null
        else JSONObject(call("$API/repos/$owner/$repo/releases", "POST", JSONObject().put("tag_name", pkg).put("name", name).put("body", "Kasa yedekleri: $name ($pkg)")))
    }

    fun vaultList(owner: String, repo: String, pkg: String): List<Rel> =
        vaultRelease(owner, repo, pkg, false)?.let { relFrom(it, true) }?.sortedWith { a, b -> if (newer(a.version, b.version)) -1 else if (newer(b.version, a.version)) 1 else 0 } ?: emptyList()

    /** APK'yi kasaya yükler; aynı sürüm varsa üzerine yazar, en yeni [keep] sürümü tutar. */
    fun vaultUpload(owner: String, repo: String, pkg: String, name: String, version: String, f: File, keep: Int = 4, progress: (Float) -> Unit = {}) {
        val rel = vaultRelease(owner, repo, pkg, true, name)!!
        val id = rel.getLong("id")
        val fname = "${pkg}_$version.apk"
        val assets = rel.getJSONArray("assets")
        for (i in 0 until assets.length()) { val a = assets.getJSONObject(i); if (a.getString("name") == fname) call("$API/repos/$owner/$repo/releases/assets/${a.getLong("id")}", "DELETE") }
        val c = open("https://uploads.github.com/repos/$owner/$repo/releases/$id/assets?name=${URLEncoder.encode(fname, "UTF-8")}", "POST")
        c.doOutput = true; c.setFixedLengthStreamingMode(f.length()); c.setRequestProperty("Content-Type", "application/vnd.android.package-archive")
        c.outputStream.use { o -> f.inputStream().use { i -> val buf = ByteArray(64 * 1024); var done = 0L; while (true) { val n = i.read(buf); if (n < 0) break; o.write(buf, 0, n); done += n; progress(done.toFloat() / f.length()) } } }
        if (c.responseCode >= 400) throw GhError(c.responseCode, explain(c.responseCode, c.body()))
        // eskileri temizle
        val all = vaultList(owner, repo, pkg)
        all.drop(keep).forEach { runCatching { call("$API/repos/$owner/$repo/releases/assets/${it.assetId}", "DELETE") } }
    }

    fun vaultDelete(owner: String, repo: String, r: Rel) { call("$API/repos/$owner/$repo/releases/assets/${r.assetId}", "DELETE") }

    /** Herkese açık ya da özel varlığı indirir (yönlendirmelerde anahtar gönderilmez). */
    fun download(r: Rel, dest: File, progress: (Float) -> Unit): File {
        dest.parentFile?.mkdirs()
        if (dest.exists() && r.size > 0 && dest.length() == r.size) { progress(1f); return dest }
        val part = File(dest.path + ".part")
        var url = r.url; var first = true; var hops = 0
        var c: HttpURLConnection
        while (true) {
            c = open(url, auth = first && (r.private || Token.has && url.startsWith(API)), accept = if (r.private) "application/octet-stream" else "*/*")
            c.instanceFollowRedirects = false
            val code = c.responseCode
            if (code in 300..399 && hops++ < 8) { url = c.getHeaderField("Location") ?: break; first = false; c.disconnect(); continue }
            if (code >= 400) throw GhError(code, explain(code, c.body()))
            break
        }
        val total = c.contentLengthLong.takeIf { it > 0 } ?: r.size
        c.inputStream.use { i -> FileOutputStream(part).use { o -> val buf = ByteArray(64 * 1024); var done = 0L; while (true) { val n = i.read(buf); if (n < 0) break; o.write(buf, 0, n); done += n; if (total > 0) progress(done.toFloat() / total) } } }
        if (r.size > 0 && part.length() != r.size) { part.delete(); throw Exception("İndirme yarım kaldı") }
        dest.delete(); part.renameTo(dest)
        return dest
    }
}
