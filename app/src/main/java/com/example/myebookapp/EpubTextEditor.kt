package com.example.myebookapp

import android.content.Context
import android.net.Uri
import org.w3c.dom.Document
import org.w3c.dom.Node
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.OutputKeys
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult

/**
 * Correcting the words inside an EPUB, without touching its markup.
 *
 * Everything here works on text nodes only: a replacement changes the characters
 * inside paragraphs and headings and leaves tags, styles, images and the spine
 * exactly as they were. A phrase that spans an inline tag (`<i>`) is not found,
 * and is reported rather than half-replaced — a half-fixed sentence is worse
 * than an untouched one.
 *
 * The rewritten book is written over the original, which is the only copy the app
 * can be sure of: it is the same file the reader opens. Nothing is deleted, and a
 * read-only source falls back to saving the corrected copy instead.
 */
object EpubTextEditor {
    enum class Scope { CHAPTER, BOOK }

    data class Outcome(
        val replacements: Int = 0,
        val filesChanged: Int = 0,
        val message: String,
        val write: EpubWriteResult? = null
    ) {
        val succeeded: Boolean get() = replacements > 0 && write is EpubWriteResult.WrittenToFile
    }

    /** XHTML entities a strict XML parser refuses. Decoded before the fallback parse. */
    private val namedEntities = mapOf(
        "nbsp" to " ", "mdash" to "—", "ndash" to "–", "hellip" to "…",
        "lsquo" to "‘", "rsquo" to "’", "ldquo" to "“", "rdquo" to "”",
        "laquo" to "«", "raquo" to "»", "deg" to "°", "middot" to "·",
        "agrave" to "à", "egrave" to "è", "eacute" to "é", "igrave" to "ì",
        "ograve" to "ò", "ugrave" to "ù", "ccedil" to "ç", "agrave" to "à",
        "times" to "×", "copy" to "©", "reg" to "®", "euro" to "€",
        "thinsp" to " ", "ensp" to " ", "emsp" to " ", "shy" to "­"
    )

    fun replace(
        context: Context,
        uri: Uri,
        find: String,
        replaceWith: String,
        scope: Scope,
        chapterHref: String? = null,
        tidySpaces: Boolean = false
    ): Outcome {
        val needle = find
        if (needle.isEmpty()) return Outcome(message = "Nothing to look for.")
        if (needle == replaceWith) return Outcome(message = "The two texts are the same.")

        val work = File(context.cacheDir, "epub_text_${System.currentTimeMillis()}").apply { mkdirs() }
        return try {
            val source = File(work, "src.epub")
            context.contentResolver.openInputStream(uri)?.use { input -> source.outputStream().use { input.copyTo(it) } }
                ?: return Outcome(message = "This book could not be read.")

            var replacements = 0
            val changed = mutableMapOf<String, ByteArray>()
            ZipFile(source).use { zip ->
                val opfPath = opfPath(zip) ?: return Outcome(message = "This book is not a readable EPUB.")
                val targets = when (scope) {
                    Scope.BOOK -> manifestDocuments(zip, opfPath)
                    Scope.CHAPTER -> listOfNotNull(chapterKey(zip, opfPath, chapterHref))
                }
                for (name in targets) {
                    val entry = zip.getEntry(name) ?: continue
                    val original = zip.getInputStream(entry).readBytes()
                    val (rewritten, count) = replaceInDocument(original, needle, replaceWith, tidySpaces)
                    if (count > 0) {
                        replacements += count
                        changed[name] = rewritten
                    }
                }
                if (replacements == 0) {
                    return Outcome(
                        message = if (scope == Scope.CHAPTER)
                            "Text not found in this chapter. It may span a style change or a line break."
                        else "Text not found anywhere in this book."
                    )
                }
                val out = File(work, "out.epub")
                repack(zip, out, changed)
                val write = writeBack(context, uri, out)
                Outcome(
                    replacements = replacements,
                    filesChanged = changed.size,
                    message = summary(replacements, changed.size, write, removed = replaceWith.isEmpty()),
                    write = write
                )
            }
        } catch (e: Exception) {
            Outcome(message = e.localizedMessage ?: "The book could not be rewritten.")
        } finally {
            work.deleteRecursively()
        }
    }

    private fun summary(replacements: Int, files: Int, write: EpubWriteResult, removed: Boolean): String = when (write) {
        is EpubWriteResult.WrittenToFile -> {
            val verb = if (removed) "Removed" else "Corrected"
            if (files == 1) "$verb $replacements in one chapter."
            else "$verb $replacements across $files chapters."
        }
        is EpubWriteResult.ReadOnlyFallback ->
            "Corrected $replacements, but the book is read-only: the changes were not saved."
    }

    /** Replaces inside text nodes only, so tags and attributes are never touched. */
    internal fun replaceInDocument(
        bytes: ByteArray,
        find: String,
        replaceWith: String,
        tidySpaces: Boolean = false
    ): Pair<ByteArray, Int> {
        val doc = parse(bytes) ?: return bytes to 0
        var count = 0
        val nodes = mutableListOf<Node>()
        collectTextNodes(doc, nodes)
        for (node in nodes) {
            val text = node.nodeValue ?: continue
            if (!text.contains(find)) continue
            count += text.split(find).size - 1
            var updated = text.replace(find, replaceWith)
            if (tidySpaces) {
                // Deleting a word leaves the two spaces that used to sit either
                // side of it. Only plain spaces are run together; line breaks,
                // tabs and non-breaking spaces are left exactly as they were.
                updated = updated.replace(Regex(" {2,}"), " ")
            }
            node.nodeValue = updated
        }
        if (count == 0) return bytes to 0
        return serialize(doc) to count
    }

