package com.example.myebookapp

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Writing an EPUB back to disk. Shared by everything that edits a book, so the
 * awkward parts — the mimetype entry having to be first and uncompressed, and a
 * read-only source having somewhere to go — exist in one place only.
 */
internal object EpubArchive {
    /**
     * Copies every entry of [src] into [out], substituting [changed] and skipping
     * [removed]. The mimetype entry is written first and stored, as the format
     * requires; a reader that finds it compressed may refuse the book.
     */
    fun repack(src: ZipFile, out: File, changed: Map<String, ByteArray> = emptyMap(), removed: Set<String> = emptySet()) {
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
                if (original.name == "mimetype" || original.name in removed) continue
                zip.putNextEntry(ZipEntry(original.name))
                val replacement = changed[original.name]
                if (replacement != null) zip.write(replacement)
                else src.getInputStream(original).use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    fun writeBack(context: Context, uri: Uri, file: File): EpubWriteResult = try {
        context.contentResolver.openOutputStream(uri, "wt")?.use { output ->
            file.inputStream().use { it.copyTo(output) }
        }
        EpubWriteResult.WrittenToFile
    } catch (e: Exception) {
        EpubWriteResult.ReadOnlyFallback(e.localizedMessage ?: "Read-only")
    }

    fun parse(zip: ZipFile, entry: ZipEntry): org.w3c.dom.Document? = runCatching {
        val bytes = zip.getInputStream(entry).readBytes()
        builder().parse(bytes.inputStream())
    }.getOrNull()

    fun parse(bytes: ByteArray): org.w3c.dom.Document? = runCatching {
        builder().parse(bytes.inputStream())
    }.getOrNull()

    fun builder() = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        isExpandEntityReferences = false
    }.newDocumentBuilder()

    fun serialize(document: org.w3c.dom.Document): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val transformer = javax.xml.transform.TransformerFactory.newInstance().newTransformer().apply {
            setOutputProperty(javax.xml.transform.OutputKeys.ENCODING, "UTF-8")
            setOutputProperty(javax.xml.transform.OutputKeys.OMIT_XML_DECLARATION, "no")
            setOutputProperty(javax.xml.transform.OutputKeys.METHOD, "xml")
        }
        transformer.transform(javax.xml.transform.dom.DOMSource(document), javax.xml.transform.stream.StreamResult(out))
        return out.toByteArray()
    }

    fun opfPath(zip: ZipFile): String? {
        val container = zip.getEntry("META-INF/container.xml") ?: return null
        val document = parse(zip, container) ?: return null
        val rootFile = document.getElementsByTagNameNS("*", "rootfile").item(0) as? org.w3c.dom.Element
        return rootFile?.getAttribute("full-path")?.takeIf { it.isNotBlank() }
    }
}
