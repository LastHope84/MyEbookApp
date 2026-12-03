package com.example.myebookapp

import android.content.Context
import android.net.Uri
import android.util.LruCache
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min

data class PdfWord(
    val text: String,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float
)

data class PdfMatch(val range: IntRange, val snippet: String)

class PdfPageText(
    val pageWidth: Float,
    val pageHeight: Float,
    val words: List<PdfWord>
) {
    val text: String
    val wordStarts: IntArray
    val wordEnds: IntArray

    init {
        val builder = StringBuilder()
        val starts = IntArray(words.size)
        val ends = IntArray(words.size)
        words.forEachIndexed { index, word ->
            if (builder.isNotEmpty()) builder.append(' ')
            starts[index] = builder.length
            builder.append(word.text)
            ends[index] = builder.length
        }
        text = builder.toString()
        wordStarts = starts
        wordEnds = ends
    }

    fun wordText(index: Int): String = words.getOrNull(index)?.text ?: ""

    fun textForRange(range: IntRange): String {
        if (words.isEmpty()) return ""
        val first = range.first.coerceIn(0, words.lastIndex)
        val last = range.last.coerceIn(first, words.lastIndex)
        return text.substring(wordStarts[first], wordEnds[last])
    }

    fun sentenceRangeFor(wordIndex: Int): IntRange {
        if (words.isEmpty()) return 0..0
        val index = wordIndex.coerceIn(0, words.lastIndex)
        val offset = wordStarts[index]
        var start = offset
        while (start > 0) {
            val ch = text[start - 1]
            if (ch == '.' || ch == '!' || ch == '?' || ch == '…' || ch == '\n') break
            start--
        }
        var end = offset
        while (end < text.length) {
            val ch = text[end]
            end++
            if (ch == '.' || ch == '!' || ch == '?' || ch == '…' || ch == '\n') break
        }
        return wordRangeForOffsets(start, end) ?: (index..index)
    }

    fun wordRangeForOffsets(start: Int, end: Int): IntRange? {
        if (words.isEmpty() || end <= start) return null
        var first = -1
        var last = -1
        for (i in words.indices) {
            if (wordEnds[i] <= start) continue
            if (wordStarts[i] >= end) break
            if (first < 0) first = i
            last = i
        }
        return if (first in 0..last) first..last else null
    }

    fun findMatches(query: String, limit: Int = 60): List<PdfMatch> {
        val needle = query.trim()
        if (needle.isEmpty()) return emptyList()
        val haystack = text.lowercase()
        val target = needle.lowercase()
        val out = mutableListOf<PdfMatch>()
        var from = 0
        while (out.size < limit) {
            val at = haystack.indexOf(target, from)
            if (at < 0) break
            val range = wordRangeForOffsets(at, at + target.length)
            if (range != null) {
                val snippetStart = (at - 32).coerceAtLeast(0)
                val snippetEnd = (at + target.length + 32).coerceAtMost(text.length)
                out.add(PdfMatch(range, text.substring(snippetStart, snippetEnd).trim()))
            }
            from = at + target.length.coerceAtLeast(1)
        }
        return out
    }
}

/**
 * Extracts word positions with PDFBox. Rendering stays with the native PdfRenderer;
 * this is only the selectable/searchable text layer. PDFBox is single-threaded,
 * so every document call runs on one dedicated thread.
 */
