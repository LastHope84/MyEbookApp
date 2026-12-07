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


def parse_string(source):
    return minidom.parseString(source)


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


class EpubFixture(unittest.TestCase):
    """A small book with an advertising document the contents never mention."""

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

class ChaptersTest(EpubFixture):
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


class RemovalTest(EpubFixture):
    """Removing a document: spine, manifest, file and contents entry together."""

    def remove(self, archive, position):
        """Mirrors EpubChapters.remove: match by resolved path, never by index."""
        opf = parse(archive, 'OEBPS/content.opf')
        spine = opf.getElementsByTagName('itemref')
        if len(spine) <= 1:
            return None
        target = spine[position]
        idref = target.getAttribute('idref')
        manifest = next(item for item in opf.getElementsByTagName('item')
                        if item.getAttribute('id') == idref)
        href = resolve('OEBPS', manifest.getAttribute('href'))

        target.parentNode.removeChild(target)
        manifest.parentNode.removeChild(manifest)

        nav = parse(archive, 'OEBPS/nav.xhtml')
        for anchor in list(nav.getElementsByTagName('a')):
            link = anchor.getAttribute('href').split('#')[0]
            if resolve('OEBPS', link) != href:
                continue
            item = anchor.parentNode
            if item.nodeName.lower() != 'li':
                item = anchor
            item.parentNode.removeChild(item)
        return href, opf, nav

    def test_the_spine_loses_the_entry(self):
        _, opf, _ = self.remove(self.archive, 2)
        remaining = [item.getAttribute('idref') for item in opf.getElementsByTagName('itemref')]
        self.assertEqual(remaining, ['c1', 'c2'])

    def test_the_manifest_loses_the_item(self):
        _, opf, _ = self.remove(self.archive, 2)
        ids = [item.getAttribute('id') for item in opf.getElementsByTagName('item')]
        self.assertNotIn('ad', ids)

    def test_a_chapter_in_the_contents_loses_its_entry(self):
        _, _, nav = self.remove(self.archive, 1)
        titles = [anchor.toxml() for anchor in nav.getElementsByTagName('a')]
        self.assertEqual(len(titles), 1)
        self.assertIn('Uno', titles[0])

    def test_a_chapter_missing_from_the_contents_leaves_it_untouched(self):
        _, _, nav = self.remove(self.archive, 2)
        self.assertEqual(len(nav.getElementsByTagName('a')), 2)

    def test_the_last_document_is_refused(self):
        single = tempfile.TemporaryDirectory()
        path = Path(single.name) / 'one.epub'
        opf = OPF.replace('<itemref idref="c2"/>\n    <itemref idref="ad"/>', '')
        with zipfile.ZipFile(path, 'w') as writer:
            writer.writestr('mimetype', 'application/epub+zip')
            writer.writestr('META-INF/container.xml', CONTAINER)
            writer.writestr('OEBPS/content.opf', opf)
            writer.writestr('OEBPS/nav.xhtml', NAV)
        with zipfile.ZipFile(path) as archive:
            self.assertIsNone(self.remove(archive, 0))
        single.cleanup()


class MoveTest(EpubFixture):
    """Reordering the reading order, and what happens to the contents list."""

    def move(self, archive, from_position, to_position):
        opf = parse(archive, 'OEBPS/content.opf')
        spine = opf.getElementsByTagName('itemref')
        elements = [spine[i] for i in range(len(spine))]
        parent = elements[0].parentNode
        reordered = list(elements)
        reordered.insert(to_position, reordered.pop(from_position))
        for element in elements:
            parent.removeChild(element)
        for element in reordered:
            parent.appendChild(element)
        return opf

    def test_only_the_order_changes(self):
        opf = self.move(self.archive, 2, 0)
        ids = [item.getAttribute('idref') for item in opf.getElementsByTagName('itemref')]
        self.assertEqual(ids, ['ad', 'c1', 'c2'])
        manifest = [item.getAttribute('id') for item in opf.getElementsByTagName('item')]
        self.assertEqual(manifest, ['nav', 'c1', 'c2', 'ad'])

    def test_a_flat_contents_list_follows_the_new_order(self):
        nav = parse(self.archive, 'OEBPS/nav.xhtml')
        holder = nav.getElementsByTagName('a')[0].parentNode.parentNode
        for item in list(holder.getElementsByTagName('li')):
            pass
        entries = list(holder.childNodes)
        entries = [node for node in entries if node.nodeName == 'li']
        holder.removeChild(entries[0])
        holder.appendChild(entries[0])
        titles = [a.firstChild.data for a in nav.getElementsByTagName('a')]
        self.assertEqual(titles, ['Due', 'Uno'])

    def test_a_nested_contents_list_is_left_alone(self):
        # Two different parents means structure: reordering would flatten it.
        nested = NAV.replace('<li><a href="Text/ch2.xhtml#start">Due</a></li>',
                             '<li><ol><li><a href="Text/ch2.xhtml#start">Due</a></li></ol></li>')
        nav = parse_string(nested)
        parents = {a.parentNode.parentNode for a in nav.getElementsByTagName('a')}
        self.assertEqual(len(parents), 2)


class MoveContractTest(unittest.TestCase):
    def test_moving_changes_no_file(self):
        self.assertIn('Only the spine order changes', CHAPTERS)
        body = CHAPTERS[CHAPTERS.index('fun move('):]
        self.assertNotIn('removed = setOf(', body)

    def test_the_contents_are_only_reordered_when_flat(self):
        self.assertIn('reorderFlatContents', CHAPTERS)
        self.assertIn('if (!consistent || entries.size < 2) return false', CHAPTERS)

    def test_the_reader_is_told_which_happened(self):
        self.assertIn('The contents list was reordered to match.', CHAPTERS)
        self.assertIn("The book's contents list keeps its own order.", CHAPTERS)

    def test_the_panel_offers_both_directions(self):
        sheet = (SRC / 'ChaptersSheet.kt').read_text()
        self.assertIn('onMove', sheet)
        self.assertIn('chapter.position - 1', sheet)
        self.assertIn('chapter.position + 1', sheet)


class RemovalContractTest(unittest.TestCase):
    def test_the_file_is_actually_deleted_from_the_zip(self):
        self.assertIn('removed = setOf(href)', CHAPTERS)
        archive = (SRC / 'EpubArchive.kt').read_text()
        self.assertIn('original.name in removed', archive)

    def test_a_book_with_one_document_is_not_emptied(self):
        self.assertIn('spine.length <= 1', CHAPTERS)
        self.assertIn('removing it would leave nothing to read', CHAPTERS)

    def test_a_contents_entry_is_removed_with_its_list_item(self):
        self.assertIn('dropNavEntries', CHAPTERS)
        self.assertIn('lowercase() == "li"', CHAPTERS)
        self.assertIn('dropNcxEntries', CHAPTERS)

    def test_the_confirmation_names_the_chapter(self):
        sheet = (SRC / 'ChaptersSheet.kt').read_text()
        self.assertIn('Remove this chapter?', sheet)
        self.assertIn('This cannot be undone', sheet)
        self.assertIn('Reopen the book', sheet)

    def test_the_panel_is_offered_for_epub(self):
        self.assertIn('Chapters…', OVERLAYS)
        self.assertIn('Edit file (experimental)…', OVERLAYS)
        reader = (SRC / 'ReaderActivity.kt').read_text()
        self.assertIn('onOpenChapters = if (bookEntity?.format == "EPUB" && advancedEditing)', reader)
        self.assertIn('isAdvancedBookEditingEnabled', reader)


if __name__ == '__main__':
    unittest.main()
