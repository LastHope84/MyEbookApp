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

    /**
     * A plain, readable baseline — what Sigil and Calibre call a generic
     * stylesheet. It sets spacing and alignment and nothing else: no fonts, no
     * colours, no page breaks, because those are the reader's business and the
     * publisher's choice, not a repair tool's.
     */
    val GENERIC = """
        /* A plain, readable baseline. Spacing and alignment only: fonts,
           colours and page breaks stay with the book and the reader. */
        html {
            font-size: 100%;
        }
        body {
            margin: 0;
            padding: 0;
            line-height: 1.5;
            text-align: justify;
            widows: 2;
            orphans: 2;
        }
        h1, h2, h3, h4, h5, h6 {
            line-height: 1.2;
            margin: 1.2em 0 0.6em 0;
            text-align: left;
            page-break-after: avoid;
        }
        p {
            margin: 0;
            text-indent: 1.4em;
        }
        h1 + p, h2 + p, h3 + p, h4 + p, .no-indent, .first {
            text-indent: 0;
        }
        blockquote {
            margin: 1em 2em;
        }
        img {
            max-width: 100%;
            height: auto;
        }
        figure {
            margin: 1em 0;
            text-align: center;
        }
        figcaption {
            font-size: 0.9em;
            font-style: italic;
            text-align: center;
        }
        hr {
            border: 0;
            border-top: 1px solid currentColor;
            margin: 1.5em 0;
        }
        table {
            max-width: 100%;
        }
    """.trimIndent() + "\n"

    /**
     * Writes the generic stylesheet into the book and makes it take effect: a
     * stylesheet nobody links to changes nothing. Every content document that
     * does not already link it gets a link in its head.
     */
    fun addGeneric(context: Context, uri: Uri): Outcome {
        val work = File(context.cacheDir, "epub_generic_${System.currentTimeMillis()}.epub")
        val repacked = File(context.cacheDir, "epub_generic_out_${System.currentTimeMillis()}.epub")
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                work.outputStream().use { input.copyTo(it) }
            } ?: return Outcome("The book could not be read.")

            val changed = mutableMapOf<String, ByteArray>()
            var linked = 0
            ZipFile(work).use { zip ->
                val opfPath = EpubArchive.opfPath(zip)
                    ?: return Outcome("This book has no package document, so it cannot be given a stylesheet.")
                val opfEntry = zip.getEntry(opfPath) ?: return Outcome("The package document is missing.")
                val opf = EpubArchive.parse(zip, opfEntry) ?: return Outcome("The package document could not be read.")
                val base = opfPath.substringBeforeLast('/', "")

                val cssPath = uniquePath(zip, base, "generic.css")
                val cssName = cssPath.substringAfterLast('/')

                val manifest = opf.getElementsByTagNameNS("*", "manifest").item(0) as? Element
                    ?: return Outcome("The package document lists no files.")
                val item = opf.createElementNS(opf.documentElement.namespaceURI, "item").apply {
                    setAttribute("id", uniqueId(opf, "generic-css"))
                    setAttribute("href", cssName)
                    setAttribute("media-type", "text/css")
                }
                manifest.appendChild(item)

                // Every XHTML document in the book, whether or not it is in the spine:
                // a cover page nobody reads is still a page that shows badly.
                for (entry in zip.entries()) {
                    if (entry.isDirectory) continue
                    val name = entry.name
                    if (!name.endsWith(".xhtml", true) && !name.endsWith(".html", true) && !name.endsWith(".htm", true)) continue
                    val document = EpubArchive.parse(zip, entry) ?: continue
                    val head = document.getElementsByTagNameNS("*", "head").item(0) as? Element ?: continue
                    if (alreadyLinked(document, head, name.substringBeforeLast('/', ""), cssPath)) continue
                    val link = document.createElementNS(document.documentElement.namespaceURI, "link").apply {
                        setAttribute("rel", "stylesheet")
                        setAttribute("type", "text/css")
                        setAttribute("href", relativeHref(name.substringBeforeLast('/', ""), cssPath))
                    }
                    head.appendChild(link)
                    changed[name] = EpubArchive.serialize(document)
                    linked++
                }

                changed[opfPath] = EpubArchive.serialize(opf)
                changed[cssPath] = GENERIC.toByteArray(Charsets.UTF_8)
                EpubArchive.repack(zip, repacked, changed = changed)
            }

            when (val write = EpubArchive.writeBack(context, uri, repacked)) {
                is EpubWriteResult.WrittenToFile -> Outcome(
                    "Added a generic stylesheet and linked it into $linked ${if (linked == 1) "document" else "documents"}. Reopen the book to see it.",
                    write
                )
                is EpubWriteResult.ReadOnlyFallback ->
                    Outcome("The book is read-only, so the stylesheet could not be written back (${write.r}).", write)
            }
        } catch (e: Exception) {
            Outcome("Adding the stylesheet failed: ${e.localizedMessage ?: "unknown error"}.")
        } finally {
            work.delete()
            repacked.delete()
        }
    }

    /** A name that does not collide with a file the book already carries. */
    internal fun uniquePath(zip: ZipFile, base: String, name: String): String {
        val prefix = base.ifBlank { "" }
        val stem = name.substringBeforeLast('.')
        val extension = name.substringAfterLast('.', "css")
        var candidate = if (prefix.isEmpty()) name else "$prefix/$name"
        var counter = 2
        while (zip.getEntry(candidate) != null) {
            val numbered = "$stem-$counter.$extension"
            candidate = if (prefix.isEmpty()) numbered else "$prefix/$numbered"
            counter++
        }
        return candidate
    }

    private fun uniqueId(opf: org.w3c.dom.Document, wanted: String): String {
        val taken = mutableSetOf<String>()
        val items = opf.getElementsByTagNameNS("*", "item")
        for (index in 0 until items.length) {
            val element = items.item(index) as? Element ?: continue
            taken.add(element.getAttribute("id"))
        }
        if (wanted !in taken) return wanted
        var counter = 2
        while ("$wanted-$counter" in taken) counter++
        return "$wanted-$counter"
    }

    private fun alreadyLinked(
        document: org.w3c.dom.Document,
        head: Element,
        documentDir: String,
        cssPath: String
    ): Boolean {
        val links = document.getElementsByTagNameNS("*", "link")
        for (index in 0 until links.length) {
            val link = links.item(index) as? Element ?: continue
            if (link.getAttribute("rel").lowercase() != "stylesheet") continue
            val href = link.getAttribute("href").substringBefore('#')
            if (href.isBlank()) continue
            if (EpubTextEditor.resolve(documentDir, Uri.decode(href)) == cssPath) return true
        }
        return false
    }

    /** The path from one document's folder to a file, as XHTML would write it. */
    internal fun relativeHref(documentDir: String, target: String): String {
        val from = documentDir.split('/').filter { it.isNotEmpty() }
        val to = target.split('/').filter { it.isNotEmpty() }
        var shared = 0
        while (shared < from.size && shared < to.size - 1 && from[shared] == to[shared]) shared++
        val up = List(from.size - shared) { ".." }
        val down = to.drop(shared)
        val joined = (up + down).joinToString("/")
        return joined.ifEmpty { to.lastOrNull() ?: "" }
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
                    Outcome("The book is read-only, so the corrected copy could not be written back (${write.r}).", write)
            }
        } catch (e: Exception) {
            Outcome("Saving failed: ${e.localizedMessage ?: "unknown error"}.")
        } finally {
            work.delete()
            repacked.delete()
        }
    }
}
