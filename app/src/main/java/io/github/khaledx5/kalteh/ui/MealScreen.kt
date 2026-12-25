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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Food
import io.github.khaledx5.kalteh.domain.Meal
import io.github.khaledx5.kalteh.domain.MealLog
import io.github.khaledx5.kalteh.domain.Picks
import io.github.khaledx5.kalteh.domain.SlotState
import io.github.khaledx5.kalteh.domain.diaryTime
import io.github.khaledx5.kalteh.domain.mealLog
import io.github.khaledx5.kalteh.domain.measure
import io.github.khaledx5.kalteh.domain.number
import io.github.khaledx5.kalteh.domain.slotStates
import io.github.khaledx5.kalteh.domain.suggest
import io.github.khaledx5.kalteh.domain.usualNotes
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

private const val MEAL_TIME_STEP = 5

private fun picksOf(log: MealLog?): Picks =
    log?.foods.orEmpty().groupBy { it.slotId }.mapValues { (_, foods) -> foods.associate { it.foodId to it.number } }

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
    var notes by remember { mutableStateOf(saved?.notes.orEmpty().associate { it.slotId to it.text }) }
    var ready by remember { mutableStateOf(saved?.ready ?: false) }
    var pickedTime by remember { mutableStateOf(saved?.let { LocalDateTime.parse(it.time) }) }
    val shownTime = pickedTime ?: diaryTime(date, LocalTime.now())
    val draft = mealLog(meal, variant, picks, shownTime.toString(), other, ready, notes)

    Column(Modifier.fillMaxSize().imePadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                TitleSticker(texts.plan(meal.name), Modifier.weight(1f), titleArt(variant, draft.foods))
                BackButton(onDone)
            }
            if (meal.variants.size > 1) {
                Choices(meal.variants.map { texts.plan(it.name) }, meal.variants.indexOf(variant)) {
                    variant = meal.variants[it]
                    own = emptyMap()
                    picks = emptyMap()
                }
            }
            SoftButton({ picks = suggest(diary, date, variant, own) }, Modifier.fillMaxWidth()) {
                Text(if (picks == own) texts.suggest else texts.suggestAgain)
            }
            slotStates(variant, picks).forEach { state ->
                val slot = state.slot
                val usual = remember(slot) { diary.usualNotes(slot, date) }
                SlotPicker(state, picks[slot.id].orEmpty(), {
                    NoteField(notes[slot.id].orEmpty(), usual) { notes = notes + (slot.id to it) }
                }) { picked ->
                    picks = picks + (slot.id to picked)
                    own = own + (slot.id to picked)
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
                TimeStepper(texts.whenEaten, shownTime.toLocalTime(), MEAL_TIME_STEP) {
                    pickedTime = diaryTime(date, it)
                }
                if (saved != null) {
                    QuietButton({
                        model.changeDay(date) { it.copy(meals = it.meals - meal.id) }
                        onDone()
                    }, isDanger = true) { Text(texts.deleteMeal) }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 8.dp) {
            Column(Modifier.fillMaxWidth().padding(16.dp, 10.dp)) {
                MealStatus(draft)
                MainButton(
                    {
                        model.changeDay(date) { it.copy(meals = it.meals + (meal.id to draft)) }
                        onDone()
                    },
                    Modifier.fillMaxWidth(),
                    enabled = draft.foods.isNotEmpty() || draft.other.isNotBlank() || draft.notes.isNotEmpty(),
                ) { Text(texts.saveMeal) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Choices(names: List<String>, selected: Int, onPick: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        names.forEachIndexed { i, name -> ChoiceChip(i == selected, { onPick(i) }, name) }
    }
}

/** The food is picked by its name alone; how much of it comes after, beside what the plan says. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SlotPicker(
    state: SlotState,
    picked: Map<String, Double>,
    note: @Composable () -> Unit,
    onPicked: (Map<String, Double>) -> Unit,
) {
    val texts = LocalTexts.current
    val slot = state.slot
    val hint = when {
        state.over -> texts.tooMuch
        state.left == 0 -> texts.done
        slot.need == 1 -> if (state.got > 0) texts.lessThanPlanned else texts.pickOne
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
                val isPicked = food.id in picked
                ChoiceChip(isPicked, {
                    onPicked(if (isPicked) picked - food.id else picked + (food.id to measure(food.amount).low))
                }, texts.plan(food.name))
            }
        }
        slot.options.forEach { food ->
            picked[food.id]?.let { number -> AmountStepper(food, number) { onPicked(picked + (food.id to it)) } }
        }
        note()
    }
}

@Composable
private fun AmountStepper(food: Food, number: Double, onNumber: (Double) -> Unit) {
    val texts = LocalTexts.current
    val planned = measure(food.amount)
    Stepper(
        texts.plan(food.name),
        texts.amount(planned, number),
        canLower = number > planned.step,
        hint = texts.planned(food) + if (food.pending) texts.waitsForDoctor else "",
    ) { onNumber(number + it * planned.step) }
}
