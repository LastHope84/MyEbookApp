package com.example.myebookapp

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Grid thumbnails are keyed by a hash of the book's URI and export covers by a
 * timestamp, so every rescan, restore or cover edit can leave files behind that
 * no book row points at any more. They are never read, but they are copied into
 * every backup and they sit in app storage forever.
 */
internal object CoverCleanup {
    data class Result(val deleted: Int, val freedBytes: Long)

    /** Deletes cover files the library no longer references. Book files are never touched. */
    suspend fun pruneOrphans(context: Context, db: AppDatabase): Result = withContext(Dispatchers.IO) {
        val referenced = buildSet {
            db.bookDao().getAllBooksOnce().forEach { book ->
                book.coverPath?.let { add(it) }
                book.exportCoverPath?.let { add(it) }
            }
        }
        var deleted = 0
        var freed = 0L
        for (name in listOf("covers", "covers_export")) {
            val dir = File(context.filesDir, name)
            if (!dir.isDirectory) continue
            dir.walkTopDown().filter { it.isFile && it.absolutePath !in referenced }.forEach { file ->
                val length = file.length()
                if (runCatching { file.delete() }.getOrDefault(false)) {
                    deleted++
                    freed += length
                }
            }
        }
        Result(deleted, freed)
    }
}
