"""Correcting words inside an EPUB without touching its markup.

This mirrors the text-node walk in EpubTextEditor.kt: a replacement is applied to
the characters inside paragraphs and headings only, never to tags, attributes or
stylesheets. The Kotlin uses org.w3c.dom; here Python's DOM does the same job, so
the behaviour being checked is the same one.

The real risk with this feature is not the replacement itself but where it can
land: inside a <script>, across an <i>, or in a file the reader never sees. Those
are the cases tested.
"""
import re
import unittest
from pathlib import Path
from xml.dom import minidom

ROOT = Path(__file__).resolve().parents[1]
SRC = (ROOT / 'app/src/main/java/com/example/myebookapp')
EDITOR = (SRC / 'EpubTextEditor.kt').read_text()
DIALOG = (SRC / 'EpubTextFixDialog.kt').read_text()
READER = (SRC / 'ReaderActivity.kt').read_text()

CHAPTER = '''<?xml version="1.0" encoding="utf-8"?>
<html xmlns="http://www.w3.org/1999/xhtml"><head><title>Cicheto</title>
<style>p.cicheto { color: #cicheto; }</style></head>
<body><p>Si serve su pane, su <i>stuzzicadenti</i> o su carta da formaggio.</p>
<p>Un altro cicheto, per sicurezza.</p>
<script>var cicheto = "cicheto";</script>
</body></html>'''


def text_nodes(node, into):
    if node.nodeType == node.TEXT_NODE:
        into.append(node)
        return
    if node.nodeType == node.ELEMENT_NODE and node.tagName.lower() in ('script', 'style'):
        return
    for child in node.childNodes:
        text_nodes(child, into)


def replace_in_document(source, find, replacement, tidy=False):
    document = minidom.parseString(source)
    nodes = []
    text_nodes(document, nodes)
    count = 0
    for node in nodes:
        if find not in node.data:
            continue
        count += node.data.count(find)
        updated = node.data.replace(find, replacement)
        if tidy:
            updated = re.sub(' {2,}', ' ', updated)
        node.data = updated
    return document, count


class TextNodeOnlyTest(unittest.TestCase):
    def test_words_are_replaced(self):
        document, count = replace_in_document(CHAPTER, 'cicheto', 'cicheto corretto')
        self.assertEqual(count, 1)
        self.assertIn('Un altro cicheto corretto', document.toxml())

    def test_markup_is_never_touched(self):
        document, _ = replace_in_document(CHAPTER, 'cicheto', 'bacaro')
        xml = document.toxml()
        self.assertIn('<i>stuzzicadenti</i>', xml)
        self.assertIn('xmlns="http://www.w3.org/1999/xhtml"', xml)
        self.assertIn('<title>', xml)

    def test_a_stylesheet_is_left_alone(self):
        document, count = replace_in_document(CHAPTER, '#cicheto', '#bacaro')
        self.assertEqual(count, 0)
        self.assertIn('#cicheto', document.toxml())

    def test_a_script_is_left_alone(self):
        _, count = replace_in_document(CHAPTER, '"cicheto"', '"bacaro"')
        self.assertEqual(count, 0)

    def test_a_phrase_split_by_italics_is_not_half_replaced(self):
        # "su stuzzicadenti" spans a tag, so the plain text never contains it.
        _, count = replace_in_document(CHAPTER, 'su stuzzicadenti', 'su stecchini')
        self.assertEqual(count, 0)

    def test_every_occurrence_in_a_document_is_counted(self):
        source = '<html><body><p>cicheto e cicheto</p><p>cicheto</p></body></html>'
        document, count = replace_in_document(source, 'cicheto', 'bacaro')
        self.assertEqual(count, 3)
        self.assertNotIn('cicheto', document.toxml())


class DeletionTest(unittest.TestCase):
    """Removing text outright, which is the other half of correcting it."""

    def test_leaving_the_replacement_empty_removes_the_words(self):
        document, count = replace_in_document(CHAPTER, ', per sicurezza', '')
        self.assertEqual(count, 1)
        self.assertNotIn('per sicurezza', document.toxml())
        self.assertIn('Un altro cicheto.', document.toxml())

    def test_deleting_a_word_can_leave_a_double_space(self):
        # Removing "su" leaves both spaces that sat around it: that gap is what
        # the tidy option exists for.
        document, count = replace_in_document('<p>pane su cicheto</p>', 'su', '')
        self.assertEqual(count, 1)
        self.assertEqual(document.documentElement.firstChild.data, 'pane  cicheto')

    def test_the_leftover_spaces_can_be_closed_up(self):
        document, _ = replace_in_document('<p>pane  su cicheto</p>', 'cicheto', '', tidy=True)
        self.assertEqual(document.documentElement.firstChild.data, 'pane su ')

    def test_only_plain_spaces_are_run_together(self):
        # Line breaks and non-breaking spaces are layout, not typing.
        source = '<p>a  b\n\nc\u00a0\u00a0d</p>'
        document, _ = replace_in_document(source, 'b', '', tidy=True)
        self.assertEqual(document.documentElement.firstChild.data, 'a \n\nc\u00a0\u00a0d')


