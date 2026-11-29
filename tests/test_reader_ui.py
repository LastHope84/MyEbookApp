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
        self.assertIn('painterResource(R.drawable.ic_reader_rotate)', OVERLAYS)


class ReaderMenuTest(unittest.TestCase):
    def test_epub_top_bar_moves_secondary_actions_into_a_menu(self):
        self.assertIn('Icons.Filled.MoreVert', OVERLAYS)
        self.assertIn('DropdownMenu(expanded = overflowOpen', OVERLAYS)
        for entry in ('"Table of contents"', '"Rotate"', '"Quotes"'):
            self.assertIn(entry, OVERLAYS)
        self.assertNotIn('Icons.Filled.Refresh', OVERLAYS)

    def test_pdf_top_bar_puts_quotes_in_its_menu(self):
        self.assertIn('Icons.Filled.MoreVert', PAGE)
        self.assertIn('DropdownMenu(expanded = menuOpen', PAGE)
        self.assertIn('Text("Quotes")', PAGE)


class DetailsSheetTest(unittest.TestCase):
    def test_details_sheet_is_compact(self):
        self.assertNotIn('Choose a shelf if you like', DETAILS)
        self.assertIn('"Quotes ($quoteCount)"', DETAILS)
        self.assertIn('val canMarkRead = b.readingStatus != "FINISHED"', DETAILS)


class StartupTimingTest(unittest.TestCase):
    def test_library_ready_is_logged(self):
        self.assertIn('"Library ready ${elapsed} ms after app start"', MAIN)
        self.assertIn('getStartUptimeMillis()', MAIN)


if __name__ == '__main__':
    unittest.main()
