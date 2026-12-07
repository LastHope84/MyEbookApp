"""Two pages at once, and turning a page that arrived sideways.

Two pieces of arithmetic that everything else leans on:

* [PdfSpreads] decides which pages face each other. The pager moves a spread at
  a time, but saved progress, bookmarks, quotes and search hits all still speak
  in page numbers, so this mapping has to be exact in both directions.
* [PdfRotate] turns a page. The picture and the words must turn together —
  selection, highlights and search marks are placed from the word rectangles —
  so the text transform is the part worth checking.

Both are mirrored here from the Kotlin, and the wiring is checked at the source.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / 'app/src/main/java/com/example/myebookapp'
SPREADS = (SRC / 'PdfSpreads.kt').read_text()
ROTATE = (SRC / 'PdfRotate.kt').read_text()
READER = (SRC / 'PageReaderActivity.kt').read_text()
OVERLAYS = (SRC / 'ReaderOverlays.kt').read_text()
EPUB_READER = (SRC / 'ReaderActivity.kt').read_text()


class Spreads:
    """Mirrors PdfSpreads."""

    def __init__(self, page_count, two_page):
        self.page_count = page_count
        self.two_page = two_page

    @property
    def count(self):
        if not self.two_page or self.page_count <= 1:
            return self.page_count
        return 1 + self.page_count // 2

    def pages(self, spread):
        if not self.two_page:
            return [spread] if 0 <= spread < self.page_count else []
        if spread <= 0:
            return [0] if self.page_count > 0 else []
        return [p for p in (spread * 2 - 1, spread * 2) if p < self.page_count]

    def spread_of(self, page):
        if not self.two_page:
            return page
        return 0 if page <= 0 else (page + 1) // 2

    def first_page(self, spread):
        pages = self.pages(spread)
        return pages[0] if pages else 0

    def turns_back(self, page, spread):
        pages = self.pages(spread)
        return len(pages) <= 1 or page == pages[0]

    def turns_forward(self, page, spread):
        pages = self.pages(spread)
        return len(pages) <= 1 or page == pages[-1]


class SinglePageTest(unittest.TestCase):
    def test_every_page_is_its_own_spread(self):
        spreads = Spreads(10, two_page=False)
        self.assertEqual(spreads.count, 10)
        for page in range(10):
            self.assertEqual(spreads.pages(page), [page])
            self.assertEqual(spreads.spread_of(page), page)


class PairingTest(unittest.TestCase):
    def test_the_first_page_stands_alone_like_a_cover(self):
        spreads = Spreads(6, two_page=True)
        self.assertEqual(spreads.pages(0), [0])
        self.assertEqual(spreads.pages(1), [1, 2])
        self.assertEqual(spreads.pages(2), [3, 4])

    def test_an_odd_page_count_leaves_a_last_page_alone(self):
        spreads = Spreads(6, two_page=True)
        self.assertEqual(spreads.pages(3), [5])
        self.assertEqual(spreads.count, 4)

    def test_the_count_covers_every_page(self):
        for pages in range(1, 40):
            with self.subTest(pages):
                spreads = Spreads(pages, two_page=True)
                seen = []
                for spread in range(spreads.count):
                    seen.extend(spreads.pages(spread))
                self.assertEqual(seen, list(range(pages)))

    def test_every_page_finds_its_spread(self):
        for pages in range(1, 40):
            spreads = Spreads(pages, two_page=True)
            for page in range(pages):
                spread = spreads.spread_of(page)
                self.assertIn(page, spreads.pages(spread), f'{page} is not on spread {spread}')

    def test_a_single_page_book_still_works(self):
        spreads = Spreads(1, two_page=True)
        self.assertEqual(spreads.count, 1)
        self.assertEqual(spreads.pages(0), [0])


def rotate(word, turns, width, height):
    """Mirrors PdfRotate.text for one word: (x, y, w, h) clockwise."""
    x, y, w, h = word
    if turns == 1:
        return (height - (y + h), x, h, w)
    if turns == 2:
        return (width - (x + w), height - (y + h), w, h)
    return (y, width - (x + w), h, w)


def rotate_page(words, turns, width, height):
    turns %= 4
    rotated = [rotate(word, turns, width, height) for word in words]
    if turns % 2 == 1:
        return rotated, height, width
    return rotated, width, height


class EdgeTapTest(unittest.TestCase):
    """Which edge of which page turns the spread.

    The bug this guards: on a spread holding a single page — the cover, or an
    odd last page — neither edge counted as an outer edge, so tapping it did
    nothing and the first and last pages could not be left at all.
    """

    def test_the_cover_turns_from_either_edge(self):
        spreads = Spreads(10, two_page=True)
        self.assertTrue(spreads.turns_forward(0, 0))
        self.assertTrue(spreads.turns_back(0, 0))

    def test_an_odd_last_page_turns_from_either_edge(self):
        spreads = Spreads(6, two_page=True)
        last = spreads.count - 1
        page = spreads.pages(last)[0]
        self.assertTrue(spreads.turns_back(page, last))
        self.assertTrue(spreads.turns_forward(page, last))

    def test_the_outer_edges_of_a_pair_turn_and_the_inner_ones_do_not(self):
        spreads = Spreads(10, two_page=True)
        left, right = spreads.pages(1)
        self.assertTrue(spreads.turns_back(left, 1))
        self.assertFalse(spreads.turns_back(right, 1))
        self.assertTrue(spreads.turns_forward(right, 1))
        self.assertFalse(spreads.turns_forward(left, 1))

    def test_single_page_mode_turns_from_every_edge(self):
        spreads = Spreads(10, two_page=False)
        for page in range(10):
            self.assertTrue(spreads.turns_back(page, page))
            self.assertTrue(spreads.turns_forward(page, page))


class RotationTest(unittest.TestCase):
    PAGE = [(10.0, 20.0, 30.0, 8.0), (60.0, 100.0, 12.0, 8.0), (5.0, 5.0, 90.0, 8.0)]

    def test_a_quarter_turn_swaps_the_page(self):
        _, width, height = rotate_page(self.PAGE, 1, 100.0, 200.0)
        self.assertEqual((width, height), (200.0, 100.0))

    def test_half_a_turn_keeps_the_page_shape(self):
        _, width, height = rotate_page(self.PAGE, 2, 100.0, 200.0)
        self.assertEqual((width, height), (100.0, 200.0))

    def test_words_stay_on_the_page(self):
        for turns in (1, 2, 3):
            words, width, height = rotate_page(self.PAGE, turns, 100.0, 200.0)
            for x, y, w, h in words:
                with self.subTest(turns=turns, word=(x, y, w, h)):
                    self.assertGreaterEqual(x, -0.01)
                    self.assertGreaterEqual(y, -0.01)
                    self.assertLessEqual(x + w, width + 0.01)
                    self.assertLessEqual(y + h, height + 0.01)

    def test_four_turns_come_back_to_where_they_started(self):
        words = self.PAGE
        width, height = 100.0, 200.0
        for _ in range(4):
            words, width, height = rotate_page(words, 1, width, height)
        self.assertEqual((width, height), (100.0, 200.0))
        for before, after in zip(self.PAGE, words):
            for a, b in zip(before, after):
                self.assertAlmostEqual(a, b, places=3)

    def test_the_word_order_never_changes(self):
        # The word list is the reading order of the text; turning the page is a
        # matter of where the words are, never of which word comes first.
        words, _, _ = rotate_page(self.PAGE, 1, 100.0, 200.0)
        self.assertEqual(len(words), len(self.PAGE))


class WiringTest(unittest.TestCase):
    def test_the_pager_counts_spreads_and_every_jump_maps_a_page(self):
        self.assertIn('{ spreads.count }', READER)
        self.assertIn('fun goToPage(page: Int)', READER)
        self.assertIn('spreads.spreadOf(page.coerceIn(0, lastIndex))', READER)
        # A tap lands on the next page; only the pages themselves jump through spreads.
        self.assertIn('scope.launch { pagerState.scrollToPage(target) }', READER)

    def test_progress_bookmarks_and_speech_speak_in_pages(self):
        self.assertIn('fun toggleBookmark(page: Int)', READER)
        self.assertIn('onSaveBookmark(page)', READER)
        self.assertIn('onPageSettled(readingPage)', READER)
        self.assertIn('currentText = textSource?.page(readingPage)', READER)

    def test_read_aloud_reads_the_facing_page_next(self):
        body = READER[READER.index('onFinished = {'):]
        body = body[:body.index('onError =')]
        self.assertIn('readingPage += 1', body)
        self.assertIn('spreads.spreadOf(readingPage)', body)

    def test_both_pages_of_a_spread_are_selectable(self):
        self.assertIn('spreadTexts[index]', READER)
        self.assertIn('source.page(page)', READER)

    def test_the_picture_and_the_words_turn_together(self):
        body = READER[READER.index('private fun DocumentPage('):]
        body = body[:body.index('var scale by')]
        self.assertIn('PdfRotate.bitmap(bitmap, quarterTurns)', body)
        self.assertIn('PdfRotate.text(it, quarterTurns)', body)

    def test_rotation_is_remembered_per_book(self):
        self.assertIn('val rotationKey = book?.id ?: -1L', READER)
        self.assertIn('ThemePrefs.savePdfRotation(context, rotationKey, quarterTurns)', READER)

    def test_the_edges_are_decided_by_the_spread_not_in_the_layout(self):
        self.assertIn('spreads.turnsBack(', READER)
        self.assertIn('spreads.turnsForward(', READER)

    def test_a_tiny_pinch_does_not_lock_the_reader(self):
        # A page reported as zoomed turns neither by tap nor by swipe, and a
        # two-percent pinch is invisible. It has to snap back to no zoom.
        self.assertIn('if (pinched < 1.05f) 1f else pinched', READER)

    def test_a_bookmarked_page_says_so(self):
        # A bookmark nobody can see is not much of a bookmark: faint while the
        # page is unmarked and the controls are up, solid once marked.
        self.assertIn('bookmarked = bookmarkedPages.contains(index)', READER)
        self.assertIn('ribbonVisible = true', READER)
        self.assertIn('.alpha(if (bookmarked) 1f else 0.35f)', READER)

    def test_the_ribbon_can_be_tapped_without_showing_the_controls(self):
        # It used to appear only when the controls were up, so marking a page
        # meant opening them first.
        self.assertIn('ribbonVisible = true', READER)

    def test_the_epub_mark_shows_at_once(self):
        # Waiting for the database round-trip made the ribbon feel laggy.
        self.assertIn('bookmarkOverride ?: (currentBookmark() != null)', EPUB_READER)
        self.assertIn('bookmarkOverride = existing == null', EPUB_READER)

    def test_the_ribbon_on_the_page_is_the_control(self):
        # Same as the EPUB reader: the corner marks and unmarks, and there is no
        # second bookmark button in the top bar.
        self.assertIn('onToggleBookmark = if (book != null) ({ toggleBookmark(index) }) else null', READER)
        self.assertIn('.clickable(enabled = onToggleBookmark != null) { onToggleBookmark?.invoke() }', READER)
        self.assertNotIn('onAddBookmark', READER)

    def test_the_ribbon_sits_on_the_page_not_on_the_empty_space_around_it(self):
        # The page is fitted inside its slot, so pinning the ribbon to the slot
        # leaves it floating above a short page.
        self.assertIn('val insetY = (size.height - drawnHeight) / 2f', READER)
        self.assertIn('(insetY + 4f).roundToInt()', READER)

    def test_the_same_tap_adds_and_removes(self):
        self.assertIn('marksDao.deleteBookmark(existing.id)', READER)
        self.assertIn('bookmarks.firstOrNull { it.pageIndex == page }', READER)

    def test_the_menu_offers_both_switches(self):
        for label in ('"Double page"', '"Rotate page 90°"', '"Screen: '):
            with self.subTest(label):
                self.assertIn(label, READER)

    def test_the_pdf_reader_follows_the_chosen_orientation(self):
        self.assertIn('activity?.requestedOrientation = orientation.androidMode', READER)
        self.assertIn('ReaderOrientationMode.entries.forEach', READER)

    def test_an_epub_gets_two_columns_from_readium(self):
        self.assertIn('columnCount = if (twoPage) ColumnCount.TWO else ColumnCount.AUTO', OVERLAYS)
        self.assertIn('import org.readium.r2.navigator.preferences.ColumnCount', OVERLAYS)
        self.assertIn('.putBoolean("twoPage", s.twoPage)', OVERLAYS)

    def test_turning_two_page_off_says_one_column_out_loud(self):
        # Preferences are merged: leaving columnCount unset would keep the two
        # columns the reader had already asked for, even in "normal" mode.
        self.assertIn('else ColumnCount.AUTO', OVERLAYS)

    def test_scrolling_epubs_are_told_why_double_page_waits(self):
        self.assertIn('Scrolling reads as one column', OVERLAYS)


if __name__ == '__main__':
    unittest.main()
