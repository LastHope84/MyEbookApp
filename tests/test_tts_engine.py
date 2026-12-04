"""Choosing the phone's speech engine, and the shape of the awkward ones.

LivreCat used to take whatever engine Android called the default, which meant a
reader who installed a second engine (SherpaTTS, for one) had to make it the
system default before read aloud would use it — changing speech for every other
app on the phone too.

SherpaTTS is the case that shapes this: it is a normal Android engine, but it
never reports voices. It reports languages, and the actual voice — the model —
is chosen inside its own app. An engine with no voice list still has to be
choosable, and an engine that accepts text and then says nothing has to be
noticed rather than waited on forever.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / 'app/src/main/java/com/example/myebookapp'
SETTINGS = (SRC / 'TtsSettings.kt').read_text()
CONTROLLER = (SRC / 'TtsController.kt').read_text()
PDF_SPEECH = (SRC / 'PdfSpeech.kt').read_text()
MANIFEST = (ROOT / 'app/src/main/AndroidManifest.xml').read_text()


class PackageVisibilityTest(unittest.TestCase):
    """Android 11 hides other apps, engines included, unless asked by intent."""

    def test_the_manifest_asks_for_tts_services(self):
        self.assertIn('<queries>', MANIFEST)
        self.assertIn('android.intent.action.TTS_SERVICE', MANIFEST)

    def test_the_list_is_built_from_that_intent(self):
        self.assertIn('TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE', SETTINGS)
        self.assertIn('queryIntentServices', SETTINGS)

    def test_the_reader_can_always_go_back_to_the_phone_default(self):
        self.assertIn('TtsEngineOption(null, "System default")', SETTINGS)


class EnginePreferenceTest(unittest.TestCase):
    def test_the_chosen_engine_is_remembered(self):
        self.assertIn('KEY_ENGINE = "engine_package"', SETTINGS)
        self.assertIn('fun engine(context: Context): String?', SETTINGS)
        self.assertIn('fun saveEngine(context: Context, packageName: String?)', SETTINGS)

    def test_switching_engine_forgets_the_other_engine_s_voice(self):
        # A voice name is only meaningful to the engine that advertised it.
        body = SETTINGS[SETTINGS.index('fun saveEngine('):]
        body = body[:body.index('fun save(')]
        self.assertIn('remove(KEY_VOICE)', body)
        self.assertIn('remove(KEY_LOCALE)', body)

    def test_every_engine_is_created_with_the_chosen_package(self):
        # TextToSpeech(Context, OnInitListener, String): the engine is the third
        # argument, so the listener can never be a trailing lambda.
        self.assertIn('TextToSpeech(context, ::onEngineReady, TtsPrefs.engine(context))', CONTROLLER)
        self.assertIn('}, TtsPrefs.engine(context))', PDF_SPEECH)
        self.assertIn('val enginePackage = TtsPrefs.engine(context)', SETTINGS)
        self.assertIn('}, enginePackage)', SETTINGS)

    def test_the_engine_is_named_in_the_failure_messages(self):
        # "Text-to-speech is not available" over an engine the reader chose
        # deliberately, and which app it means, is not a useful sentence.
        self.assertIn('TtsPrefs.engineLabel(context)', CONTROLLER)
        self.assertIn('TtsPrefs.engineLabel(context)', PDF_SPEECH)


class LanguageOnlyEngineTest(unittest.TestCase):
    """SherpaTTS lists no voices; it must still be usable."""

    def test_a_voice_list_is_not_assumed(self):
        self.assertIn('instance.voices', SETTINGS)
        self.assertIn('if (voices.isEmpty())', SETTINGS)

    def test_languages_are_offered_when_voices_are_missing(self):
        self.assertIn('candidateLanguages', SETTINGS)
        self.assertIn('isLanguageAvailable', SETTINGS)
        self.assertIn('fun saveLanguage(context: Context, code: String)', SETTINGS)

    def test_the_reason_is_explained_instead_of_an_empty_list(self):
        self.assertIn("offers languages rather than voices", SETTINGS)
        self.assertIn("chosen inside the engine's own app", SETTINGS)

    def test_an_empty_language_list_still_says_what_to_do(self):
        self.assertIn('did not list any language for the app to choose', SETTINGS)

    def test_a_refused_language_does_not_stop_the_reading(self):
        # The engine can still speak in its own language; refusing to read at
        # all would be the worse outcome.
        body = SETTINGS[SETTINGS.index('fun apply('):]
        body = body[:body.index('@Composable')]
        self.assertIn('keeping its own language', body)
        self.assertIn('return true', body)
        self.assertNotIn('return false\n    }', body)


class SilentEngineTest(unittest.TestCase):
    """An engine that accepts text and produces no speech must be noticed."""

    def test_a_stall_guard_exists(self):
        self.assertIn('watchForSilence', CONTROLLER)
        self.assertIn('stallGuard', CONTROLLER)

    def test_it_is_armed_for_each_utterance_and_disarmed_by_speech(self):
        self.assertIn('watchForSilence(currentUtterance)', CONTROLLER)
        start = CONTROLLER[CONTROLLER.index('override fun onStart'):]
        self.assertIn('stallGuard?.cancel()', start[:200])

    def test_the_message_says_which_engine_and_why(self):
        self.assertIn('did not start reading', CONTROLLER)
        self.assertIn('SherpaTTS', CONTROLLER)

    def test_a_paused_or_finished_reader_is_not_blamed(self):
        body = CONTROLLER[CONTROLLER.index('private fun watchForSilence'):]
        body = body[:body.index('private val progressListener')]
        self.assertIn('state != TtsState.PLAYING', body)
        self.assertIn('currentUtterance != utterance', body)


class SettingsSurfaceTest(unittest.TestCase):
    def test_the_engine_has_its_own_row(self):
        self.assertIn('Text("Speech engine"', SETTINGS)
        self.assertIn('TtsEnginePickerDialog', SETTINGS)

    def test_the_summary_names_both_engine_and_voice(self):
        body = SETTINGS[SETTINGS.index('fun summary('):]
        body = body[:body.index('fun apply(')]
        self.assertIn('engineLabel(context)', body)


if __name__ == '__main__':
    unittest.main()
