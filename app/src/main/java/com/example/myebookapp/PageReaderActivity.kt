package com.example.myebookapp

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class PageReaderActivity : FragmentActivity() {
    companion object {
        // Saves must finish even when the reader is closing.
        private val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    private data class OpenedDocument(
        val book: BookEntity,
        val source: PagedImageSource,
        val text: PdfTextSource?,
        val start: Int
    )

    private val loading = mutableStateOf(true)
    private val loadError = mutableStateOf<String?>(null)
    private var book: BookEntity? = null
    private var source: PagedImageSource? = null
    private var textSource: PdfTextSource? = null
    private var loader: PageLoader? = null
    private var pageCount = 0
    private var startPage = 0
    private var requestedPage = -1
    private var currentPage = 0
    private var lastSavedPage = -1
    private val dao by lazy { AppDatabase.getInstance(this).bookDao() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.statusBarColor = android.graphics.Color.BLACK
        @Suppress("DEPRECATION")
        window.navigationBarColor = android.graphics.Color.BLACK
        window.decorView.setBackgroundColor(android.graphics.Color.BLACK)

        val uriString = intent.getStringExtra("book_uri")
        requestedPage = intent.getIntExtra("book_page", -1)
        if (uriString.isNullOrBlank()) {
            loadError.value = "No document was selected."
            loading.value = false
        } else {
            openDocument(uriString)
        }

        setContent {
            MyEbookTheme(mode = AppThemeMode.DARK, amoledDark = true, forceDark = true) {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    val error = loadError.value
                    val pageLoader = loader
                    when {
                        loading.value -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                            CircularProgressIndicator(color = Color.White)
                        }
                        error != null -> ErrorScreen(error) { finish() }
                        pageLoader != null && pageCount > 0 -> PageReaderScreen(
                            title = book?.title ?: "Document",
                            pageCount = pageCount,
                            startPage = startPage,
                            loader = pageLoader,
                            textSource = textSource,
                            language = book?.language ?: "Unknown",
                            initialRtl = ThemePrefs.isComicRtl(this@PageReaderActivity),
                            book = book,
                            onRtlChange = { ThemePrefs.saveComicRtl(this@PageReaderActivity, it) },
                            onPageSettled = {
                                currentPage = it
                                savePage(it)
                            },
                            onSaveQuote = { text, page, start, end, color -> saveQuote(text, page, start, end, color) },
                            onSaveBookmark = { page -> saveBookmark(page) },
                            onBack = { finish() }
                        )
                    }
                }
            }
        }
    }

    private fun openDocument(uriString: String) {
        lifecycleScope.launch {
            val result: Result<OpenedDocument> = withContext(Dispatchers.IO) {
                try {
                    val stored = dao.getByUri(uriString)
                        ?: throw IllegalStateException("This document is not in the library anymore.")
                    val opened: PagedImageSource = when (stored.format) {
                        "PDF" -> PdfPageSource.open(
                            this@PageReaderActivity, uriString, stored.fileSize, stored.lastModified
                        )
                        "CBR" -> if (ArchiveSniffer.kind(this@PageReaderActivity, uriString) == "ZIP") {
                            ComicPageSource.open(
                                this@PageReaderActivity, uriString, stored.fileSize, stored.lastModified
                            )
                        } else {
                            CbrPageSource.open(
                                this@PageReaderActivity, uriString, stored.fileSize, stored.lastModified
                            )
                        }
                        else -> ComicPageSource.open(
                            this@PageReaderActivity, uriString, stored.fileSize, stored.lastModified
                        )
                    }
                    val text = if (stored.format == "PDF") {
                        try {
                            PdfTextSource.open(
                                this@PageReaderActivity, uriString, stored.fileSize, stored.lastModified
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            null
                        }
                    } else null
                    val saved = stored.lastLocatorJson?.let {
                        runCatching { JSONObject(it).optInt("page", -1) }.getOrNull()
                    } ?: -1
                    val total = opened.pageCount
                    if (total <= 0) {
                        text?.close()
                        opened.close()
                        throw IllegalStateException("This document has no readable pages.")
                    }
                    val start = when {
                        requestedPage in 0 until total -> requestedPage
                        saved in 0 until total -> saved
                        stored.progressPercent > 0.0 -> ((stored.progressPercent * total).toInt() - 1).coerceIn(0, total - 1)
                        else -> 0
                    }
                    val now = System.currentTimeMillis()
                    dao.touchOpened(uriString, now)
                    dao.markStarted(uriString)
                    Result.success(OpenedDocument(stored, opened, text, start))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
            result.onSuccess { opened ->
                if (isFinishing || isDestroyed) {
                    opened.source.close()
                    opened.text?.close()
                    return@onSuccess
                }
                book = opened.book
                source = opened.source
                textSource = opened.text
                pageCount = opened.source.pageCount
                startPage = opened.start
                currentPage = opened.start
                val metrics = resources.displayMetrics
                loader = PageLoader(opened.source, metrics.widthPixels, metrics.heightPixels)
                loading.value = false
            }.onFailure { error ->
                loadError.value = error.localizedMessage ?: "Could not open this document."
                loading.value = false
            }
        }
    }

    private var readingSessionId: Long? = null
    private var readingSessionStart = 0L

    private fun startReadingSession() {
        val stored = book ?: return
        if (readingSessionId != null) return
        val start = System.currentTimeMillis()
        readingSessionStart = start
        saveScope.launch {
            readingSessionId = withContext(Dispatchers.IO) {
                dao.insertReadingSession(ReadingSessionEntity(bookId = stored.id, startedAt = start, endedAt = start))
            }
        }
    }

    private fun closeReadingSession() {
        val id = readingSessionId ?: return
        val start = readingSessionStart
        readingSessionId = null
        val end = System.currentTimeMillis()
        saveScope.launch {
            withContext(Dispatchers.IO) {
                if (end - start < 30_000L) dao.deleteReadingSession(id)
                else dao.closeReadingSession(id, start, end)
            }
        }
    }

    private fun savePage(index: Int) {
        val stored = book ?: return
        val total = pageCount
        if (total == 0 || index !in 0 until total || index == lastSavedPage) return
        lastSavedPage = index
        val percent = (index + 1).toDouble() / total
        val locator = JSONObject().put("page", index).toString()
        val uri = stored.uriString
        saveScope.launch {
            dao.updateReadingPosition(uri, locator, percent, System.currentTimeMillis())
            if (index == total - 1) dao.markFinished(uri)
        }
    }

    private fun saveBookmark(pageIndex: Int) {
        val stored = book ?: return
        saveScope.launch {
            dao.insertBookmark(
                BookmarkEntity(
                    bookId = stored.id,
                    pageIndex = pageIndex,
                    label = "Page ${pageIndex + 1}"
                )
            )
            withContext(Dispatchers.Main) {
                Toast.makeText(this@PageReaderActivity, "Bookmark saved", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun saveQuote(
        raw: String,
        pageIndex: Int,
        startWord: Int = -1,
        endWord: Int = -1,
        color: String? = null
    ) {
        val stored = book ?: return
        val text = QuoteText.normalize(raw) ?: return
        saveScope.launch {
            val locator = if (startWord >= 0 && endWord >= startWord) {
                JSONObject().put("page", pageIndex).put("start", startWord).put("end", endWord).toString()
            } else null
            val message = withContext(Dispatchers.IO) {
                val existing = locator?.let { candidate ->
                    dao.getQuotesForBookOnce(stored.id)
                        .firstOrNull { QuoteIdentity.samePassage(it.locatorJson, candidate) }
                }
                if (existing != null) {
                    dao.setQuoteColor(existing.id, color ?: HighlightColor.YELLOW.name)
                    "Colour updated"
                } else {
                    dao.insertQuote(
                        QuoteEntity(
                            bookId = stored.id,
                            text = text,
                            pageIndex = pageIndex,
                            label = "Page ${pageIndex + 1}",
                            // Word indices let the reader draw the passage back onto the page.
                            locatorJson = locator,
                            highlightColor = color ?: HighlightColor.YELLOW.name
                        )
                    )
                    "Highlight saved"
                }
            }
            withContext(Dispatchers.Main) {
                Toast.makeText(this@PageReaderActivity, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        startReadingSession()
    }

    override fun onPause() {
        closeReadingSession()
        savePage(currentPage)
        super.onPause()
    }

    override fun onDestroy() {
        source?.close()
        textSource?.close()
        loader?.clear()
        super.onDestroy()
    }
}

/** Where a saved PDF passage sits on the page, and the colour it asked for. */
private data class PdfHighlight(val page: Int, val range: IntRange, val tint: Int)

/** A saved quote's word range, when it was made from a text selection. */
private fun quoteHighlight(quote: QuoteEntity): PdfHighlight? {
    val raw = quote.locatorJson ?: return null
    val json = runCatching { JSONObject(raw) }.getOrNull() ?: return null
    if (!json.has("start") || !json.has("end")) return null
    val page = json.optInt("page", quote.pageIndex ?: -1)
    val start = json.optInt("start", -1)
    val end = json.optInt("end", -1)
    if (page < 0 || start < 0 || end < start) return null
    return PdfHighlight(page, start..end, HighlightColor.tintOf(quote.highlightColor))
}

private data class PendingPdfQuote(val text: String, val page: Int, val startWord: Int, val endWord: Int)

private data class PdfSelection(
    val pageIndex: Int,
    val startWord: Int,
    val endWord: Int,
    val text: String,
    /** The word that was long-pressed. A drag stretches the range from here. */
    val anchor: Int = startWord
)

private data class PdfSearchResult(val page: Int, val snippet: String)

/** What a drag is currently moving: a handle, or the selection as a whole. */
private enum class PdfDragMode { None, Start, End, Anchor }

private sealed class PageState {
    object Loading : PageState()
    class Ready(val bitmap: Bitmap) : PageState()
    object Failed : PageState()
}

@Composable
private fun PageReaderScreen(
    title: String,
    pageCount: Int,
    startPage: Int,
    loader: PageLoader,
    textSource: PdfTextSource?,
    language: String,
    initialRtl: Boolean,
    book: BookEntity?,
    onRtlChange: (Boolean) -> Unit,
    onPageSettled: (Int) -> Unit,
    onSaveQuote: (String, Int, Int, Int, String?) -> Unit,
    onSaveBookmark: (Int) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context.findFragmentActivity()
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    var rtl by remember { mutableStateOf(initialRtl) }
    var chromeVisible by remember { mutableStateOf(true) }
    // Any interaction restarts the clock, so the bars leave when reading resumes.
    var chromeTick by remember { mutableIntStateOf(0) }
    // While the slider is being dragged the controls must stay: the drag is
    // changing pages, and a page change is what normally puts them away.
    var sliderDragging by remember { mutableStateOf(false) }
    // Moves made by the slider are not reading turns: they should not put the
    // controls away the instant the finger lifts.
    var lastSeekAt by remember { mutableLongStateOf(0L) }
    var zoomed by remember { mutableStateOf(false) }
    var selection by remember { mutableStateOf<PdfSelection?>(null) }
    var currentText by remember { mutableStateOf<PdfPageText?>(null) }
    var speechState by remember { mutableStateOf(TtsState.IDLE) }
    var speechRange by remember { mutableStateOf<IntRange?>(null) }
    var autoAdvance by remember { mutableStateOf(false) }
    var selectionSpeech by remember { mutableStateOf(false) }
    var showQuotes by remember { mutableStateOf(false) }
    var showBookmarks by remember { mutableStateOf(false) }
    var showPagePicker by remember { mutableStateOf(false) }
    var pageLabel by remember { mutableStateOf<String?>(null) }
    var pendingQuote by remember { mutableStateOf<PendingPdfQuote?>(null) }
    val pageQuotes by remember(book?.id) {
        AppDatabase.getInstance(context).bookDao().observeQuotes(book?.id ?: -1L)
    }.collectAsState(initial = emptyList())
    val highlightsByPage = remember(pageQuotes) {
        pageQuotes.mapNotNull { quoteHighlight(it) }.groupBy({ it.page }, { it })
    }
    val bookmarks by remember(book?.id) {
        AppDatabase.getInstance(context).bookDao().observeBookmarks(book?.id ?: -1L)
    }.collectAsState(initial = emptyList())
    val bookmarkedPages = remember(bookmarks) { bookmarks.mapNotNull { it.pageIndex }.toSet() }
    val marksDao = remember { AppDatabase.getInstance(context).bookDao() }

    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<PdfSearchResult>>(emptyList()) }
    var searchRanges by remember { mutableStateOf<Map<Int, List<IntRange>>>(emptyMap()) }
    var searching by remember { mutableStateOf(false) }
    var searchProgress by remember { mutableStateOf(0) }
    var searchJob by remember { mutableStateOf<Job?>(null) }

    var dictWord by remember { mutableStateOf<String?>(null) }
    var dictEntry by remember { mutableStateOf<DictionaryEntry?>(null) }
    var dictLoading by remember { mutableStateOf(false) }

    val lastIndex = (pageCount - 1).coerceAtLeast(0)
    var twoPage by remember { mutableStateOf(ThemePrefs.isPdfTwoPageEnabled(context)) }
    // A sideways scan stays turned for this book only.
    val rotationKey = book?.id ?: -1L
    var quarterTurns by remember(rotationKey) { mutableStateOf(ThemePrefs.pdfRotation(context, rotationKey)) }
    var orientation by remember { mutableStateOf(ThemePrefs.pdfOrientation(context)) }
    LaunchedEffect(orientation) { activity?.requestedOrientation = orientation.androidMode }
    val spreads = remember(pageCount, twoPage) { PdfSpreads(pageCount, twoPage) }
    val lastSpread = (spreads.count - 1).coerceAtLeast(0)
    // The page the reader is on, as opposed to the spread on screen: read aloud
    // and the "current page" for bookmarks both speak in pages.
    var readingPage by remember { mutableStateOf(startPage.coerceIn(0, lastIndex)) }
    val pagerState = rememberPagerState(
        initialPage = spreads.spreadOf(startPage.coerceIn(0, lastIndex))
    ) { spreads.count }
    val speechHolder = remember { arrayOfNulls<PdfSpeech>(1) }
    val speech = remember {
        PdfSpeech(
            context = context,
            scope = scope,
            onState = { speechState = it },
            onSentence = { start, end, _ ->
                speechRange = if (start >= 0 && end > start) {
                    currentText?.wordRangeForOffsets(start, end)
                } else null
            },
            onFinished = {
                if (selectionSpeech) {
                    speechHolder[0]?.stop()
                } else if (readingPage < lastIndex) {
                    // Read on in reading order: the facing page first, then the
                    // next spread, which may be the same pager page.
                    autoAdvance = true
                    readingPage += 1
                    val target = spreads.spreadOf(readingPage)
                    if (target != pagerState.currentPage) {
                        scope.launch { pagerState.animateScrollToPage(target) }
                    }
                } else {
                    speechHolder[0]?.stop()
                }
            },
            onError = { message -> Toast.makeText(context, message, Toast.LENGTH_LONG).show() }
        ).also { speechHolder[0] = it }
    }
    DisposableEffect(Unit) {
        onDispose {
            speech.release()
            searchJob?.cancel()
        }
    }

    LaunchedEffect(readingPage, textSource) {
        pageLabel = textSource?.label(readingPage)
    }

    LaunchedEffect(readingPage, textSource) {
        selection = null
        speechRange = null
        currentText = textSource?.page(readingPage)
        if (speechState != TtsState.IDLE && !autoAdvance) speech.stop()
    }

    // Text for every page on screen, so either half of a spread can be
    // selected from, not just the one read aloud starts on.
    var spreadTexts by remember { mutableStateOf<Map<Int, PdfPageText>>(emptyMap()) }
    val shownPages = spreads.pages(pagerState.currentPage)
    LaunchedEffect(shownPages, textSource) {
        val source = textSource ?: return@LaunchedEffect
        val loaded = shownPages.mapNotNull { page -> source.page(page)?.let { page to it } }.toMap()
        spreadTexts = loaded
    }

    // Switching between one and two pages keeps the reader where they were.
    LaunchedEffect(twoPage) {
        val target = spreads.spreadOf(readingPage)
        if (target != pagerState.currentPage) pagerState.scrollToPage(target)
    }

    LaunchedEffect(currentText) {
        val text = currentText
        if (autoAdvance && text != null) {
            autoAdvance = false
            selectionSpeech = false
            speech.speak(text.text)
        }
    }

    // Decode the pages either side of the one on screen, so a swipe shows a page
    // rather than an empty frame. The loader keeps them in its own cache.
    LaunchedEffect(pagerState.settledPage, spreads) {
        val spread = pagerState.settledPage
        val showing = spreads.pages(spread).toSet()
        val neighbours = (spread - 1..spread + 1)
            .filter { it in 0..lastSpread }
            .flatMap { spreads.pages(it) }
            .filter { it !in showing }
        withContext(Dispatchers.IO) { neighbours.forEach { loader.load(it) } }
    }

    var lastSettledSpread by remember { mutableStateOf(pagerState.currentPage) }
    LaunchedEffect(pagerState, spreads) {
        snapshotFlow { pagerState.settledPage }.collect { spread ->
            zoomed = false
            // Turning a page is reading, so the bars get out of the way — but
            // not while the reader is dragging the slider, which turns pages
            // for them and would otherwise make the bar disappear mid-drag.
            if (spread != lastSettledSpread) {
                lastSettledSpread = spread
                // A page reached through the slider — or a jump from search or a
                // bookmark — keeps the controls up, so the reader can see where
                // they landed and carry on from there.
                val justSeeked = System.currentTimeMillis() - lastSeekAt < 1500
                if (!sliderDragging && !justSeeked) chromeVisible = false
            }
            // Read aloud may be on the facing page of this very spread; only
            // move the reading position when the page it is on is not on screen.
            if (readingPage !in spreads.pages(spread)) readingPage = spreads.firstPage(spread)
            onPageSettled(readingPage)
        }
    }

    // The bars are for finding things, not for reading with: they leave on
    // their own, the way they do in every other reader.
    LaunchedEffect(chromeVisible, chromeTick, selection, showPagePicker, sliderDragging) {
        if (chromeVisible && selection == null && !showPagePicker && !sliderDragging) {
            delay(4000)
            chromeVisible = false
        }
    }

    LaunchedEffect(chromeVisible) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (chromeVisible) controller.show(WindowInsetsCompat.Type.systemBars())
        else controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    fun turn(delta: Int) {
        val target = (pagerState.currentPage + delta).coerceIn(0, lastSpread)
        // A tap asks for the next page, not for a journey to it: the slide is
        // what made turning feel unresponsive. Swiping still moves smoothly.
        if (target != pagerState.currentPage) scope.launch { pagerState.scrollToPage(target) }
    }

    fun toggleBookmark(page: Int) {
        if (book == null) return
        val existing = bookmarks.firstOrNull { it.pageIndex == page }
        scope.launch(Dispatchers.IO) {
            if (existing != null) {
                marksDao.deleteBookmark(existing.id)
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Bookmark removed", Toast.LENGTH_SHORT).show()
                }
            } else {
                onSaveBookmark(page)
            }
        }
    }

    var seekJob by remember { mutableStateOf<Job?>(null) }
    fun goToPage(page: Int) {
        lastSeekAt = System.currentTimeMillis()
        // A slider move is not a reading turn: it restarts the clock that puts
        // the controls away, so the bar is still there when the finger lifts.
        chromeTick++
        // A drag asks for a page over and over; only the last one matters.
        seekJob?.cancel()
        seekJob = scope.launch {
            pagerState.scrollToPage(spreads.spreadOf(page.coerceIn(0, lastIndex)))
        }
    }

    fun next() = turn(if (rtl) -1 else 1)
    fun previous() = turn(if (rtl) 1 else -1)

    fun toggleSpeech() {
        when (speechState) {
            TtsState.PLAYING -> speech.pause()
            TtsState.PAUSED -> speech.resume()
            TtsState.IDLE -> {
                val text = currentText
                if (text == null || text.text.isBlank()) {
                    Toast.makeText(context, "This page has no selectable text.", Toast.LENGTH_SHORT).show()
                } else {
                    selectionSpeech = false
                    autoAdvance = false
                    speech.speak(text.text)
                }
            }
        }
    }

    fun startSearch() {
        val source = textSource ?: return
        val query = searchQuery.trim()
        searchJob?.cancel()
        searchResults = emptyList()
        searchRanges = emptyMap()
        searchProgress = 0
        if (query.isEmpty()) {
            searching = false
            return
        }
        searching = true
        searchJob = scope.launch {
            val found = mutableListOf<PdfSearchResult>()
            val ranges = mutableMapOf<Int, List<IntRange>>()
            for (page in 0 until pageCount) {
                if (!isActive) break
                val text = source.page(page) ?: continue
                val matches = text.findMatches(query)
                if (matches.isNotEmpty()) {
                    ranges[page] = matches.map { it.range }
                    matches.forEach { found.add(PdfSearchResult(page, it.snippet)) }
                    searchRanges = ranges.toMap()
                    searchResults = found.toList()
                }
                searchProgress = page + 1
                if (found.size >= 80) break
            }
            searching = false
        }
    }

    val translationAvailable = ThemePrefs.isOfflineTranslationEnabled(context) && TranslationRuntime.isAvailable()
    val canSpeak = textSource != null

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(
            state = pagerState,
            reverseLayout = rtl,
            userScrollEnabled = !zoomed,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize()
        ) { spread ->
            val pages = spreads.pages(spread)
            Row(Modifier.fillMaxSize()) {
                pages.forEach { index ->
                    // In a spread the outer edges turn the page and the inner
                    // edges leave it alone, so a tap meant for one page cannot
                    // turn the pair underneath the reader's finger. A spread
                    // holding a single page — the cover, or an odd last page —
                    // has both edges outer, or it could not be left at all.
                    val turnsBack = spreads.turnsBack(index, spread)
                    val turnsForward = spreads.turnsForward(index, spread)
                    DocumentPage(
                        loader = loader,
                        index = index,
                        active = pagerState.currentPage == spread,
                        modifier = Modifier.weight(1f),
                        quarterTurns = quarterTurns,
                        pageText = spreadTexts[index] ?: if (readingPage == index) currentText else null,
                        selection = selection?.takeIf { it.pageIndex == index },
                        speechRange = if (readingPage == index) speechRange else null,
                        searchRanges = searchRanges[index].orEmpty(),
                        highlights = highlightsByPage[index].orEmpty(),
                        bookmarked = bookmarkedPages.contains(index),
                        // Always there to tap: a bookmark you can only make
                        // by showing the controls first is not much of a shortcut.
                        ribbonVisible = true,
                        onToggleBookmark = if (book != null) ({ toggleBookmark(index) }) else null,
                        onSelection = { selection = it },
                        onZoomChanged = { isZoomed -> if (pagerState.currentPage == spread) zoomed = isZoomed },
                        onTap = { fraction ->
                            when {
                                fraction < 0.32f && turnsBack -> if (rtl) next() else previous()
                                fraction > 0.68f && turnsForward -> if (rtl) previous() else next()
                                else -> {
                                    chromeVisible = !chromeVisible
                                    chromeTick++
                                }
                            }
                        }
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            ReaderTopBar(
                title = title,
                page = readingPage + 1,
                total = pageCount,
                onBack = onBack,
                onSearch = if (textSource != null) ({ showSearch = true }) else null,
                onOpenQuotes = if (book != null) ({ showQuotes = true }) else null,
                onOpenBookmarks = if (book != null) ({ showBookmarks = true }) else null,
                speechState = if (canSpeak) speechState else null,
                onToggleSpeech = if (canSpeak) ({ toggleSpeech() }) else null,
                twoPage = twoPage,
                onToggleTwoPage = {
                    twoPage = !twoPage
                    ThemePrefs.savePdfTwoPageEnabled(context, twoPage)
                    zoomed = false
                },
                orientation = orientation,
                onOrientation = { mode ->
                    orientation = mode
                    ThemePrefs.savePdfOrientation(context, mode)
                },
                onRotate = {
                    quarterTurns = (quarterTurns + 1) % 4
                    ThemePrefs.savePdfRotation(context, rotationKey, quarterTurns)
                }
            )
        }

        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            ReaderBottomBar(
                page = readingPage,
                total = pageCount,
                pageLabel = pageLabel,
                rtl = rtl,
                twoPage = twoPage,
                onSeek = { goToPage(it) },
                onOpenPicker = { showPagePicker = true },
                onDraggingChange = { sliderDragging = it },
                onToggleTwoPage = {
                    twoPage = !twoPage
                    ThemePrefs.savePdfTwoPageEnabled(context, twoPage)
                    zoomed = false
                },
                onToggleRtl = {
                    rtl = !rtl
                    onRtlChange(rtl)
                    zoomed = false
                }
            )
        }

        if (showPagePicker) {
            PagePickerDialog(
                current = readingPage,
                total = pageCount,
                resolveLabel = { input -> textSource?.pageForLabel(input) },
                onGo = { target ->
                    showPagePicker = false
                    selection = null
                    goToPage(target)
                },
                onDismiss = { showPagePicker = false }
            )
        }

        selection?.let { selected ->
            Box(
                Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = if (chromeVisible) 104.dp else 20.dp)
            ) {
                SelectionActions(
                    canTranslate = translationAvailable,
                    onCopy = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("PDF text", selected.text))
                        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                        selection = null
                    },
                    onDefine = {
                        dictWord = selected.text
                        dictEntry = null
                        dictLoading = true
                        scope.launch {
                            val entry = withContext(Dispatchers.IO) {
                                WordDictionary.lookup(selected.text, language)
                            }
                            dictEntry = entry
                            dictLoading = false
                        }
                    },
                    onTranslate = { activity?.let { ReaderTranslationDialog(it).show(selected.text) } },
                    onSpeak = {
                        val text = currentText
                        if (text != null) {
                            selectionSpeech = true
                            autoAdvance = false
                            speech.speak(
                                selected.text,
                                baseOffset = text.wordStarts.getOrElse(selected.startWord) { 0 }
                            )
                        }
                    },
                    onQuote = {
                        val chosen = selected
                        selection = null
                        // Ask for the colour first: the same passage never becomes two quotes.
                        pendingQuote = PendingPdfQuote(
                            text = chosen.text,
                            page = chosen.pageIndex,
                            startWord = chosen.startWord,
                            endWord = chosen.endWord
                        )
                    },
                    onSentence = {
                        val text = currentText
                        if (text != null) {
                            val range = text.sentenceRangeFor(selected.startWord)
                            selection = PdfSelection(
                                selected.pageIndex,
                                range.first,
                                range.last,
                                text.textForRange(range),
                                anchor = range.first
                            )
                        }
                    },
                    onDismiss = { selection = null }
                )
            }
        }
    }

    if (showSearch) {
        PdfSearchDialog(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            searching = searching,
            progress = searchProgress,
            pageCount = pageCount,
            results = searchResults,
            onSearch = { startSearch() },
            onJump = { page ->
                showSearch = false
                goToPage(page)
            },
            onDismiss = {
                searchJob?.cancel()
                searching = false
                showSearch = false
            }
        )
    }

    dictWord?.let { word ->
        DictionaryBottomSheet(
            word = word,
            isLoading = dictLoading,
            entry = dictEntry,
            onOpenInBrowser = {
                val encoded = URLEncoder.encode(word, "UTF-8")
                val prefix = if (language.lowercase().startsWith("it")) "it" else "en"
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://$prefix.wiktionary.org/wiki/$encoded"))
                runCatching {
                    if (activity != null) activity.startActivity(intent)
                    else context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            },
            onDismiss = {
                dictWord = null
                dictEntry = null
            }
        )
    }

    pendingQuote?.let { pending ->
        HighlightColorDialog(
            alreadySaved = false,
            onPick = { color ->
                pendingQuote = null
                onSaveQuote(pending.text, pending.page, pending.startWord, pending.endWord, color.name)
            },
            onDismiss = { pendingQuote = null }
        )
    }

    if (showBookmarks && book != null) {
        val marksDao = remember { AppDatabase.getInstance(context).bookDao() }
        val marks by remember(book.id) { marksDao.observeBookmarks(book.id) }.collectAsState(initial = emptyList())
        BookmarksBottomSheet(
            book = book,
            bookmarks = marks,
            onOpen = { mark ->
                showBookmarks = false
                mark.pageIndex?.let { target -> goToPage(target) }
            },
            onDelete = { mark -> scope.launch(Dispatchers.IO) { marksDao.deleteBookmark(mark.id) } },
            onDismiss = { showBookmarks = false }
        )
    }

    if (showQuotes && book != null) {
        val dao = remember { AppDatabase.getInstance(context).bookDao() }
        val quotes by remember(book.id) { dao.observeQuotes(book.id) }.collectAsState(initial = emptyList())
        QuotesBottomSheet(
            book = book,
            quotes = quotes,
            onOpen = { quote ->
                showQuotes = false
                quote.pageIndex?.let { target -> goToPage(target) }
            },
            onDelete = { quote -> scope.launch(Dispatchers.IO) { dao.deleteQuote(quote.id) } },
            onDismiss = { showQuotes = false },
            onSetNote = { quote, note -> scope.launch(Dispatchers.IO) { dao.setQuoteNote(quote.id, note) } },
            onSetColor = { quote, color -> scope.launch(Dispatchers.IO) { dao.setQuoteColor(quote.id, color) } }
        )
    }
}

@Composable
private fun SelectionActions(
    canTranslate: Boolean,
    onCopy: () -> Unit,
    onDefine: () -> Unit,
    onTranslate: () -> Unit,
    onSpeak: () -> Unit,
    onSentence: () -> Unit,
    onQuote: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 6.dp,
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onCopy) { Text("Copy") }
            TextButton(onClick = onDefine) { Text("Define") }
            TextButton(onClick = onSentence) { Text("Sentence") }
            TextButton(onClick = onQuote) { Text("Highlight") }
            if (canTranslate) TextButton(onClick = onTranslate) { Text("Translate") }
            TextButton(onClick = onSpeak) { Text("Speak") }
            TextButton(onClick = onDismiss) { Text("×") }
        }
    }
}

@Composable
private fun PdfSearchDialog(
    query: String,
    onQueryChange: (String) -> Unit,
    searching: Boolean,
    progress: Int,
    pageCount: Int,
    results: List<PdfSearchResult>,
    onSearch: () -> Unit,
    onJump: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Find in PDF") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    label = { Text("Word or phrase") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = onSearch, enabled = query.isNotBlank() && !searching) { Text("Search") }
                    Spacer(Modifier.width(12.dp))
                    when {
                        searching -> Text(
                            "Page $progress of $pageCount",
                            style = MaterialTheme.typography.labelMedium
                        )
                        results.isNotEmpty() -> Text(
                            "${results.size} match${if (results.size == 1) "" else "es"}",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                if (results.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                        results.forEach { result ->
                            TextButton(
                                onClick = { onJump(result.page) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                                    Text(
                                        "Page ${result.page + 1}",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        result.snippet,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun ReaderTopBar(
    title: String,
    page: Int,
    total: Int,
    onBack: () -> Unit,
    onSearch: (() -> Unit)?,
    onOpenQuotes: (() -> Unit)?,
    speechState: TtsState?,
    onToggleSpeech: (() -> Unit)?,
    onOpenBookmarks: (() -> Unit)? = null,
    twoPage: Boolean = false,
    onToggleTwoPage: (() -> Unit)? = null,
    orientation: ReaderOrientationMode = ReaderOrientationMode.AUTO,
    onOrientation: ((ReaderOrientationMode) -> Unit)? = null,
    onRotate: (() -> Unit)? = null
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.78f))
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
        }
        Text(
            title,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        if (onSearch != null) {
            IconButton(onClick = onSearch) {
                Icon(Icons.Filled.Search, contentDescription = "Find", tint = Color.White)
            }
        }
        if (onOpenQuotes != null || onOpenBookmarks != null || onToggleTwoPage != null) {
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "More", tint = Color.White)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (onOpenBookmarks != null) {
                        DropdownMenuItem(
                            text = { Text("Bookmarks") },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_bookmark), contentDescription = null) },
                            onClick = { menuOpen = false; onOpenBookmarks() }
                        )
                    }
                    if (onOpenQuotes != null) {
                        DropdownMenuItem(
                            text = { Text("Highlights") },
                            leadingIcon = { Text("❝", style = MaterialTheme.typography.titleMedium) },
                            onClick = { menuOpen = false; onOpenQuotes() }
                        )
                    }
                    if (onToggleTwoPage != null) {
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Double page") },
                            trailingIcon = { if (twoPage) Text("✓", color = MaterialTheme.colorScheme.primary) },
                            onClick = { menuOpen = false; onToggleTwoPage() }
                        )
                    }
                    if (onRotate != null) {
                        DropdownMenuItem(
                            text = { Text("Rotate page 90°") },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_reader_rotate), contentDescription = null) },
                            onClick = { menuOpen = false; onRotate() }
                        )
                    }
                    if (onOrientation != null) {
                        ReaderOrientationMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text("Screen: ${mode.label}") },
                                trailingIcon = {
                                    if (orientation == mode) Text("✓", color = MaterialTheme.colorScheme.primary)
                                },
                                onClick = { menuOpen = false; onOrientation(mode) }
                            )
                        }
                    }
                }
            }
        }
        if (onToggleSpeech != null) {
            IconButton(onClick = onToggleSpeech) {
                if (speechState == TtsState.PLAYING) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(4.dp, 16.dp).background(Color.White, RoundedCornerShape(1.dp)))
                        Box(Modifier.size(4.dp, 16.dp).background(Color.White, RoundedCornerShape(1.dp)))
                    }
                } else {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = "Read aloud",
                        tint = Color.White
                    )
                }
            }
        }
        Text(
            "$page / $total",
            color = Color.White.copy(alpha = 0.8f),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(end = 12.dp)
        )
    }
}

