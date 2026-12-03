"""PDF title/author reading: the SQL side and the opt-in default.

The heuristic lives in Kotlin and cannot run here, but two things must hold no
matter how it is tuned: a value is only ever written to a book the reader has not
edited, and the feature stays off until it is switched on.
"""
import re
import sqlite3
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / 'app/src/main/java/com/example/myebookapp'
DB = (SRC / 'BookDatabase.kt').read_text()
PREFS = (SRC / 'AppTheme.kt').read_text()
PARSER = (SRC / 'PdfBook.kt').read_text()
META = (SRC / 'PdfMetadata.kt').read_text()

QUERIES = {name: sql for sql, name in re.findall(r'@Query\("([^"\n]*)"\) (?:suspend )?fun (\w+)\(', DB)}

SCHEMA = '''
CREATE TABLE books(id INTEGER PRIMARY KEY, format TEXT, title TEXT, author TEXT,
  metadataEdited INTEGER, uriString TEXT, fileName TEXT, fileSize INTEGER,
  lastModified INTEGER);
'''

BOOKS = [
    (1, 'PDF', 'scanned.pdf', 'Unknown', 0),
    (2, 'PDF', 'edited.pdf', 'Unknown', 1),
    (3, 'EPUB', 'book.pdf', 'Someone', 0),
]


def library():
    connection = sqlite3.connect(':memory:')
    connection.execute(SCHEMA)
    connection.executemany(
        'INSERT INTO books(id, format, title, author, metadataEdited) VALUES (?,?,?,?,?)', BOOKS)
    return connection


class PdfMetadataSqlTest(unittest.TestCase):
    def test_only_pdfs_are_reconsidered(self):
        connection = library()
        rows = connection.execute(QUERIES['getPdfBooksOnce'].replace('*', 'id')).fetchall()
        self.assertEqual([row[0] for row in rows], [1, 2])

    def test_a_title_never_overwrites_a_hand_edited_book(self):
        connection = library()
        changed = connection.execute(QUERIES['setPdfTitle'], {'title': 'Il nome della rosa', 'id': 2}).rowcount
        connection.execute(QUERIES['setPdfTitle'], {'title': 'Il nome della rosa', 'id': 1})
        self.assertEqual(changed, 0)
        self.assertEqual(connection.execute('SELECT title FROM books WHERE id = 2').fetchone()[0], 'edited.pdf')
        self.assertEqual(connection.execute('SELECT title FROM books WHERE id = 1').fetchone()[0], 'Il nome della rosa')

    def test_an_author_never_overwrites_a_hand_edited_book(self):
        connection = library()
        changed = connection.execute(QUERIES['setPdfAuthor'], {'author': 'Umberto Eco', 'id': 2}).rowcount
        connection.execute(QUERIES['setPdfAuthor'], {'author': 'Umberto Eco', 'id': 1})
        self.assertEqual(changed, 0)
        self.assertEqual(connection.execute('SELECT author FROM books WHERE id = 2').fetchone()[0], 'Unknown')
        self.assertEqual(connection.execute('SELECT author FROM books WHERE id = 1').fetchone()[0], 'Umberto Eco')


class PdfMetadataOptInTest(unittest.TestCase):
    def test_the_preference_defaults_to_off(self):
        self.assertRegex(
            PREFS,
            r'(?s)isPdfMetadataEnabled.*?getBoolean\(KEY_PDF_METADATA, false\)',
            'reading a PDF\'s own details must stay opt-in'
        )

    def test_the_parser_without_the_preference_keeps_the_file_name(self):
        self.assertIn('if (ThemePrefs.isPdfMetadataEnabled(context))', PARSER)
        self.assertIn('title = details?.title ?: fileTitle', PARSER)

    def test_values_that_are_really_file_names_are_rejected(self):
        # The guard that makes the feature safe: anything ending in a known file
        # extension, or equal to the file's own name, is not a title.
        self.assertIn('fileExtensions.any { lower.endsWith(".$it") }', META)
        self.assertIn('lower == base.lowercase() || lower == withoutExtension.lowercase()', META)
        self.assertIn('producerPrefixes.any { lower.startsWith(it) }', META)


if __name__ == '__main__':
    unittest.main()
