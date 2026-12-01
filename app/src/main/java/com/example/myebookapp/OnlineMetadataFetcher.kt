package com.example.myebookapp

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class OnlineBookCandidate(
    val source: String,
    val title: String,
    val author: String,
    val publishingDate: String,
    val publisher: String,
    val language: String,
    val coverUrl: String?,
    /** Only Open Library publishes a series field; the other sources leave it null. */
    val series: String? = null
)

object OnlineMetadataFetcher {
    private const val MAX_TEXT_BYTES = 2 * 1024 * 1024
    private const val MAX_COVER_BYTES = 8 * 1024 * 1024
    private const val MAX_REDIRECTS = 4

    fun search(rawTitle: String, rawAuthor: String): List<OnlineBookCandidate> {
        val cleanTitle = cleanTitleForSearch(rawTitle)
        val shortTitle = cleanTitle.substringBefore(":").substringBefore(" - ").trim()
        val cleanAuthor = cleanAuthorForSearch(rawAuthor)

        if (cleanTitle.isBlank() && cleanAuthor.isBlank()) return emptyList()

        val fullTerm = listOf(cleanTitle, cleanAuthor).filter { it.isNotBlank() }.joinToString(" ")
        val shortTerm = listOf(shortTitle, cleanAuthor).filter { it.isNotBlank() }.joinToString(" ")

        val appleResults = mutableListOf<OnlineBookCandidate>()
        val otherResults = mutableListOf<OnlineBookCandidate>()

        runCatching {
            val itBooks = searchAppleBooks(fullTerm, country = "IT")
            if (itBooks.isNotEmpty()) appleResults.addAll(itBooks)
            else if (shortTerm != fullTerm && shortTerm.isNotBlank()) appleResults.addAll(searchAppleBooks(shortTerm, country = "IT"))
        }

        runCatching {
            val gb = searchGoogleBooks(fullTerm)
            if (gb.isNotEmpty()) otherResults.addAll(gb)
            else if (shortTerm != fullTerm && shortTerm.isNotBlank()) otherResults.addAll(searchGoogleBooks(shortTerm))
        }

        runCatching {
            otherResults.addAll(searchOpacSbn(if (shortTerm.isNotBlank()) shortTerm else fullTerm))
        }

        if (appleResults.size + otherResults.size < 3) {
            runCatching { appleResults.addAll(searchAppleBooks(shortTerm.ifBlank { fullTerm }, country = "US")) }
        }

        // Always consulted: it is the only source that publishes a series field,
        // and it is cheap next to the catalogues above.
        runCatching { otherResults.addAll(searchOpenLibrary(shortTerm.ifBlank { fullTerm })) }

        return (appleResults + otherResults).take(12)
    }

