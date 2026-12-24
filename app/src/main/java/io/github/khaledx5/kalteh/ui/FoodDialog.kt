package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.domain.Food
import io.github.khaledx5.kalteh.domain.steppedAmount

private val pointsRange = 1..20

@Composable
fun FoodDialog(food: Food, onClose: () -> Unit, onDelete: (() -> Unit)? = null, onSave: (Food) -> Unit) {
    val texts = LocalTexts.current
    var name by remember { mutableStateOf(food.name) }
    var amount by remember { mutableStateOf(food.amount) }
    var points by remember { mutableIntStateOf(food.points) }
    var pending by remember { mutableStateOf(food.pending) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(texts.editFood) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(texts.foodName) })
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val less = steppedAmount(amount, -1)
                    val more = steppedAmount(amount, 1)
                    StepButton("−", texts.less(texts.foodAmount), less != null) { less?.let { amount = it } }
                    OutlinedTextField(
                        amount,
                        { amount = it },
                        Modifier.weight(1f),
                        label = { Text(texts.foodAmount) },
                    )
                    StepButton("+", texts.more(texts.foodAmount), more != null) { more?.let { amount = it } }
                }
                CountStepper(texts.foodWorth, points, pointsRange) { points = it }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(texts.waitsForAnswer)
                    Switch(pending, { pending = it })
                }
                onDelete?.let {
                    TextButton(it) { Text(texts.delete, color = MaterialTheme.colorScheme.tertiary) }
                }
            }
        },
        confirmButton = {
            Button(
                {
                    val named = name.trim()
                    // The picture was chosen for the old name.
                    val art = food.art.takeIf { named == food.name }
                    onSave(
                        food.copy(name = named, amount = amount.trim(), points = points, pending = pending, art = art),
                    )
                },
                enabled = name.isNotBlank() && amount.isNotBlank(),
            ) { Text(texts.save) }
        },
        dismissButton = { TextButton(onClose) { Text(texts.cancel) } },
    )
}
