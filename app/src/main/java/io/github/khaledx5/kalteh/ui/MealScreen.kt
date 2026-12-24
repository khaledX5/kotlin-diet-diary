package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Meal
import io.github.khaledx5.kalteh.domain.MealLog
import io.github.khaledx5.kalteh.domain.Picks
import io.github.khaledx5.kalteh.domain.SlotState
import io.github.khaledx5.kalteh.domain.mealLog
import io.github.khaledx5.kalteh.domain.slotStates
import io.github.khaledx5.kalteh.domain.suggest
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

private fun picksOf(log: MealLog?): Picks =
    log?.foods.orEmpty().groupBy { it.slotId }.mapValues { (_, foods) -> foods.associate { it.foodId to it.count } }

/** Hours before 5 belong to the night of the same diary day. */
private fun at(date: LocalDate, time: LocalTime): LocalDateTime =
    (if (time.hour < 5) date.plusDays(1) else date).atTime(time)

@Composable
fun MealScreen(model: AppViewModel, diary: Diary, date: LocalDate, meal: Meal, onDone: () -> Unit) {
    val texts = LocalTexts.current
    val saved = diary.day(date).meals[meal.id]
    var variant by remember {
        mutableStateOf(meal.variants.find { it.id == saved?.variantId } ?: meal.variants.first())
    }
    var own by remember { mutableStateOf(picksOf(saved)) }
    var picks by remember { mutableStateOf(own) }
    var other by remember { mutableStateOf(saved?.other.orEmpty()) }
    var ready by remember { mutableStateOf(saved?.ready ?: false) }
    var pickedTime by remember { mutableStateOf(saved?.let { LocalDateTime.parse(it.time) }) }
    var askTime by remember { mutableStateOf(false) }
    val shownTime = pickedTime ?: at(date, LocalTime.now())
    val draft = mealLog(meal, variant, picks, shownTime.toString(), other, ready)

    Column(Modifier.fillMaxSize().imePadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(texts.plan(meal.name), style = MaterialTheme.typography.headlineMedium)
                TextButton(onDone) { Text(texts.back) }
            }
            if (meal.variants.size > 1) {
                Choices(meal.variants.map { texts.plan(it.name) }, meal.variants.indexOf(variant)) {
                    variant = meal.variants[it]
                    own = emptyMap()
                    picks = emptyMap()
                }
            }
            FilledTonalButton({ picks = suggest(diary, date, variant, own) }, Modifier.fillMaxWidth()) {
                Text(if (picks == own) texts.suggest else texts.suggestAgain)
            }
            slotStates(variant, picks).forEach { state ->
                SlotPicker(state, picks[state.slot.id].orEmpty()) { foodId, count ->
                    picks = picks + (state.slot.id to (picks[state.slot.id].orEmpty() + (foodId to count)))
                    own = own + (state.slot.id to picks.getValue(state.slot.id))
                }
            }
            Section(texts.details) {
                OutlinedTextField(
                    other,
                    { other = it },
                    Modifier.fillMaxWidth(),
                    label = { Text(texts.ateOffPlan) },
                )
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(texts.readyFood)
                    Switch(ready, { ready = it })
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(texts.at(shownTime.toString()))
                    TextButton({ askTime = true }) { Text(texts.changeTime) }
                }
                if (saved != null) {
                    TextButton({
                        model.changeDay(date) { it.copy(meals = it.meals - meal.id) }
                        onDone()
                    }) { Text(texts.deleteMeal, color = MaterialTheme.colorScheme.tertiary) }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 8.dp) {
            Column(Modifier.fillMaxWidth().padding(16.dp, 10.dp)) {
                MealStatus(draft)
                Button(
                    {
                        model.changeDay(date) { it.copy(meals = it.meals + (meal.id to draft)) }
                        onDone()
                    },
                    Modifier.fillMaxWidth(),
                    enabled = draft.foods.isNotEmpty() || draft.other.isNotBlank(),
                ) { Text(texts.saveMeal) }
            }
        }
    }
    if (askTime) {
        TimeDialog(texts.whenEaten, shownTime.toLocalTime(), { askTime = false }) {
            pickedTime = at(date, it)
            askTime = false
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Choices(names: List<String>, selected: Int, onPick: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        names.forEachIndexed { i, name -> FilterChip(i == selected, { onPick(i) }, { Text(name) }) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SlotPicker(state: SlotState, picked: Map<String, Int>, onCount: (String, Int) -> Unit) {
    val texts = LocalTexts.current
    val slot = state.slot
    val hint = when {
        state.over -> texts.tooMuch
        state.left == 0 -> texts.done
        slot.need == 1 -> texts.pickOne
        slot.options.any { it.points == slot.need } -> texts.pickOneOrFill(state.left)
        else -> texts.leftOf(state.left, slot.need)
    }
    Section(null) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(texts.plan(slot.name), style = MaterialTheme.typography.titleMedium)
            Text(
                hint,
                color = with(MaterialTheme.colorScheme) { if (state.over) tertiary else onSurfaceVariant },
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            slot.options.forEach { food ->
                val count = picked[food.id] ?: 0
                FilterChip(
                    count > 0,
                    { onCount(food.id, if (count > 0) 0 else 1) },
                    {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            Text(texts.plan(food.name))
                            Text(
                                texts.plan(food.amount) + if (food.pending) texts.waitsForDoctor else "",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    },
                    trailingIcon = if (count > 0) {
                        { TextButton({ onCount(food.id, count + 1) }) { Text("×$count  +") } }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(title: String, start: LocalTime, onClose: () -> Unit, onPick: (LocalTime) -> Unit) {
    val texts = LocalTexts.current
    val state = rememberTimePickerState(start.hour, start.minute, is24Hour = false)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = { InAppLanguage { TimeInput(state) } },
        confirmButton = { Button({ onPick(LocalTime.of(state.hour, state.minute)) }) { Text(texts.ok) } },
        dismissButton = { TextButton(onClose) { Text(texts.cancel) } },
    )
}
