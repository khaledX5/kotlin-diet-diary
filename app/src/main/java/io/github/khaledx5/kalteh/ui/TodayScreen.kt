package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.domain.CUP_LITERS
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Extra
import io.github.khaledx5.kalteh.domain.ExtraKind
import io.github.khaledx5.kalteh.domain.Meal
import io.github.khaledx5.kalteh.domain.MealLog
import io.github.khaledx5.kalteh.domain.warnings
import java.time.LocalDate
import java.time.LocalDateTime

@Composable
fun DateBar(date: LocalDate, today: LocalDate, onDate: (LocalDate) -> Unit) {
    val texts = LocalTexts.current
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        TextButton({ onDate(date.minusDays(1)) }) { Text(texts.dayBefore) }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (date == today) texts.today else texts.day(date), style = MaterialTheme.typography.headlineSmall)
            if (date == today) Text(texts.day(date), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton({ onDate(date.plusDays(1)) }, enabled = date < today) { Text(texts.dayAfter) }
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
) {
    val day = diary.day(date)
    var adding by remember { mutableStateOf<ExtraKind?>(null) }
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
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
        DayPlate(diary.plan.meals, day, onMeal)
        diary.plan.meals.firstOrNull { it.id !in day.meals }?.let { NextMeal(it) { onMeal(it.id) } }
        diary.plan.meals.forEach { meal -> day.meals[meal.id]?.let { MealCard(meal, it) { onMeal(meal.id) } } }
        WaterCard(day.waterCups, diary.plan.rules.waterLiters) { cups ->
            model.changeDay(date) { it.copy(waterCups = (it.waterCups + cups).coerceAtLeast(0)) }
        }
        ExtrasCard(day.extras, { adding = it }) { gone ->
            model.changeDay(date) { it.copy(extras = it.extras - gone) }
        }
        WeightAndNote(model, diary, date)
    }
    adding?.let { kind ->
        ExtraDialog(kind, { adding = null }) { text ->
            val now = LocalDateTime.now()
            val time = if (date == today) now else date.atTime(now.toLocalTime())
            model.changeDay(date) { it.copy(extras = it.extras + Extra(kind, text.trim(), time.toString())) }
            adding = null
        }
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
private fun MealCard(meal: Meal, log: MealLog, onOpen: () -> Unit) {
    val texts = LocalTexts.current
    Section(null) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(texts.plan(meal.name), style = MaterialTheme.typography.titleLarge)
                Text(texts.eatenAt(log), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onOpen) { Text(texts.edit) }
        }
        if (log.foods.isNotEmpty()) Text(texts.foods(log))
        if (log.other.isNotBlank()) Text(texts.offPlanLine(log.other))
        MealStatus(log)
    }
}

@Composable
fun MealStatus(log: MealLog) {
    val texts = LocalTexts.current
    val colors = MaterialTheme.colorScheme
    if (log.complete) Text(texts.mealComplete, color = colors.secondary, style = MaterialTheme.typography.titleSmall)
    if (log.missing.isNotEmpty()) Text(texts.missingLine(log), color = colors.tertiary)
    if (log.over.isNotEmpty()) Text(texts.overLine(log), color = colors.tertiary)
}

@Composable
private fun WaterCard(cups: Int, goal: Double, onAdd: (Int) -> Unit) {
    val texts = LocalTexts.current
    val drunk = cups * CUP_LITERS
    Section(texts.water(cups, goal)) {
        LinearProgressIndicator({
            (drunk / goal).toFloat().coerceIn(0f, 1f)
        }, Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.secondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton({ onAdd(1) }) { Text(texts.glassOfWater) }
            TextButton({ onAdd(-1) }, enabled = cups > 0) { Text(texts.removeOne) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExtrasCard(extras: List<Extra>, onAdd: (ExtraKind) -> Unit, onRemove: (Extra) -> Unit) {
    val texts = LocalTexts.current
    Section(texts.otherThings) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraKind.entries.forEach { kind -> OutlinedButton({ onAdd(kind) }) { Text("+ ${texts.extra(kind)}") } }
        }
        extras.forEach { extra ->
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                val name = listOf(texts.extra(extra.kind), extra.text).filter { it.isNotBlank() }.joinToString(": ")
                Text("$name - ${texts.time(extra.time)}", Modifier.weight(1f))
                TextButton({ onRemove(extra) }) { Text(texts.delete) }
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
            Button({ onSave(text) }, enabled = text.isNotBlank() || kind == ExtraKind.SUGAR) { Text(texts.log) }
        },
        dismissButton = { TextButton(onClose) { Text(texts.cancel) } },
    )
}

@Composable
private fun WeightAndNote(model: AppViewModel, diary: Diary, date: LocalDate) {
    val texts = LocalTexts.current
    val day = diary.day(date)
    var weight by remember(date) { mutableStateOf(day.weight?.toString().orEmpty()) }
    var note by remember(date) { mutableStateOf(day.note) }
    val number = weight.replace(',', '.').replace('٫', '.').toDoubleOrNull()
    val valid = number != null && number in 30.0..300.0
    Section(texts.weightAndNotes) {
        OutlinedTextField(
            weight,
            {
                weight = it
                val typed = it.replace(',', '.').replace('٫', '.').toDoubleOrNull()?.takeIf { kg -> kg in 30.0..300.0 }
                if (typed != null || it.isBlank()) model.changeDay(date) { d -> d.copy(weight = typed) }
            },
            Modifier.fillMaxWidth(),
            label = { Text(texts.weightLabel) },
            isError = weight.isNotBlank() && !valid,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        OutlinedTextField(
            note,
            {
                note = it
                model.changeDay(date) { d -> d.copy(note = it) }
            },
            Modifier.fillMaxWidth(),
            label = { Text(texts.noteLabel) },
        )
    }
}
