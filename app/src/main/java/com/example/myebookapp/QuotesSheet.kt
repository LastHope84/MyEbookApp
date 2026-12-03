package com.example.myebookapp

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuotesBottomSheet(
    book: BookEntity,
    quotes: List<QuoteEntity>,
    onOpen: (QuoteEntity) -> Unit,
    onDelete: (QuoteEntity) -> Unit,
    onDismiss: () -> Unit,
    onSetNote: (QuoteEntity, String?) -> Unit = { _, _ -> },
    onSetColor: (QuoteEntity, String?) -> Unit = { _, _ -> }
) {
    val ctx = LocalContext.current
    val sheetS = rememberModalBottomSheetState(true)
    var pendingDelete by remember { mutableStateOf<QuoteEntity?>(null) }
    var editingNote by remember { mutableStateOf<QuoteEntity?>(null) }
    val dateFormat = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetS) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                when (quotes.size) {
                    0 -> "No saved highlights yet"
                    1 -> "1 saved highlight"
                    else -> "${quotes.size} saved highlights"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            if (quotes.isEmpty()) {
                Text(
                    "While reading, select a passage and choose Highlight in an EPUB or a PDF. Saved passages are listed here.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            quotes.forEach { quote ->
                Card(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(quote.text, style = MaterialTheme.typography.bodyMedium, maxLines = 8, overflow = TextOverflow.Ellipsis)
                        val meta = listOfNotNull(
                            quote.label?.takeIf { it.isNotBlank() },
                            dateFormat.format(Date(quote.createdAt))
                        ).joinToString(" · ")
                        if (meta.isNotEmpty()) {
                            Text(
                                meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        // One row of swatches per passage, so each keeps its own colour.
                        Row(
                            Modifier.padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HighlightColor.entries.forEach { option ->
                                val chosen = HighlightColor.from(quote.highlightColor) == option
                                Box(
                                    Modifier.size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color(option.tint))
                                        .border(
                                            width = if (chosen) 2.dp else 1.dp,
                                            color = if (chosen) MaterialTheme.colorScheme.onSurface
                                                    else Color.Gray.copy(alpha = 0.4f),
                                            shape = CircleShape
                                        )
                                        .clickable { onSetColor(quote, option.name) }
                                )
                            }
                        }
                        quote.note?.takeIf { it.isNotBlank() }?.let { note ->
                            Text(
                                note,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { editingNote = quote }) {
                                Text(if (quote.note.isNullOrBlank()) "Add note" else "Edit note")
                            }
                            TextButton(onClick = { copyQuote(ctx, book, quote) }) { Text("Copy") }
                            TextButton(onClick = { shareQuote(ctx, book, quote) }) { Text("Share") }
                            TextButton(onClick = { onOpen(quote) }) { Text("Open") }
                            TextButton(onClick = { pendingDelete = quote }) {
                                Text("Delete", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    editingNote?.let { quote ->
        var draft by remember(quote.id) { mutableStateOf(quote.note.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editingNote = null },
            title = { Text("Note on this passage") },
            text = {
                Column {
                    Text(quote.text, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        label = { Text("Your note") },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSetNote(quote, draft.trim().ifBlank { null })
                    editingNote = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingNote = null }) { Text("Cancel") } }
        )
    }

    pendingDelete?.let { quote ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete this highlight?") },
            text = { Text("The passage stays in the book; only the saved copy is removed.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    onDelete(quote)
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } }
        )
    }
}

private fun quoteShareText(book: BookEntity, quote: QuoteEntity): String {
    val source = listOf(book.title, book.author.takeIf { it.isNotBlank() && it != "Unknown" })
        .filterNotNull()
        .joinToString(" — ")
    return "\"${quote.text}\"\n\n— $source"
}

private fun copyQuote(ctx: Context, book: BookEntity, quote: QuoteEntity) {
    val clipboard = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("Highlight", quoteShareText(book, quote)))
    Toast.makeText(ctx, "Highlight copied", Toast.LENGTH_SHORT).show()
}

private fun shareQuote(ctx: Context, book: BookEntity, quote: QuoteEntity) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, quoteShareText(book, quote))
    }
    ctx.startActivity(Intent.createChooser(intent, "Share highlight"))
}
