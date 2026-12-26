package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import io.github.khaledx5.kalteh.domain.CUP_LITERS
import io.github.khaledx5.kalteh.domain.DayLog
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Extra
import io.github.khaledx5.kalteh.domain.ExtraKind
import io.github.khaledx5.kalteh.domain.Meal
import io.github.khaledx5.kalteh.domain.MealLog
import io.github.khaledx5.kalteh.domain.diaryTime
import io.github.khaledx5.kalteh.domain.lastOpenDate
import io.github.khaledx5.kalteh.domain.mealsOutsidePlan
import io.github.khaledx5.kalteh.domain.ownMealId
import io.github.khaledx5.kalteh.domain.ownMeals
import io.github.khaledx5.kalteh.domain.warnings
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@Composable
fun DateBar(date: LocalDate, today: LocalDate, onDate: (LocalDate) -> Unit) {
    val texts = LocalTexts.current
    val last = lastOpenDate(LocalDateTime.now())
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        StickerButton(texts.dayBefore, Towards.START) { onDate(date.minusDays(1)) }
        DaySticker(date, today, Modifier.weight(1f))
        StickerButton(texts.dayAfter, Towards.END, enabled = date < last) { onDate(date.plusDays(1)) }
    }
}

@Composable
fun TodayScreen(
    model: AppViewModel,
    diary: Diary,
    date: LocalDate,
    today: LocalDate,
    onDate: (LocalDate) -> Unit,
    onMeal: (String) -> Unit,
    onBody: () -> Unit,
    onPlan: () -> Unit,
    scroll: ScrollState,
) {
    val day = diary.day(date)
    var adding by remember { mutableStateOf<ExtraKind?>(null) }
    val addExtra = { kind: ExtraKind, text: String ->
        val time = if (date == today) LocalDateTime.now() else diaryTime(date, LocalTime.now())
        model.changeDay(date) { it.copy(extras = it.extras + Extra(kind, text.trim(), time.toString())) }
    }
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DateBar(date, today, onDate)
        warnings(diary, date).takeIf { it.isNotEmpty() }?.let { list ->
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    MaterialTheme.colorScheme.tertiaryContainer,
                    MaterialTheme.colorScheme.onTertiaryContainer,
                ),
            ) { list.forEach { Text("• $it", Modifier.padding(16.dp, 6.dp)) } }
        }
        if (diary.plan.meals.isEmpty()) NoPlanCard(onPlan) else DayPlate(diary.plan.meals, day, onMeal)
        diary.plan.meals.firstOrNull { it.id !in day.meals }?.let { NextMeal(it) { onMeal(it.id) } }
        diary.plan.meals.forEach { meal -> day.meals[meal.id]?.let { MealCard(meal, it) { onMeal(meal.id) } } }
        OutsidePlanCard(diary.mealsOutsidePlan(day)) { gone ->
            model.changeDay(date) { it.copy(meals = it.meals - gone) }
        }
        OwnMealsCard(day, onMeal)
        WaterCard(day.waterCups, diary.plan.rules.waterLiters) { cups ->
            model.changeDay(date) { it.copy(waterCups = (it.waterCups + cups).coerceAtLeast(0)) }
        }
        ExtrasCard(day.extras, { if (it == ExtraKind.SUGAR) addExtra(it, "") else adding = it }) { gone ->
            model.changeDay(date) { it.copy(extras = it.extras - gone) }
        }
        SleepCard(diary, date) { sleep -> model.changeDay(date) { it.copy(sleep = sleep) } }
        WeightAndNote(model, diary, date, onBody)
    }
    adding?.let { kind ->
        ExtraDialog(kind, { adding = null }) { text ->
            addExtra(kind, text)
            adding = null
        }
    }
}

@Composable
private fun NoPlanCard(onPlan: () -> Unit) {
    val texts = LocalTexts.current
    Section(texts.noPlanYet) {
        Text(texts.noPlanHint)
        MainButton(onPlan, Modifier.fillMaxWidth()) { Text(texts.addPlan) }
    }
}