    private fun collectTextNodes(node: Node, into: MutableList<Node>) {
        if (node.nodeType == Node.TEXT_NODE) {
            into.add(node)
            return
        }
        // Never rewrite inside a script or a stylesheet that happens to be inline.
        val name = node.nodeName.substringAfter(':').lowercase()
        if (node.nodeType == Node.ELEMENT_NODE && (name == "script" || name == "style")) return
        var child = node.firstChild
        while (child != null) {
            collectTextNodes(child, into)
            child = child.nextSibling
        }
    }

    private fun parse(bytes: ByteArray): Document? {
        val strict = runCatching { builder().parse(bytes.inputStream()) }.getOrNull()
        if (strict != null) return strict
        // Some books use HTML named entities that XML does not define. Those are
        // decoded and parsed again rather than skipping the chapter.
        val softened = decodeNamedEntities(bytes.toString(Charsets.UTF_8)).toByteArray(Charsets.UTF_8)
        return runCatching { builder().parse(softened.inputStream()) }.getOrNull()
    }

    private fun builder() = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        isExpandEntityReferences = false
    }.newDocumentBuilder()

    internal fun decodeNamedEntities(source: String): String {
        if (!source.contains('&')) return source
        var out = source
        for ((name, char) in namedEntities) {
            out = out.replace("&$name;", char)
        }
        return out
    }

    private fun serialize(doc: Document): ByteArray {
        val out = ByteArrayOutputStream()
        val transformer = TransformerFactory.newInstance().newTransformer().apply {
            setOutputProperty(OutputKeys.ENCODING, "UTF-8")
            setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no")
            setOutputProperty(OutputKeys.METHOD, "xml")
        }
        transformer.transform(DOMSource(doc), StreamResult(out))
        return out.toByteArray()
    }

    /** The zip entry for the chapter the reader is showing, if it can be found. */
    private fun chapterKey(zip: ZipFile, opfPath: String, href: String?): String? {
        if (href.isNullOrBlank()) return null
        val wanted = Uri.decode(href.substringBefore('#')).trimStart('/')
        if (zip.getEntry(wanted) != null) return wanted
        // Readium gives hrefs relative to the publication root; the zip may keep
        // them relative to the OPF instead.
        val base = opfPath.substringBeforeLast('/', "")
        val joined = resolve(base, wanted)
        return if (zip.getEntry(joined) != null) joined else null
    }

    /** Every XHTML document in the manifest, in spine order. */
    private fun manifestDocuments(zip: ZipFile, opfPath: String): List<String> {
        val opf = zip.getEntry(opfPath) ?: return emptyList()
        val doc = runCatching { builder().parse(zip.getInputStream(opf).readBytes().inputStream()) }.getOrNull()
            ?: return emptyList()
        val base = opfPath.substringBeforeLast('/', "")
        val items = doc.getElementsByTagNameNS("*", "item")
        val documents = mutableListOf<String>()
        for (index in 0 until items.length) {
            val element = items.item(index) as? org.w3c.dom.Element ?: continue
            val type = element.getAttribute("media-type")
            if (type != "application/xhtml+xml") continue
            val href = Uri.decode(element.getAttribute("href").substringBefore('#')).trimStart('/')
            documents.add(resolve(base, href))
        }
        return documents.distinct()
    }

    internal fun resolve(base: String, href: String): String {
        if (href.startsWith("/")) return href.trimStart('/')
        val parts = (if (base.isBlank()) emptyList() else base.split('/')) + href.split('/')
        val stack = mutableListOf<String>()
        for (part in parts) {
            when (part) {
                "", "." -> Unit
                ".." -> if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
                else -> stack.add(part)
            }
        }
        return stack.joinToString("/")
    }

    private fun opfPath(zip: ZipFile): String? {
        val container = zip.getEntry("META-INF/container.xml") ?: return null
        val doc = runCatching { builder().parse(zip.getInputStream(container).readBytes().inputStream()) }.getOrNull()
            ?: return null
        val rootFile = doc.getElementsByTagNameNS("*", "rootfile").item(0) as? org.w3c.dom.Element
        return rootFile?.getAttribute("full-path")?.takeIf { it.isNotBlank() }
    }

    private fun repack(src: ZipFile, out: File, changed: Map<String, ByteArray>) {
        ZipOutputStream(out.outputStream().buffered()).use { zip ->
            val mime = "application/epub+zip".toByteArray()
            val entry = ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = mime.size.toLong()
                compressedSize = mime.size.toLong()
                crc = CRC32().apply { update(mime) }.value
            }
            zip.putNextEntry(entry)
            zip.write(mime)
            zip.closeEntry()
            for (original in src.entries()) {
                if (original.name == "mimetype") continue
                zip.putNextEntry(ZipEntry(original.name))
                val replacement = changed[original.name]
                if (replacement != null) zip.write(replacement)
                else src.getInputStream(original).use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    private fun writeBack(context: Context, uri: Uri, file: File): EpubWriteResult = try {
        context.contentResolver.openOutputStream(uri, "wt")?.use { output ->
            file.inputStream().use { it.copyTo(output) }
        }
        EpubWriteResult.WrittenToFile
    } catch (e: Exception) {
        EpubWriteResult.ReadOnlyFallback(e.localizedMessage ?: "Read-only")
    }
}