class CoverEmbeddingTest(unittest.TestCase):
    """The edited cover has to end up inside the book, not only on the shelf."""

    EDITOR_META = (SRC / 'EpubMetadataEditor.kt').read_text()
    MAIN = (SRC / 'MainActivity.kt').read_text()

    def test_the_cover_bytes_are_actually_written(self):
        self.assertIn('cover = EpubTextEditor.resolve(opfDir, Uri.decode(href)) to bytes', self.EDITOR_META)

    def test_a_book_without_a_cover_gets_one_added(self):
        self.assertIn('if (cov != null && !wroteCover)', self.EDITOR_META)
        self.assertIn('images/cover.jpg', self.EDITOR_META)

    def test_the_manifest_item_is_marked_as_the_cover(self):
        self.assertIn('"cover-image"', self.EDITOR_META)
        self.assertIn('setMetaCover', self.EDITOR_META)

    def test_removing_the_cover_removes_the_file_too(self):
        self.assertIn('skip.add(EpubTextEditor.resolve(opfDir, Uri.decode(href)))', self.EDITOR_META)

    def test_a_placeholder_is_never_written_into_a_book(self):
        # "Unknown" on the shelf means "we do not know"; the book's own value stays.
        self.assertIn('if (v.isBlank() || v.equals("Unknown", true)) return', self.EDITOR_META)
        self.assertIn('!ed.author.equals("Unknown", true)', self.EDITOR_META)

    def test_a_read_only_book_says_so(self):
        self.assertIn('The book file is read-only, so it was not changed.', self.MAIN)

    def test_saving_metadata_updates_the_file(self):
        self.assertIn('EpubMetadataEditor.writeMetadataToEpub(ctx, Uri.parse(b.uriString), r)', self.MAIN)
        self.assertIn('Saved in the app and inside the book.', self.MAIN)


class SecretsTest(unittest.TestCase):
    """Nothing secret belongs in a public repository."""

    ROOT = Path(__file__).resolve().parents[1]

    def test_no_signing_password_in_the_build_files(self):
        for name in ('app/build.gradle.kts', 'build.gradle.kts', '.github/workflows/build.yml'):
            text = (self.ROOT / name).read_text()
            for word in ('storePassword = "', 'keyPassword = "'):
                if word in text:
                    self.assertNotRegex(
                        text, word + r'[^"$]+"',
                        f'{name} contains a literal password'
                    )

    def test_the_password_comes_from_a_property_or_the_environment(self):
        gradle = (self.ROOT / 'app/build.gradle.kts').read_text()
        self.assertIn('providers.gradleProperty("persistentKeystorePassword")', gradle)
        self.assertIn('System.getenv("MYEBOOKAPP_KEYSTORE_PASSWORD")', gradle)
        self.assertIn('persistentPassword.isNotBlank()', gradle)
        self.assertIn('if (usePersistentKeystore)', gradle)

    def test_the_workflow_passes_it_from_a_secret(self):
        workflow = (self.ROOT / '.github/workflows/build.yml').read_text()
        self.assertIn('MYEBOOKAPP_KEYSTORE_PASSWORD: ${{ secrets.KEYSTORE_PASSWORD }}', workflow)


