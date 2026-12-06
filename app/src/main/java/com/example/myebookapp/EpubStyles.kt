package com.example.myebookapp

import android.content.Context
import android.net.Uri
import org.w3c.dom.Element
import java.io.File
import java.util.zip.ZipFile

/**
 * A book's own stylesheets: the files that decide how its text looks.
 *
 * Reading them is straightforward — they are text files in the zip, named by
 * the package manifest. Writing one is the same operation as correcting a
 * sentence: the changed file is substituted, everything else in the book is
 * copied through untouched, and the mimetype entry stays first and stored.
 *
 * A stylesheet is the one place in an EPUB where a small mistake is invisible
 * until the book is reopened and then unreadable, so nothing here saves text
 * that cannot even be parsed: braces and comments are checked first, and a
 * stylesheet that fails is reported instead of written.
 */
object EpubStyles {

    data class StyleSheet(val href: String, val size: Int)

    data class Outcome(
        val message: String,
        val write: EpubWriteResult? = null
    ) {
        val succeeded: Boolean get() = write is EpubWriteResult.WrittenToFile
    }

    /** Every stylesheet the book declares, plus any stray .css file it carries. */
    fun list(context: Context, uri: Uri): List<StyleSheet> {
        val work = File(context.cacheDir, "epub_styles_${System.currentTimeMillis()}.epub")
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                work.outputStream().use { input.copyTo(it) }
            } ?: return emptyList()
            ZipFile(work).use { zip -> list(zip) }
        } catch (e: Exception) {
            emptyList()
        } finally {
            work.delete()
        }
    }

    internal fun list(zip: ZipFile): List<StyleSheet> {
        val named = linkedMapOf<String, StyleSheet>()
        val opfPath = EpubArchive.opfPath(zip)
        if (opfPath != null) {
            val opf = zip.getEntry(opfPath)?.let { EpubArchive.parse(zip, it) }
            val base = opfPath.substringBeforeLast('/', "")
            val items = opf?.getElementsByTagNameNS("*", "item")
            if (items != null) {
                for (index in 0 until items.length) {
                    val element = items.item(index) as? Element ?: continue
                    if (element.getAttribute("media-type") != "text/css") continue
                    val href = element.getAttribute("href").substringBefore('#')
                    if (href.isBlank()) continue
                    val path = EpubTextEditor.resolve(base, Uri.decode(href))
                    val entry = zip.getEntry(path) ?: continue
                    named[path] = StyleSheet(path, entry.size.toInt())
                }
            }
        }
        // A stylesheet the package forgot to declare still shapes the book, and
        // is exactly the kind of leftover that makes text look wrong.
        for (entry in zip.entries()) {
            if (entry.isDirectory) continue
            if (!entry.name.endsWith(".css", ignoreCase = true)) continue
            if (named.containsKey(entry.name)) continue
            named[entry.name] = StyleSheet(entry.name, entry.size.toInt())
        }
        return named.values.sortedBy { it.href }
    }

    fun read(context: Context, uri: Uri, href: String): String? {
        val work = File(context.cacheDir, "epub_style_${System.currentTimeMillis()}.epub")
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                work.outputStream().use { input.copyTo(it) }
            } ?: return null
            ZipFile(work).use { zip ->
                zip.getEntry(href)?.let { zip.getInputStream(it).readBytes().toString(Charsets.UTF_8) }
            }
        } catch (e: Exception) {
            null
        } finally {
            work.delete()
        }
    }

    /**
     * Why this stylesheet could not be saved, or null when it looks like CSS.
     * Deliberately shallow — it counts what CSS itself counts, ignoring braces
     * inside comments and quoted strings, which are the false alarms a plain
     * character count produces.
     */
    fun problem(text: String): String? {
        if (text.isBlank()) return "This stylesheet is empty. An empty stylesheet is allowed, but it will not be saved by accident."
        var depth = 0
        var index = 0
        while (index < text.length) {
            when {
                text.startsWith("/*", index) -> {
                    val end = text.indexOf("*/", index + 2)
                    if (end < 0) return "A comment is never closed: /* without */."
                    index = end + 2
                    continue
                }
                text[index] == '"' || text[index] == '\'' -> {
                    val quote = text[index]
                    index++
                    while (index < text.length && text[index] != quote) {
                        if (text[index] == '\\') index++
                        index++
                    }
                    if (index >= text.length) return "A quoted value is never closed."
                }
                text[index] == '{' -> depth++
                text[index] == '}' -> {
                    depth--
                    if (depth < 0) return "There is a } without a { before it."
                }
            }
            index++
        }
        if (depth != 0) return "A rule is never closed: $depth { without a matching }."
        return null
    }

    fun save(context: Context, uri: Uri, href: String, text: String): Outcome {
        val work = File(context.cacheDir, "epub_style_edit_${System.currentTimeMillis()}.epub")
        val repacked = File(context.cacheDir, "epub_style_out_${System.currentTimeMillis()}.epub")
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                work.outputStream().use { input.copyTo(it) }
            } ?: return Outcome("The book could not be read.")

            ZipFile(work).use { zip ->
                if (zip.getEntry(href) == null) return Outcome("That stylesheet is not in the book any more.")
                EpubArchive.repack(zip, repacked, changed = mapOf(href to text.toByteArray(Charsets.UTF_8)))
            }

            when (val write = EpubArchive.writeBack(context, uri, repacked)) {
                is EpubWriteResult.WrittenToFile ->
                    Outcome("Saved into the book. Reopen it to see the change.", write)
                is EpubWriteResult.ReadOnlyFallback ->
                    Outcome("The book is read-only, so the corrected copy could not be written back (${write.reason}).", write)
            }
        } catch (e: Exception) {
            Outcome("Saving failed: ${e.localizedMessage ?: "unknown error"}.")
        } finally {
            work.delete()
            repacked.delete()
        }
    }
}
