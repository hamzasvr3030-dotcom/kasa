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

    /** GET yanıtları ETag ile önbelleklenir: "değişmedi" (304) yanıtı GitHub istek sınırından düşmez. */
    private fun cacheFile(url: String, auth: Boolean): File? = runCatching {
        File(Store.ctx.cacheDir, "gh").apply { mkdirs() }.let { File(it, "${url.hashCode()}_${if (auth) 1 else 0}.json") }
    }.getOrNull()

    private fun call(url: String, method: String = "GET", json: JSONObject? = null, auth: Boolean = true): String {
        val c = open(url, method, auth)
        val cf = if (method == "GET") cacheFile(url, auth) else null
        val cached = cf?.takeIf { it.exists() }?.let { f -> runCatching { JSONObject(f.readText()) }.getOrNull() }
        cached?.optString("etag")?.takeIf { it.isNotBlank() }?.let { c.setRequestProperty("If-None-Match", it) }
        if (json != null) { c.doOutput = true; c.setRequestProperty("Content-Type", "application/json"); c.outputStream.use { it.write(json.toString().toByteArray()) } }
        val code = c.responseCode
        if (code == 304 && cached != null) return cached.getString("body")
        val b = c.body()
        if (code >= 400) {
            val limited = code == 429 || (code == 403 && (b.contains("rate limit", true) || c.getHeaderField("X-RateLimit-Remaining") == "0"))
            if (limited && cached != null) return cached.getString("body")   // sınır doluyken son bilinen yanıtla devam
            if (limited) {
                val reset = c.getHeaderField("X-RateLimit-Reset")?.toLongOrNull()
                val at = reset?.let { java.text.SimpleDateFormat("HH:mm", java.util.Locale("tr")).format(java.util.Date(it * 1000)) }
                throw GhError(403, "GitHub istek sınırı doldu" + (at?.let { ", $it'de açılır" } ?: ", biraz sonra dene") +
                    if (!Token.has) ". Ayarlar'dan GitHub anahtarı bağlarsan sınır saatte 5000 olur." else "")
            }
            throw GhError(code, explain(code, b))
        }
        val etag = c.getHeaderField("ETag")
        if (cf != null && etag != null) runCatching { cf.writeText(JSONObject().put("etag", etag).put("body", b).toString()) }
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
            call("$API/user/repos", "POST", JSONObject().put("name", repo).put("private", true).put("auto_init", true).put("description", "Kasa: uygulamaların özel kasası"))
            Thread.sleep(1500)
        }
    }

    private fun relFrom(o: JSONObject, private: Boolean, ext: String = ".apk"): List<Rel> {
        val a = o.getJSONArray("assets"); val out = ArrayList<Rel>()
        for (i in 0 until a.length()) {
            val x = a.getJSONObject(i); val n = x.getString("name")
            if (!n.endsWith(ext)) continue
            val ver = if (private) n.removeSuffix(ext).substringAfterLast("_") else o.getString("tag_name").removePrefix("v")
            out += Rel(ver, if (private) x.getString("url") else x.getString("browser_download_url"),
                x.optLong("size"), o.optString("body"), x.getLong("id"), private, (if (private) x.optString("updated_at") else o.optString("published_at")).take(10),
                pre = o.optBoolean("prerelease"), tag = o.optString("tag_name"), digest = x.optString("digest").removePrefix("sha256:"))
        }
        return out
    }

    // ---------- API'siz yol: GitHub web sayfaları istek sınırına tabi değil ----------
    // Mobil veride aynı IP'yi binlerce kişi paylaştığı için kimliksiz API sınırı (saatte 60)
    // çoğu zaman başkaları yüzünden dolu oluyor. Anahtar yoksa sürümler web akışından okunur.
    private fun web(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 30000; c.setRequestProperty("User-Agent", "Kasa-Android")
        val code = c.responseCode
        if (code == 404) throw GhError(404, "Bulunamadı")
        if (code >= 400) throw GhError(code, "GitHub sayfası açılamadı (HTTP $code)")
        return c.inputStream.bufferedReader().readText()
    }

    private fun unXml(s: String) = s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&")

    private fun htmlToNotes(h: String): String = unXml(h)
        .replace(Regex("<h[1-6][^>]*>", RegexOption.IGNORE_CASE), "\n## ").replace(Regex("<li[^>]*>", RegexOption.IGNORE_CASE), "\n- ")
        .replace(Regex("<br\\s*/?>|</p>|</h[1-6]>", RegexOption.IGNORE_CASE), "\n").replace(Regex("<[^>]+>"), "")
        .let { unXml(it) }.lines().map { it.trimEnd() }.joinToString("\n").replace(Regex("\n{3,}"), "\n\n").trim()

    private fun sizeOf(txt: String): Long {
        val m = Regex("([0-9]+(?:[.,][0-9]+)?)\\s*(KB|MB|GB)").find(txt) ?: return 0
        val v = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return 0
        return (v * when (m.groupValues[2]) { "KB" -> 1024.0; "MB" -> 1024.0 * 1024; else -> 1024.0 * 1024 * 1024 }).toLong()
    }

    private fun releasesWeb(repo: String, max: Int = 3): List<Rel> {
        val atom = web("https://github.com/$OWNER/$repo/releases.atom")
        val out = ArrayList<Rel>()
        for (m in Regex("<entry>(.*?)</entry>", RegexOption.DOT_MATCHES_ALL).findAll(atom)) {
            if (out.size >= max) break
            val e = m.groupValues[1]
            val tag = Regex("/releases/tag/([^\"<]+)").find(e)?.groupValues?.get(1)?.let { java.net.URLDecoder.decode(it, "UTF-8") } ?: continue
            val date = Regex("<updated>([^<]+)</updated>").find(e)?.groupValues?.get(1)?.take(10) ?: ""
            val notes = Regex("<content type=\"html\">(.*?)</content>", RegexOption.DOT_MATCHES_ALL).find(e)?.groupValues?.get(1)?.let { htmlToNotes(it) } ?: ""
            val assets = runCatching { web("https://github.com/$OWNER/$repo/releases/expanded_assets/${URLEncoder.encode(tag, "UTF-8")}") }.getOrNull() ?: continue
            val am = Regex("href=\"(/$OWNER/$repo/releases/download/[^\"]+?\\.apk)\"").find(assets) ?: continue
            val after = assets.substring(am.range.last, (am.range.last + 1500).coerceAtMost(assets.length))
            out += Rel(tag.removePrefix("v"), "https://github.com" + am.groupValues[1], sizeOf(after), notes, 0, false, date,
                tag = tag, digest = Regex("SHA-256:\\s*([0-9a-fA-F]{64})").find(notes)?.groupValues?.get(1)?.lowercase() ?: "")
        }
        return out.sortedWith { a, b -> cmpVer(b.version, a.version) }
    }

    /** Herkese açık depodaki son kararlı sürüm. null = sürüm yok. */
    fun latestPublic(repo: String): Rel? = if (!Token.has) try { releasesWeb(repo, 1).firstOrNull() } catch (e: GhError) { if (e.code == 404) null else throw e } else try {
        relFrom(JSONObject(call("$API/repos/$OWNER/$repo/releases/latest", auth = Token.has)), false).firstOrNull()
    } catch (e: GhError) { if (e.code == 404) null else throw e }

    /** Herkese açık depodaki bütün sürümler (beta/deneysel "pre-release" dahil), yeniden eskiye. */
    fun releases(repo: String): List<Rel> = if (!Token.has) try { releasesWeb(repo) } catch (e: GhError) { if (e.code == 404) emptyList() else throw e } else try {
        val arr = JSONArray(call("$API/repos/$OWNER/$repo/releases?per_page=40", auth = Token.has))
        (0 until arr.length()).map { arr.getJSONObject(it) }.filter { !it.optBoolean("draft") }.flatMap { relFrom(it, false).take(1) }
            .sortedWith { a, b -> cmpVer(b.version, a.version) }
    } catch (e: GhError) { if (e.code == 404) emptyList() else throw e }

    // ---------- kasa (özel depo): her uygulama bir sürüm (tag = paket adı), varlıklar <paket>_<sürüm>.apk ----------
    private fun vaultRelease(owner: String, repo: String, tag: String, create: Boolean, name: String = tag, body: String = "Kasa yedekleri: $name ($tag)"): JSONObject? = try {
        JSONObject(call("$API/repos/$owner/$repo/releases/tags/$tag"))
    } catch (e: GhError) {
        if (e.code != 404 || !create) null
        else JSONObject(call("$API/repos/$owner/$repo/releases", "POST", JSONObject().put("tag_name", tag).put("name", name).put("body", body)))
    }

    fun vaultList(owner: String, repo: String, pkg: String): List<Rel> =
        vaultRelease(owner, repo, pkg, false)?.let { relFrom(it, true) }?.sortedWith { a, b -> cmpVer(b.version, a.version) } ?: emptyList()

    private fun upload(owner: String, repo: String, releaseId: Long, fname: String, f: File, type: String, progress: (Float) -> Unit): JSONObject {
        val c = open("https://uploads.github.com/repos/$owner/$repo/releases/$releaseId/assets?name=${URLEncoder.encode(fname, "UTF-8")}", "POST")
        c.doOutput = true; c.setFixedLengthStreamingMode(f.length()); c.setRequestProperty("Content-Type", type)
        c.outputStream.use { o -> f.inputStream().use { i -> val buf = ByteArray(64 * 1024); var done = 0L; while (true) { val n = i.read(buf); if (n < 0) break; o.write(buf, 0, n); done += n; progress(done.toFloat() / f.length()) } } }
        if (c.responseCode >= 400) throw GhError(c.responseCode, explain(c.responseCode, c.body()))
        return JSONObject(c.body())
    }

    /** APK'yi kasaya yükler; aynı sürüm varsa üzerine yazar, en yeni [keep] sürümü tutar. */
    fun vaultUpload(owner: String, repo: String, pkg: String, name: String, version: String, f: File, keep: Int = 4, progress: (Float) -> Unit = {}) {
        val rel = vaultRelease(owner, repo, pkg, true, name)!!
        val fname = "${pkg}_$version.apk"
        val assets = rel.getJSONArray("assets")
        for (i in 0 until assets.length()) { val a = assets.getJSONObject(i); if (a.getString("name") == fname) call("$API/repos/$owner/$repo/releases/assets/${a.getLong("id")}", "DELETE") }
        upload(owner, repo, rel.getLong("id"), fname, f, "application/vnd.android.package-archive", progress)
        vaultList(owner, repo, pkg).drop(keep).forEach { runCatching { call("$API/repos/$owner/$repo/releases/assets/${it.assetId}", "DELETE") } }
    }

    fun deleteAsset(owner: String, repo: String, id: Long) { call("$API/repos/$owner/$repo/releases/assets/$id", "DELETE") }

    /** Özel depodaki bütün varlıkların toplam boyutu ve sürüm sayısı. */
    fun vaultUsage(owner: String, repo: String): Pair<Long, Int> {
        val arr = JSONArray(call("$API/repos/$owner/$repo/releases?per_page=100"))
        var bytes = 0L; var n = 0
        for (i in 0 until arr.length()) { val a = arr.getJSONObject(i).getJSONArray("assets"); for (j in 0 until a.length()) { bytes += a.getJSONObject(j).optLong("size"); n++ } }
        return bytes to n
    }

    // ---------- şifreli veri yedekleri: tag = "veri-<paket>", varlıklar <paket>_<yyyyMMdd-HHmm>.kbak ----------
    fun dataList(owner: String, repo: String, pkg: String): List<DataBackup> {
        val r = vaultRelease(owner, repo, "veri-$pkg", false) ?: return emptyList()
        val a = r.getJSONArray("assets")
        return (0 until a.length()).map { a.getJSONObject(it) }.filter { it.getString("name").endsWith(".kbak") }.map {
            DataBackup(pkg, it.getString("name"), runCatching { java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).parse(it.getString("name").removeSuffix(".kbak").substringAfterLast("_"))!!.time }.getOrDefault(0),
                it.optLong("size"), it.getLong("id"), it.getString("url"))
        }.sortedByDescending { it.at }
    }

    fun dataUpload(owner: String, repo: String, pkg: String, name: String, f: File, keep: Int, progress: (Float) -> Unit = {}) {
        val rel = vaultRelease(owner, repo, "veri-$pkg", true, "$name verisi", "Kasa: $name uygulamasının şifreli veri yedekleri (AES-256-GCM)")!!
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date())
        upload(owner, repo, rel.getLong("id"), "${pkg}_$stamp.kbak", f, "application/octet-stream", progress)
        dataList(owner, repo, pkg).drop(keep).forEach { runCatching { deleteAsset(owner, repo, it.assetId) } }
    }

    /** Veri kasası yapılandırması (tuz + doğrulayıcı) özel depoda "kasa-config" sürümünde tutulur. */
    fun putConfig(owner: String, repo: String, json: String, tmp: File) {
        val rel = vaultRelease(owner, repo, "kasa-config", true, "Kasa yapılandırması", "Veri kasası parametreleri (gizli bilgi içermez)")!!
        val a = rel.getJSONArray("assets")
        for (i in 0 until a.length()) if (a.getJSONObject(i).getString("name") == "config.json") deleteAsset(owner, repo, a.getJSONObject(i).getLong("id"))
        tmp.writeText(json); upload(owner, repo, rel.getLong("id"), "config.json", tmp, "application/json") {}
    }
    fun getConfig(owner: String, repo: String, tmp: File): String? {
        val rel = vaultRelease(owner, repo, "kasa-config", false) ?: return null
        val a = rel.getJSONArray("assets")
        for (i in 0 until a.length()) { val x = a.getJSONObject(i); if (x.getString("name") == "config.json") { download(Rel("config", x.getString("url"), x.optLong("size"), private = true), tmp) {}; return tmp.readText() } }
        return null
    }

    // ---------- çökme raporu → issue ----------
    fun createIssue(owner: String, repo: String, title: String, body: String): Pair<Int, String> {
        val o = JSONObject(call("$API/repos/$owner/$repo/issues", "POST", JSONObject().put("title", title).put("body", body)))
        return o.getInt("number") to o.getString("html_url")
    }
    fun comment(owner: String, repo: String, issue: Int, body: String) { call("$API/repos/$owner/$repo/issues/$issue/comments", "POST", JSONObject().put("body", body)) }

    // ---------- GitHub Actions ----------
    fun lastRun(repo: String): CiRun? = try {
        val runs = JSONObject(call("$API/repos/$OWNER/$repo/actions/runs?per_page=1", auth = Token.has)).getJSONArray("workflow_runs")
        if (runs.length() == 0) null else runs.getJSONObject(0).let { r ->
            val f = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
            val secs = runCatching { (f.parse(r.getString("updated_at"))!!.time - f.parse(r.getString("run_started_at"))!!.time) / 1000 }.getOrDefault(0)
            CiRun(repo, r.optString("status"), r.optString("conclusion"), secs, r.optString("html_url"), r.optString("updated_at").take(16).replace('T', ' '))
        }
    } catch (e: GhError) { if (e.code == 404) null else throw e }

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
