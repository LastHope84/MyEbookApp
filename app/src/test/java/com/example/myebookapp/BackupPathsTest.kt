package com.example.myebookapp

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupPathsTest {
    private val filesDir = File("/data/user/0/new.pkg/files").path

    @Test
    fun rebasesCoverPathsFromAnotherPackage() {
        assertEquals(
            File(filesDir, "covers/abc.webp").path,
            BackupPaths.rebase("/data/user/0/old.pkg/files/covers/abc.webp", filesDir)
        )
        assertEquals(
            File(filesDir, "covers_export/abc.webp").path,
            BackupPaths.rebase("/data/data/old.pkg/files/covers_export/abc.webp", filesDir)
        )
    }

    @Test
    fun rebasesFileUrisKeepingTheScheme() {
        assertEquals(
            "file://" + File(filesDir, "imports/book.epub").path,
            BackupPaths.rebaseUri("file:///data/user/0/old.pkg/files/imports/book.epub", filesDir)
        )
    }

    @Test
    fun leavesForeignPathsAlone() {
        val saf = "content://com.android.providers.downloads.documents/tree/primary%3ABooks/document/primary%3ABooks%2Fbook.epub"
        assertEquals(saf, BackupPaths.rebaseUri(saf, filesDir))
        assertEquals("/storage/emulated/0/Books/book.epub", BackupPaths.rebase("/storage/emulated/0/Books/book.epub", filesDir))
    }

    @Test
    fun refusesTraversal() {
        assertEquals("/data/user/0/old.pkg/files/../../secret", BackupPaths.rebase("/data/user/0/old.pkg/files/../../secret", filesDir))
    }

    @Test
    fun keepsNullAndBlank() {
        assertNull(BackupPaths.rebase(null, filesDir))
        assertEquals("", BackupPaths.rebase("", filesDir))
    }
}
