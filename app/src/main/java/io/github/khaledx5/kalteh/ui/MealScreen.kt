package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.R
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Food
import io.github.khaledx5.kalteh.domain.Meal
import io.github.khaledx5.kalteh.domain.MealLog
import io.github.khaledx5.kalteh.domain.OffPlanFood
import io.github.khaledx5.kalteh.domain.Picks
import io.github.khaledx5.kalteh.domain.SlotState
import io.github.khaledx5.kalteh.domain.diaryDate
import io.github.khaledx5.kalteh.domain.diaryTime
import io.github.khaledx5.kalteh.domain.mealLog
import io.github.khaledx5.kalteh.domain.measure
import io.github.khaledx5.kalteh.domain.number
import io.github.khaledx5.kalteh.domain.readSpokenMeal
import io.github.khaledx5.kalteh.domain.slotStates
import io.github.khaledx5.kalteh.domain.suggest
import io.github.khaledx5.kalteh.domain.usualNotes
import io.github.khaledx5.kalteh.domain.withFoodIn
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

private const val MEAL_TIME_STEP = 5
private val DONE_SIZE = 34.dp

private fun picksOf(log: MealLog?): Picks =
    log?.foods.orEmpty().groupBy { it.slotId }.mapValues { (_, foods) -> foods.associate { it.foodId to it.number } }

