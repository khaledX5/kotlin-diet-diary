package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.R
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.MealLog
import io.github.khaledx5.kalteh.domain.diaryTime
import io.github.khaledx5.kalteh.domain.ownMealLog
import io.github.khaledx5.kalteh.domain.readSpokenFoods
import io.github.khaledx5.kalteh.domain.usualOwnFoods
import io.github.khaledx5.kalteh.domain.usualOwnNames
import io.github.khaledx5.kalteh.domain.usualOwnNotes
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

private const val TIME_STEP = 5

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnMealScreen(model: AppViewModel, diary: Diary, date: LocalDate, id: String, onDone: () -> Unit) {
    val texts = LocalTexts.current
    val saved = diary.day(date).meals[id]
    val names = remember { (listOf(texts.snack) + diary.usualOwnNames(date) + texts.mealIdeas).distinct() }
    val usual = remember { diary.usualOwnFoods(date) }
    var name by remember { mutableStateOf(saved?.mealName ?: texts.snack) }
    var foods by remember { mutableStateOf(saved?.foods.orEmpty().associate { it.name to it.count }) }
    val usualNotes = remember { diary.usualOwnNotes(date) }
    var note by remember { mutableStateOf(saved?.notes?.firstOrNull()?.text.orEmpty()) }
    var heard by remember { mutableStateOf<Heard?>(null) }
    var typed by remember { mutableStateOf("") }
    var time by remember {
        mutableStateOf(saved?.let { LocalDateTime.parse(it.time) } ?: diaryTime(date, LocalTime.now()))
    }
    val withTyped = typed.trim().let { if (it.isEmpty()) foods else foods + (it to (foods[it] ?: 0) + 1) }
    var confirming by remember { mutableStateOf<MealLog?>(null) }
    var deleting by remember { mutableStateOf<MealLog?>(null) }
    confirming?.let { log ->
        SaveMealDialog(log, isPlanned = false, { confirming = null }) {
            model.changeDay(date) { it.copy(meals = it.meals + (id to log)) }
            onDone()
        }
    }
    deleting?.let { log ->
        DeleteLogDialog(log, { deleting = null }) {
            model.changeDay(date) { it.copy(meals = it.meals - id) }
            onDone()
        }
    }
    FormScreen(
        name.ifBlank { texts.snack },
        onDone,
        withTyped.isNotEmpty(),
        {
            // A food still in the field was meant to be saved too.
            confirming = ownMealLog(name.trim().ifEmpty { texts.snack }, withTyped, time.toString(), note)
        },
        texts.deleteMeal.takeIf { saved != null },
        { deleting = saved },
        art = titleArt(null, ownMealLog(name, foods, time.toString()).foods),
    ) {
        Section(texts.mealName) {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true)
            Choices(names, names.indexOf(name)) { name = names[it] }
        }
        VoiceButton(model, heard, Modifier.fillMaxWidth()) { guesses ->
            val said = guesses.first()
            val spoken = readSpokenFoods(said, usual)
            foods = foods + spoken.mapValues { (food, count) -> (foods[food] ?: 0) + count }
            heard = Heard(said, spoken.isNotEmpty())
        }
        heard?.let { HeardCard(it) }
        Section(texts.whatWasIt) {
            foods.forEach { (food, count) ->
                Stepper(food, "$count") {
                    foods = if (count + it > 0) foods + (food to count + it) else foods - food
                }
            }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                OutlinedTextField(
                    typed,
                    { typed = it },
                    Modifier.weight(1f),
                    label = { Text(texts.foodExample) },
                    singleLine = true,
                )
                StepButton("+", texts.more(typed), typed.isNotBlank()) {
                    foods = withTyped
                    typed = ""
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                usual.filter { it !in foods }.forEach { food ->
                    LineButton({ foods = foods + (food to 1) }, icon = R.drawable.ic_add) { Text(food) }
                }
            }
            NoteField(note, usualNotes) { note = it }
            TimeStepper(texts.whenEaten, time.toLocalTime(), TIME_STEP) { time = diaryTime(date, it) }
        }
    }
}