/** The one thing to do next, so it gets the strongest colour on the screen. */
@Composable
private fun NextMeal(meal: Meal, onOpen: () -> Unit) {
    val texts = LocalTexts.current
    val colors = MaterialTheme.colorScheme
    Card(onOpen, Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(colors.primary, colors.onPrimary)) {
        Row(Modifier.fillMaxWidth().padding(20.dp, 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(texts.next(meal), style = MaterialTheme.typography.titleLarge)
                Text(texts.due(meal))
            }
            Text(
                texts.log,
                Modifier.background(colors.onPrimary, MaterialTheme.shapes.small).padding(20.dp, 6.dp),
                color = colors.primary,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
private fun OutsidePlanCard(meals: Map<String, MealLog>, onDelete: (String) -> Unit) {
    if (meals.isEmpty()) return
    val texts = LocalTexts.current
    Section(texts.outsidePlan) {
        meals.forEach { (id, log) ->
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${texts.plan(log.mealName)} - ${texts.time(log.time)}")
                    Text(texts.foods(log), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    MealNotes(log)
                }
                QuietButton({ onDelete(id) }, isDanger = true) { Text(texts.delete) }
            }
        }
    }
}

@Composable
private fun OwnMealsCard(day: DayLog, onMeal: (String) -> Unit) {
    val texts = LocalTexts.current
    Section(texts.ownMeals) {
        day.ownMeals.forEach { (id, log) ->
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${log.mealName} - ${texts.time(log.time)}", style = MaterialTheme.typography.titleMedium)
                    Text(texts.foods(log))
                    MealNotes(log)
                }
                QuietButton({ onMeal(id) }, icon = R.drawable.ic_edit) { Text(texts.edit) }
            }
        }
        LineButton({ onMeal(ownMealId(newId())) }, icon = R.drawable.ic_add) { Text(texts.addMeal) }
    }
}

@Composable
private fun MealCard(meal: Meal, log: MealLog, onOpen: () -> Unit) {
    val texts = LocalTexts.current
    Section(null) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(texts.plan(meal.name), style = MaterialTheme.typography.titleLarge)
                Text(texts.eatenAt(log), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (log.complete) StickerArt(R.drawable.sticker_star, 48.dp, Modifier.padding(horizontal = 10.dp))
            LineButton(onOpen, icon = R.drawable.ic_edit) { Text(texts.edit) }
        }
        if (log.foods.isNotEmpty()) Text(texts.foods(log))
        MealNotes(log)
        if (log.other.isNotBlank()) Text(texts.offPlanLine(log.other))
        MealStatus(log)
    }
}

@Composable
private fun MealNotes(log: MealLog) {
    val texts = LocalTexts.current
    log.notes.forEach { Text(texts.note(it), color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

@Composable
fun MealStatus(log: MealLog) {
    val texts = LocalTexts.current
    val colors = MaterialTheme.colorScheme
    if (log.complete) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            StickerArt(R.drawable.sticker_done, 34.dp)
            Text(texts.mealComplete, color = colors.secondary, style = MaterialTheme.typography.titleSmall)
        }
    }
    if (log.missing.isNotEmpty()) Text(texts.missingLine(log), color = colors.tertiary)
    if (log.over.isNotEmpty()) Text(texts.overLine(log), color = colors.tertiary)
}

@Composable
private fun WaterCard(cups: Int, goal: Double, onAdd: (Int) -> Unit) {
    val texts = LocalTexts.current
    val drunk = cups * CUP_LITERS
    Section(texts.water(cups, goal), sticker = { WaterGlass((drunk / goal).toFloat()) }) {
        LinearProgressIndicator({
            (drunk / goal).toFloat().coerceIn(0f, 1f)
        }, Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.secondary)
        Stepper(texts.glassOfWater, "$cups", cups > 0) { onAdd(it) }
    }
}

@Composable
private fun ExtrasCard(extras: List<Extra>, onAdd: (ExtraKind) -> Unit, onRemove: (Extra) -> Unit) {
    val texts = LocalTexts.current
    Section(texts.otherThings, sticker = { StickerArt(R.drawable.sticker_cookie, STICKER_SIZE) }) {
        ExtraKind.entries.forEach { kind ->
            val some = extras.filter { it.kind == kind }
            Stepper(texts.extra(kind), "${some.size}", some.isNotEmpty()) {
                if (it > 0) onAdd(kind) else onRemove(some.last())
            }
        }
        // One without a word says nothing more than its count above.
        extras.filter { it.text.isNotBlank() }.forEach { extra ->
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("${extra.text} - ${texts.time(extra.time)}", Modifier.weight(1f))
                QuietButton({ onRemove(extra) }, isDanger = true) { Text(texts.delete) }
            }
        }
    }
}

@Composable
private fun ExtraDialog(kind: ExtraKind, onClose: () -> Unit, onSave: (String) -> Unit) {
    val texts = LocalTexts.current
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(texts.extra(kind)) },
        text = { OutlinedTextField(text, { text = it }, label = { Text(texts.whatWasIt) }) },
        confirmButton = {
            MainButton({ onSave(text) }, enabled = text.isNotBlank()) { Text(texts.log) }
        },
        dismissButton = { QuietButton(onClose) { Text(texts.cancel) } },
    )
}