@Composable
fun MealScreen(model: AppViewModel, diary: Diary, date: LocalDate, meal: Meal, onDone: () -> Unit) {
    val texts = LocalTexts.current
    val saved = diary.day(date).meals[meal.id]
    var variantId by remember { mutableStateOf(saved?.variantId) }
    // Looked up each time, because a food may be added to the plan from here.
    val variant = meal.variants.find { it.id == variantId } ?: meal.variants.first()
    var own by remember { mutableStateOf(picksOf(saved)) }
    var picks by remember { mutableStateOf(own) }
    var other by remember { mutableStateOf(saved?.other.orEmpty()) }
    var notes by remember { mutableStateOf(saved?.notes.orEmpty().associate { it.slotId to it.text }) }
    var ready by remember { mutableStateOf(saved?.ready ?: false) }
    var heard by remember { mutableStateOf<Heard?>(null) }
    var pickedTime by remember { mutableStateOf(saved?.let { LocalDateTime.parse(it.time) }) }
    // A day that has not come yet is filled in ahead, so the time of the plan is the better guess.
    val plannedTime = meal.start.takeIf { it.isNotEmpty() && date > diaryDate(LocalDateTime.now()) }
    val shownTime = pickedTime ?: diaryTime(date, plannedTime?.let(LocalTime::parse) ?: LocalTime.now())
    // What was said and not placed yet is not lost: it is saved as eaten off the plan.
    val allOther = other.withFoods(heard?.offPlan.orEmpty().map { it.text }, texts.comma)
    val draft = mealLog(meal, variant, picks, shownTime.toString(), allOther, ready, notes)
    var confirming by remember { mutableStateOf<MealLog?>(null) }
    var deleting by remember { mutableStateOf<MealLog?>(null) }
    var placing by remember { mutableStateOf<OffPlanFood?>(null) }
    val placed = { food: OffPlanFood ->
        heard = heard?.let { it.copy(offPlan = it.offPlan - food) }
        placing = null
    }

    Party(draft.foods.isNotEmpty() && draft.missing.isEmpty() && draft.over.isEmpty()) {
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
                        if (meal.variants[it] == variant) return@Choices
                        variantId = meal.variants[it].id
                        // What was not in the other choice may be in this one.
                        val said = heard?.offPlan.orEmpty().mapNotNull { food ->
                            readSpokenMeal(listOf(food.text), listOf(meal.variants[it]))
                        }
                        own = said.fold<_, Picks>(emptyMap()) { all, spoken -> spoken.addedTo(all) }
                        picks = own
                        heard = heard?.copy(offPlan = said.flatMap { spoken -> spoken.offPlan })
                    }
                }
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), Arrangement.spacedBy(8.dp)) {
                    val half = Modifier.weight(1f).fillMaxHeight()
                    VoiceButton(model, heard, half) { guesses ->
                        val isEmpty = own.values.all { it.isEmpty() }
                        // Another choice would drop what was already picked in this one.
                        val variants = if (isEmpty) listOf(variant) + (meal.variants - variant) else listOf(variant)
                        val spoken = readSpokenMeal(guesses, variants) ?: return@VoiceButton
                        variantId = spoken.variant.id
                        // What was only suggested was not said to be eaten.
                        own = spoken.addedTo(if (isEmpty) emptyMap() else own)
                        picks = own
                        val offPlan = (heard?.offPlan.orEmpty() + spoken.offPlan).distinctBy { it.text }
                        heard = Heard(spoken.said, spoken.picks.isNotEmpty() || spoken.offPlan.isNotEmpty(), offPlan)
                    }
                    SoftButton({ picks = suggest(diary, date, variant, own) }, half, icon = R.drawable.ic_suggest) {
                        Text(if (picks == own) texts.suggest else texts.suggestAgain, textAlign = TextAlign.Center)
                    }
                }
                heard?.let { card -> HeardCard(card) { placing = it } }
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
                            deleting = saved
                        }, isDanger = true) { Text(texts.deleteMeal) }
                    }
                }
            }
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 8.dp) {
                Column(Modifier.fillMaxWidth().padding(16.dp, 10.dp)) {
                    MealStatus(draft)
                    MainButton(
                        {
                            confirming = draft
                        },
                        Modifier.fillMaxWidth(),
                        enabled = draft.foods.isNotEmpty() || draft.other.isNotBlank() || draft.notes.isNotEmpty(),
                    ) { Text(texts.saveMeal) }
                }
            }
        }
    }
    confirming?.let { log ->
        SaveMealDialog(log, isPlanned = true, { confirming = null }) {
            model.changeDay(date) { it.copy(meals = it.meals + (meal.id to log)) }
            onDone()
        }
    }
    deleting?.let { log ->
        DeleteLogDialog(log, { deleting = null }) {
            model.changeDay(date) { it.copy(meals = it.meals - meal.id) }
            onDone()
        }
    }
    placing?.let { food ->
        OffPlanDialog(food, variant.slots, { placing = null }, { placed(food) }, {
            other = other.withFoods(listOf(food.text), texts.comma)
            placed(food)
            model.tell(texts.wroteInDetails(food.text))
        }) { slot, new ->
            model.editPlan(diaryDate(LocalDateTime.now())) { it.withFoodIn(meal.id, variant.id, slot.id, new) }
            // One of that name may have been there already, with an amount in another unit.
            val there = slot.options.find { it.name.trim() == new.name } ?: new
            val had = own[slot.id].orEmpty()
            val eaten = slot.id to had + (there.id to (had[there.id] ?: measure(there.amount).low))
            own = own + eaten
            picks = picks + eaten
            placed(food)
            model.tell(texts.addedToPlan(new.name))
        }
    }
}

/** Adds the [foods] that are not written yet, and leaves what the user typed as it is. */
private fun String.withFoods(foods: List<String>, comma: String): String {
    val written = split(comma.trim()).map { it.trim() }
    return (listOf(trim()) + (foods.distinct() - written.toSet())).filter { it.isNotEmpty() }.joinToString(comma)
}

/** Celebrates over [content] when the meal becomes full, and not when it was opened that way. */
@Composable
private fun Party(isFull: Boolean, content: @Composable () -> Unit) {
    var wasFull by remember { mutableStateOf(isFull) }
    var isOn by remember { mutableStateOf(false) }
    LaunchedEffect(isFull) {
        if (isFull && !wasFull) isOn = true
        wasFull = isFull
    }
    Box {
        content()
        if (isOn) Celebration { isOn = false }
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
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(texts.plan(slot.name), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val isDone = state.left == 0 && !state.over
                val colors = MaterialTheme.colorScheme
                Text(
                    hint,
                    color = if (state.over) {
                        colors.tertiary
                    } else if (isDone) {
                        colors.secondary
                    } else {
                        colors.onSurfaceVariant
                    },
                )
                if (isDone) StickerArt(R.drawable.sticker_done, DONE_SIZE)
            }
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