class EditorContractTest(unittest.TestCase):
    def test_only_text_nodes_are_rewritten(self):
        self.assertIn('node.nodeType == Node.TEXT_NODE', EDITOR)
        self.assertIn('node.nodeValue = updated', EDITOR)

    def test_scripts_and_styles_are_skipped(self):
        self.assertIn('name == "script" || name == "style"', EDITOR)

    def test_the_same_text_is_refused(self):
        self.assertIn('if (needle == replaceWith) return Outcome(message = "The two texts are the same.")', EDITOR)

    def test_the_mimetype_entry_stays_stored_and_first(self):
        archive = (SRC / 'EpubArchive.kt').read_text()
        entry = archive[archive.index('fun repack'):archive.index('fun writeBack')]
        self.assertIn('ZipEntry.STORED', entry)
        self.assertLess(entry.index('mimetype'), entry.index('for (original in src.entries())'))
        # Both editors go through it, so the rule cannot drift between them.
        self.assertIn('EpubArchive.repack', EDITOR)
        self.assertIn('EpubArchive.repack', (SRC / 'EpubChapters.kt').read_text())

    def test_html_named_entities_are_decoded_before_giving_up(self):
        self.assertIn('decodeNamedEntities', EDITOR)
        self.assertIn('"nbsp"', EDITOR)

    def test_apply_is_never_a_dead_button(self):
        self.assertIn('enabled = !working,', DIALOG)
        self.assertIn('Type the text to correct in the first field.', DIALOG)
        self.assertIn('Both fields say the same thing, so nothing would change.', DIALOG)

    def test_an_empty_replacement_is_offered_as_deletion(self):
        self.assertIn('leave empty to delete it', DIALOG)
        self.assertIn('Leaving this empty removes the text.', DIALOG)
        self.assertIn('Close up the double spaces it leaves', DIALOG)

    def test_the_tidy_option_is_only_applied_to_deletions(self):
        self.assertIn('replace.isEmpty() && tidySpaces', DIALOG)
        self.assertIn('Regex(" {2,}")', EDITOR)

    def test_an_edit_can_reopen_the_book_to_show_the_change(self):
        self.assertIn('Reopen the book', DIALOG)
        self.assertIn('private fun reopenAfterEdit()', READER)
        self.assertIn('Intent(this, ReaderActivity::class.java).apply { putExtra("book_uri", uri) }', READER)

    def test_nothing_beyond_the_basic_reader_sits_on_the_first_screen(self):
        settings = (SRC / 'AppSettingsSheet.kt').read_text()
        # Every extra tool lives behind a door, and each door opens a full page.
        self.assertIn('"Additional features"', settings)
        self.assertIn('"Library maintenance"', settings)
        self.assertIn('Modifier.fillMaxSize()', settings)
        branch = settings[settings.index('"maintenance" -> {'):]
        for label in ('Read Aloud (TTS)', 'Offline Translation', 'Book editor',
                      'PDF details', 'Send to Kindle Email'):
            self.assertIn(label, branch)

    def test_maintenance_has_its_own_page(self):
        settings = (SRC / 'AppSettingsSheet.kt').read_text()
        page = settings[settings.index('"maintenance" -> {'):settings.index('else -> {', settings.index('"maintenance" -> {'))]
        self.assertIn('Library Maintenance', page)

    def test_updates_come_after_backup_in_the_everyday_sheet(self):
        settings = (SRC / 'AppSettingsSheet.kt').read_text()
        sheet = settings[settings.index('if (openSection == null) {'):]
        self.assertLess(sheet.index('SectionLabel("Backup & Restore")'),
                        sheet.index('SectionLabel("Updates")'))
        self.assertEqual(settings.count('SectionLabel("Updates")'), 1,
                         'a copy of the Updates section was left behind by an edit')

    def test_the_sheet_keeps_only_the_everyday_settings(self):
        settings = (SRC / 'AppSettingsSheet.kt').read_text()
        sheet = settings[settings.index('if (openSection == null) {'):]
        for label in ('Appearance & Material You', 'E-Reader Behavior',
                      'Converted EPUB folder', 'Updates', 'Backup & Restore'):
            self.assertIn(label, sheet)
        self.assertNotIn('Read Aloud (TTS)', sheet)
        self.assertNotIn('Library Maintenance', sheet)

    def test_the_tools_stay_hidden_until_asked_for(self):
        prefs = (SRC / 'AppTheme.kt').read_text()
        self.assertIn('getBoolean(KEY_ADVANCED_EDITING, false)', prefs)
        settings = (SRC / 'AppSettingsSheet.kt').read_text()
        self.assertIn('Book editor', settings)
        self.assertIn('Enable book editor', settings)

    def test_the_selection_menu_follows_the_switch(self):
        self.assertIn('if (ThemePrefs.isAdvancedBookEditingEnabled(this@ReaderActivity))', READER)

    def test_the_feature_is_marked_experimental(self):
        overlays = (SRC / 'ReaderOverlays.kt').read_text()
        self.assertIn('Fix text in this book…', overlays)
        self.assertIn('Edit file (experimental)…', overlays)
        self.assertIn('Experimental. Only the words change', DIALOG)

    def test_it_is_offered_for_epub_only(self):
        self.assertIn('onFixText = if (bookEntity?.format == "EPUB" && advancedEditing)', READER)

    def test_the_stored_text_index_is_dropped_after_an_edit(self):
        self.assertIn('TextIndex.invalidate(this@ReaderActivity, fixBook.id)', READER)


if __name__ == '__main__':
    unittest.main()
