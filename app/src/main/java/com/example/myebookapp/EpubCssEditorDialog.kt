package com.example.myebookapp

import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The book's stylesheets, opened for editing.
 *
 * Two screens in one dialog: what the book carries, and then one of them. The
 * save is deliberately not a single tap — it rewrites the book file, there is no
 * undo, and a stylesheet that no longer parses leaves a book that will not
 * read. The check before saving is the same one [EpubStyles.problem] describes.
 */
@Composable
internal fun EpubCssEditorDialog(
    uri: Uri,
    onDismiss: () -> Unit,
    onReopen: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sheets by remember { mutableStateOf<List<EpubStyles.StyleSheet>?>(null) }
    var openHref by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }
    var original by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    var confirming by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<EpubStyles.Outcome?>(null) }
    var listOutcome by remember { mutableStateOf<EpubStyles.Outcome?>(null) }
    var confirmingGeneric by remember { mutableStateOf(false) }
    var addingGeneric by remember { mutableStateOf(false) }

    LaunchedEffect(uri) {
        sheets = withContext(Dispatchers.IO) { EpubStyles.list(context, uri) }
    }

    fun open(sheet: EpubStyles.StyleSheet) {
        scope.launch {
            val text = withContext(Dispatchers.IO) { EpubStyles.read(context, uri, sheet.href) }
            if (text == null) {
                problem = "That stylesheet could not be read."
                return@launch
            }
            original = text
            draft = text
            openHref = sheet.href
            problem = null
            outcome = null
        }
    }

    fun addGeneric() {
        addingGeneric = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { EpubStyles.addGeneric(context, uri) }
            addingGeneric = false
            confirmingGeneric = false
            listOutcome = result
            if (result.succeeded) {
                sheets = withContext(Dispatchers.IO) { EpubStyles.list(context, uri) }
            }
        }
    }

    val editing = openHref

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(if (editing == null) "Stylesheets" else editing.substringAfterLast('/')) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                when {
                    editing != null -> {
                        Text(
                            editing,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = draft,
                            onValueChange = {
                                draft = it
                                problem = null
                            },
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.None,
                                imeAction = ImeAction.Default
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 200.dp, max = 380.dp)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = {
                                draft = EpubStyles.GENERIC
                                problem = null
                                outcome = null
                            }) { Text("Fill with generic CSS") }
                            Spacer(Modifier.weight(1f))
                            Text(
                                if (draft == original) "Unchanged" else "Changed",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        problem?.let {
                            Spacer(Modifier.height(6.dp))
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        outcome?.let {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                it.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (it.succeeded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                            if (it.succeeded && onReopen != null) {
                                TextButton(onClick = onReopen) { Text("Reopen the book") }
                            }
                        }
                        Text(
                            "Saving rewrites the book file itself. There is no undo: a backup is the way back.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    sheets == null -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Reading the book's stylesheets…")
                        }
                    }
                    sheets?.isEmpty() == true -> {
                        Text(
                            "This book carries no stylesheet of its own. Its look comes from the reader.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    else -> {
                        Text(
                            "The files that decide how this book looks. Editing one changes the book itself.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
                            items(sheets.orEmpty(), key = { it.href }) { sheet ->
                                TextButton(
                                    onClick = { open(sheet) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.fillMaxWidth()) {
                                        Text(sheet.href.substringAfterLast('/'), style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            "${sheet.href} · ${formatSize(sheet.size)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        Text(
                            "A book with no stylesheet, or one that will not parse, can be given a plain readable " +
                                "baseline: spacing and alignment only, leaving fonts and colours to the reader.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            enabled = !addingGeneric,
                            onClick = { confirmingGeneric = true }
                        ) { Text(if (addingGeneric) "Adding…" else "Add a generic stylesheet") }
                        listOutcome?.let {
                            Text(
                                it.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (it.succeeded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                            if (it.succeeded && onReopen != null) {
                                TextButton(onClick = onReopen) { Text("Reopen the book") }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (editing != null) {
                TextButton(
                    enabled = !saving && draft != original,
                    onClick = {
                        val bad = EpubStyles.problem(draft)
                        if (bad != null) {
                            problem = bad
                        } else {
                            confirming = true
                        }
                    }
                ) { Text(if (saving) "Saving…" else "Save") }
            } else {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
        dismissButton = {
            if (editing != null) {
                TextButton(enabled = !saving, onClick = {
                    openHref = null
                    problem = null
                    outcome = null
                    draft = ""
                    original = ""
                }) { Text("Back") }
            }
        }
    )

    if (confirmingGeneric) {
        AlertDialog(
            onDismissRequest = { if (!addingGeneric) confirmingGeneric = false },
            title = { Text("Add a generic stylesheet?") },
            text = {
                Text(
                    "A plain stylesheet will be written into the book and linked from every chapter, so it " +
                        "takes effect. Nothing already in the book is removed — an existing stylesheet keeps " +
                        "its link, and this one is added after it."
                )
            },
            confirmButton = {
                TextButton(enabled = !addingGeneric, onClick = { addGeneric() }) {
                    Text(if (addingGeneric) "Adding…" else "Add it")
                }
            },
            dismissButton = { TextButton(onClick = { confirmingGeneric = false }) { Text("Not yet") } }
        )
    }

    if (confirming) {
        val href = editing
        AlertDialog(
            onDismissRequest = { if (!saving) confirming = false },
            title = { Text("Write this into the book?") },
            text = {
                Text(
                    "The stylesheet will be replaced inside the book file, and the reader will show the new look " +
                        "next time the book is opened. This cannot be undone."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !saving,
                    onClick = {
                        if (href == null) return@TextButton
                        saving = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                EpubStyles.save(context, uri, href, draft)
                            }
                            saving = false
                            confirming = false
                            outcome = result
                            if (result.succeeded) original = draft
                        }
                    }
                ) { Text(if (saving) "Saving…" else "Save it") }
            },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text("Not yet") } }
        )
    }
}

private fun formatSize(bytes: Int): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
}
