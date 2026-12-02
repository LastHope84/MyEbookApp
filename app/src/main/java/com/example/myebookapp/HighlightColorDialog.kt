package com.example.myebookapp

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Asked straight after a passage is selected, so the colour is chosen before the
 * quote exists rather than fixed afterwards in the list.
 */
@Composable
fun HighlightColorDialog(
    alreadySaved: Boolean,
    onPick: (HighlightColor) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (alreadySaved) "Already saved" else "Highlight colour") },
        text = {
            Column {
                Text(
                    if (alreadySaved) "This passage is already saved. Pick a colour to change it, or cancel."
                    else "Choose how this passage is drawn.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HighlightColor.entries.forEach { option ->
                        Box(
                            Modifier.size(34.dp)
                                .clip(CircleShape)
                                .background(Color(option.tint))
                                .border(1.dp, Color.Gray.copy(alpha = 0.4f), CircleShape)
                                .clickable { onPick(option) }
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
