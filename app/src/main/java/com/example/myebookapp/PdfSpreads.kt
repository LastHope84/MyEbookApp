package com.example.myebookapp

/**
 * How pages pair in the two-page view, for tablets and anything else wide
 * enough to hold two pages side by side.
 *
 * The first page stands alone, the way a cover does in a printed book; every
 * later pair faces each other. That is the convention readers expect, and it
 * also means page 2 sits on the left of a spread rather than alone in the
 * middle of one.
 *
 * The reader's pager moves one spread at a time, so this is the only place that
 * knows how a spread maps back to page numbers. Everything else — saved
 * progress, bookmarks, quotes, search jumps — keeps speaking in pages, which is
 * why those need no changes at all.
 */
internal class PdfSpreads(val pageCount: Int, val twoPage: Boolean) {

    /** How many pager pages there are: spreads when paired, pages otherwise. */
    val count: Int = when {
        !twoPage || pageCount <= 1 -> pageCount
        // The lone first page, then the facing pairs.
        else -> 1 + pageCount / 2
    }

    /** The pages shown together, in reading order. The last spread may hold one. */
    fun pages(spread: Int): List<Int> {
        if (!twoPage) return listOf(spread).filter { it in 0 until pageCount }
        if (spread <= 0) return listOf(0).filter { it in 0 until pageCount }
        return listOf(spread * 2 - 1, spread * 2).filter { it < pageCount }
    }

    /** Which spread a page belongs to, for jumping from a search hit or a bookmark. */
    fun spreadOf(page: Int): Int = when {
        !twoPage -> page
        page <= 0 -> 0
        else -> (page + 1) / 2
    }

    /** The page that speaks for the spread: the one progress is saved against. */
    fun firstPage(spread: Int): Int = pages(spread).firstOrNull() ?: 0

    /**
     * Whether a tap on the left edge of [pageIndex] should turn the page back.
     * Only the outer edge of a spread turns it — the inner edges belong to the
     * page beside them — and a spread holding one page has both edges outer,
     * or the cover and an odd last page could never be left.
     */
    fun turnsBack(pageIndex: Int, spread: Int): Boolean {
        val pages = pages(spread)
        return pages.size <= 1 || pageIndex == pages.first()
    }

    fun turnsForward(pageIndex: Int, spread: Int): Boolean {
        val pages = pages(spread)
        return pages.size <= 1 || pageIndex == pages.last()
    }
}
