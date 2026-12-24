package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Language
import io.github.khaledx5.kalteh.domain.Meal
import io.github.khaledx5.kalteh.domain.Rules
import io.github.khaledx5.kalteh.domain.ThemeMode
import java.time.DayOfWeek
import java.time.LocalTime

private const val WATER_STEP = 0.25
private val waterRange = 0.5..6.0
private val gapRange = 0..12
private val readyRange = 0..14
private val marketRange = 0..5
private val sugarRange = 0..10

/** The week as it is read in Egypt, starting on Saturday. */
private val weekDays = List(DayOfWeek.entries.size) { DayOfWeek.SATURDAY.plus(it.toLong()) }

@Composable
fun SettingsScreen(diary: Diary, onChange: ((Diary) -> Diary) -> Unit) {
    val texts = LocalTexts.current
    val settings = diary.settings
    var editing by remember { mutableStateOf<Meal?>(null) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(texts.tabSettings, style = MaterialTheme.typography.headlineMedium)
        Section(texts.look) {
            Choices(ThemeMode.entries.map(texts::theme), settings.theme.ordinal) { i ->
                onChange { it.copy(settings = it.settings.copy(theme = ThemeMode.entries[i])) }
            }
        }
        Section(texts.languageTitle) {
            // Each language is written in itself, so it can be found from the other one.
            Choices(listOf("عربي", "English"), settings.language.ordinal) { i ->
                onChange { it.copy(settings = it.settings.copy(language = Language.entries[i])) }
            }
        }
        Section(texts.mealTimes) {
            diary.plan.meals.forEach { meal -> MealTimeRow(meal) { editing = meal } }
        }
        RulesSection(diary.plan.rules) { rules -> onChange { it.copy(plan = it.plan.copy(rules = rules)) } }
        Section(texts.checkupDay) {
            Text(texts.checkupHint)
            Choices(weekDays.map(texts::weekDay), weekDays.indexOf(diary.checkupDay)) { i ->
                onChange { it.copy(checkupDay = weekDays[i]) }
            }
        }
    }
    editing?.let { meal ->
        MealTimeDialog(meal, { editing = null }) { start, end ->
            onChange { it.copy(plan = it.plan.withMealTime(meal.id, start, end)) }
            editing = null
        }
    }
}

@Composable
private fun MealTimeRow(meal: Meal, onEdit: () -> Unit) {
    val texts = LocalTexts.current
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = texts.edit, onClick = onEdit).padding(vertical = 10.dp),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically,
    ) {
        Text(texts.plan(meal.name))
        Text(texts.mealTime(meal), color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun RulesSection(rules: Rules, onRules: (Rules) -> Unit) {
    val texts = LocalTexts.current
    Section(texts.rules) {
        val gap = rules.minHoursBetweenMeals
        Stepper(texts.gapRule, texts.hours(gap), gap > gapRange.first, gap < gapRange.last) {
            onRules(rules.copy(minHoursBetweenMeals = gap + it))
        }
        val water = rules.waterLiters
        Stepper(texts.waterRule, texts.litersText(water), water > waterRange.start, water < waterRange.endInclusive) {
            onRules(rules.copy(waterLiters = (water + it * WATER_STEP).coerceIn(waterRange)))
        }
        CountStepper(texts.readyRule, rules.readyMealsPerWeek, readyRange) {
            onRules(rules.copy(readyMealsPerWeek = it))
        }
        CountStepper(texts.marketRule, rules.supermarketPerDay, marketRange) {
            onRules(rules.copy(supermarketPerDay = it))
        }
        CountStepper(texts.sugarRule, rules.sugarSpoonsPerDay, sugarRange) {
            onRules(rules.copy(sugarSpoonsPerDay = it))
        }
    }
}

@Composable
private fun CountStepper(name: String, value: Int, range: IntRange, onValue: (Int) -> Unit) =
    Stepper(name, value.toString(), value > range.first, value < range.last) { onValue(value + it) }

@Composable
private fun Stepper(name: String, value: String, canLower: Boolean, canRaise: Boolean, onStep: (Int) -> Unit) {
    val texts = LocalTexts.current
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f))
        StepButton("−", texts.less(name), canLower) { onStep(-1) }
        Text(
            value,
            Modifier.widthIn(min = 72.dp).semantics { contentDescription = "$name: $value" },
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
        )
        StepButton("+", texts.more(name), canRaise) { onStep(1) }
    }
}

@Composable
private fun StepButton(sign: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalIconButton(onClick, enabled = enabled) {
        Text(
            sign,
            Modifier.clearAndSetSemantics { contentDescription = label },
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MealTimeDialog(meal: Meal, onClose: () -> Unit, onSave: (LocalTime, LocalTime) -> Unit) {
    val texts = LocalTexts.current
    val from = LocalTime.parse(meal.start)
    val to = LocalTime.parse(meal.end)
    val start = rememberTimePickerState(from.hour, from.minute, is24Hour = false)
    val end = rememberTimePickerState(to.hour, to.minute, is24Hour = false)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(texts.plan(meal.name)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(texts.mealFrom, style = MaterialTheme.typography.titleSmall)
                InAppLanguage { TimeInput(start) }
                Text(texts.mealTo, style = MaterialTheme.typography.titleSmall)
                InAppLanguage { TimeInput(end) }
            }
        },
        confirmButton = {
            Button({ onSave(LocalTime.of(start.hour, start.minute), LocalTime.of(end.hour, end.minute)) }) {
                Text(texts.save)
            }
        },
        dismissButton = { TextButton(onClose) { Text(texts.cancel) } },
    )
}
