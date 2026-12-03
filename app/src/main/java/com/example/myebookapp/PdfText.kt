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
    val height: Float,
    /** Gap measurements for a suspiciously long "word"; written to the activity log. */
    val debug: String? = null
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
                if (pieces.size > 1) {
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
                        height = (bottom - top).coerceAtLeast(1f),
                        debug = if (value.length > 25) gapReport(textPositions) else null
                    )
                )
            }

            /**
             * What the gaps in this run actually look like. A selection that still
             * swallows a phrase can then be reported from the device instead of
             * guessed at: the numbers say whether the split was never attempted or
             * was rejected for producing letters.
             */
            fun gapReport(positions: List<TextPosition>): String {
                val heights = positions.map { it.heightDir }.filter { it > 0f }.sorted()
                val height = heights.getOrNull(heights.size / 2) ?: 0f
                val gaps = positions.zipWithNext { a, b -> b.xDirAdj - (a.xDirAdj + a.widthDirAdj) }
                    .filter { it > 0f && it.isFinite() }
                    .sorted()
                if (gaps.isEmpty() || height <= 0f) return "chars=${positions.size} height=$height gaps=none"
                val min = gaps.first()
                val median = gaps[gaps.size / 2]
                val max = gaps.last()
                return "chars=${positions.size} height=%.2f gaps=%.2f/%.2f/%.2f n=%d"
                    .format(height, min, median, max, gaps.size)
            }
        }
        stripper.sortByPosition = true
        stripper.startPage = index + 1
        stripper.endPage = index + 1
        stripper.getText(document)

        val rotated = words.map { rotate(it, rotation, baseWidth, baseHeight) }
        val displayWidth = if (rotation == 90 || rotation == 270) baseHeight else baseWidth
        val displayHeight = if (rotation == 90 || rotation == 270) baseWidth else baseHeight
        // PDFBox sorts a page by height and then by width, which reads a
        // two-column page row by row: the end of the left column is followed by
        // the start of the right one at the same height. Selections and quotes
        // work on word order, so a phrase in the left column picked up stray
        // words from the right. Put the words back into reading order first.
        return PdfPageText(displayWidth, displayHeight, orderByColumns(rotated, displayWidth))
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
    /**
     * Splits on the space glyphs themselves, which is exact and needs no
     * threshold. PDFBox only ever separates words by guessing at gaps — a space
     * character is simply appended to the current word — so when a line's spaces
     * are real glyphs carrying their own width, the guessed gaps are almost zero
     * and nothing separates. The glyph is right there in the run, so use it.
     */
    private fun splitOnSpaceGlyphs(positions: List<TextPosition>): List<List<TextPosition>> {
        val pieces = mutableListOf<List<TextPosition>>()
        var current = mutableListOf<TextPosition>()
        for (position in positions) {
            if (isSpaceGlyph(position)) {
                if (current.isNotEmpty()) pieces.add(current)
                current = mutableListOf()
            } else {
                current.add(position)
            }
        }
        if (current.isNotEmpty()) pieces.add(current)
        return if (pieces.isEmpty()) listOf(positions) else pieces
    }

    /**
     * A glyph that only exists to separate words. Non-breaking spaces matter most
     * here: Java does not treat them as whitespace, and neither the stripper nor
     * this app would otherwise notice them.
     */
    private fun isSpaceGlyph(position: TextPosition): Boolean {
        val text = position.unicode
        if (text.isEmpty()) return false
        return text.all { char ->
            char == ' ' || char == '\u00A0' || char == '\u2007' || char == '\u202F' ||
                char == '\u2009' || char == '\u200A' || char == '\u200B' ||
                char == '\u2028' || char == '\u2029' || char == '\t' || char == '\n'
        }
    }

    private fun splitOnVisualGaps(positions: List<TextPosition>): List<List<TextPosition>> {
        if (positions.size < 2) return listOf(positions)
        // Space glyphs first: exact, and they survive any threshold.
        val bySpace = splitOnSpaceGlyphs(positions)
        if (bySpace.size > 1) return bySpace.flatMap { piece -> splitOnGuessedGaps(piece) }
        return splitOnGuessedGaps(positions)
    }

    private fun splitOnGuessedGaps(positions: List<TextPosition>): List<List<TextPosition>> {
        if (positions.size < 2) return listOf(positions)
        // Unmapped glyphs would come back as replacement or null characters; the
        // stripper's own text is the trustworthy source then, so do not split.
        if (positions.any { it.unicode.any { c -> c == '\uFFFD' || c == '\u0000' } }) {
            return listOf(positions)
        }
        val height = medianHeight(positions)
        if (height <= 0f) return listOf(positions)
        // Widest first: the most conservative threshold that still yields words
        // wins, so a file whose letters are widely spaced is not chopped up
        // before a narrower threshold has a chance to separate only its words.
        val candidates = listOf(
            adaptiveThreshold(positions, height),
            height * 0.09f,
            height * 0.07f,
            height * 0.05f,
            height * 0.035f,
            height * 0.025f
        )
        for (threshold in candidates) {
            val runs = splitAt(positions, threshold)
            if (runs.size < 2) continue
            if (looksLikeWords(runs)) return runs
        }
        return listOf(positions)
    }

    /**
     * Whether a candidate split produced words rather than letters. A majority of
     * single-character pieces means the threshold cut inside words; a median
     * piece of one character says the same thing when there are few pieces.
     */
    private fun looksLikeWords(runs: List<List<TextPosition>>): Boolean {
        val lengths = runs.map { run -> run.sumOf { it.unicode.length } }.sorted()
        val single = lengths.count { it <= 1 }
        if (single * 2 > runs.size) return false
        return lengths[lengths.size / 2] >= 2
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

/**
 * Reorders a page's words so a two- or three-column layout reads one column at a
 * time, top to bottom, instead of row by row across the whole page.
 *
 * Columns are found from the words themselves: a column gutter is a vertical
 * band that no ordinary word crosses. Wide words — a title spanning both
 * columns, a figure caption — are ignored while looking for gutters and are then
 * placed by their left edge, which keeps a spanning title at the top of the
 * first column. Anything ambiguous leaves the page exactly as it was.
 */
internal fun orderByColumns(words: List<PdfWord>, pageWidth: Float): List<PdfWord> {
    if (words.size < 12 || pageWidth <= 0f) return words
    val bins = 200
    val binWidth = pageWidth / bins
    val narrow = words.filter { it.width < pageWidth * 0.3f }
    if (narrow.size < 10) return words

    val crossings = IntArray(bins)
    for (word in narrow) {
        val first = (word.x / binWidth).toInt().coerceIn(0, bins - 1)
        val last = ((word.x + word.width) / binWidth).toInt().coerceIn(0, bins - 1)
        for (bin in first..last) crossings[bin]++
    }

    // A gutter may be crossed by the odd word without stopping being a gutter.
    val tolerance = max(1, (narrow.size * 0.01f).toInt())
    val minimumGutter = max(4, (bins * 0.02f).toInt())
    val gutters = mutableListOf<IntRange>()
    var start = -1
    for (bin in 0..bins) {
        val empty = bin < bins && crossings[bin] <= tolerance
        if (empty && start < 0) start = bin
        if (!empty && start >= 0) {
            // A gutter touching the page edge is a margin, not a column break.
            if (start > 0 && bin < bins && bin - start >= minimumGutter) gutters.add(start until bin)
            start = -1
        }
    }
    if (gutters.isEmpty() || gutters.size > 3) return words

    val boundaries = gutters.map { (it.first + it.last) / 2f * binWidth }
    fun columnOf(word: PdfWord): Int = boundaries.count { word.x > it }
    val columnCount = boundaries.size + 1
    val ordered = words.sortedWith(
        compareBy<PdfWord> { columnOf(it) }.thenBy { it.y }.thenBy { it.x }
    )
    // Every column has to hold a real share of the text, or this was a figure or
    // an indent rather than a column layout.
    val sizes = IntArray(columnCount)
    for (word in ordered) sizes[columnOf(word)]++
    val smallest = sizes.min()
    if (smallest < (words.size * 0.12f).toInt().coerceAtLeast(1)) return words
    return ordered
}
