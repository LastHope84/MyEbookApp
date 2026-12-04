package com.example.myebookapp

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * The book's structure as the reader will meet it: every document in the spine,
 * in reading order, with the title its own table of contents gives it. Read-only
 * for now — the point is to see the shape of the book before anything is allowed
 * to change it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChaptersSheet(
    chapters: List<EpubChapters.Chapter>,
    onDismiss: () -> Unit,
    onRemove: (suspend (EpubChapters.Chapter) -> EpubChapters.Removal)? = null,
    onMove: (suspend (EpubChapters.Chapter, Int) -> EpubChapters.Movement)? = null,
    onReopen: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    var pendingRemoval by remember { mutableStateOf<EpubChapters.Chapter?>(null) }
    var working by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<EpubChapters.Removal?>(null) }
    var moved by remember { mutableStateOf<EpubChapters.Movement?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Chapters", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Done") }
            }
            Text(
                if (chapters.isEmpty()) "This book's structure could not be read."
                else "${chapters.size} documents in reading order, as the book itself lists them.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            HorizontalDivider()
            if (chapters.isNotEmpty()) {
                LazyColumn(Modifier.fillMaxWidth().height(420.dp)) {
                    items(chapters, key = { it.position }) { chapter ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${chapter.position + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    chapter.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    if (chapter.fromTableOfContents) chapter.href
                                    else "${chapter.href} · not in the contents",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (onMove != null) {
                                TextButton(
                                    enabled = !working && chapter.position > 0,
                                    onClick = {
                                        working = true
                                        scope.launch {
                                            moved = onMove?.invoke(chapter, chapter.position - 1)
                                            working = false
                                        }
                                    }
                                ) { Text("↑") }
                                TextButton(
                                    enabled = !working && chapter.position < chapters.lastIndex,
                                    onClick = {
                                        working = true
                                        scope.launch {
                                            moved = onMove?.invoke(chapter, chapter.position + 1)
                                            working = false
                                        }
                                    }
                                ) { Text("↓") }
                            }
                            if (onRemove != null) {
                                TextButton(
                                    onClick = { pendingRemoval = chapter },
                                    enabled = !working
                                ) { Text("Remove") }
                            }
                        }
                    }
                }
            }
            moved?.let { outcome ->
                Spacer(Modifier.height(8.dp))
                Text(
                    outcome.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (outcome.succeeded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                if (outcome.succeeded && onReopen != null) {
                    TextButton(onClick = { onReopen() }) { Text("Reopen the book") }
                }
            }
            result?.let { outcome ->
                Spacer(Modifier.height(8.dp))
                Text(
                    outcome.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (outcome.succeeded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                if (outcome.succeeded && onReopen != null) {
                    TextButton(onClick = { onReopen() }) { Text("Reopen the book") }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (onRemove == null) "This version can look, not change."
                else "Removing a document deletes its file from the book. There is no undo: a backup is the way back.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    pendingRemoval?.let { chapter ->
        AlertDialog(
            onDismissRequest = { if (!working) pendingRemoval = null },
            title = { Text("Remove this chapter?") },
            text = {
                Text(
                    "\"${chapter.title}\" will be deleted from the book: its entry in the reading order, " +
                        "its entry in the package, and the file itself. Its contents entry goes too. " +
                        "This cannot be undone, and the stylesheets or images it used stay behind unused."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !working,
                    onClick = {
                        working = true
                        scope.launch {
                            val outcome = onRemove?.invoke(chapter)
                            working = false
                            pendingRemoval = null
                            if (outcome != null) result = outcome
                        }
                    }
                ) { Text(if (working) "Removing…" else "Remove") }
            },
            dismissButton = { TextButton(onClick = { pendingRemoval = null }) { Text("Keep it") } }
        )
    }
}