@Composable
private fun ReaderBottomBar(
    page: Int,
    total: Int,
    pageLabel: String? = null,
    rtl: Boolean,
    twoPage: Boolean = false,
    onSeek: (Int) -> Unit,
    onOpenPicker: () -> Unit = {},
    onDraggingChange: (Boolean) -> Unit = {},
    onToggleTwoPage: () -> Unit = {},
    onToggleRtl: () -> Unit
) {
    var dragging by remember { mutableStateOf(false) }
    var sliderValue by remember(page) { mutableFloatStateOf(page.toFloat()) }
    // Where the finger first landed, and whether it has actually travelled.
    var pressValue by remember { mutableStateOf<Float?>(null) }
    var travelled by remember { mutableStateOf(false) }
    var lastPreviewed by remember { mutableIntStateOf(-1) }
    // Keep the tapped page until the pager reports it, so the thumb does not
    // snap back to the old position on a tap.
    var pendingPage by remember { mutableStateOf<Float?>(null) }
    val lastIndex = (total - 1).coerceAtLeast(1)
    LaunchedEffect(page) { pendingPage = null }
    LaunchedEffect(pendingPage) {
        if (pendingPage != null) {
            delay(1200)
            pendingPage = null
        }
    }
    val shown = when {
        dragging -> sliderValue
        pendingPage != null -> pendingPage ?: page.toFloat()
        else -> page.toFloat()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.82f))
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Slider(
            value = shown,
            onValueChange = { value ->
                val start = pressValue
                if (start == null) {
                    pressValue = value
                } else if (!travelled && abs(value - start) > 1f) {
                    // The finger is moving: from here it is a seek, not a tap.
                    travelled = true
                    dragging = true
                    onDraggingChange(true)
                    sliderValue = value
                    lastPreviewed = value.roundToInt()
                } else if (travelled) {
                    sliderValue = value
                    // Follow the finger: the page under the thumb is the page
                    // on screen, which is how you feel how sensitive it is.
                    val pageNow = value.roundToInt()
                    if (pageNow != lastPreviewed) {
                        lastPreviewed = pageNow
                        onSeek(pageNow)
                    }
                }
            },
            onValueChangeFinished = {
                val start = pressValue
                pressValue = null
                val travelledNow = travelled
                travelled = false
                onDraggingChange(false)
                if (!travelledNow && start != null) {
                    // A tap on the track turns one page, the way a scrollbar
                    // does: in a long book a jump to wherever you touched is
                    // almost never what you meant.
                    val step = if (start > page.toFloat()) 1 else -1
                    val target = (page + step).coerceIn(0, (total - 1).coerceAtLeast(0))
                    dragging = false
                    pendingPage = target.toFloat()
                    onSeek(target)
                } else {
                    dragging = false
                    pendingPage = sliderValue
                    onSeek(sliderValue.roundToInt())
                }
            },
            valueRange = 0f..lastIndex.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = 0.3f)
            )
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onToggleRtl) {
                Text(if (rtl) "Right to left" else "Left to right", color = Color.White)
            }
            Spacer(Modifier.weight(1f))
            val number = shown.roundToInt().coerceIn(0, (total - 1).coerceAtLeast(0)) + 1
            // On a spread, name both pages: "12–13 / 300" says what is on screen.
            val facing = if (twoPage && number < total && number != 1) number + 1 else null
            val counter = if (facing != null) "$number–$facing / $total" else "$number / $total"
            TextButton(onClick = onOpenPicker) {
                Text(
                    // The book's own label first, since that is what the printed page says.
                    if (pageLabel != null) "$pageLabel  ·  $counter" else counter,
                    color = Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

/**
 * Jump straight to a page. The slider is fine for a short book but useless in a
 * nine-hundred-page one, so the page counter itself opens this. It accepts the
 * page number or the book's own label, because that is what the printed page
 * says: typing "xii" or "A98" lands on the page carrying that label.
 */
@Composable
private fun PagePickerDialog(
    current: Int,
    total: Int,
    resolveLabel: suspend (String) -> Int?,
    onGo: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf((current + 1).toString()) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val lastPage = total.coerceAtLeast(1)

    fun submit() {
        val typed = input.trim()
        if (typed.isEmpty()) {
            error = "Type a page number."
            return
        }
        val asNumber = typed.toIntOrNull()
        if (asNumber != null) {
            if (asNumber in 1..lastPage) {
                onGo(asNumber - 1)
            } else {
                error = "This book has pages 1 to $lastPage."
            }
            return
        }
        busy = true
        error = null
        scope.launch {
            val target = resolveLabel(typed)
            busy = false
            if (target == null) {
                error = "No page labelled \"$typed\" in this book."
            } else {
                onGo(target)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Go to page") },
        text = {
            Column {
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        error = null
                    },
                    singleLine = true,
                    isError = error != null,
                    label = { Text("Page number or label") },
                    supportingText = {
                        Text(error ?: "This book has $lastPage pages.")
                    }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { submit() }, enabled = !busy) {
                Text(if (busy) "Looking…" else "Go")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun DocumentPage(
    loader: PageLoader,
    index: Int,
    active: Boolean,
    modifier: Modifier = Modifier,
    quarterTurns: Int = 0,
    bookmarked: Boolean = false,
    ribbonVisible: Boolean = false,
    onToggleBookmark: (() -> Unit)? = null,
    pageText: PdfPageText?,
    selection: PdfSelection?,
    speechRange: IntRange?,
    searchRanges: List<IntRange>,
    highlights: List<PdfHighlight> = emptyList(),
    onSelection: (PdfSelection?) -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    onTap: (Float) -> Unit
) {
    val state by produceState<PageState>(initialValue = PageState.Loading, index, quarterTurns) {
        val bitmap = loader.load(index)
        value = if (bitmap == null) PageState.Failed else PageState.Ready(PdfRotate.bitmap(bitmap, quarterTurns))
    }
    // The picture and the words turn together; see PdfRotate.
    val shownText = remember(pageText, quarterTurns) { pageText?.let { PdfRotate.text(it, quarterTurns) } }
    var scale by remember(index) { mutableFloatStateOf(1f) }
    var dragMode by remember(index) { mutableStateOf(PdfDragMode.None) }
    var multiTouch by remember(index) { mutableStateOf(false) }
    var pan by remember(index) { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val context = LocalContext.current
    val activeState by rememberUpdatedState(active)
    val onZoomState by rememberUpdatedState(onZoomChanged)
    val onTapState by rememberUpdatedState(onTap)
    val onSelectionState by rememberUpdatedState(onSelection)
    val selectionState by rememberUpdatedState(selection)

    fun clampPan(candidate: Offset, currentScale: Float): Offset {
        if (currentScale <= 1f || size.width == 0) return Offset.Zero
        val maxX = size.width * (currentScale - 1f) / 2f
        val maxY = size.height * (currentScale - 1f) / 2f
        return Offset(candidate.x.coerceIn(-maxX, maxX), candidate.y.coerceIn(-maxY, maxY))
    }

    fun reset() {
        scale = 1f
        pan = Offset.Zero
        if (activeState) onZoomState(false)
    }

    fun pagePoint(position: Offset): Offset? {
        val text = shownText ?: return null
        if (size.width == 0 || size.height == 0 || text.pageWidth <= 0f || text.pageHeight <= 0f) return null
        val fit = min(size.width / text.pageWidth, size.height / text.pageHeight)
        val dx = (size.width - text.pageWidth * fit) / 2f
        val dy = (size.height - text.pageHeight * fit) / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val content = if (scale <= 1f) {
            position
        } else {
            Offset(
                (position.x - center.x - pan.x) / scale + center.x,
                (position.y - center.y - pan.y) / scale + center.y
            )
        }
        return Offset((content.x - dx) / fit, (content.y - dy) / fit)
    }

    fun wordAt(position: Offset): Int? {
        val text = shownText ?: return null
        val point = pagePoint(position) ?: return null
        var best = -1
        var bestDistance = Float.MAX_VALUE
        text.words.forEachIndexed { i, word ->
            val dx = max(0f, max(word.x - point.x, point.x - (word.x + word.width)))
            val dy = max(0f, max(word.y - point.y, point.y - (word.y + word.height)))
            val distance = dx * dx + dy * dy
            if (distance < bestDistance) {
                bestDistance = distance
                best = i
            }
        }
        return if (best >= 0 && bestDistance <= 48f * 48f) best else null
    }

    /**
     * Where a handle sits on screen, in the same coordinates as a touch. The two
     * handles are the two *ends* of the selection: the left edge of its first
     * word and the right edge of its last. Everything here is in view pixels —
     * the page's own units are only used to build the box first.
     */
    fun handleCentre(word: PdfWord, atStart: Boolean): Offset {
        val text = shownText ?: return Offset.Zero
        if (text.pageWidth <= 0f || text.pageHeight <= 0f || size.width == 0) return Offset.Zero
        val fit = min(size.width / text.pageWidth, size.height / text.pageHeight)
        val dx = (size.width - text.pageWidth * fit) / 2f
        val dy = (size.height - text.pageHeight * fit) / 2f
        val radius = (word.height * fit * 0.45f).coerceIn(6f, 22f)
        val content = Offset(
            dx + (if (atStart) word.x else word.x + word.width) * fit,
            dy + (word.y + word.height) * fit + radius * 0.6f
        )
        if (scale <= 1f) return content
        val centre = Offset(size.width / 2f, size.height / 2f)
        return Offset(
            (content.x - centre.x) * scale + centre.x + pan.x,
            (content.y - centre.y) * scale + centre.y + pan.y
        )
    }

    /** A touch within this many view pixels of a handle grabs it. */
    fun handleReach(word: PdfWord): Float {
        val text = shownText ?: return 24f
        if (text.pageWidth <= 0f || text.pageHeight <= 0f || size.width == 0) return 24f
        val fit = min(size.width / text.pageWidth, size.height / text.pageHeight)
        // Scaled with the zoom, so a handle is as easy to grab when pinched in.
        return (word.height * fit * 1.6f).coerceIn(24f, 72f) * if (scale > 1f) scale.coerceAtMost(2.5f) else 1f
    }

    fun nearHandle(position: Offset, selection: PdfSelection, startHandle: Boolean): Boolean {
        val text = shownText ?: return false
        val index = if (startHandle) selection.startWord else selection.endWord
        val word = text.words.getOrNull(index.coerceIn(0, text.words.lastIndex)) ?: return false
        val centre = handleCentre(word, atStart = startHandle)
        val dx = position.x - centre.x
        val dy = position.y - centre.y
        val reach = handleReach(word)
        return dx * dx + dy * dy <= reach * reach
    }

    fun selectWordAt(position: Offset): Boolean {
        val text = shownText ?: return false
        val word = wordAt(position) ?: return false
        onSelectionState(PdfSelection(index, word, word, text.textForRange(word..word)))
        // A "word" this long is the failure this feature is here to prevent.
        // Record what the file's text layer looked like, so a report from the
        // device carries the numbers instead of a description.
        text.words.getOrNull(word)?.debug?.let {
            LibraryScanner.logEvent(context, "PDF page ${index + 1} long selection: $it")
        }
        return true
    }

    LaunchedEffect(active) {
        if (!active) reset()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            // The tap detector is outermost so its long-press sees the down
            // before inner detectors consume it. The zoom detector sits in the
            // middle; the selection drag detector is innermost.
            .pointerInput(index, shownText) {
                detectTapGestures(
                    onTap = { position ->
                        if (scale <= 1.01f && size.width > 0) {
                            if (selectionState != null) onSelectionState(null)
                            else onTapState(position.x / size.width)
                        }
                    },
                    onDoubleTap = { position ->
                        if (scale > 1.01f) {
                            reset()
                        } else {
                            val target = 2.5f
                            val center = Offset(size.width / 2f, size.height / 2f)
                            scale = target
                            pan = clampPan((center - position) * (target - 1f), target)
                            if (activeState) onZoomState(true)
                        }
                    },
                    onLongPress = { position ->
                        val text = shownText
                        when {
                            text == null -> Toast.makeText(
                                context,
                                "Text is still loading or unavailable for this page.",
                                Toast.LENGTH_SHORT
                            ).show()
                            text.words.isEmpty() -> Toast.makeText(
                                context,
                                "This page has no selectable text.",
                                Toast.LENGTH_SHORT
                            ).show()
                            !selectWordAt(position) -> Toast.makeText(
                                context,
                                "No word found there. Hold directly on a word.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )
            }
            // Stretching a selection. Works while zoomed too: wordAt() maps the
            // touch back through the zoom and pan, so the page coordinate is the
            // same either way. Dragging one of the two handles moves that end and
            // leaves the other alone; dragging from anywhere else grows the
            // selection from the word that was originally pressed.
            .pointerInput(index, shownText) {
                detectDragGestures(
                    onDragStart = { start ->
                        val current = selectionState
                        dragMode = when {
                            current == null || current.pageIndex != index -> PdfDragMode.None
                            nearHandle(start, current, startHandle = true) -> PdfDragMode.Start
                            nearHandle(start, current, startHandle = false) -> PdfDragMode.End
                            else -> PdfDragMode.Anchor
                        }
                    },
                    onDragEnd = { dragMode = PdfDragMode.None },
                    onDragCancel = { dragMode = PdfDragMode.None },
                    onDrag = drag@{ change, _ ->
                        val current = selectionState
                        if (current == null || current.pageIndex != index || dragMode == PdfDragMode.None || multiTouch) {
                            return@drag
                        }
                        val target = wordAt(change.position) ?: return@drag
                        val start: Int
                        val end: Int
                        when (dragMode) {
                            PdfDragMode.Start -> {
                                start = min(target, current.endWord)
                                end = current.endWord
                            }
                            PdfDragMode.End -> {
                                start = current.startWord
                                end = max(target, current.startWord)
                            }
                            else -> {
                                start = min(current.anchor, target)
                                end = max(current.anchor, target)
                            }
                        }
                        if (start != current.startWord || end != current.endWord) {
                            onSelectionState(
                                current.copy(
                                    startWord = start,
                                    endWord = end,
                                    text = shownText?.textForRange(start..end).orEmpty()
                                )
                            )
                        }
                        change.consume()
                    }
                )
            }
            .pointerInput(index) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var event: PointerEvent
                    do {
                        event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        multiTouch = pressed > 1
                        // One finger pans only when there is nothing to select with
                        // it, and only once it has actually moved — otherwise a
                        // long press on a zoomed page would never begin a selection.
                        val dragging = event.changes.any { it.position != it.previousPosition }
                        if (pressed > 1 || (scale > 1f && selectionState == null && dragging)) {
                            // A pinch of a few percent is a touch, not a zoom.
                            // Keeping it would report the page as zoomed, and a
                            // zoomed page turns neither by tap nor by swipe —
                            // a trap the reader cannot see and cannot leave.
                            val pinched = (scale * event.calculateZoom()).coerceIn(1f, 4f)
                            val newScale = if (pinched < 1.05f) 1f else pinched
                            val newPan = if (newScale == 1f) Offset.Zero else clampPan(pan + event.calculatePan(), newScale)
                            scale = newScale
                            pan = newPan
                            if (activeState) onZoomState(newScale > 1.01f)
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = pan.x
                    translationY = pan.y
                }
        ) {
            when (val current = state) {
                is PageState.Ready -> Image(
                    bitmap = current.bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                PageState.Loading -> CircularProgressIndicator(
                    color = Color.White.copy(alpha = 0.6f),
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(28.dp).align(Alignment.Center)
                )
                PageState.Failed -> Text(
                    "This page could not be read.",
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // The page is fitted inside its slot, so a ribbon pinned to the slot
            // floats in the empty space above a short page. It is pinned to the
            // page's own top corner instead, and zooms with it.
            if (ribbonVisible && state is PageState.Ready && size.width > 0) {
                val bitmap = (state as PageState.Ready).bitmap
                val fit = min(size.width / bitmap.width.toFloat(), size.height / bitmap.height.toFloat())
                val drawnWidth = bitmap.width * fit
                val drawnHeight = bitmap.height * fit
                val insetX = (size.width - drawnWidth) / 2f
                val insetY = (size.height - drawnHeight) / 2f
                Box(
                    Modifier
                        .offset {
                            IntOffset(
                                (insetX + drawnWidth - 26f).roundToInt().coerceAtLeast(0),
                                (insetY + 4f).roundToInt().coerceAtLeast(0)
                            )
                        }
                        .size(width = 16.dp, height = 24.dp)
                        // Faint until the page is marked, so the corner is a
                        // target while the controls are up and a sign once the
                        // page is bookmarked — the EPUB reader's behaviour.
                        .alpha(if (bookmarked) 1f else 0.35f)
                        .clickable(enabled = onToggleBookmark != null) { onToggleBookmark?.invoke() }
                        .background(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)
                        )
                )
            }

            val text = shownText
            if (text != null && text.words.isNotEmpty()) {
                Canvas(Modifier.fillMaxSize()) {
                    if (text.pageWidth <= 0f || text.pageHeight <= 0f) return@Canvas
                    val fit = min(size.width / text.pageWidth, size.height / text.pageHeight)
                    val dx = (size.width - text.pageWidth * fit) / 2f
                    val dy = (size.height - text.pageHeight * fit) / 2f
                    fun drawRange(range: IntRange, color: Color) {
                        val first = range.first.coerceIn(0, text.words.lastIndex)
                        val last = range.last.coerceIn(first, text.words.lastIndex)
                        for (i in first..last) {
                            val word = text.words[i]
                            drawRect(
                                color = color,
                                topLeft = Offset(dx + word.x * fit, dy + word.y * fit),
                                size = Size(word.width * fit, word.height * fit)
                            )
                        }
                    }
                    // Saved passages sit under the live overlays so a selection still wins.
                    highlights.forEach { drawRange(it.range, Color(it.tint)) }
                    searchRanges.forEach { drawRange(it, Color(0x55FF9800)) }
                    speechRange?.let { drawRange(it, Color(0x66FFEB3B)) }
                    selection?.let { drawRange(it.startWord..it.endWord, Color(0x663B82F6)) }
                    // Handles at both ends: without them nothing suggests the
                    // selection can be dragged wider.
                    selection?.let { selected ->
                        val first = selected.startWord.coerceIn(0, text.words.lastIndex)
                        val last = selected.endWord.coerceIn(first, text.words.lastIndex)
                        val startWord = text.words[first]
                        val endWord = text.words[last]
                        val radius = (startWord.height * fit * 0.45f).coerceIn(6f, 22f)
                        drawCircle(
                            color = Color(0xFF3B82F6),
                            radius = radius,
                            center = Offset(
                                dx + startWord.x * fit,
                                dy + (startWord.y + startWord.height) * fit + radius * 0.6f
                            )
                        )
                        drawCircle(
                            color = Color(0xFF3B82F6),
                            radius = radius,
                            center = Offset(
                                dx + (endWord.x + endWord.width) * fit,
                                dy + (endWord.y + endWord.height) * fit + radius * 0.6f
                            )
                        )
                    }
                }
            }
        }
    }
}

private fun Context.findFragmentActivity(): FragmentActivity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is FragmentActivity) return current
        current = current.baseContext
    }
    return null
}

@Composable
private fun ErrorScreen(message: String, onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Could not open this file", color = Color.White, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            message,
            color = Color.White.copy(alpha = 0.75f),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onBack) { Text("Back to library") }
    }
}
