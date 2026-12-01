package com.example.myebookapp

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Locale

/** Tags are stored as one string per book; membership is decided here, not in SQL. */
internal fun splitTags(tags: String?): List<String> =
    tags.orEmpty().split(',', ';')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase(Locale.ROOT) }

/** Tag names with their book counts, in display order. */
internal fun tagCounts(books: List<BookEntity>): List<NameCount> {
    val counts = LinkedHashMap<String, Pair<String, Int>>()
    books.forEach { book ->
        splitTags(book.tags).forEach { tag ->
            val key = tag.lowercase(Locale.ROOT)
            val existing = counts[key]
            counts[key] = if (existing == null) tag to 1 else existing.first to existing.second + 1
        }
    }
    return counts.values.map { NameCount(it.first, it.second) }
        .sortedWith(compareBy({ it.name.lowercase(Locale.ROOT) }))
}

internal fun booksWithTag(books: List<BookEntity>, tag: String): List<BookEntity> {
    val key = tag.lowercase(Locale.ROOT)
    return books.filter { book -> splitTags(book.tags).any { it.lowercase(Locale.ROOT) == key } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseListSheet(
    title: String,
    emptyMessage: String,
    entries: List<NameCount>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetS = rememberModalBottomSheetState(true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetS) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                when (entries.size) {
                    0 -> emptyMessage
                    1 -> "1 entry"
                    else -> "${entries.size} entries"
                },
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.fillMaxWidth()) {
                items(entries, key = { it.name }) { entry ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { onSelect(entry.name) }
                            .padding(vertical = 12.dp)
                    ) {
                        Text(
                            entry.name,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text("${entry.bookCount}", style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider()
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseBooksSheet(
    title: String,
    books: List<BookEntity>,
    onOpen: (BookEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetS = rememberModalBottomSheetState(true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetS) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                when (books.size) {
                    0 -> "No books"
                    1 -> "1 book"
                    else -> "${books.size} books"
                },
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.fillMaxWidth()) {
                items(books, key = { it.id }) { book ->
                    Column(
                        Modifier.fillMaxWidth()
                            .clickable { onOpen(book) }
                            .padding(vertical = 10.dp)
                    ) {
                        Text(
                            book.title,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            listOfNotNull(
                                book.author.takeIf { it.isNotBlank() },
                                book.seriesIndex?.let { index -> "#${formatSeriesIndex(index)}" }
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    HorizontalDivider()
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** 1.0 reads as "1", 1.5 stays "1.5": series indexes are whole numbers most of the time. */
internal fun formatSeriesIndex(index: Double): String =
    if (index % 1.0 == 0.0) index.toInt().toString() else index.toString()
