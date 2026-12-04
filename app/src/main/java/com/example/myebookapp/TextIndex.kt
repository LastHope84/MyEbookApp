package com.example.myebookapp

import android.content.Context
import android.net.Uri
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipInputStream

data class TextSearchHit(
    val bookId: Long,
    val title: String,
    val author: String,
    val snippet: String
)

/**
 * Full text of the books, searchable across the whole library.
 *
 * Built on demand from Settings rather than during a scan: it costs real space
 * (tens to hundreds of megabytes) and minutes of work, so the reader decides.
 * The index is a virtual FTS table created and written through the raw SQLite
 * handle, which keeps it out of Room's schema and lets it be dropped cleanly.
 */
object TextIndex {
    /** Beyond this a single book is truncated; a whole book is rarely useful past it. */
    private const val MAX_CHARS_PER_BOOK = 1_500_000
    private const val SNIPPET_TOKENS = 14

    private fun SupportSQLiteDatabase.ensureTable() {
        execSQL(
            "CREATE VIRTUAL TABLE IF NOT EXISTS book_text_fts " +
                "USING fts4(content, bookId, notindexed=bookId)"
        )
    }

    private fun writable(context: Context): SupportSQLiteDatabase =
        AppDatabase.getInstance(context).openHelper.writableDatabase.also { it.ensureTable() }

    private fun readable(context: Context): SupportSQLiteDatabase =
        AppDatabase.getInstance(context).openHelper.readableDatabase.also { it.ensureTable() }

    suspend fun indexedBooks(context: Context): Int = withContext(Dispatchers.IO) {
        runCatching {
            readable(context).query("SELECT COUNT(DISTINCT bookId) FROM book_text_fts").use { cursor ->
                if (cursor.moveToFirst()) cursor.getInt(0) else 0
            }
        }.getOrDefault(0)
    }

    /** The index lives in the app's own database file, so its size is reported as a share of it. */
    suspend fun databaseBytes(context: Context): Long = withContext(Dispatchers.IO) {
        context.getDatabasePath("my_ebook_library.db")?.length() ?: 0L
    }

    suspend fun clear(context: Context): Unit = withContext(Dispatchers.IO) {
        writable(context).execSQL("DELETE FROM book_text_fts")
    }

    /**
     * Rebuilds the whole index. Cancelling the coroutine stops between books, so
     * a partial index is still a usable one.
     */
    /** Drops one book from the index, after its text was edited in place. */
    suspend fun invalidate(context: Context, bookId: Long): Unit = withContext(Dispatchers.IO) {
        runCatching {
            writable(context).execSQL("DELETE FROM book_text_fts WHERE bookId = ?", arrayOf(bookId.toString()))
        }
    }

    suspend fun build(
        context: Context,
        onProgress: (done: Int, total: Int, title: String) -> Unit = { _, _, _ -> }
    ): Int = withContext(Dispatchers.IO) {
        val dao = AppDatabase.getInstance(context).bookDao()
        val db = writable(context)
        db.execSQL("DELETE FROM book_text_fts")
        val books = dao.getAllBooksOnce().filter { it.format.uppercase() in setOf("EPUB", "PDF") }
        var done = 0
        for (book in books) {
            onProgress(done, books.size, book.title)
            val text = runCatching {
                if (book.format.uppercase() == "PDF") extractPdf(context, book) else extractEpub(context, book)
            }.getOrNull()
            if (!text.isNullOrBlank()) {
                db.execSQL(
                    "INSERT INTO book_text_fts(content, bookId) VALUES(?, ?)",
                    arrayOf(text.take(MAX_CHARS_PER_BOOK), book.id.toString())
                )
            }
            done++
        }
        onProgress(done, books.size, "")
        done
    }

    suspend fun search(context: Context, rawQuery: String, limit: Int = 40): List<TextSearchHit> =
        withContext(Dispatchers.IO) {
            val match = toFtsQuery(rawQuery) ?: return@withContext emptyList()
            val rows = mutableListOf<Pair<Long, String>>()
            runCatching {
                readable(context).query(
                    "SELECT bookId, snippet(book_text_fts, '[', ']', '…', -1, $SNIPPET_TOKENS) " +
                        "FROM book_text_fts WHERE content MATCH ? LIMIT $limit",
                    arrayOf<Any>(match)
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        val id = cursor.getString(0)?.toLongOrNull() ?: continue
                        rows.add(id to (cursor.getString(1) ?: ""))
                    }
                }
            }
            if (rows.isEmpty()) return@withContext emptyList()
            val dao = AppDatabase.getInstance(context).bookDao()
            val books = dao.getByIds(rows.map { it.first }).associateBy { it.id }
            rows.mapNotNull { (id, snippet) ->
                val book = books[id] ?: return@mapNotNull null
                TextSearchHit(id, book.title, book.author, snippet)
            }
        }

    // ---- extraction ----

    private fun extractEpub(context: Context, book: BookEntity): String? {
        val uri = Uri.parse(book.uriString)
        val stream = if (uri.scheme == "file") {
            uri.path?.let { File(it).inputStream() }
        } else {
            context.contentResolver.openInputStream(uri)
        } ?: return null
        val builder = StringBuilder()
        stream.use { input ->
            ZipInputStream(input.buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null && builder.length < MAX_CHARS_PER_BOOK) {
                    val name = entry.name.lowercase()
                    if (!entry.isDirectory && (name.endsWith(".xhtml") || name.endsWith(".html") || name.endsWith(".htm"))) {
                        val raw = runCatching { zip.readBytes().toString(Charsets.UTF_8) }.getOrNull()
                        if (raw != null) {
                            builder.append(stripMarkup(raw)).append('\n')
                        }
                    }
                    entry = zip.nextEntry
                }
            }
        }
        return builder.toString().takeIf { it.isNotBlank() }
    }

    private suspend fun extractPdf(context: Context, book: BookEntity): String? {
        val source = runCatching {
            PdfTextSource.open(context, book.uriString, book.fileSize, book.lastModified)
        }.getOrNull() ?: return null
        return try {
            val builder = StringBuilder()
            for (page in 0 until source.pageCount) {
                if (builder.length >= MAX_CHARS_PER_BOOK) break
                val text = source.page(page)?.text ?: continue
                if (text.isNotBlank()) builder.append(text).append('\n')
            }
            builder.toString().takeIf { it.isNotBlank() }
        } finally {
            runCatching { source.close() }
        }
    }

    /** Enough to make prose searchable: tags dropped, entities decoded, whitespace collapsed. */
    private fun stripMarkup(html: String): String {
        val withoutHead = html
            .replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), " ")
            .replace(Regex("(?is)<head[^>]*>.*?</head>"), " ")
        val text = withoutHead.replace(Regex("(?s)<[^>]+>"), " ")
        return text
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
