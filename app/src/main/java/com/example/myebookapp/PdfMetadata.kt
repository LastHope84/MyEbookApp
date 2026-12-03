package com.example.myebookapp

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

/**
 * The title and author a PDF carries in its own document information dictionary,
 * when they look like real values.
 *
 * A PDF has no internal name the way an EPUB has a `dc:title`: `/Info` holds
 * whatever a person or a program typed when the file was made. Publishers and
 * converters usually fill it properly, and then `9788834901234.pdf` can become
 * the book's actual title. Word, PowerPoint and scanners just as often leave
 * `Microsoft Word - bozza3.docx`, `Documento1` or the file name with its
 * extension still attached, and `/Author` can hold the person who produced the
 * file rather than the author of the book. So every value is checked, and a
 * rejected field simply keeps what the scan already had.
 *
 * This is opt-in: nothing here runs unless the reader switches it on in
 * Settings, because it is a guess, not a fact.
 */
object PdfMetadata {
    data class Details(val title: String?, val author: String?)

    private val junkValues = setOf(
        "", "-", "—", "n/a", "na", "none", "null", "undefined",
        "untitled", "untitled document", "no title", "title", "titolo",
        "document", "documento", "documento1", "doc1", "pdf", "file",
        "unknown", "sconosciuto", "senza titolo", "sans titre", "ohne titel",
        "author", "autore", "auteur", "admin", "administrator", "amministratore",
        "user", "utente", "owner", "proprietario", "windows user", "utente windows",
        "microsoft office user", "microsoft office", "microsoft", "adobe",
        "adobe systems", "adobe acrobat", "acrobat", "scanner", "scansione"
    )

    private val fileExtensions = listOf(
        "pdf", "doc", "docx", "odt", "rtf", "txt", "tex", "dvi", "ps", "indd",
        "qxd", "qxp", "ppt", "pptx", "xls", "xlsx", "html", "htm", "xml",
        "epub", "mobi", "azw", "azw3", "jpg", "jpeg", "png", "tif", "tiff", "bmp"
    )

    /** Programs that write their own name into /Title, followed by the file name. */
    private val producerPrefixes = listOf(
        "microsoft word - ", "microsoft powerpoint - ", "microsoft excel - ",
        "documento microsoft word - ", "documento di microsoft word - ",
        "microsoft word - documento", "powerpoint presentation", "presentazione"
    )

    suspend fun read(
        context: Context,
        uriString: String,
        fileName: String,
        fileSize: Long,
        lastModified: Long
    ): Details? {
        val executor = Executors.newSingleThreadExecutor { runnable -> Thread(runnable, "pdf-meta") }
        val dispatcher = executor.asCoroutineDispatcher()
        return try {
            withContext(dispatcher) { runCatching { readNow(context, uriString, fileName, fileSize, lastModified) }.getOrNull() }
        } finally {
            runCatching { dispatcher.close() }
        }
    }

    private fun readNow(
        context: Context,
        uriString: String,
        fileName: String,
        fileSize: Long,
        lastModified: Long
    ): Details? {
        PDFBoxResourceLoader.init(context.applicationContext)
        val file = PdfTextSource.textFile(context, uriString, fileSize, lastModified)
        val tempDir = File(context.cacheDir, "pdfbox").apply { mkdirs() }
        val document = PDDocument.load(
            file,
            MemoryUsageSetting.setupMixed(16L * 1024 * 1024).setTempDir(tempDir)
        )
        return try {
            val info = runCatching { document.documentInformation }.getOrNull()
            // XMP is written by Word and InDesign and is sometimes filled in when
            // /Info is empty, so it is the fallback rather than the first choice.
            val xmp = runCatching { xmpFields(document) }.getOrNull()
            val title = clean(info?.title ?: xmp?.first, fileName, isTitle = true)
            val author = clean(info?.author ?: xmp?.second, fileName, isTitle = false)
            if (title == null && author == null) null else Details(title, author)
        } finally {
            runCatching { document.close() }
        }
    }

    /** Minimal XMP read: the two dc: fields, without pulling in a second XML stack. */
    private fun xmpFields(document: PDDocument): Pair<String?, String?> {
        val stream = document.documentCatalog?.metadata?.createInputStream() ?: return null to null
        val xml = stream.use { it.readBytes().toString(Charsets.UTF_8) }
        fun field(tag: String): String? =
            Regex("<dc:$tag\\b[^>]*>(.*?)</dc:$tag>", RegexOption.DOT_MATCHES_ALL)
                .find(xml)?.groupValues?.get(1)
                ?.let { inner ->
                    Regex("<rdf:li\\b[^>]*>(.*?)</rdf:li>", RegexOption.DOT_MATCHES_ALL)
                        .find(inner)?.groupValues?.get(1) ?: inner
                }
                ?.let { unescapeXml(it) }
        return field("title") to field("creator")
    }

    private fun unescapeXml(raw: String): String = raw
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&")

    /**
     * Returns the value only when it is worth showing. `fileName` is compared with
     * and without its extension: a title identical to the file's own name adds
     * nothing, since that is what the scan would have used anyway.
     */
    internal fun clean(raw: String?, fileName: String, isTitle: Boolean): String? {
        val value = raw?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        if (value.length !in 2..200) return null
        if (value.lowercase() in junkValues) return null
        if (value.any { it == '/' || it == '\\' }) return null

        val lower = value.lowercase()
        if (producerPrefixes.any { lower.startsWith(it) }) return null

        val base = fileName.trim()
        val withoutExtension = base.substringBeforeLast('.')
        if (lower == base.lowercase() || lower == withoutExtension.lowercase()) return null
        if (fileExtensions.any { lower.endsWith(".$it") }) return null

        // An author that is a URL or a bare email is the tool, not a person.
        if (!isTitle && (lower.startsWith("http") || lower.endsWith(".com") || lower.endsWith(".org"))) return null

        return value
    }
}
