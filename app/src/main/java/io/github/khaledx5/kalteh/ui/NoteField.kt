package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.domain.matchingNotes
import kotlinx.coroutines.delay

private const val KEYBOARD_MILLIS = 350L

/** A comment to type, or to pick from what was written before in its place. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun NoteField(note: String, usual: List<String>, onNote: (String) -> Unit) {
    val texts = LocalTexts.current
    val focus = LocalFocusManager.current
    val view = remember { BringIntoViewRequester() }
    var isFocused by remember { mutableStateOf(false) }
    val matches = if (isFocused) matchingNotes(usual, note) else emptyList()
    // The keyboard comes up over what is under the field, so both are moved above it.
    LaunchedEffect(isFocused, matches.size) {
        if (!isFocused) return@LaunchedEffect
        delay(KEYBOARD_MILLIS)
        view.bringIntoView()
    }
    Column(Modifier.fillMaxWidth().bringIntoViewRequester(view), Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            note,
            onNote,
            Modifier.fillMaxWidth().onFocusChanged { isFocused = it.isFocused },
            label = { Text(texts.slotNote) },
            shape = MaterialTheme.shapes.small,
            maxLines = 3,
        )
        if (matches.isEmpty()) return@Column
        Text(
            texts.usualNotes,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            matches.forEach { usualNote ->
                ChoiceChip(false, {
                    onNote(usualNote)
                    focus.clearFocus()
                }, usualNote)
            }
        }
    }
}
