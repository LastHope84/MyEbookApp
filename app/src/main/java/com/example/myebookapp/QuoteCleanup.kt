package com.example.myebookapp

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Removes the copies that older builds created for the same passage. */
internal object QuoteCleanup {
    suspend fun pruneDuplicates(context: Context, db: AppDatabase): Int = withContext(Dispatchers.IO) {
        val dao = db.bookDao()
        var deleted = 0
        dao.getAllQuotesOnce().groupBy { it.bookId }.forEach { (bookId, quotes) ->
            QuoteIdentity.duplicatesOf(quotes, bookId).forEach { duplicate ->
                deleted += dao.deleteQuote(duplicate.id)
            }
        }
        deleted
    }
}
