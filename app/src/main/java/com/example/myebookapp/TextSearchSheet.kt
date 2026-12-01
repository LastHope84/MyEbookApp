package com.example.myebookapp

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import android.content.Context

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextSearchSheet(
    indexedBooks: Int,
    onOpenBook: (Long) -> Unit,
    onDismiss: () -> Unit,
    initialQuery: String = ""
) {
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val sheetS = rememberModalBottomSheetState(true)
    var query by remember { mutableStateOf(initialQuery) }
    var results by remember { mutableStateOf<List<TextSearchHit>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) {
            results = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(250) // settle while typing
        results = withContext(Dispatchers.IO) { TextIndex.search(context, q) }
        searching = false
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetS) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
            Text("Search inside books", style = MaterialTheme.typography.titleMedium)
            Text(
                when {
                    indexedBooks == 0 -> "No text index yet. Build it in Settings, under Library Maintenance."
                    indexedBooks == 1 -> "Searching the text of 1 book."
                    else -> "Searching the text of $indexedBooks books."
                },
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Words to find") },
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            when {
                indexedBooks == 0 -> Unit
                searching -> Text("Searching…", style = MaterialTheme.typography.bodySmall)
                query.trim().length >= 2 && results.isEmpty() ->
                    Text("Nothing found in the indexed books.", style = MaterialTheme.typography.bodySmall)
            }
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                items(results, key = { "${it.bookId}-${it.snippet}" }) { hit ->
                    Column(
                        Modifier.fillMaxWidth()
                            .clickable { onOpenBook(hit.bookId) }
                            .padding(vertical = 10.dp)
                    ) {
                        Text(
                            hit.title,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (hit.author.isNotBlank()) {
                            Text(hit.author, style = MaterialTheme.typography.labelSmall)
                        }
                        Text(
                            hit.snippet,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 3,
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

/** Kept out of the composable so the sheet stays readable. */
internal suspend fun buildTextIndex(context: Context, onProgress: (String) -> Unit): Int =
    TextIndex.build(context) { done, total, title ->
        if (title.isNotBlank()) onProgress("Indexing ${done + 1} of $total: $title")
    }