    fun downloadCoverBitmap(urlString: String, maxDimension: Int = 1600): Bitmap? {
        if (maxDimension <= 0) return null
        return runCatching {
            val bytes = fetchBytes(urlString, timeoutMs = 12_000, maxBytes = MAX_COVER_BYTES) ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDimension || bounds.outHeight / sampleSize > maxDimension) {
                sampleSize *= 2
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sampleSize })
        }.getOrNull()
    }

    private fun searchAppleBooks(term: String, country: String): List<OnlineBookCandidate> {
        val encoded = URLEncoder.encode(term, "UTF-8")
        val body = fetchText("https://itunes.apple.com/search?term=$encoded&media=ebook&country=$country&limit=6") ?: return emptyList()
        val items = JSONObject(body).optJSONArray("results") ?: return emptyList()
        val list = mutableListOf<OnlineBookCandidate>()
        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            val t = obj.optString("trackName", "").trim()
            if (t.isBlank()) continue
            val rawDate = obj.optString("releaseDate", "").trim()
            val date = if (rawDate.length >= 10) rawDate.take(10) else rawDate
            val cover = obj.optString("artworkUrl100", "").trim()
                .takeIf { it.isNotBlank() }
                ?.replace("100x100bb", "1200x1200bb")
                ?.replace("http://", "https://")
            list.add(
                OnlineBookCandidate(
                    source = if (country == "IT") "Apple Books IT" else "Apple Books",
                    title = t,
                    author = obj.optString("artistName", "").trim(),
                    publishingDate = date,
                    publisher = "",
                    language = "",
                    coverUrl = cover
                )
            )
        }
        return list
    }

    private fun searchGoogleBooks(term: String): List<OnlineBookCandidate> {
        val query = URLEncoder.encode(term, "UTF-8")
        val body = fetchText("https://www.googleapis.com/books/v1/volumes?q=$query&maxResults=6") ?: return emptyList()
        val items = JSONObject(body).optJSONArray("items") ?: return emptyList()
        val list = mutableListOf<OnlineBookCandidate>()
        for (i in 0 until items.length()) {
            val info = items.optJSONObject(i)?.optJSONObject("volumeInfo") ?: continue
            val t = info.optString("title", "").trim()
            if (t.isBlank()) continue
            val authorsArr = info.optJSONArray("authors")
            val authorsList = mutableListOf<String>()
            if (authorsArr != null) {
                for (a in 0 until authorsArr.length()) {
                    val name = authorsArr.optString(a, "").trim()
                    if (name.isNotBlank()) authorsList.add(name)
                }
            }
            val imageLinks = info.optJSONObject("imageLinks")
            val coverUrl = imageLinks?.optString("extraLarge", "")
                ?.ifBlank { imageLinks.optString("large", "") }
                ?.ifBlank { imageLinks.optString("medium", "") }
                ?.ifBlank { imageLinks.optString("thumbnail", "") }
                ?.ifBlank { imageLinks.optString("smallThumbnail", "") }
                ?.ifBlank { null }
                ?.replace("http://", "https://")
                ?.replace("&edge=curl", "")
                // Google serves the largest original when zoom is 0.
                ?.replace(Regex("zoom=[0-9]+"), "zoom=0")
            list.add(
                OnlineBookCandidate(
                    source = "Google Books",
                    title = t,
                    author = authorsList.joinToString("; "),
                    publishingDate = info.optString("publishedDate", "").trim(),
                    publisher = info.optString("publisher", "").trim(),
                    language = info.optString("language", "").trim(),
                    coverUrl = coverUrl
                )
            )
        }
        return list
    }

    private fun searchOpacSbn(term: String): List<OnlineBookCandidate> {
        val query = URLEncoder.encode(term, "UTF-8")
        val body = fetchText("https://opac.sbn.it/opacmobilegw/search.json?any=$query&type=0&start=0&rows=4", timeoutMs = 5_000) ?: return emptyList()
        // The mobile gateway names this "briefRecords"; "records" is kept as a fallback
        // in case the older name returns. Without it this source yielded nothing at all.
        val parsed = JSONObject(body)
        val records = parsed.optJSONArray("briefRecords") ?: parsed.optJSONArray("records") ?: return emptyList()
        val list = mutableListOf<OnlineBookCandidate>()
        for (i in 0 until records.length()) {
            val rec = records.optJSONObject(i) ?: continue
            val cleanTitle = rec.optString("titolo", "").trim().substringBefore(" / ").trim()
            if (cleanTitle.isBlank()) continue
            val pubRaw = rec.optString("pubblicazione", "").trim()
            val year = Regex("(19|20)\\d{2}").find(pubRaw)?.value ?: ""
            val publisher = if (pubRaw.contains(":")) pubRaw.substringAfter(":").substringBefore(",").trim() else ""
            list.add(
                OnlineBookCandidate(
                    source = "OPAC SBN (IT)",
                    title = cleanTitle,
                    author = rec.optString("autorePrincipale", "").trim(),
                    publishingDate = year,
                    publisher = publisher,
                    language = "",
                    coverUrl = null
                )
            )
        }
        return list
    }

    private fun searchOpenLibrary(term: String): List<OnlineBookCandidate> {
        val query = URLEncoder.encode(term, "UTF-8")
        val body = fetchText("https://openlibrary.org/search.json?q=$query&limit=5") ?: return emptyList()
        val docs = JSONObject(body).optJSONArray("docs") ?: return emptyList()
        val list = mutableListOf<OnlineBookCandidate>()
        for (i in 0 until docs.length()) {
            val doc = docs.optJSONObject(i) ?: continue
            val t = doc.optString("title", "").trim()
            if (t.isBlank()) continue
            val authorArr = doc.optJSONArray("author_name")
            val authors = mutableListOf<String>()
            if (authorArr != null) {
                for (a in 0 until authorArr.length()) {
                    val name = authorArr.optString(a, "").trim()
                    if (name.isNotBlank()) authors.add(name)
                }
            }
            val year = doc.optInt("first_publish_year", 0)
            val coverId = doc.optLong("cover_i", 0L)
            list.add(
                OnlineBookCandidate(
                    source = "Open Library",
                    title = t,
                    author = authors.joinToString("; "),
                    publishingDate = if (year > 0) year.toString() else "",
                    publisher = doc.optJSONArray("publisher")?.optString(0, "")?.trim() ?: "",
                    language = normalizeLang(doc.optJSONArray("language")?.optString(0, "")?.trim() ?: ""),
                    coverUrl = if (coverId > 0L) "https://covers.openlibrary.org/b/id/$coverId-L.jpg" else null,
                    series = doc.optJSONArray("series")
                        ?.let { arr -> (0 until arr.length()).map { arr.optString(it, "").trim() }.firstOrNull { it.isNotBlank() } }
                )
            )
        }
        return list
    }

    private fun fetchText(urlString: String, timeoutMs: Int = 8_000): String? =
        fetchBytes(urlString, timeoutMs = timeoutMs, maxBytes = MAX_TEXT_BYTES)?.let { String(it, Charsets.UTF_8) }

    private fun fetchBytes(urlString: String, timeoutMs: Int, maxBytes: Int): ByteArray? {
        var current = URL(urlString)
        var redirects = 0
        while (true) {
            // Validate every hop, including relative and scheme-relative redirects.
            if (!current.protocol.equals("https", ignoreCase = true) ||
                current.host.isNullOrBlank() || current.userInfo != null) return null
            val conn = (current.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "MyEbookApp/1.0 (Android)")
            }
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    if (redirects >= MAX_REDIRECTS) return null
                    val location = conn.getHeaderField("Location") ?: return null
                    current = URL(current, location)
                    redirects++
                    continue
                }
                if (code !in 200..299) return null
                val declaredLength = conn.getHeaderField("Content-Length")?.toLongOrNull()
                if (declaredLength != null && declaredLength > maxBytes) return null
                return conn.inputStream.use { input ->
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count == -1) break
                        if (count > maxBytes - total) return null
                        output.write(buffer, 0, count)
                        total += count
                    }
                    output.toByteArray()
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun cleanTitleForSearch(raw: String): String = raw
        .replace(Regex("^\"[^\"]*\\d+[^\"]*\"\\s*"), "")
        .replace(Regex("\\([^)]*edition[^)]*\\)", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\[[^]]*]"), "")
        .replace("\"", "")
        .trim()

    private fun cleanAuthorForSearch(raw: String): String {
        val first = raw.split(";").firstOrNull()?.trim() ?: return ""
        if (first.equals("Unknown", ignoreCase = true)) return ""
        val commaParts = first.split(",")
        return if (commaParts.size == 2) "${commaParts[1].trim()} ${commaParts[0].trim()}".trim() else first
    }

    private fun normalizeLang(code: String): String = when (code.lowercase()) {
        "ita" -> "it"
        "eng" -> "en"
        "fra", "fre" -> "fr"
        "spa" -> "es"
        "deu", "ger" -> "de"
        "por" -> "pt"
        else -> code
    }
}
