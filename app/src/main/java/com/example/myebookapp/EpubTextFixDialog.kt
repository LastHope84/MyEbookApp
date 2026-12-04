package com.example.myebookapp

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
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
    onApply: suspend (find: String, replace: String) -> EpubTextEditor.Outcome
) {
    var find by remember { mutableStateOf(initialFind) }
    var replace by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        title = { Text(if (wholeBook) "Fix text in this book" else "Fix this text") },
        text = {
            Column {
                OutlinedTextField(
                    value = find,
                    onValueChange = { find = it },
                    label = { Text("Incorrect text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = replace,
                    onValueChange = { replace = it },
                    label = { Text("Replace with") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (wholeBook) "Every occurrence in every chapter of this book."
                    else "Only in the chapter you are reading.",
                    style = MaterialTheme.typography.labelSmall
                )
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
            TextButton(
                enabled = !working && find.isNotBlank() && find != replace,
                onClick = {
                    working = true
                    result = null
                    scope.launch {
                        val outcome = onApply(find, replace)
                        working = false
                        failed = outcome.replacements == 0
                        result = outcome.message
                    }
                }
            ) { Text(if (working) "Saving…" else "Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (result != null) "Done" else "Cancel") } }
    )
}
