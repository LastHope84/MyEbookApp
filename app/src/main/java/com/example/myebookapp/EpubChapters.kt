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

    private fun opfPath(zip: ZipFile): String? = EpubArchive.opfPath(zip)

    private fun parse(zip: ZipFile, entry: java.util.zip.ZipEntry): org.w3c.dom.Document? =
        EpubArchive.parse(zip, entry)

    data class Removal(
        val removedTitle: String,
        val removedHref: String,
        val contentsEntriesCleaned: Int,
        val message: String,
        val succeeded: Boolean
    )

    /**
     * Removes one document from the book: its spine entry, its manifest entry, the
     * file itself, and any contents entry pointing at it.
     *
     * All four together or none: a manifest without the file fails validation, a
     * spine without a manifest item breaks reading, and a contents entry pointing
     * at a missing document is a dead link in the menu. Nothing else is touched —
     * a stylesheet or image that only that document used is left in place, unused,
     * rather than guessed at.
     */
    fun remove(context: Context, uri: Uri, position: Int): Removal {
        val work = File(context.cacheDir, "epub_remove_${System.currentTimeMillis()}").apply { mkdirs() }
        return try {
            val source = File(work, "src.epub")
            context.contentResolver.openInputStream(uri)?.use { input -> source.outputStream().use { input.copyTo(it) } }
                ?: return Removal("", "", 0, "This book could not be read.", false)

            ZipFile(source).use { zip ->
                val opfPath = EpubArchive.opfPath(zip)
                    ?: return Removal("", "", 0, "This book is not a readable EPUB.", false)
                val opfEntry = zip.getEntry(opfPath)
                    ?: return Removal("", "", 0, "This book has no package file.", false)
                val opf = EpubArchive.parse(zip, opfEntry)
                    ?: return Removal("", "", 0, "The package file could not be read.", false)

                val opfBase = opfPath.substringBeforeLast('/', "")
                val spine = opf.getElementsByTagNameNS("*", "itemref")
                if (position !in 0 until spine.length) {
                    return Removal("", "", 0, "That chapter is not in this book.", false)
                }
                if (spine.length <= 1) {
                    return Removal("", "", 0, "This book has only one document; removing it would leave nothing to read.", false)
                }

                val target = spine.item(position) as? Element
                    ?: return Removal("", "", 0, "That chapter could not be identified.", false)
                val idref = target.getAttribute("idref")

                val items = opf.getElementsByTagNameNS("*", "item")
                var manifestItem: Element? = null
                for (index in 0 until items.length) {
                    val element = items.item(index) as? Element ?: continue
                    if (element.getAttribute("id") == idref) { manifestItem = element; break }
                }
                val manifest = manifestItem
                    ?: return Removal("", "", 0, "That chapter has no file of its own.", false)
                val href = EpubTextEditor.resolve(opfBase, Uri.decode(manifest.getAttribute("href").substringBefore('#')))

                // Titles before anything is deleted, for the message the reader sees.
                val title = runCatching { read(zip).firstOrNull { it.position == position }?.title }.getOrNull()
                    ?: href.substringAfterLast('/')

                target.parentNode?.removeChild(target)
                manifest.parentNode?.removeChild(manifest)

                var contents = 0
                val changed = mutableMapOf<String, ByteArray>()
                for (index in 0 until items.length) {
                    val element = items.item(index) as? Element ?: continue
                    val type = element.getAttribute("media-type")
                    val properties = element.getAttribute("properties")
                    val navHref = element.getAttribute("href").substringBefore('#')
                    if (navHref.isBlank()) continue
                    val path = EpubTextEditor.resolve(opfBase, Uri.decode(navHref))
                    val isNcx = type == "application/x-dtbncx+xml"
                    val isNav = type == "application/xhtml+xml" &&
                        (properties.contains("nav") || path.endsWith("nav.xhtml", true) || path.endsWith("nav.html", true))
                    if (!isNcx && !isNav) continue
                    val document = zip.getEntry(path)?.let { EpubArchive.parse(zip, it) } ?: continue
                    val base = path.substringBeforeLast('/', "")
                    val cleaned = if (isNcx) dropNcxEntries(document, base, href) else dropNavEntries(document, base, href)
                    if (cleaned > 0) {
                        contents += cleaned
                        changed[path] = EpubArchive.serialize(document)
                    }
                }

                changed[opfPath] = EpubArchive.serialize(opf)
                val out = File(work, "out.epub")
                EpubArchive.repack(zip, out, changed, removed = setOf(href))
                val write = EpubArchive.writeBack(context, uri, out)
                val written = write is EpubWriteResult.WrittenToFile
                Removal(
                    removedTitle = title,
                    removedHref = href,
                    contentsEntriesCleaned = contents,
                    message = if (written) {
                        val menu = when (contents) {
                            0 -> ""
                            1 -> " The contents entry for it was removed too."
                            else -> " $contents contents entries were removed too."
                        }
                        "Removed \"$title\".$menu"
                    } else {
                        "Removed \"$title\", but the book is read-only: the change was not saved."
                    },
                    succeeded = written
                )
            }
        } catch (e: Exception) {
            Removal("", "", 0, e.localizedMessage ?: "The book could not be rewritten.", false)
        } finally {
            work.deleteRecursively()
        }
    }

    /** Drops contents anchors pointing at the removed document; returns how many. */
    private fun dropNavEntries(document: org.w3c.dom.Document, base: String, target: String): Int {
        var removed = 0
        val anchors = document.getElementsByTagNameNS("*", "a")
        val doomed = mutableListOf<org.w3c.dom.Node>()
        for (index in 0 until anchors.length) {
            val anchor = anchors.item(index) as? Element ?: continue
            val href = anchor.getAttribute("href").substringBefore('#')
            if (href.isBlank()) continue
            if (EpubTextEditor.resolve(base, Uri.decode(href)) != target) continue
            doomed.add(anchor)
        }
        for (anchor in doomed) {
            // Take the list item with it, so an empty bullet is not left behind.
            val parent = anchor.parentNode
            val victim = if (parent != null && parent.nodeName.substringAfter(':').lowercase() == "li") parent else anchor
            victim.parentNode?.removeChild(victim)
            removed++
        }
        return removed
    }

    /** The same for an EPUB 2 navigation document: navPoint entries. */
    private fun dropNcxEntries(document: org.w3c.dom.Document, base: String, target: String): Int {
        var removed = 0
        val points = document.getElementsByTagNameNS("*", "navPoint")
        val doomed = mutableListOf<org.w3c.dom.Node>()
        for (index in 0 until points.length) {
            val point = points.item(index) as? Element ?: continue
            val content = point.getElementsByTagNameNS("*", "content").item(0) as? Element ?: continue
            val href = content.getAttribute("src").substringBefore('#')
            if (href.isBlank()) continue
            if (EpubTextEditor.resolve(base, Uri.decode(href)) != target) continue
            doomed.add(point)
        }
        for (point in doomed) {
            point.parentNode?.removeChild(point)
            removed++
        }
        return removed
    }

    data class Movement(
        val title: String,
        val message: String,
        val contentsReordered: Boolean,
        val succeeded: Boolean
    )

    /**
     * Moves one document to another place in the reading order.
     *
     * Only the spine order changes: no file is renamed or moved, so moving a
     * chapter back puts the book exactly as it was. The table of contents is
     * reordered too when it is a simple flat list of the same documents — the
     * common case — and left alone otherwise, because a nested contents list
     * carries structure that guessing would damage. The panel says which happened.
     */
    fun move(context: Context, uri: Uri, from: Int, to: Int): Movement {
        val failure = { message: String -> Movement("", message, false, false) }
        if (from == to) return failure("That is where it already is.")
        val work = File(context.cacheDir, "epub_move_${System.currentTimeMillis()}").apply { mkdirs() }
        return try {
            val source = File(work, "src.epub")
            context.contentResolver.openInputStream(uri)?.use { input -> source.outputStream().use { input.copyTo(it) } }
                ?: return failure("This book could not be read.")

            ZipFile(source).use { zip ->
                val opfPath = EpubArchive.opfPath(zip) ?: return failure("This book is not a readable EPUB.")
                val opfEntry = zip.getEntry(opfPath) ?: return failure("This book has no package file.")
                val opf = EpubArchive.parse(zip, opfEntry) ?: return failure("The package file could not be read.")

                val opfBase = opfPath.substringBeforeLast('/', "")
                val spine = opf.getElementsByTagNameNS("*", "itemref")
                if (from !in 0 until spine.length || to !in 0 until spine.length) {
                    return failure("That chapter is not in this book.")
                }
                val parent = spine.item(from).parentNode ?: return failure("This book's reading order could not be read.")
                val elements = (0 until spine.length).map { spine.item(it) }
                val title = runCatching {
                    val hrefs = manifestHrefs(opf, opfBase)
                    val idref = (elements[from] as? Element)?.getAttribute("idref")
                    val href = idref?.let { hrefs[it] }
                    contentsTitles(zip, opf, opfBase)[href] ?: href?.substringAfterLast('/')
                }.getOrNull() ?: "this chapter"

                val reordered = elements.toMutableList().apply { add(to, removeAt(from)) }
                for (element in elements) parent.removeChild(element)
                for (element in reordered) parent.appendChild(element)

                var contentsMoved = false
                val changed = mutableMapOf<String, ByteArray>()
                val order = reordered.mapNotNull { item ->
                    val idref = (item as? Element)?.getAttribute("idref") ?: return@mapNotNull null
                    manifestHrefs(opf, opfBase)[idref]
                }
                for (path in navDocuments(zip, opf, opfBase)) {
                    val document = zip.getEntry(path)?.let { EpubArchive.parse(zip, it) } ?: continue
                    if (reorderFlatContents(document, path.substringBeforeLast('/', ""), order)) {
                        contentsMoved = true
                        changed[path] = EpubArchive.serialize(document)
                    }
                }

                changed[opfPath] = EpubArchive.serialize(opf)
                val out = File(work, "out.epub")
                EpubArchive.repack(zip, out, changed)
                val written = EpubArchive.writeBack(context, uri, out) is EpubWriteResult.WrittenToFile
                Movement(
                    title = title,
                    message = when {
                        !written -> "Moved \"$title\", but the book is read-only: the change was not saved."
                        contentsMoved -> "Moved \"$title\" to position ${to + 1}. The contents list was reordered to match."
                        else -> "Moved \"$title\" to position ${to + 1}. The book's contents list keeps its own order."
                    },
                    contentsReordered = contentsMoved,
                    succeeded = written
                )
            }
        } catch (e: Exception) {
            failure(e.localizedMessage ?: "The book could not be rewritten.")
        } finally {
            work.deleteRecursively()
        }
    }

    private fun manifestHrefs(opf: org.w3c.dom.Document, opfBase: String): Map<String, String> {
        val hrefs = mutableMapOf<String, String>()
        val items = opf.getElementsByTagNameNS("*", "item")
        for (index in 0 until items.length) {
            val element = items.item(index) as? Element ?: continue
            val id = element.getAttribute("id").takeIf { it.isNotBlank() } ?: continue
            val href = element.getAttribute("href").substringBefore('#')
            if (href.isBlank()) continue
            hrefs[id] = EpubTextEditor.resolve(opfBase, Uri.decode(href))
        }
        return hrefs
    }

    private fun navDocuments(zip: ZipFile, opf: org.w3c.dom.Document, opfBase: String): List<String> {
        val paths = mutableListOf<String>()
        val items = opf.getElementsByTagNameNS("*", "item")
        for (index in 0 until items.length) {
            val element = items.item(index) as? Element ?: continue
            val type = element.getAttribute("media-type")
            val properties = element.getAttribute("properties")
            val href = element.getAttribute("href").substringBefore('#')
            if (href.isBlank()) continue
            val path = EpubTextEditor.resolve(opfBase, Uri.decode(href))
            val isNcx = type == "application/x-dtbncx+xml"
            val isNav = type == "application/xhtml+xml" &&
                (properties.contains("nav") || path.endsWith("nav.xhtml", true) || path.endsWith("nav.html", true))
            // NCX is left alone: its entries carry playOrder and nesting that are
            // easy to break and rarely read by modern readers anyway.
            if (isNav && !isNcx) paths.add(path)
        }
        return paths
    }

    /**
     * Reorders a flat contents list to match [order]. Returns false — changing
     * nothing — when the list is nested, or when it does not mention enough of the
     * documents to be reordered without guessing.
     */
    private fun reorderFlatContents(document: org.w3c.dom.Document, base: String, order: List<String>): Boolean {
        val positions = order.withIndex().associate { (index, href) -> href to index }
        val anchors = document.getElementsByTagNameNS("*", "a")
        val entries = mutableListOf<Pair<org.w3c.dom.Node, Int>>()
        var parent: org.w3c.dom.Node? = null
        var consistent = true
        for (index in 0 until anchors.length) {
            val anchor = anchors.item(index) as? Element ?: continue
            val href = anchor.getAttribute("href").substringBefore('#')
            if (href.isBlank()) continue
            val resolved = EpubTextEditor.resolve(base, Uri.decode(href))
            val position = positions[resolved] ?: continue
            val listItem = anchor.parentNode ?: continue
            if (listItem.nodeName.substringAfter(':').lowercase() != "li") continue
            val owner = listItem.parentNode ?: continue
            if (parent == null) parent = owner else if (parent !== owner) consistent = false
            entries.add(listItem to position)
        }
        val holder = parent ?: return false
        if (!consistent || entries.size < 2) return false
        if (entries.map { it.second } == entries.map { it.second }.sorted()) return false
        // Re-appending existing nodes moves them, which keeps their attributes and
        // children intact; anything in the list that is not a chapter stays where
        // it falls.
        for ((listItem, _) in entries.sortedBy { it.second }) holder.appendChild(listItem)
        return true
    }
}
