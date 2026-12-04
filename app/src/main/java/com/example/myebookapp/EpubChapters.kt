package com.example.myebookapp

import android.content.Context
import android.net.Uri
import org.w3c.dom.Element
import java.io.File
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Reading a book's structure: the spine, in the order the reader sees it.
 *
 * The spine is the only thing that decides reading order — the files inside the
 * zip have no order of their own. Each entry names a manifest item, and that item
 * names a file. Titles come from the book's own table of contents (`nav.xhtml` in
 * EPUB 3, `toc.ncx` in EPUB 2) and fall back to the file name, which is often how
 * a stray advertising page gives itself away.
 *
 * This is deliberately read-only: seeing the structure has to be trustworthy
 * before anything is allowed to change it.
 */
object EpubChapters {
    data class Chapter(
        val position: Int,
        val href: String,
        val title: String,
        val fromTableOfContents: Boolean
    )

    fun list(context: Context, uri: Uri): List<Chapter> {
        val work = File(context.cacheDir, "epub_chapters_${System.currentTimeMillis()}.epub")
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                work.outputStream().use { input.copyTo(it) }
            } ?: return emptyList()
            ZipFile(work).use { zip -> read(zip) }
        } catch (e: Exception) {
            emptyList()
        } finally {
            work.delete()
        }
    }

    internal fun read(zip: ZipFile): List<Chapter> {
        val opfPath = opfPath(zip) ?: return emptyList()
        val opf = zip.getEntry(opfPath)?.let { parse(zip, it) } ?: return emptyList()
        val opfBase = opfPath.substringBeforeLast('/', "")

        val manifestHrefs = mutableMapOf<String, String>()
        val items = opf.getElementsByTagNameNS("*", "item")
        for (index in 0 until items.length) {
            val element = items.item(index) as? Element ?: continue
            val id = element.getAttribute("id").takeIf { it.isNotBlank() } ?: continue
            val href = element.getAttribute("href").substringBefore('#')
            if (href.isBlank()) continue
            manifestHrefs[id] = EpubTextEditor.resolve(opfBase, Uri.decode(href))
        }

        // Titles from the book's own contents list, keyed by resolved file path.
        val titles = contentsTitles(zip, opf, opfBase)

        val chapters = mutableListOf<Chapter>()
        val spine = opf.getElementsByTagNameNS("*", "itemref")
        for (index in 0 until spine.length) {
            val element = spine.item(index) as? Element ?: continue
            val href = manifestHrefs[element.getAttribute("idref")] ?: continue
            val fromContents = titles[href]
            chapters.add(
                Chapter(
                    position = chapters.size,
                    href = href,
                    title = fromContents ?: href.substringAfterLast('/').substringBeforeLast('.'),
                    fromTableOfContents = fromContents != null
                )
            )
        }
        return chapters
    }

    /** Maps every document mentioned in the contents to the title it is given. */
    private fun contentsTitles(zip: ZipFile, opf: org.w3c.dom.Document, opfBase: String): Map<String, String> {
        val titles = mutableMapOf<String, String>()
        val items = opf.getElementsByTagNameNS("*", "item")
        for (index in 0 until items.length) {
            val element = items.item(index) as? Element ?: continue
            val type = element.getAttribute("media-type")
            val properties = element.getAttribute("properties")
            if (type != "application/xhtml+xml" && type != "application/x-dtbncx+xml") continue
            val href = element.getAttribute("href").substringBefore('#')
            if (href.isBlank()) continue
            val path = EpubTextEditor.resolve(opfBase, Uri.decode(href))
            val document = zip.getEntry(path)?.let { parse(zip, it) } ?: continue
            val base = path.substringBeforeLast('/', "")
            if (type == "application/x-dtbncx+xml") {
                readNcx(document, base, titles)
            } else if (properties.contains("nav") || path.endsWith("nav.xhtml", true) || path.endsWith("nav.html", true)) {
                readNav(document, base, titles)
            }
        }
        return titles
    }

    private fun readNav(document: org.w3c.dom.Document, base: String, into: MutableMap<String, String>) {
        val anchors = document.getElementsByTagNameNS("*", "a")
        for (index in 0 until anchors.length) {
            val anchor = anchors.item(index) as? Element ?: continue
            val href = anchor.getAttribute("href").substringBefore('#')
            val title = anchor.textContent?.trim().orEmpty()
            if (href.isBlank() || title.isBlank()) continue
            val path = EpubTextEditor.resolve(base, Uri.decode(href))
            into.putIfAbsent(path, title)
        }
    }

    private fun readNcx(document: org.w3c.dom.Document, base: String, into: MutableMap<String, String>) {
        val navPoints = document.getElementsByTagNameNS("*", "navPoint")
        for (index in 0 until navPoints.length) {
            val point = navPoints.item(index) as? Element ?: continue
            val source = point.getElementsByTagNameNS("*", "content").item(0) as? Element ?: continue
            val label = point.getElementsByTagNameNS("*", "text").item(0)?.textContent?.trim().orEmpty()
            val href = source.getAttribute("src").substringBefore('#')
            if (href.isBlank() || label.isBlank()) continue
            val path = EpubTextEditor.resolve(base, Uri.decode(href))
            into.putIfAbsent(path, label)
        }
    }

    private fun opfPath(zip: ZipFile): String? {
        val container = zip.getEntry("META-INF/container.xml") ?: return null
        val document = parse(zip, container) ?: return null
        val rootFile = document.getElementsByTagNameNS("*", "rootfile").item(0) as? Element
        return rootFile?.getAttribute("full-path")?.takeIf { it.isNotBlank() }
    }

    private fun parse(zip: ZipFile, entry: java.util.zip.ZipEntry): org.w3c.dom.Document? =
        runCatching {
            val bytes = zip.getInputStream(entry).readBytes()
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                isExpandEntityReferences = false
            }
            factory.newDocumentBuilder().parse(bytes.inputStream())
        }.getOrNull()
}
