package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.R
import io.github.khaledx5.kalteh.domain.BellyLine
import io.github.khaledx5.kalteh.domain.bellyRange

private const val FIRST_BELLY = 90.0
private const val BELLY_STEP = 0.5
private val BELLY_SIZE = 62.dp

private val BellyLine.art
    get() = when (this) {
        BellyLine.ABOVE -> R.drawable.sticker_belly_above
        BellyLine.NAVEL -> R.drawable.sticker_belly_navel
        BellyLine.BELOW -> R.drawable.sticker_belly_below
    }

/**
 * The belly in three lines, each with a picture of where the tape goes. It counts for the day once it is saved; until
 * then it is a [draft], which is null while the form is closed.
 */
@Composable
fun BellyPart(
    saved: Map<BellyLine, Double>,
    last: Map<BellyLine, Double>,
    draft: Map<BellyLine, Double>?,
    onDraft: (Map<BellyLine, Double>?) -> Unit,
    onBelly: (Map<BellyLine, Double>) -> Unit,
) {
    val texts = LocalTexts.current
    when {
        draft != null -> BellyForm(draft, last, onDraft, { onDraft(null) }) {
            onBelly(it)
            onDraft(null)
        }

        saved.isNotEmpty() -> {
            Text(texts.bellyTitle, style = MaterialTheme.typography.titleMedium)
            BellyLine.entries.forEach { line -> saved[line]?.let { SavedLine(line, it, last[line]) } }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LineButton({ onDraft(saved) }, icon = R.drawable.ic_edit) { Text(texts.changeBelly) }
                QuietButton({ onBelly(emptyMap()) }, isDanger = true) { Text(texts.removeBelly) }
            }
        }

        else -> LineButton({ onDraft(emptyMap()) }, icon = R.drawable.ic_add) { Text(texts.measureBelly) }
    }
}

@Composable
private fun SavedLine(line: BellyLine, value: Double, last: Double?) {
    val texts = LocalTexts.current
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        StickerArt(line.art, BELLY_SIZE, tilt = 0f)
        Column(Modifier.weight(1f)) {
            Text(texts.belly(line, value), style = MaterialTheme.typography.titleSmall)
            last?.let { Text(texts.bellyBefore(it, value), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun BellyForm(
    typed: Map<BellyLine, Double>,
    last: Map<BellyLine, Double>,
    onTyped: (Map<BellyLine, Double>) -> Unit,
    onCancel: () -> Unit,
    onSave: (Map<BellyLine, Double>) -> Unit,
) {
    val texts = LocalTexts.current
    val wrong = remember { mutableStateMapOf<BellyLine, Boolean>() }
    Text(texts.bellyTitle, style = MaterialTheme.typography.titleMedium)
    Text(texts.bellyHint, color = MaterialTheme.colorScheme.onSurfaceVariant)
    BellyLine.entries.forEach { line ->
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            StickerArt(line.art, BELLY_SIZE, tilt = 0f)
            Column(Modifier.weight(1f)) {
                Text(texts.bellyLine(line), style = MaterialTheme.typography.titleSmall)
                NumberStepper(
                    texts.bellyLine(line),
                    typed[line],
                    last[line] ?: FIRST_BELLY,
                    BELLY_STEP,
                    bellyRange,
                    { wrong[line] = !it },
                    label = texts.centimeters,
                ) { onTyped(if (it == null) typed - line else typed + (line to it)) }
                last[line]?.let {
                    Text(
                        texts.bellyBefore(it, typed[line]),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MainButton({ onSave(typed) }, enabled = typed.isNotEmpty() && wrong.values.none { it }) {
            Text(texts.saveBelly)
        }
        QuietButton(onCancel) { Text(texts.cancel) }
    }
}
