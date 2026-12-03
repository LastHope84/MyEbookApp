"""Two-column pages, and the order words are read in.

PDFBox sorts a page by height and then width, so a two-column page comes back
row by row: the end of the left column is followed by the start of the right one
at the same height. Selections, quotes and search all work on word order, so a
phrase in the left column used to pick up stray words from the right — the bug a
reader reported as "the highlights merge".

This mirrors orderByColumns in PdfText.kt. Keep it in step with the Kotlin.
"""
import re
import unittest
from pathlib import Path

SRC = (Path(__file__).resolve().parents[1]
       / 'app/src/main/java/com/example/myebookapp/PdfText.kt').read_text()

BINS = 200


def word(text, x, y, width=40.0):
    return {'text': text, 'x': x, 'y': y, 'width': width}


def column(prefix, first_x, rows, per_row, y_step=20.0):
    """A column of `rows` lines, `per_row` words each, named prefix_row_index."""
    out = []
    for row in range(rows):
        for i in range(per_row):
            out.append(word(f'{prefix}{row}_{i}', first_x + i * 45.0, row * y_step, 40.0))
    return out


def order_by_columns(words, page_width):
    if len(words) < 12 or page_width <= 0:
        return words
    bin_width = page_width / BINS
    narrow = [w for w in words if w['width'] < page_width * 0.3]
    if len(narrow) < 10:
        return words
    crossings = [0] * BINS
    for w in narrow:
        first = min(max(int(w['x'] / bin_width), 0), BINS - 1)
        last = min(max(int((w['x'] + w['width']) / bin_width), 0), BINS - 1)
        for b in range(first, last + 1):
            crossings[b] += 1
    tolerance = max(1, int(len(narrow) * 0.01))
    minimum_gutter = max(4, int(BINS * 0.02))
    gutters, start = [], -1
    for b in range(BINS + 1):
        empty = b < BINS and crossings[b] <= tolerance
        if empty and start < 0:
            start = b
        if not empty and start >= 0:
            if start > 0 and b < BINS and b - start >= minimum_gutter:
                gutters.append((start, b))
            start = -1
    if not gutters or len(gutters) > 3:
        return words
    boundaries = [(s + e) / 2 * bin_width for s, e in gutters]

    def column_of(w):
        return sum(1 for b in boundaries if w['x'] > b)

    ordered = sorted(words, key=lambda w: (column_of(w), w['y'], w['x']))
    sizes = [0] * (len(boundaries) + 1)
    for w in ordered:
        sizes[column_of(w)] += 1
    if min(sizes) < max(1, int(len(words) * 0.12)):
        return words
    return ordered


def two_column_page(rows=6, per_row=4):
    left = column('L', 50.0, rows, per_row)
    right = column('R', 320.0, rows, per_row)
    # What PDFBox gives us: sorted by height, then width.
    return sorted(left + right, key=lambda w: (w['y'], w['x'])), left, right


class ColumnOrderTest(unittest.TestCase):
    def test_a_two_column_page_reads_one_column_at_a_time(self):
        page, left, right = two_column_page()
        ordered = order_by_columns(page, 600.0)
        texts = [w['text'] for w in ordered]
        self.assertEqual(texts, [w['text'] for w in left] + [w['text'] for w in right])

    def test_the_bug_itself(self):
        # In the original order the word after the last left-column word of a
        # row is a right-column word, which is how a selection jumped columns.
        page, _, _ = two_column_page()
        texts = [w['text'] for w in page]
        last_left_of_row = 'L0_3'
        self.assertTrue(texts[texts.index(last_left_of_row) + 1].startswith('R0_'),
                        "PDFBox puts a right-column word straight after it")
        ordered = [w['text'] for w in order_by_columns(page, 600.0)]
        index = ordered.index(last_left_of_row)
        self.assertTrue(ordered[index + 1].startswith('L1_'),
                        "after reordering the next word is the next line of the same column")

    def test_a_single_column_page_is_left_alone(self):
        words = [word(f'w{i}', 50.0 + (i % 5) * 45.0, (i // 5) * 20.0) for i in range(24)]
        self.assertEqual(order_by_columns(words, 600.0), words)

    def test_a_title_spanning_both_columns_comes_first(self):
        page, left, _ = two_column_page()
        title = word('TITLE', 50.0, -40.0, width=500.0)
        ordered = order_by_columns([title] + page, 600.0)
        self.assertEqual(ordered[0]['text'], 'TITLE')
        self.assertEqual(ordered[1]['text'], left[0]['text'])

    def test_three_columns_are_ordered_left_to_right(self):
        cols = [column(prefix, x, 6, 3) for prefix, x in (('A', 50.0), ('B', 320.0), ('C', 590.0))]
        page = sorted(cols[0] + cols[1] + cols[2], key=lambda w: (w['y'], w['x']))
        ordered = order_by_columns(page, 860.0)
        self.assertEqual([w['text'] for w in ordered],
                         [w['text'] for w in cols[0]] + [w['text'] for w in cols[1]] + [w['text'] for w in cols[2]])

    def test_an_uneven_split_is_not_treated_as_columns(self):
        # One full-width body of text plus a couple of words far to the right is
        # an indented aside or a figure caption, not a column, and must not
        # reorder the page.
        body = [word(f'b{i}', 50.0 + (i % 5) * 45.0, (i // 5) * 20.0) for i in range(24)]
        aside = [word('side', 620.0, 100.0 + i * 20.0) for i in range(2)]
        page = sorted(body + aside, key=lambda w: (w['y'], w['x']))
        self.assertEqual(order_by_columns(page, 700.0), page)


class ColumnContractTest(unittest.TestCase):
    def test_the_page_is_reordered_before_its_text_is_built(self):
        self.assertIn('orderByColumns(rotated, displayWidth)', SRC)

    def test_wide_words_do_not_hide_the_gutter(self):
        body = SRC[SRC.index('internal fun orderByColumns'):]
        self.assertIn('it.width < pageWidth * 0.3f', body)

    def test_a_gutter_at_the_page_edge_is_a_margin(self):
        body = SRC[SRC.index('internal fun orderByColumns'):]
        self.assertIn('start > 0 && bin < bins', body)


if __name__ == '__main__':
    unittest.main()
