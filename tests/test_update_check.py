"""Guards the update check: opt-out switch, daily throttle, own server only."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / 'app/src/main/java/com/example/myebookapp'
CHECKER = (SRC / 'UpdateChecker.kt').read_text()
SETTINGS = (SRC / 'AppSettingsSheet.kt').read_text()
MAIN = (SRC / 'MainActivity.kt').read_text()
PREFS = (SRC / 'AppTheme.kt').read_text()


class UpdateCheckTest(unittest.TestCase):
    def test_the_version_check_reads_github_not_the_project_server(self):
        # update.json lives in the repository now: the project server sleeps when
        # idle, and a check that depends on it times out and looks broken. The
        # APK is still mirrored there; only the version check moved.
        self.assertIn(
            'https://raw.githubusercontent.com/LastHope84/MyEbookApp/main/update.json', CHECKER)
        self.assertEqual(CHECKER.count('http://'), 0)
        self.assertNotIn('api.github.com', CHECKER)
        self.assertNotIn('rhealyn.clodhost.com', CHECKER)

    def test_update_json_matches_the_running_version(self):
        # The file every installed app reads for its next update: if it drifts
        # from version.properties, the checker and reality disagree.
        import json, re
        version = re.search(r'^versionName=(.+)$', (ROOT / 'version.properties').read_text(), re.M).group(1).strip()
        data = json.loads((ROOT / 'update.json').read_text())
        self.assertEqual(data['versionName'], version)
        self.assertRegex(data['url'], r'^https://github\.com/.*/releases/download/')

    def test_switch_and_daily_throttle(self):
        self.assertIn('Text("Check for updates"', SETTINGS)
        self.assertIn('ThemePrefs.saveUpdateCheckEnabled(context, enabled)', SETTINGS)
        self.assertIn('isUpdateCheckEnabled', PREFS)
        self.assertIn('isUpdateCheckEnabled', MAIN)
        self.assertIn('24L * 60L * 60L * 1000L', MAIN)

    def test_download_page_is_offered_and_named(self):
        # The button names where the file comes from: an unexplained APK link is
        # exactly what a careful reader refuses to tap.
        self.assertIn('Download from GitHub', SETTINGS)
        self.assertIn('Intent.ACTION_VIEW', SETTINGS)
        self.assertIn('Uri.parse(download).host', SETTINGS)


if __name__ == '__main__':
    unittest.main()
