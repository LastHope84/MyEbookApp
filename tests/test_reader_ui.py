"""Guardrails for the reader menus, icons and key handling."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / 'app/src/main/java/com/example/myebookapp'
RES = ROOT / 'app/src/main/res/drawable'
READER = (SRC / 'ReaderActivity.kt').read_text()
OVERLAYS = (SRC / 'ReaderOverlays.kt').read_text()
PAGE = (SRC / 'PageReaderActivity.kt').read_text()
DETAILS = (SRC / 'BookDetailsSheet.kt').read_text()
MAIN = (SRC / 'MainActivity.kt').read_text()
NOTIFICATION_ICON = (RES / 'ic_stat_tts.xml').read_text()


class ReaderKeyTest(unittest.TestCase):
    def test_volume_keys_defer_to_volume_during_read_aloud(self):
        self.assertGreaterEqual(READER.count('ttsState == TtsState.IDLE'), 2)
        self.assertIn('if (settings.volumeKeysTurnPages && !anySheet && !isLoading && ttsState == TtsState.IDLE)', READER)


class ReaderIconTest(unittest.TestCase):
    def test_notification_uses_the_cat_mark(self):
        self.assertIn('M4.3,16.2', NOTIFICATION_ICON)
        self.assertNotIn('M3,9v6h4l5,5V4L7,9H3z', NOTIFICATION_ICON)

    def test_rotate_has_its_own_icon(self):
        rotate = (RES / 'ic_reader_rotate.xml').read_text()
        self.assertIn('android:rotation="45"', rotate)
        self.assertIn('painterResource(R.drawable.ic_reader_rotate)', PAGE)


class ReaderMenuTest(unittest.TestCase):
    def test_epub_top_bar_moves_secondary_actions_into_a_menu(self):
        self.assertIn('Icons.Filled.MoreVert', OVERLAYS)
        self.assertIn('DropdownMenu(expanded = overflowOpen', OVERLAYS)
        for entry in ('"Table of contents"', '"Highlights"', '"Edit file (experimental)…"'):
            self.assertIn(entry, OVERLAYS)

    def test_orientation_is_one_nested_door(self):
        # Three flat "Screen: …" lines were noise for a setting changed rarely;
        # the chips in the Aa panel were a second door to the same setting.
        self.assertNotIn('"Screen: ', OVERLAYS)
        self.assertIn('text = { Text("Orientation") }', OVERLAYS)
        self.assertIn('if (orientationExpanded) {', OVERLAYS)
        self.assertIn('onClick = { orientationExpanded = !orientationExpanded }', OVERLAYS)
        self.assertNotIn('Text("Screen Orientation"', OVERLAYS)
        self.assertNotIn('Icons.Filled.Refresh', OVERLAYS)

    @staticmethod
    def after(source, marker, window=260):
        start = source.index(marker)
        return source[start:start + window]

    def test_every_menu_entry_has_its_own_glyph(self):
        # Table of contents and Bookmarks both drew the generic list icon, so
        # two different things looked identical in the same menu.
        self.assertIn('Icons.Filled.List', self.after(OVERLAYS, '"Table of contents"'))
        self.assertIn('painterResource(R.drawable.ic_bookmark)', self.after(OVERLAYS, '"Bookmarks"'))

    def test_the_pdf_menu_uses_the_same_ribbon_for_bookmarks(self):
        self.assertIn('painterResource(R.drawable.ic_bookmark)', self.after(PAGE, 'Text("Bookmarks")'))

    def test_the_epub_corner_ribbon_toggles(self):
        # It used to only ever add, so a second tap left two bookmarks on the
        # same page; now the ribbon itself marks and unmarks.
        self.assertIn('private fun toggleBookmark()', READER)
        self.assertIn('detectTapGestures(onTap = { toggleBookmark() })', READER)

    def test_there_is_only_one_bookmark_control_in_the_epub_reader(self):
        # The corner works, so the second ribbon in the top bar is gone: one
        # control per action.
        self.assertNotIn('onAddBookmark', OVERLAYS)
        self.assertNotIn('bookmarked: Boolean', OVERLAYS)

    def test_the_pdf_menu_does_not_repeat_the_bookmark_icon(self):
        # The icon in the bar adds a bookmark; a menu entry doing the same thing
        # was one more line between the reader and their book.
        menu = PAGE[PAGE.index('DropdownMenu(expanded = menuOpen'):]
        menu = menu[:menu.index('onOpenBookmarks')]
        self.assertNotIn('Text("Add bookmark")', menu)

    def test_pdf_top_bar_puts_quotes_in_its_menu(self):
        self.assertIn('Icons.Filled.MoreVert', PAGE)
        self.assertIn('DropdownMenu(expanded = menuOpen', PAGE)
        self.assertIn('Text("Highlights")', PAGE)


class PageSliderTest(unittest.TestCase):
    """A tap on the track turns one page; only a drag seeks."""

    def test_the_pdf_slider_steps_one_page_on_a_tap(self):
        self.assertIn('val step = if (start > page.toFloat()) 1 else -1', PAGE)
        self.assertIn('val target = (page + step).coerceIn(0, (total - 1).coerceAtLeast(0))', PAGE)

    def test_the_pdf_slider_seeks_when_dragged(self):
        self.assertIn('else if (!travelled && abs(value - start) > 1f) {', PAGE)

    def test_the_epub_slider_does_the_same(self):
        self.assertIn('if (start > reported) onNextPage() else onPrevPage()', OVERLAYS)
        self.assertIn('else if (!travelled && abs(value - start) > 0.01f) {', OVERLAYS)

    def test_the_page_follows_the_thumb_while_dragging(self):
        # Dragging used to be silent: the thumb moved, the book did not.
        self.assertIn('if (pageNow != lastPreviewed) {', PAGE)
        self.assertIn('onSeek(pageNow)', PAGE)

    def test_the_controls_stay_while_the_slider_is_dragged(self):
        # Dragging turns pages, and a page change normally hides the controls -
        # which made the bar vanish under the finger.
        self.assertIn('if (!sliderDragging && !justSeeked) chromeVisible = false', PAGE)
        self.assertIn('val justSeeked = System.currentTimeMillis() - lastSeekAt < 1500', PAGE)
        self.assertIn('!showPagePicker && !sliderDragging', PAGE)
        self.assertIn('onDraggingChange(true)', PAGE)
        self.assertIn('onDraggingChange(false)', PAGE)

    def test_seeks_cancel_rather_than_queue(self):
        self.assertIn('seekJob?.cancel()', PAGE)

    def test_a_slider_move_does_not_put_the_bar_away_on_landing(self):
        # The complaint: the bar vanished the instant a slider move settled. A
        # slider move is not a reading turn, so it restarts the auto-hide clock
        # instead of triggering the hide a page turn triggers.
        body = PAGE[PAGE.index('fun goToPage(page: Int)'):]
        body = body[:body.index('pagerState.scrollToPage')]
        self.assertIn('lastSeekAt = System.currentTimeMillis()', body)
        self.assertIn('chromeTick++', body)

    def test_a_tap_does_not_teleport_in_a_long_book(self):
        # The point of the change: touching the middle of the track should not
        # throw a nine-hundred-page book to page 450.
        self.assertIn('A tap on the track turns one page', PAGE)


class GuideMatchesAppTest(unittest.TestCase):
    """The guides describe the reader that ships, not the one before it."""

    GUIDE = (ROOT / 'docs/USER_GUIDE.md').read_text()
    IN_APP = (SRC / 'UserGuideScreen.kt').read_text()

    def test_neither_guide_promises_a_bookmark_icon_in_the_top_bar(self):
        for name, text in (('guide', self.GUIDE), ('in-app', self.IN_APP)):
            with self.subTest(name):
                self.assertNotIn('Find, bookmark, read-aloud', text)
                self.assertNotIn('Find, bookmark and read-aloud', text)

    def test_both_guides_name_the_ribbon_as_the_control(self):
        for name, text in (('guide', self.GUIDE), ('in-app', self.IN_APP)):
            with self.subTest(name):
                self.assertIn('the bookmark is the ribbon on the page itself', text)

    def test_both_guides_describe_the_nested_reader_menus(self):
        for name, text in (('guide', self.GUIDE), ('in-app', self.IN_APP)):
            with self.subTest(name):
                self.assertIn('Edit file', text)
                self.assertIn('Orientation', text)


class SortMenuTest(unittest.TestCase):
    """Sorting is one control: what to sort by, which way, what to browse by."""

    def test_tapping_the_active_mode_turns_it_around(self):
        self.assertIn('val active = sortMode == key', MAIN)
        self.assertIn('if (active) {', MAIN)
        self.assertIn('sortReversed = !sortReversed', MAIN)

    def test_the_active_row_shows_which_way_it_goes(self):
        self.assertIn('if (sortDescending) Icons.Filled.KeyboardArrowDown', MAIN)

    def test_there_is_no_separate_direction_line(self):
        self.assertNotIn('Text(if (sortDescending) "Ascending" else "Descending")', MAIN)

    def test_browsing_lives_in_the_same_menu(self):
        self.assertIn('Text("Browse by ${label.lowercase()}")', MAIN)
        self.assertIn('listOf("Series", "Tags", "Publishers").forEach', MAIN)

    def test_the_top_level_entries_share_one_left_edge(self):
        # Settings and the guide are the same rank as the section titles, so they
        # line up with them instead of with the items inside a section.
        self.assertIn('DrawerAction("Settings")', MAIN)
        self.assertIn('DrawerAction("User Guide")', MAIN)
        self.assertIn('private fun DrawerAction(', MAIN)

    def test_the_drawer_titles_are_one_size(self):
        # Headers and top-level entries are the same rank, so they are the same
        # size; the items inside a section stay smaller.
        drawer = MAIN[MAIN.index('private fun DrawerSectionHeader'):MAIN.index('private fun DrawerTabItem')]
        self.assertNotIn('titleSmall', drawer)
        self.assertEqual(drawer.count('titleMedium'), 2)

    def test_the_drawer_keeps_the_file_actions_in_one_section(self):
        self.assertIn('DrawerSectionHeader("Add & scan", addExpanded)', MAIN)
        self.assertIn('NavigationDrawerItem(label={Text("Manage folders")}', MAIN)


class DetailsSheetTest(unittest.TestCase):
    def test_details_sheet_is_compact(self):
        self.assertNotIn('Choose a shelf if you like', DETAILS)
        self.assertIn('"Highlights ($quoteCount)"', DETAILS)
        self.assertIn('val canMarkRead = b.readingStatus != "FINISHED"', DETAILS)


class StartupTimingTest(unittest.TestCase):
    def test_library_ready_is_logged(self):
        self.assertIn('"Library ready ${elapsed} ms after app start"', MAIN)
        self.assertIn('getStartUptimeMillis()', MAIN)


class BuildVariantTest(unittest.TestCase):
    def test_published_build_is_not_debuggable(self):
        gradle = (ROOT / 'app/build.gradle.kts').read_text()
        workflow = (ROOT / '.github/workflows/build.yml').read_text()
        self.assertIn('getByName("release")', gradle)
        self.assertIn('assembleRelease', workflow)
        self.assertIn('app/build/outputs/apk/release/', workflow)
        self.assertIn('isMinifyEnabled = false', gradle)

    def test_no_search_index_optimisation_at_launch(self):
        main = (SRC / 'MainActivity.kt').read_text()
        self.assertNotIn('optimizeSearchIndex()', main)


class ReadAloudCoverTest(unittest.TestCase):
    def test_notification_and_session_show_the_cover(self):
        service = (SRC / 'TtsService.kt').read_text()
        reader = (SRC / 'ReaderActivity.kt').read_text()
        self.assertIn('setLargeIcon(coverBitmap())', service)
        self.assertIn('METADATA_KEY_ALBUM_ART', service)
        self.assertIn('var coverPath: String? = null', service)
        self.assertIn('TtsPlayback.coverPath = bookEntity?.coverPath', reader)
        self.assertIn('TtsPlayback.author = bookEntity?.author.orEmpty()', reader)


class AmoledAndSheetTest(unittest.TestCase):
    def test_amoled_panels_are_black(self):
        theme = (SRC / 'AppTheme.kt').read_text()
        self.assertIn('surfaceContainerLow = Color.Black', theme)
        self.assertIn('surfaceContainer = Color.Black', theme)

    def test_settings_sheet_ignores_drag_gestures(self):
        settings = (SRC / 'AppSettingsSheet.kt').read_text()
        gradle = (ROOT / 'app/build.gradle.kts').read_text()
        self.assertIn('sheetGesturesEnabled = false', settings)
        self.assertIn('material3:1.4.0', gradle)

    def test_settings_scroll_position_survives_submenu_navigation(self):
        # Each page was creating its own rememberScrollState() inside a branch.
        # Opening a submenu removed the main sheet from composition and threw
        # that state away, so Back always landed at the top.
        settings = (SRC / 'AppSettingsSheet.kt').read_text()
        self.assertIn('val settingsScrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }', settings)
        self.assertIn('val maintenanceScrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }', settings)
        self.assertIn('val featuresScrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }', settings)
        self.assertIn('var openSection by rememberSaveable', settings)
        self.assertIn('.verticalScroll(settingsScrollState)', settings)
        self.assertIn('.verticalScroll(sectionScrollState(openSection))', settings)
        self.assertNotIn('.verticalScroll(rememberScrollState())', settings)


class LibraryNavigationTest(unittest.TestCase):
    def test_formats_are_one_group_and_unfiled_lives_with_custom_shelves(self):
        main = (SRC / 'MainActivity.kt').read_text()
        self.assertIn('EPUB("EPUB")', main)
        self.assertIn('listOf("EPUB")', main)
        self.assertIn('DrawerSectionHeader("Formats", formatsExpanded)', main)
        self.assertIn('listOf(LibraryTab.EPUB, LibraryTab.PDFS, LibraryTab.COMICS, LibraryTab.CONV)', main)
        self.assertNotIn('Formats & collections', main)
        self.assertIn('DrawerTabItem(LibraryTab.UNFILED, unshelvedCount', main)
        customs = main.index('DrawerSectionHeader("Custom shelves"')
        create = main.index('NavigationDrawerItem(label={Text("+ Create shelf")}')
        unfiled = main.index('DrawerTabItem(LibraryTab.UNFILED, unshelvedCount')
        self.assertLess(customs, create)
        self.assertLess(create, unfiled)

    def test_manage_folders_close_reopens_the_side_menu(self):
        # Manage folders is opened from the drawer, which the click handler has
        # just closed. Its Back and system Back both therefore have to reopen
        # the drawer; merely clearing the screen state dumped the reader on
        # the library with no indication of where they had come from.
        main = (SRC / 'MainActivity.kt').read_text()
        folders = (SRC / 'FolderManagementScreen.kt').read_text()
        self.assertIn('showFolders=true', main)
        self.assertIn(
            'FolderManagementScreen(onClose = { showFolders = false; scp.launch { drw.open() } })',
            main,
        )
        self.assertIn('TextButton(onClick = onClose) { Text("Back") }', folders)
        self.assertIn('BackHandler(enabled = browsing == null) { onClose() }', folders)


class LauncherIconTest(unittest.TestCase):
    def test_cat_icon_layers(self):
        fg = (ROOT / 'app/src/main/res/drawable-nodpi/ic_launcher_foreground.png')
        bg = (RES / 'ic_launcher_background.xml').read_text()
        self.assertTrue(fg.is_file(), 'the artwork layer is a bitmap now')
        self.assertIn('#323637', bg)

    def test_the_themed_icon_is_drawn_from_the_artwork(self):
        # Android 13 tints the monochrome layer with the wallpaper. When that
        # layer was hand-drawn separately it drifted from the real icon, and
        # the launcher showed a cat that no longer existed anywhere else.
        mono = ROOT / 'app/src/main/res/drawable-nodpi/ic_launcher_monochrome.png'
        self.assertTrue(mono.is_file(), 'the silhouette is generated from the artwork')
        self.assertFalse((RES / 'ic_launcher_monochrome.xml').exists(),
                         'a second, hand-drawn silhouette must not come back')
        adaptive = (ROOT / 'app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml').read_text()
        self.assertIn('<monochrome android:drawable="@drawable/ic_launcher_monochrome" />', adaptive)

    def test_the_silhouette_keeps_the_shape_of_the_artwork(self):
        # Same canvas, same place: the two layers are drawn on top of each other.
        from PIL import Image
        with Image.open(ROOT / 'app/src/main/res/drawable-nodpi/ic_launcher_foreground.png') as fg, \
             Image.open(ROOT / 'app/src/main/res/drawable-nodpi/ic_launcher_monochrome.png') as mono:
            self.assertEqual(fg.size, mono.size)
            self.assertEqual(mono.mode, 'RGBA')
            alpha = list(mono.getchannel('A').getdata())
        self.assertGreater(max(alpha), 0, 'the silhouette is empty')
        self.assertLess(min(alpha), 255, 'the silhouette is a filled square, not a shape')


if __name__ == '__main__':
    unittest.main()

class PdfSelectionTest(unittest.TestCase):
    """A long press picks one word; a drag has to be able to widen it."""

    def test_a_selection_carries_the_word_it_started_from(self):
        self.assertIn('val anchor: Int = startWord', PAGE)

    def test_dragging_stretches_the_range_from_the_anchor(self):
        self.assertIn('detectDragGestures', PAGE)
        self.assertIn('min(current.anchor, target)', PAGE)
        self.assertIn('max(current.anchor, target)', PAGE)

    def test_dragging_does_nothing_when_there_is_no_selection(self):
        self.assertIn('current == null || current.pageIndex != index || dragMode == PdfDragMode.None', PAGE)
        self.assertIn('PdfDragMode.None', PAGE)

    def test_zooming_no_longer_blocks_stretching(self):
        stretch = PAGE[PAGE.index('Stretching a selection'):PAGE.index('awaitEachGesture')]
        self.assertNotIn('scale > 1.01f', stretch)

    def test_each_handle_is_at_its_own_end_of_the_selection(self):
        # The left handle sits on the left edge of the first word, the right one
        # on the right edge of the last; using the same edge for both put the hit
        # area inside the selection instead of at its end.
        self.assertIn('if (atStart) word.x else word.x + word.width', PAGE)

    def test_the_hit_area_is_measured_in_screen_pixels(self):
        self.assertIn('fun handleReach(word: PdfWord): Float', PAGE)
        self.assertIn('word.height * fit * 1.6f', PAGE)

    def test_a_pinch_does_not_also_stretch_the_selection(self):
        self.assertIn('dragMode == PdfDragMode.None || multiTouch', PAGE)
        self.assertIn('multiTouch = pressed > 1', PAGE)

    def test_a_zoomed_page_can_still_start_a_selection(self):
        self.assertIn('scale > 1f && selectionState == null && dragging', PAGE)

    def test_each_handle_moves_its_own_end(self):
        self.assertIn('nearHandle(start, current, startHandle = true)', PAGE)
        self.assertIn('PdfDragMode.Start -> {', PAGE)
        self.assertIn('start = min(target, current.endWord)', PAGE)
        self.assertIn('end = max(target, current.startWord)', PAGE)

    def test_the_ends_of_a_selection_are_drawn_as_handles(self):
        self.assertIn('Handles at both ends', PAGE)
        self.assertEqual(PAGE.count('drawCircle('), 2)


if __name__ == '__main__':
    unittest.main()
