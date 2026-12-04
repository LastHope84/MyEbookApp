"""A book's spine, and the titles its contents give it.

The spine is what decides reading order — the files in the zip have no order of
their own. This mirrors EpubChapters.read() against a small EPUB built in the
test, including the case that matters for a book littered with ads: a document
the contents do not mention, which falls back to its file name.
"""
import tempfile
import unittest
import zipfile
from pathlib import Path
from xml.dom import minidom

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / 'app/src/main/java/com/example/myebookapp'
CHAPTERS = (SRC / 'EpubChapters.kt').read_text()
OVERLAYS = (SRC / 'ReaderOverlays.kt').read_text()

CONTAINER = '''<?xml version="1.0"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
  <rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles>
</container>'''

OPF = '''<?xml version="1.0"?>
<package xmlns="http://www.idpf.org/2007/opf" version="3.0">
  <manifest>
    <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
    <item id="c1" href="Text/ch1.xhtml" media-type="application/xhtml+xml"/>
    <item id="c2" href="Text/ch2.xhtml" media-type="application/xhtml+xml"/>
    <item id="ad" href="Text/advert.xhtml" media-type="application/xhtml+xml"/>
  </manifest>
  <spine>
    <itemref idref="c1"/>
    <itemref idref="c2"/>
    <itemref idref="ad"/>
  </spine>
</package>'''

NAV = '''<?xml version="1.0"?>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
<body><nav epub:type="toc"><ol>
  <li><a href="Text/ch1.xhtml">Uno</a></li>
  <li><a href="Text/ch2.xhtml#start">Due</a></li>
</ol></nav></body></html>'''


def resolve(base, href):
    href = href.lstrip('/')
    parts = (base.split('/') if base else []) + href.split('/')
    stack = []
    for part in parts:
        if part in ('', '.'):
            continue
        if part == '..':
            if stack:
                stack.pop()
            continue
        stack.append(part)
    return '/'.join(stack)


def parse(archive, name):
    return minidom.parseString(archive.read(name))


def read_chapters(archive):
    opf_path = 'META-INF/container.xml'
    document = parse(archive, opf_path)
    rootfile = document.getElementsByTagName('rootfile')[0].getAttribute('full-path')
    opf = parse(archive, rootfile)
    opf_base = rootfile.rsplit('/', 1)[0] if '/' in rootfile else ''

    hrefs = {}
    for item in opf.getElementsByTagName('item'):
        href = item.getAttribute('href').split('#')[0]
        if not href:
            continue
        hrefs[item.getAttribute('id')] = resolve(opf_base, href)

    titles = {}
    for item in opf.getElementsByTagName('item'):
        if item.getAttribute('media-type') != 'application/xhtml+xml':
            continue
        if 'nav' not in item.getAttribute('properties'):
            continue
        path = resolve(opf_base, item.getAttribute('href'))
        base = path.rsplit('/', 1)[0] if '/' in path else ''
        for anchor in parse(archive, path).getElementsByTagName('a'):
            href = anchor.getAttribute('href').split('#')[0]
            title = ''.join(anchor.childNodes[i].data for i in range(anchor.childNodes.length)
                            if anchor.childNodes[i].nodeType == anchor.TEXT_NODE).strip()
            if href and title:
                titles.setdefault(resolve(base, href), title)

    out = []
    for itemref in opf.getElementsByTagName('itemref'):
        href = hrefs.get(itemref.getAttribute('idref'))
        if not href:
            continue
        title = titles.get(href)
        out.append((title or href.rsplit('/', 1)[-1].rsplit('.', 1)[0], title is not None, href))
    return out


class ChaptersTest(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        path = Path(self.directory.name) / 'book.epub'
        with zipfile.ZipFile(path, 'w') as archive:
            archive.writestr('mimetype', 'application/epub+zip')
            archive.writestr('META-INF/container.xml', CONTAINER)
            archive.writestr('OEBPS/content.opf', OPF)
            archive.writestr('OEBPS/nav.xhtml', NAV)
            for name in ('ch1', 'ch2', 'advert'):
                archive.writestr(f'OEBPS/Text/{name}.xhtml', f'<html><body><p>{name}</p></body></html>')
        self.archive = zipfile.ZipFile(path)

    def tearDown(self):
        self.archive.close()
        self.directory.cleanup()

    def test_reading_order_comes_from_the_spine(self):
        chapters = read_chapters(self.archive)
        self.assertEqual([chapter[2] for chapter in chapters],
                         ['OEBPS/Text/ch1.xhtml', 'OEBPS/Text/ch2.xhtml', 'OEBPS/Text/advert.xhtml'])

    def test_titles_come_from_the_contents(self):
        chapters = read_chapters(self.archive)
        self.assertEqual([chapter[0] for chapter in chapters], ['Uno', 'Due', 'advert'])

    def test_a_document_missing_from_the_contents_is_marked(self):
        chapters = read_chapters(self.archive)
        self.assertEqual([chapter[1] for chapter in chapters], [True, True, False])

    def test_a_fragment_in_the_contents_still_matches_the_document(self):
        # nav.xhtml points at "Text/ch2.xhtml#start"; the spine names the file.
        chapters = read_chapters(self.archive)
        self.assertEqual(chapters[1][0], 'Due')


class ChaptersContractTest(unittest.TestCase):
    def test_the_panel_is_read_only_for_now(self):
        self.assertNotIn('fun remove(', CHAPTERS)
        self.assertNotIn('fun move(', CHAPTERS)
        self.assertIn('nothing here changes the book yet', (SRC / 'ChaptersSheet.kt').read_text())

    def test_both_kinds_of_contents_are_read(self):
        self.assertIn('readNav', CHAPTERS)
        self.assertIn('readNcx', CHAPTERS)

    def test_the_file_name_is_the_fallback_title(self):
        self.assertIn('substringAfterLast(\'/\').substringBeforeLast(\'.\')', CHAPTERS)

    def test_the_panel_is_offered_for_epub(self):
        self.assertIn('Chapters (experimental)', OVERLAYS)
        reader = (SRC / 'ReaderActivity.kt').read_text()
        self.assertIn('onOpenChapters = if (bookEntity?.format == "EPUB")', reader)


if __name__ == '__main__':
    unittest.main()
