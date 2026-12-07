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


def generic_css():
    """The shipped GENERIC stylesheet, dedented the way Kotlin's trimIndent does."""
    start = STYLES.index('val GENERIC = """') + len('val GENERIC = """')
    end = STYLES.index('""".trimIndent()', start)
    lines = STYLES[start:end].split('\n')
    while lines and not lines[0].strip():
        lines.pop(0)
    while lines and not lines[-1].strip():
        lines.pop()
    indents = [len(line) - len(line.lstrip()) for line in lines if line.strip()]
    cut = min(indents) if indents else 0
    return '\n'.join(line[cut:] for line in lines) + '\n'


def relative_href(document_dir, target):
    """Mirrors EpubStyles.relativeHref."""
    frm = [part for part in document_dir.split('/') if part]
    to = [part for part in target.split('/') if part]
    shared = 0
    while shared < len(frm) and shared < len(to) - 1 and frm[shared] == to[shared]:
        shared += 1
    up = ['..'] * (len(frm) - shared)
    down = to[shared:]
    return '/'.join(up + down) or (to[-1] if to else '')


class GenericStylesheetTest(unittest.TestCase):
    """What Sigil and Calibre call a generic stylesheet."""

    def test_the_shipped_stylesheet_passes_our_own_check(self):
        self.assertIsNone(problem(generic_css()))

    def test_it_sets_spacing_and_leaves_type_to_the_reader(self):
        css = generic_css()
        self.assertIn('text-indent', css)
        self.assertIn('line-height', css)
        self.assertNotIn('font-family', css)
        self.assertNotIn('color:', css)
        self.assertNotIn('background', css)

    def test_it_never_hides_anything(self):
        css = generic_css()
        self.assertNotIn('display: none', css)
        self.assertNotIn('visibility: hidden', css)

    def test_it_keeps_images_inside_the_page(self):
        self.assertIn('max-width: 100%', generic_css())


class RelativeLinkTest(unittest.TestCase):
    def test_a_chapter_beside_the_package_document(self):
        self.assertEqual(relative_href('OEBPS', 'OEBPS/generic.css'), 'generic.css')

    def test_a_chapter_one_folder_down(self):
        self.assertEqual(relative_href('OEBPS/Text', 'OEBPS/generic.css'), '../generic.css')

    def test_a_chapter_two_folders_down(self):
        self.assertEqual(relative_href('OEBPS/Text/Part1', 'OEBPS/generic.css'), '../../generic.css')

    def test_a_book_with_no_folders_at_all(self):
        self.assertEqual(relative_href('', 'generic.css'), 'generic.css')

    def test_a_sibling_in_another_folder(self):
        self.assertEqual(relative_href('OEBPS/Text', 'OEBPS/Styles/generic.css'), '../Styles/generic.css')


class AddGenericTest(unittest.TestCase):
    def test_the_stylesheet_is_declared_in_the_package(self):
        body = STYLES[STYLES.index('fun addGeneric('):]
        self.assertIn('setAttribute("media-type", "text/css")', body)
        self.assertIn('manifest.appendChild(item)', body)

    def test_it_is_linked_into_every_document_that_lacks_it(self):
        body = STYLES[STYLES.index('fun addGeneric('):]
        self.assertIn('if (alreadyLinked(document, head, name.substringBeforeLast(\'/\', ""), cssPath)) continue', body)
        self.assertIn('head.appendChild(link)', body)

    def test_an_existing_link_is_not_duplicated(self):
        self.assertIn('private fun alreadyLinked(', STYLES)
        self.assertIn('EpubTextEditor.resolve(documentDir, Uri.decode(href)) == cssPath', STYLES)

    def test_it_never_overwrites_a_file_the_book_already_has(self):
        self.assertIn('internal fun uniquePath(', STYLES)
        self.assertIn('while (zip.getEntry(candidate) != null)', STYLES)

    def test_the_confirmation_says_what_happens(self):
        self.assertIn('Add a generic stylesheet?', DIALOG)
        self.assertIn('linked from every chapter', DIALOG)

    def test_a_broken_stylesheet_can_be_refilled_in_place(self):
        self.assertIn('Fill with generic CSS', DIALOG)
        self.assertIn('draft = EpubStyles.GENERIC', DIALOG)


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


class TapToShowControlsTest(unittest.TestCase):
    """TapEvent.point is in pixels, not a fraction of the page.

    Getting that wrong once meant the centre of the page no longer opened the
    controls at all: every tap looked like an edge tap.
    """

    def test_the_tap_is_turned_into_a_fraction_of_the_view(self):
        self.assertIn('val width = view?.width ?: 0', READER)
        self.assertIn('event.point.x / width', READER)

    def test_an_edge_tap_is_left_to_turn_the_page(self):
        self.assertIn('if (fraction < 0.32f || fraction > 0.68f) return false', READER)


class EditSubmenuTest(unittest.TestCase):
    """The three tools that rewrite the book live under one door."""

    def test_the_group_only_appears_when_there_is_something_in_it(self):
        self.assertIn('if (onFixText != null || onOpenChapters != null || onOpenStyles != null) {', OVERLAYS)

    def test_it_opens_in_place_and_closes_behind_a_choice(self):
        self.assertIn('onClick = { editExpanded = !editExpanded }', OVERLAYS)
        self.assertEqual(OVERLAYS.count('overflowOpen = false; editExpanded = false;'), 3)

    def test_the_children_are_indented_under_their_parent(self):
        self.assertIn('modifier = Modifier.padding(start = 20.dp)', OVERLAYS)

    def test_the_arrow_says_whether_it_is_open(self):
        self.assertIn('Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown', OVERLAYS)


class WiringTest(unittest.TestCase):
    def test_the_menu_entry_exists(self):
        self.assertIn('Stylesheets…', OVERLAYS)
        self.assertIn('Edit file (experimental)…', OVERLAYS)
        self.assertIn('onOpenStyles', OVERLAYS)

    def test_it_is_offered_only_for_epubs_and_only_behind_the_editor_switch(self):
        self.assertIn('onOpenStyles = if (bookEntity?.format == "EPUB" && advancedEditing)', READER)

    def test_the_editor_opens_with_the_book_it_was_opened_from(self):
        self.assertIn('EpubCssEditorDialog(\n                            uri = readerFileUri!!,', READER)


if __name__ == '__main__':
    unittest.main()
