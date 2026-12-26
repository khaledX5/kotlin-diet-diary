package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.domain.Food
import io.github.khaledx5.kalteh.domain.OffPlanFood
import io.github.khaledx5.kalteh.domain.Slot

/** What to do with a food that was said and is not in the plan: into one of [slots], into the details, or away. */
@Composable
fun OffPlanDialog(
    food: OffPlanFood,
    slots: List<Slot>,
    onClose: () -> Unit,
    onRemove: () -> Unit,
    onDetails: () -> Unit,
    onPlan: (Slot, Food) -> Unit,
) {
    val texts = LocalTexts.current
    var toPlan by remember { mutableStateOf(true) }
    var name by remember { mutableStateOf(food.name) }
    var amount by remember { mutableStateOf(food.amount) }
    var points by remember { mutableIntStateOf(1) }
    var slot by remember { mutableStateOf(slots.singleOrNull()) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(texts.notInPlan(food.text)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
                Choices(listOf(texts.toPlan, texts.toDetails), if (toPlan) 0 else 1) { toPlan = it == 0 }
                if (toPlan) {
                    Text(texts.toPlanHint, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text(texts.foodName) })
                    Text(texts.whichSlot, style = MaterialTheme.typography.titleSmall)
                    Choices(slots.map { texts.plan(it.name) }, slots.indexOf(slot)) { slot = slots[it] }
                    AmountField(amount) { amount = it }
                    // A part that takes one food is full with it, so there is nothing to count.
                    slot?.takeIf { it.need > 1 }?.let {
                        CountStepper(texts.foodWorth, points.coerceAtMost(it.need), 1..it.need) { n -> points = n }
                    }
                } else {
                    Text(texts.toDetailsHint, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                QuietButton(onRemove, isDanger = true) { Text(texts.didNotEat) }
            }
        },
        confirmButton = {
            val into = slot
            if (toPlan) {
                MainButton(
                    {
                        if (into != null) {
                            val worth = points.coerceAtMost(into.need)
                            onPlan(into, Food(newId(), name.trim(), amount.trim(), worth, byHand = true))
                        }
                    },
                    enabled = into != null && name.isNotBlank() && amount.isNotBlank(),
                ) { Text(texts.addToPlan) }
            } else {
                MainButton(onDetails) { Text(texts.writeIt) }
            }
        },
        dismissButton = { QuietButton(onClose) { Text(texts.cancel) } },
    )
}
