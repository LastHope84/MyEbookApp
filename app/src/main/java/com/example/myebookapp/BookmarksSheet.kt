package com.example.myebookapp

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

/** Bookmarks are positions, not passages: no text, just "come back here". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksBottomSheet(
    book: BookEntity,
    bookmarks: List<BookmarkEntity>,
    onOpen: (BookmarkEntity) -> Unit,
    onDelete: (BookmarkEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetS = rememberModalBottomSheetState(true)
    var pendingDelete by remember { mutableStateOf<BookmarkEntity?>(null) }
    val dateFormat = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetS) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                when (bookmarks.size) {
                    0 -> "No bookmarks yet"
                    1 -> "1 bookmark"
                    else -> "${bookmarks.size} bookmarks"
                },
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(8.dp))
            if (bookmarks.isEmpty()) {
                Text(
                    "Use Add bookmark in the reader menu to mark where you are.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            bookmarks.forEach { bookmark ->
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Text(
                    bookmark.label?.takeIf { it.isNotBlank() } ?: "Bookmark",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(dateFormat.format(Date(bookmark.createdAt)), style = MaterialTheme.typography.bodySmall)
                Row {
                    TextButton(onClick = { onOpen(bookmark) }) { Text("Open") }
                    TextButton(onClick = { pendingDelete = bookmark }) { Text("Delete") }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    pendingDelete?.let { bookmark ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete bookmark?") },
            text = { Text("This bookmark will be removed. Highlights and your reading position are not affected.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    onDelete(bookmark)
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } }
        )
    }
}
