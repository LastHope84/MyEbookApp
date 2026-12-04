"""The colours Material draws on top of an accent.

Only primary and the container colours are set per accent. Everything painted
*on* them — the thumb of a switch, the label of a filled button, the text of a
selected chip — came from Material's baseline colour scheme, which is purple.
So the switch dot stayed the same purple whatever accent was chosen.

The fix is to take those "on" colours from the accent as well, deepened only as
far as readability demands. This mirrors AppTheme.onTone, and checks both halves
of the promise: the tone changes with the accent, and it stays readable on the
colour underneath it.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
THEME = (ROOT / 'app/src/main/java/com/example/myebookapp/AppTheme.kt').read_text()

MIN_CONTRAST = 4.5
STEP = 0.1
STEPS = 12


def accents():
    """(label, lightPrimary, darkPrimary, lightContainer, darkContainer) in hex."""
    pattern = re.compile(
        r'\w+\("([^"]+)", Color\(0xFF[0-9A-Fa-f]{6}\), '
        r'Color\(0xFF([0-9A-Fa-f]{6})\), Color\(0xFF([0-9A-Fa-f]{6})\), '
        r'Color\(0xFF([0-9A-Fa-f]{6})\), Color\(0xFF([0-9A-Fa-f]{6})\)\)'
    )
    found = pattern.findall(THEME)
    assert found, 'no accents found in AppTheme.kt'
    return [(label, light, dark, light_container, dark_container)
            for label, light, dark, light_container, dark_container in found]


def luminance(hex_colour):
    channels = [int(hex_colour[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    linear = [c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4 for c in channels]
    return 0.2126 * linear[0] + 0.7152 * linear[1] + 0.0722 * linear[2]


def contrast(first, second):
    a, b = luminance(first), luminance(second)
    return (max(a, b) + 0.05) / (min(a, b) + 0.05)


def mix_to_black(hex_colour, fraction):
    channels = [int(hex_colour[i:i + 2], 16) for i in (0, 2, 4)]
    return ''.join(f'{round(c * (1 - fraction)):02X}' for c in channels)


def towards_white(hex_colour, fraction):
    channels = [int(hex_colour[i:i + 2], 16) for i in (0, 2, 4)]
    return ''.join(f'{round(c + (255 - c) * fraction):02X}' for c in channels)


def on_tone(background, accent):
    """Mirrors AppTheme.onTone: the accent, moved away from its background
    until it can be read on it."""
    lighter = luminance(accent) >= luminance(background)
    tone = accent
    for _ in range(STEPS):
        if contrast(background, tone) >= MIN_CONTRAST:
            return tone
        tone = towards_white(tone, STEP) if lighter else mix_to_black(tone, STEP)
    return tone


class ToneAlgorithmTest(unittest.TestCase):
    def test_the_kotlin_matches_these_constants(self):
        self.assertIn('>= 4.5f', THEME)
        self.assertIn('lerp(tone, towards, 0.1f)', THEME)
        self.assertIn('repeat(12)', THEME)

    def test_the_direction_depends_on_which_is_lighter(self):
        # A deep container needs a paler accent, not a deeper one.
        self.assertIn('accent.luminance() >= background.luminance()', THEME)


class SwitchThumbTest(unittest.TestCase):
    def test_the_thumb_changes_with_the_accent(self):
        # The complaint: the dot was the same colour whatever the theme.
        thumbs = {on_tone(dark, light) for _, light, dark, _, _ in accents()}
        self.assertEqual(len(thumbs), len(accents()), 'two accents share a switch thumb')

    def test_the_thumb_reads_on_the_track(self):
        for label, light, dark, _, _ in accents():
            with self.subTest(label):
                self.assertGreaterEqual(
                    contrast(dark, on_tone(dark, light)), MIN_CONTRAST,
                    f'{label}: the switch dot is hard to see on its track'
                )

    def test_the_thumb_is_no_longer_material_s_baseline_purple(self):
        # 381E72 is what every accent used to get, on every theme.
        baseline = '381E72'
        for label, light, dark, _, _ in accents():
            with self.subTest(label):
                self.assertNotEqual(on_tone(dark, light).upper(), baseline.upper())

    def test_the_thumb_keeps_some_of_the_accent(self):
        # Lightened or deepened, it must not collapse to plain white or black.
        for label, light, dark, _, _ in accents():
            with self.subTest(label):
                tone = on_tone(dark, light)
                self.assertNotIn(tone.upper(), ('FFFFFF', '000000'))


class OnContainerTest(unittest.TestCase):
    def test_container_text_reads_in_both_themes(self):
        for label, light, dark, light_container, dark_container in accents():
            with self.subTest(label):
                self.assertGreaterEqual(contrast(light_container, on_tone(light_container, light)), MIN_CONTRAST)
                self.assertGreaterEqual(contrast(dark_container, on_tone(dark_container, dark)), MIN_CONTRAST)


class SchemeWiringTest(unittest.TestCase):
    def test_every_on_colour_is_derived_and_none_left_to_material(self):
        scheme = THEME[THEME.index('var colorScheme: ColorScheme'):THEME.index('if (darkTheme && resolvedAmoled)')]
        for key in ('onPrimary =', 'onPrimaryContainer =', 'onSecondary =', 'onSecondaryContainer ='):
            with self.subTest(key):
                self.assertIn(key, scheme)
        # Each must go through onTone, never a bare constant.
        for line in scheme.splitlines():
            if 'onPrimary' in line or 'onSecondary' in line:
                self.assertIn('onTone(', line)

    def test_light_theme_keeps_a_white_label_on_the_accent(self):
        self.assertIn('onTone(resolvedAccent.lightPrimary, Color.White)', THEME)


if __name__ == '__main__':
    unittest.main()
