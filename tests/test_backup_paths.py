"""Guards the backup path rebasing that lets a renamed app restore a backup."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / 'app/src/main/java/com/example/myebookapp'
BACKUP = (SRC / 'BackupRestore.kt').read_text()
PATHS = (SRC / 'BackupPaths.kt').read_text()
DAO = (SRC / 'BookDatabase.kt').read_text()


class BackupPathTest(unittest.TestCase):
    def test_restore_rebases_app_paths(self):
        self.assertIn('val filesDir = context.filesDir.path', BACKUP)
        self.assertIn('BackupPaths.rebaseUri(book.uriString, filesDir)', BACKUP)
        self.assertIn('BackupPaths.rebase(book.coverPath, filesDir)', BACKUP)
        self.assertIn('BackupPaths.rebase(book.exportCoverPath, filesDir)', BACKUP)

    def test_rebasing_only_touches_this_apps_storage(self):
        self.assertIn('private const val MARKER = "/files/"', PATHS)
        self.assertIn('rest.startsWith("..")', PATHS)

    def test_removed_books_travel_in_the_backup(self):
        self.assertIn('put("removedBooks"', BACKUP)
        self.assertIn('dao.getAllQuotesOnce()', BACKUP)
        self.assertIn('dao.restoreRemoved(removed)', BACKUP)
        self.assertIn('suspend fun restoreRemoved(', DAO)


if __name__ == '__main__':
    unittest.main()
