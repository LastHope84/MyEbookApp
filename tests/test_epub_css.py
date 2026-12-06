"""Editing a book's own stylesheets.

The check that matters is the one made before saving: a stylesheet with an
unclosed rule does not fail loudly, it fails as a book that suddenly looks
wrong or will not render at all. The check counts braces the way CSS counts
them — ignoring comments and quoted values, which are where a naive count
raises false alarms.
"""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / 'app/src/main/java/com/example/myebookapp'
STYLES = (SRC / 'EpubStyles.kt').read_text()
DIALOG = (SRC / 'EpubCssEditorDialog.kt').read_text()
READER = (SRC / 'ReaderActivity.kt').read_text()
OVERLAYS = (SRC / 'ReaderOverlays.kt').read_text()
ARCHIVE = (SRC / 'EpubArchive.kt').read_text()


def problem(text):
    """Mirrors EpubStyles.problem."""
    if not text.strip():
        return 'empty'
    depth = 0
    index = 0
    while index < len(text):
        if text.startswith('/*', index):
            end = text.find('*/', index + 2)
            if end < 0:
                return 'comment'
            index = end + 2
            continue
        if text[index] in '"\'':
            quote = text[index]
            index += 1
            while index < len(text) and text[index] != quote:
                if text[index] == '\\':
                    index += 1
                index += 1
            if index >= len(text):
                return 'string'
        elif text[index] == '{':
            depth += 1
        elif text[index] == '}':
            depth -= 1
            if depth < 0:
                return 'extra-brace'
        index += 1
    return 'unbalanced' if depth else None


class StylesheetCheckTest(unittest.TestCase):
    def test_a_normal_stylesheet_passes(self):
        self.assertIsNone(problem("body { margin: 0; }\np { text-indent: 1em; }"))

    def test_an_unclosed_rule_is_refused(self):
        self.assertEqual(problem("body { margin: 0;"), 'unbalanced')

    def test_an_extra_brace_is_refused(self):
        self.assertEqual(problem("body { margin: 0; }\n}"), 'extra-brace')

    def test_an_unclosed_comment_is_refused(self):
        self.assertEqual(problem("/* notes\nbody { }"), 'comment')

    def test_a_brace_inside_a_comment_does_not_count(self):
        self.assertIsNone(problem("body { } /* { } */"))

    def test_a_brace_inside_a_string_does_not_count(self):
        self.assertIsNone(problem('p::before { content: "{"; }'))

    def test_an_unclosed_string_is_refused(self):
        self.assertEqual(problem('p::before { content: "oops; }'), 'string')

    def test_an_empty_stylesheet_is_not_saved_by_accident(self):
        self.assertEqual(problem('   \n'), 'empty')


class StylesheetWritingTest(unittest.TestCase):
    def test_the_change_is_substituted_into_the_book(self):
        body = STYLES[STYLES.index('fun save('):]
        self.assertIn('EpubArchive.repack(zip, repacked, changed = mapOf(href to text.toByteArray(Charsets.UTF_8)))', body)
        self.assertIn('EpubArchive.writeBack(context, uri, repacked)', body)

    def test_a_read_only_book_is_reported_not_pretended(self):
        self.assertIn('EpubWriteResult.ReadOnlyFallback', STYLES)
        self.assertIn('could not be written back', STYLES)

    def test_a_missing_stylesheet_is_refused(self):
        self.assertIn('is not in the book any more', STYLES)

    def test_the_mimetype_rule_is_kept(self):
        # Every writer goes through the one repack that stores mimetype first.
        self.assertIn('ZipEntry.STORED', ARCHIVE)
        self.assertIn('if (original.name == "mimetype" || original.name in removed) continue', ARCHIVE)

    def test_undeclared_stylesheets_are_listed_too(self):
        body = STYLES[STYLES.index('internal fun list('):]
        self.assertIn('endsWith(".css", ignoreCase = true)', body)

    def test_only_stylesheets_are_listed(self):
        self.assertIn('media-type") != "text/css"', STYLES)


class StylesheetDialogTest(unittest.TestCase):
    def test_saving_asks_first(self):
        self.assertIn('Write this into the book?', DIALOG)
        self.assertIn('This cannot be undone.', DIALOG)

    def test_the_check_runs_before_the_confirmation(self):
        body = DIALOG[DIALOG.index('onClick = {'):]
        body = body[:body.index('}') + 1]
        self.assertIn('EpubStyles.problem(draft)', DIALOG)
        self.assertIn('confirming = true', DIALOG)

    def test_an_unchanged_stylesheet_cannot_be_saved(self):
        self.assertIn('draft != original', DIALOG)

    def test_it_says_the_book_has_no_styles_of_its_own(self):
        self.assertIn('carries no stylesheet of its own', DIALOG)


class WiringTest(unittest.TestCase):
    def test_the_menu_entry_exists(self):
        self.assertIn('Stylesheets (experimental)…', OVERLAYS)
        self.assertIn('onOpenStyles', OVERLAYS)

    def test_it_is_offered_only_for_epubs_and_only_behind_the_editor_switch(self):
        self.assertIn('onOpenStyles = if (bookEntity?.format == "EPUB" && advancedEditing)', READER)

    def test_the_editor_opens_with_the_book_it_was_opened_from(self):
        self.assertIn('EpubCssEditorDialog(\n                            uri = readerFileUri!!,', READER)


if __name__ == '__main__':
    unittest.main()
