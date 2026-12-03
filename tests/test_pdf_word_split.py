"""The PDF word splitter, checked against synthetic glyph runs.

This is a mirror of splitOnVisualGaps/isWordGap/adaptiveThreshold in PdfText.kt.
It exists because the real risk in that code is not logic but thresholds, and a
threshold only shows its teeth on data: the first version measured gaps against
the font's declared space width, which a PDF may set to anything, and a file
with a wide one produced no split at all. Keep this mirror in step with the
Kotlin when either changes.
"""
import re
import unittest
from pathlib import Path

SRC = (Path(__file__).resolve().parents[1]
       / 'app/src/main/java/com/example/myebookapp/PdfText.kt').read_text()

HEIGHT = 10.0     # a 10pt face: heightDir in points
ADVANCE = 5.0     # glyph advance
SPACE_CHARS = {' ', '\u00a0', '\u2007', '\u202f', '\u2009', '\u200a', '\u200b', '\t'}


def run_of(word_lengths, letter_gap=0.0, word_gap=2.5):
    """Glyph x positions for a run of words, as TextPosition would report them."""
    xs, x = [], 0.0
    for index, letters in enumerate(word_lengths):
        if index:
            x += word_gap
        for position in range(letters):
            if position:
                x += letter_gap
            xs.append(x)
            x += ADVANCE
    return xs


def split_on_spaces(glyphs):
    """glyphs: list of (character, x). Mirrors splitOnSpaceGlyphs."""
    pieces, current = [], []
    for char, x in glyphs:
        if char and all(c in SPACE_CHARS for c in char):
            if current:
                pieces.append(current)
            current = []
        else:
            current.append((char, x))
    if current:
        pieces.append(current)
    return pieces or [glyphs]


def is_word_gap(previous, nxt, threshold, height=HEIGHT):
    gap = nxt - (previous + ADVANCE)
    if gap < -height * 0.6:
        return True
    return gap > threshold


def split_at(xs, threshold):
    runs, current = [], []
    for index, x in enumerate(xs):
        if index and is_word_gap(xs[index - 1], x, threshold):
            runs.append(current)
            current = []
        current.append(x)
    if current:
        runs.append(current)
    return runs


def adaptive_threshold(xs, height=HEIGHT):
    fallback = height * 0.12
    gaps = sorted(g for g in (xs[i + 1] - (xs[i] + ADVANCE) for i in range(len(xs) - 1))
                  if g > height * 0.02)
    if len(gaps) < 4:
        return fallback
    best_ratio, at = 0.0, -1
    for index in range(1, len(gaps)):
        ratio = gaps[index] / gaps[index - 1]
        if ratio > best_ratio:
            best_ratio, at = ratio, index
    if at < 2 or len(gaps) - at < 2 or best_ratio < 1.8:
        return fallback
    return (gaps[at - 1] + gaps[at]) / 2


