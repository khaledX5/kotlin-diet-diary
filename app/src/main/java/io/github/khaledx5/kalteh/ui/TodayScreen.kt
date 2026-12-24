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
import io.github.khaledx5.kalteh.domain.dayTitle
import io.github.khaledx5.kalteh.domain.foodText
import io.github.khaledx5.kalteh.domain.liters
import io.github.khaledx5.kalteh.domain.timeText
import io.github.khaledx5.kalteh.domain.warnings
import java.time.LocalDate
import java.time.LocalDateTime

@Composable
fun DateBar(date: LocalDate, today: LocalDate, onDate: (LocalDate) -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        TextButton({ onDate(date.minusDays(1)) }) { Text("اللي قبله") }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (date == today) "النهارده" else dayTitle(date), style = MaterialTheme.typography.headlineSmall)
            if (date == today) Text(dayTitle(date), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton({ onDate(date.plusDays(1)) }, enabled = date < today) { Text("اللي بعده") }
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
    val colors = MaterialTheme.colorScheme
    Card(onOpen, Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(colors.primary, colors.onPrimary)) {
        Row(Modifier.fillMaxWidth().padding(20.dp, 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("الجاي: ${meal.name}", style = MaterialTheme.typography.titleLarge)
                Text("معاده ${meal.time}")
            }
            Text(
                "سجّل",
                Modifier.background(colors.onPrimary, MaterialTheme.shapes.small).padding(20.dp, 6.dp),
                color = colors.primary,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
private fun MealCard(meal: Meal, log: MealLog, onOpen: () -> Unit) {
    Section(null) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(meal.name, style = MaterialTheme.typography.titleLarge)
                Text("أكلتها ${timeText(log.time)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onOpen) { Text("عدّل") }
        }
        if (log.foods.isNotEmpty()) Text(log.foods.joinToString("، ", transform = ::foodText))
        if (log.other.isNotBlank()) Text("بره النظام: ${log.other}")
        MealStatus(log)
    }
}

@Composable
fun MealStatus(log: MealLog) {
    val colors = MaterialTheme.colorScheme
    if (log.complete) Text("الوجبة كاملة", color = colors.secondary, style = MaterialTheme.typography.titleSmall)
    if (log.missing.isNotEmpty()) Text("ناقص: ${log.missing.joinToString("، ")}", color = colors.tertiary)
    if (log.over.isNotEmpty()) Text("زيادة في: ${log.over.joinToString("، ")}", color = colors.tertiary)
}

@Composable
private fun WaterCard(cups: Int, goal: Double, onAdd: (Int) -> Unit) {
    val drunk = cups * CUP_LITERS
    Section("المياه: ${liters(cups)} من ${goal.toString().removeSuffix(".0")} لتر") {
        LinearProgressIndicator({
            (drunk / goal).toFloat().coerceIn(0f, 1f)
        }, Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.secondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton({ onAdd(1) }) { Text("+ كوباية (ربع لتر)") }
            TextButton({ onAdd(-1) }, enabled = cups > 0) { Text("شيل واحدة") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExtrasCard(extras: List<Extra>, onAdd: (ExtraKind) -> Unit, onRemove: (Extra) -> Unit) {
    Section("حاجات تانية") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExtraKind.entries.forEach { kind -> OutlinedButton({ onAdd(kind) }) { Text("+ ${kind.label}") } }
        }
        extras.forEach { extra ->
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                val name = listOf(extra.kind.label, extra.text).filter { it.isNotBlank() }.joinToString(": ")
                Text("$name - ${timeText(extra.time)}", Modifier.weight(1f))
                TextButton({ onRemove(extra) }) { Text("امسح") }
            }
        }
    }
}

@Composable
private fun ExtraDialog(kind: ExtraKind, onClose: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(kind.label) },
        text = { OutlinedTextField(text, { text = it }, label = { Text("أكلت أو شربت إيه؟") }) },
        confirmButton = {
            Button({ onSave(text) }, enabled = text.isNotBlank() || kind == ExtraKind.SUGAR) { Text("سجّل") }
        },
        dismissButton = { TextButton(onClose) { Text("إلغاء") } },
    )
}

@Composable
private fun WeightAndNote(model: AppViewModel, diary: Diary, date: LocalDate) {
    val day = diary.day(date)
    var weight by remember(date) { mutableStateOf(day.weight?.toString().orEmpty()) }
    var note by remember(date) { mutableStateOf(day.note) }
    val number = weight.replace(',', '.').replace('٫', '.').toDoubleOrNull()
    val valid = number != null && number in 30.0..300.0
    Section("الوزن والملاحظات") {
        OutlinedTextField(
            weight,
            {
                weight = it
                val typed = it.replace(',', '.').replace('٫', '.').toDoubleOrNull()?.takeIf { kg -> kg in 30.0..300.0 }
                if (typed != null || it.isBlank()) model.changeDay(date) { d -> d.copy(weight = typed) }
            },
            Modifier.fillMaxWidth(),
            label = { Text("الوزن بالكيلو (مرة في الأسبوع)") },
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
            label = { Text("ملاحظة للدكتورة") },
        )
    }
}