class PdfTextSource private constructor(
    private val document: PDDocument,
    private val executor: ExecutorService,
    private val dispatcher: ExecutorCoroutineDispatcher,
    val pageCount: Int
) : Closeable {
    private val cache = LruCache<Int, PdfPageText>(16)

    // A PDF can name its own pages: front matter in roman numerals, an appendix
    // as "A98". Absent or unreadable labels simply mean plain page numbers.
    // getLabelsByPageIndices() is the 2.0 API: one entry per page, or null when
    // the PDF declares no /PageLabels tree at all.
    private val pageLabels: Array<String>? = runCatching {
        document.documentCatalog?.pageLabels?.labelsByPageIndices
    }.getOrNull()

    /** Reverse lookup, so typing "A98" in the page picker lands on the right page. */
    suspend fun pageForLabel(label: String): Int? = withContext(dispatcher) {
        val wanted = label.trim()
        if (wanted.isEmpty()) return@withContext null
        runCatching {
            document.documentCatalog?.pageLabels?.pageIndicesByLabels
                ?.entries?.firstOrNull { it.key.equals(wanted, ignoreCase = true) }?.value
        }.getOrNull()
    }

    /** The book's own label for this page, when it declares one. */
    suspend fun label(index: Int): String? = withContext(dispatcher) {
        pageLabels?.getOrNull(index)?.trim()?.takeIf { it.isNotEmpty() }
    }

    suspend fun page(index: Int): PdfPageText? = withContext(dispatcher) {
        if (index !in 0 until pageCount) return@withContext null
        cache.get(index)?.let { return@withContext it }
        runCatching { extract(index) }.getOrNull()?.also { cache.put(index, it) }
    }

    private fun extract(index: Int): PdfPageText {
        val page = document.getPage(index)
        val rotation = ((page.rotation % 360) + 360) % 360
        val box = page.cropBox ?: page.mediaBox
        val baseWidth = box.width
        val baseHeight = box.height
        val words = mutableListOf<PdfWord>()

        val stripper = object : PDFTextStripper() {
            override fun writeString(text: String, textPositions: List<TextPosition>) {
                val value = text.trim()
                if (value.isEmpty() || textPositions.isEmpty()) return

                // Plenty of PDFs draw a line as one run with no space characters
                // at all: the words are separated only by small gaps. PDFBox then
                // reports the whole line as a single "word", which made a long
                // press select a line instead of the word under the finger. Split
                // the run again wherever the gap is wide enough to be a space.
                val pieces = splitOnVisualGaps(textPositions)
                var added = 0
                if (pieces.size > 1 && glyphsAgreeWithText(pieces, value)) {
                    for (run in pieces) {
                        val runText = run.joinToString("") { it.unicode }.trim()
                        if (runText.isEmpty()) continue
                        addWord(runText, run)
                        added++
                    }
                }
                // Otherwise keep PDFBox's own text as one word, as before.
                if (added == 0) addWord(value, textPositions)
            }

            /**
             * The split is only worth doing if the glyphs spell what PDFBox said
             * they did. An exact match is not required: ligatures and soft
             * hyphens come back spelled differently, and refusing those would
             * throw away a good split. Unmapped glyphs — which would surface as
             * replacement or null characters — still send us back to the
             * stripper's own text.
             */
            fun glyphsAgreeWithText(pieces: List<List<TextPosition>>, value: String): Boolean {
                val glyphText = pieces.joinToString("") { run -> run.joinToString("") { it.unicode } }
                if (glyphText.any { it == '\uFFFD' || it == '\u0000' }) return false
                fun key(input: String) = input.filterNot { it.isWhitespace() || it == '\u00AD' }
                val glyphKey = key(glyphText)
                val textKey = key(value)
                if (glyphKey.isEmpty() || textKey.isEmpty()) return false
                if (glyphKey == textKey) return true
                val ratio = glyphKey.length.toFloat() / textKey.length
                return ratio in 0.8f..1.25f
            }

            fun addWord(value: String, textPositions: List<TextPosition>) {
                var left = Float.MAX_VALUE
                var top = Float.MAX_VALUE
                var right = -Float.MAX_VALUE
                var bottom = -Float.MAX_VALUE
                for (position in textPositions) {
                    val width = position.widthDirAdj
                    val height = position.heightDir
                    if (width <= 0f && height <= 0f) continue
                    val x = position.xDirAdj
                    // yDirAdj is the baseline; the glyph box sits mostly above it.
                    val baseline = position.yDirAdj
                    left = min(left, x)
                    top = min(top, baseline - height * 0.85f)
                    right = max(right, x + width)
                    bottom = max(bottom, baseline + height * 0.15f)
                }
                if (left == Float.MAX_VALUE) return
                words.add(
                    PdfWord(
                        text = value,
                        x = left,
                        y = top,
                        width = (right - left).coerceAtLeast(1f),
                        height = (bottom - top).coerceAtLeast(1f)
                    )
                )
            }
        }
        stripper.sortByPosition = true
        stripper.startPage = index + 1
        stripper.endPage = index + 1
        stripper.getText(document)

        val rotated = words.map { rotate(it, rotation, baseWidth, baseHeight) }
        val displayWidth = if (rotation == 90 || rotation == 270) baseHeight else baseWidth
        val displayHeight = if (rotation == 90 || rotation == 270) baseWidth else baseHeight
        return PdfPageText(displayWidth, displayHeight, rotated)
    }

    /**
     * Splits one PDFBox "word" into the words actually on the page, using the
     * gaps between glyphs rather than space characters.
     *
     * The width of a space is deliberately not used. A font in a PDF may declare
     * any width at all for its space glyph, and a file declaring a wide one — or
     * none, which PDFBox then replaces with half a character — sets the bar above
     * a real word gap, so nothing splits and a phrase arrives as a single word.
     * The threshold is a fraction of the text height instead: a space is roughly a
     * quarter of it, kerning well under a tenth.
     *
     * Tightly justified text can squeeze a space below that, so two narrower
     * thresholds are tried in turn. Each candidate is checked against the result:
     * if it breaks the run into single letters, it was letter spacing, not words,
     * and the next candidate is tried. A run that never splits sensibly is left
     * whole, which is what the reader saw before any of this existed.
     */
    private fun splitOnVisualGaps(positions: List<TextPosition>): List<List<TextPosition>> {
        if (positions.size < 2) return listOf(positions)
        val height = medianHeight(positions)
        if (height <= 0f) return listOf(positions)
        val candidates = listOf(adaptiveThreshold(positions, height), height * 0.09f, height * 0.06f)
        for (threshold in candidates) {
            val runs = splitAt(positions, threshold)
            if (runs.size < 2) continue
            // A piece of one character is a letter, not a word. Single-letter
            // words do occur, so a minority of them is fine; a majority means
            // the threshold cut between letters and this candidate is wrong.
            val single = runs.count { run -> run.sumOf { it.unicode.length } <= 1 }
            if (single * 2 <= runs.size) return runs
        }
        return listOf(positions)
    }

    private fun splitAt(positions: List<TextPosition>, threshold: Float): List<List<TextPosition>> {
        val runs = mutableListOf<List<TextPosition>>()
        var current = mutableListOf<TextPosition>()
        var previous: TextPosition? = null
        for (position in positions) {
            val prev = previous
            if (prev != null && isWordGap(prev, position, threshold)) {
                if (current.isNotEmpty()) runs.add(current)
                current = mutableListOf()
            }
            current.add(position)
            previous = position
        }
        if (current.isNotEmpty()) runs.add(current)
        return runs
    }

    private fun medianHeight(positions: List<TextPosition>): Float {
        val heights = positions.map { it.heightDir }.filter { it > 0f }.sorted()
        if (heights.isEmpty()) return 0f
        return heights[heights.size / 2]
    }

    /**
     * Looks for the clear jump between the gaps inside words and the gaps between
     * them. Word spaces are several times wider than anything inside a word, so
     * the widest ratio in the sorted gaps marks the boundary.
     */
    private fun adaptiveThreshold(positions: List<TextPosition>, height: Float): Float {
        val fallback = height * 0.12f
        val gaps = positions.zipWithNext { previous, next ->
            next.xDirAdj - (previous.xDirAdj + previous.widthDirAdj)
        }.filter { it > height * 0.02f }.sorted()
        if (gaps.size < 4) return fallback
        var bestRatio = 0f
        var at = -1
        for (index in 1 until gaps.size) {
            val ratio = gaps[index] / gaps[index - 1]
            if (ratio > bestRatio) {
                bestRatio = ratio
                at = index
            }
        }
        if (at < 2 || gaps.size - at < 2 || bestRatio < 1.8f) return fallback
        return (gaps[at - 1] + gaps[at]) / 2f
    }

    private fun isWordGap(prev: TextPosition, next: TextPosition, threshold: Float): Boolean {
        val height = prev.heightDir.takeIf { it > 0f } ?: return false
        // A wrapped or repositioned line starts well away from where the last
        // glyph ended; that is always a break, never a space inside a word.
        val gap = next.xDirAdj - (prev.xDirAdj + prev.widthDirAdj)
        if (gap < -height * 0.6f) return true
        if (gap > threshold) return true
        // Same line but the baseline moved by more than a fraction of the text
        // height: superscripts and subscripts stay, a new line does not.
        return kotlin.math.abs(next.yDirAdj - prev.yDirAdj) > height * 0.5f
    }

    private fun rotate(word: PdfWord, rotation: Int, pageWidth: Float, pageHeight: Float): PdfWord =
        when (rotation) {
            90 -> PdfWord(word.text, pageHeight - (word.y + word.height), word.x, word.height, word.width)
            180 -> PdfWord(
                word.text,
                pageWidth - (word.x + word.width),
                pageHeight - (word.y + word.height),
                word.width,
                word.height
            )
            270 -> PdfWord(word.text, word.y, pageWidth - (word.x + word.width), word.height, word.width)
            else -> word
        }

    override fun close() {
        runCatching {
            executor.submit { runCatching { document.close() } }.get(3, TimeUnit.SECONDS)
        }
        runCatching { dispatcher.close() }
    }

    companion object {
        suspend fun open(
            context: Context,
            uriString: String,
            fileSize: Long,
            lastModified: Long
        ): PdfTextSource {
            val executor = Executors.newSingleThreadExecutor { runnable -> Thread(runnable, "pdf-text") }
            val dispatcher = executor.asCoroutineDispatcher()
            return withContext(dispatcher) {
                try {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    val file = textFile(context, uriString, fileSize, lastModified)
                    val tempDir = File(context.cacheDir, "pdfbox").apply { mkdirs() }
                    val document = PDDocument.load(
                        file,
                        MemoryUsageSetting.setupMixed(32L * 1024 * 1024).setTempDir(tempDir)
                    )
                    PdfTextSource(document, executor, dispatcher, document.numberOfPages)
                } catch (e: CancellationException) {
                    runCatching { dispatcher.close() }
                    throw e
                } catch (e: Exception) {
                    runCatching { dispatcher.close() }
                    throw IllegalStateException("This PDF has no readable text layer.", e)
                }
            }
        }

        internal fun textFile(
            context: Context,
            uriString: String,
            fileSize: Long,
            lastModified: Long
        ): File {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                val direct = uri.path?.let { File(it) }
                if (direct != null && direct.isFile) return direct
            }
            val (size, modified) = queryDocumentVersion(context, uri, fileSize, lastModified)
            return cachedDocumentCopy(context, uriString, size, modified, "pdfs", "pdf")
        }
    }
}
