package com.example.myebookapp

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Correcting words inside a book. Deliberately plain: the wrong text, the right
 * text, and a sentence saying how far the change reaches. It never shows the
 * book's markup, and it never claims to have done more than it did.
 */
@Composable
internal fun EpubTextFixDialog(
    initialFind: String,
    wholeBook: Boolean,
    onDismiss: () -> Unit,
    onApply: suspend (find: String, replace: String, tidySpaces: Boolean) -> EpubTextEditor.Outcome,
    onReopen: (() -> Unit)? = null
) {
    var find by remember { mutableStateOf(initialFind) }
    var replace by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var tidySpaces by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    var succeeded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        title = { Text(if (wholeBook) "Fix text in this book" else "Fix this text") },
        text = {
            Column {
                OutlinedTextField(
                    value = find,
                    onValueChange = { find = it },
                    label = { Text("Text to correct") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = replace,
                    onValueChange = { replace = it },
                    label = { Text("Replace with") },
                    placeholder = { Text("leave empty to delete it") },
                    supportingText = {
                        Text(
                            if (replace.isEmpty()) "Leaving this empty removes the text."
                            else "This replaces the text above."
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (replace.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = tidySpaces, onCheckedChange = { tidySpaces = it })
                        Text(
                            "Close up the double spaces it leaves",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                if (initialFind.isBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "The selection could not be read. Type the text to correct, exactly as it appears.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (wholeBook) "Every occurrence in every chapter of this book."
                    else "Only in the chapter you are reading.",
                    style = MaterialTheme.typography.labelSmall
                )
                error?.let { message ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                result?.let { message ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Experimental. Only the words change: styles, images and chapters stay as they are. " +
                        "The book is edited in place, so make a backup first if you are unsure.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            // Never a dead button: pressing it always explains what is missing.
            TextButton(
                enabled = !working,
                onClick = {
                    error = null
                    when {
                        find.isBlank() -> error = "Type the text to correct in the first field."
                        find == replace -> error = "Both fields say the same thing, so nothing would change."
                        else -> {
                            working = true
                            result = null
                            scope.launch {
                                val outcome = onApply(find, replace, replace.isEmpty() && tidySpaces)
                                working = false
                                failed = outcome.replacements == 0
                                succeeded = outcome.succeeded
                                result = outcome.message
                            }
                        }
                    }
                }
            ) { Text(if (working) "Saving…" else "Apply") }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (succeeded && onReopen != null) {
                    // The page on screen still holds the old text; this reopens
                    // the book so the correction is actually visible.
                    TextButton(onClick = { onReopen() }) { Text("Reopen the book") }
                }
                TextButton(onClick = onDismiss) { Text(if (result != null) "Done" else "Cancel") }
            }
        }
    )
}
