package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.domain.MealLog

private val FOOD_SIZE = 30.dp

/** Everything that [log] is about to keep, to be seen once more. [isPlanned] also tells what is missing. */
@Composable
fun SaveMealDialog(log: MealLog, isPlanned: Boolean, onClose: () -> Unit, onSave: () -> Unit) {
    val texts = LocalTexts.current
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(texts.saveMealTitle(log)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                Text(texts.eatenAt(log), color = colors.onSurfaceVariant)
                log.foods.forEach { food ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(painterResource(artOf(food)), null, Modifier.size(FOOD_SIZE))
                        Text(texts.food(food), color = colors.onSurface, style = MaterialTheme.typography.titleSmall)
                    }
                }
                if (log.other.isNotBlank()) Text(texts.offPlanLine(log.other), color = colors.primary)
                if (log.ready) Text(texts.readyTag, color = colors.primary)
                log.notes.forEach { Text(texts.note(it)) }
                if (isPlanned) MealStatus(log)
            }
        },
        confirmButton = { MainButton(onSave) { Text(texts.confirm) } },
        dismissButton = { QuietButton(onClose) { Text(texts.cancel) } },
    )
}

@Composable
fun DeleteLogDialog(log: MealLog, onClose: () -> Unit, onDelete: () -> Unit) {
    val texts = LocalTexts.current
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(texts.deleteMealTitle(log)) },
        text = { Text(texts.deleteMealHint) },
        confirmButton = { MainButton(onDelete) { Text(texts.delete) } },
        dismissButton = { QuietButton(onClose) { Text(texts.cancel) } },
    )
}
