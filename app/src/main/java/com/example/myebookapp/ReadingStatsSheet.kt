package com.example.myebookapp

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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

/** Durations are read at a glance, so they never show seconds. */
internal fun formatReadingDuration(millis: Long): String {
    if (millis < 60_000L) return "less than a minute"
    val minutes = millis / 60_000L
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0L -> "$minutes min"
        rest == 0L -> "$hours h"
        else -> "$hours h $rest min"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingStatsSheet(
    totalMillis: Long,
    weekMillis: Long,
    booksRead: Int,
    topBooks: List<ReadingTotal>,
    onDismiss: () -> Unit
) {
    val sheetS = rememberModalBottomSheetState(true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetS) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Text("Reading time", style = MaterialTheme.typography.titleMedium)
            Text(
                "Counted while a book is open, on this device only. Sessions under half a minute are ignored.",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(12.dp))
            StatRow("All time", formatReadingDuration(totalMillis))
            StatRow("Last 7 days", formatReadingDuration(weekMillis))
            StatRow("Books opened", if (booksRead == 1) "1 book" else "$booksRead books")

            if (topBooks.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text("Most read", style = MaterialTheme.typography.titleSmall)
                topBooks.forEach { entry ->
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    Text(
                        entry.title,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        listOfNotNull(
                            entry.author.takeIf { it.isNotBlank() },
                            formatReadingDuration(entry.millis)
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            } else {
                Spacer(Modifier.height(8.dp))
                Text("No reading time recorded yet.", style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