def looks_like_words(runs):
    lengths = sorted(len(run) for run in runs)
    single = sum(1 for length in lengths if length <= 1)
    if single * 2 > len(runs):
        return False
    return lengths[len(lengths) // 2] >= 2


def split_into_words(xs):
    if len(xs) < 2:
        return [xs]
    candidates = [adaptive_threshold(xs)] + [HEIGHT * f for f in (0.09, 0.07, 0.05, 0.035, 0.025)]
    for threshold in candidates:
        runs = split_at(xs, threshold)
        if len(runs) < 2:
            continue
        if looks_like_words(runs):
            return runs
    return [xs]


class SplitterTest(unittest.TestCase):
    def test_ordinary_spacing_splits_into_words(self):
        xs = run_of([3, 4, 2, 5])
        self.assertEqual([len(piece) for piece in split_into_words(xs)], [3, 4, 2, 5])

    def test_kerning_inside_a_word_does_not_split_it(self):
        xs = run_of([8], letter_gap=0.4)   # 0.04 of the text height
        self.assertEqual(len(split_into_words(xs)), 1)

    def test_tightly_justified_text_still_splits(self):
        # A squeezed space, 0.08 of the text height: below the first threshold.
        xs = run_of([4, 3, 6], word_gap=0.8)
        self.assertEqual([len(piece) for piece in split_into_words(xs)], [4, 3, 6])

    def test_letter_spaced_text_is_not_chopped_into_letters(self):
        # Wide uniform tracking: every gap looks like a space, but splitting
        # would give one letter per piece, so the run is left whole.
        xs = run_of([9], letter_gap=1.5)
        self.assertEqual(len(split_into_words(xs)), 1)

    def test_a_single_letter_word_does_not_block_the_split(self):
        xs = run_of([1, 5, 2])
        self.assertEqual([len(piece) for piece in split_into_words(xs)], [1, 5, 2])

    def test_a_run_of_two_words_splits_even_with_few_gaps(self):
        xs = run_of([12, 11])
        self.assertEqual(len(split_into_words(xs)), 2)

    def test_a_tightly_set_file_with_wide_letters_still_splits_at_words(self):
        # Kerning of 0.02 and word gaps of 0.05 of the height: both below every
        # fixed threshold but clearly different from each other. The narrowest
        # thresholds cut letters, so the word-gap split has to be the one kept.
        xs = run_of([7, 4, 9], letter_gap=0.2, word_gap=0.5)
        self.assertEqual([len(piece) for piece in split_into_words(xs)], [7, 4, 9])

    def test_a_widely_tracked_line_is_left_whole(self):
        xs = run_of([10], letter_gap=0.7)
        self.assertEqual(len(split_into_words(xs)), 1)


class SpaceGlyphTest(unittest.TestCase):
    """A space can be a glyph with its own width, leaving almost no gap at all."""

    def _glyphs(self, words):
        # Tightly set: letters almost touch, and each word separator is a glyph
        # with a full advance, exactly as the reported file looked.
        glyphs, x = [], 0.0
        for index, word in enumerate(words):
            if index:
                glyphs.append(('\u00a0', x))
                x += ADVANCE
            for char in word:
                glyphs.append((char, x))
                x += ADVANCE + 0.05
        return glyphs

    def test_a_non_breaking_space_splits_the_line(self):
        pieces = split_on_spaces(self._glyphs(['stuzzicadenti', 'o', 'su', 'carta']))
        self.assertEqual([''.join(c for c, _ in piece) for piece in pieces],
                         ['stuzzicadenti', 'o', 'su', 'carta'])

    def test_the_gap_alone_would_have_missed_it(self):
        # Consecutive glyphs are 0.05 apart whether or not a word boundary sits
        # between them, so no threshold in the ladder fires: the gap says nothing
        # and only the space glyph knows where the words are.
        xs = [x for _, x in self._glyphs(['due', 'parole'])]
        gaps = [round(b - a - ADVANCE, 6) for a, b in zip(xs, xs[1:])]
        self.assertTrue(all(0 <= gap <= 0.05 for gap in gaps), gaps)
        self.assertLess(max(gaps), HEIGHT * 0.025)

    def test_ordinary_spaces_are_split_too(self):
        pieces = split_on_spaces([('a', 0.0), (' ', 5.0), ('b', 10.0)])
        self.assertEqual(len(pieces), 2)


class SplitterContractTest(unittest.TestCase):
    READER = (Path(__file__).resolve().parents[1]
              / 'app/src/main/java/com/example/myebookapp/PageReaderActivity.kt').read_text()

    def test_the_split_no_longer_depends_on_the_declared_space_width(self):
        splitter = SRC[SRC.index('private fun splitOnVisualGaps'):SRC.index('private fun splitAt')]
        self.assertNotIn('widthOfSpace', splitter,
                         'a font may declare any space width; the threshold must not use it')

    def test_every_candidate_is_tried_from_widest_to_narrowest(self):
        ladder = re.search(r'val candidates = listOf\((.*?)\n        \)', SRC, re.S).group(1)
        values = [float(v) for v in re.findall(r'height \* ([0-9.]+)f', ladder)]
        self.assertGreaterEqual(len(values), 4, 'a single narrow threshold is not enough')
        self.assertEqual(values, sorted(values, reverse=True))

    def test_letter_splitting_is_rejected(self):
        self.assertIn('private fun looksLikeWords', SRC)
        self.assertRegex(SRC, r'single \* 2 > runs\.size')

    def test_space_glyphs_are_split_before_any_threshold(self):
        self.assertIn('private fun splitOnSpaceGlyphs', SRC)
        self.assertIn('val bySpace = splitOnSpaceGlyphs(positions)', SRC)
        # A non-breaking space is not whitespace to Java, so it must be listed.
        glyph_rule = SRC[SRC.index('private fun isSpaceGlyph'):SRC.index('private fun splitOnVisualGaps')]
        self.assertIn("'\\u00A0'", glyph_rule)

    def test_the_version_is_shown_in_the_drawer_not_in_settings(self):
        root = Path(__file__).resolve().parents[1] / 'app/src/main/java/com/example/myebookapp'
        self.assertIn('Version ${versionName',
                      (root / 'MainActivity.kt').read_text())
        self.assertNotIn('"Version $versionName"',
                         (root / 'AppSettingsSheet.kt').read_text())

    def test_a_long_selection_is_reported_for_diagnosis(self):
        self.assertIn('fun gapReport', SRC)
        self.assertIn('long selection:', self.READER)


if __name__ == '__main__':
    unittest.main()
