package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.BuildConfig
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Language
import io.github.khaledx5.kalteh.domain.Meal
import io.github.khaledx5.kalteh.domain.Rules
import io.github.khaledx5.kalteh.domain.Settings
import io.github.khaledx5.kalteh.domain.ThemeMode
import io.github.khaledx5.kalteh.domain.Tracking
import io.github.khaledx5.kalteh.domain.WeighEvery
import java.time.LocalTime

private const val WATER_STEP = 0.25
private val waterRange = 0.5..6.0
private val gapRange = 0..12
private val readyRange = 0..14
private val marketRange = 0..5
private val sugarRange = 0..10

@Composable
fun SettingsScreen(
    diary: Diary,
    onChange: ((Diary) -> Diary) -> Unit,
    onReminder: (String) -> Unit,
    account: @Composable () -> Unit,
) {
    val texts = LocalTexts.current
    val settings = diary.settings
    var editing by remember { mutableStateOf<Meal?>(null) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(texts.tabSettings, style = MaterialTheme.typography.headlineMedium)
        account()
        if (BuildConfig.MEDICINES) {
            Section(texts.trackingTitle) {
                Choices(Tracking.entries.map(texts::tracking), settings.tracking.ordinal) { i ->
                    onChange { it.copy(settings = it.settings.copy(tracking = Tracking.entries[i])) }
                }
            }
        }
        RemindersSection(diary, onChange, onReminder)
        AppSections(settings) { edit -> onChange { it.copy(settings = edit(it.settings)) } }
        Section(texts.weighEveryTitle) {
            Choices(WeighEvery.entries.map(texts::weighEvery), settings.weighEvery.ordinal) { i ->
                onChange { it.copy(settings = it.settings.copy(weighEvery = WeighEvery.entries[i])) }
            }
        }
        if (settings.tracking.food) {
            if (diary.plan.meals.isNotEmpty()) {
                Section(texts.mealTimes) {
                    diary.plan.meals.forEach { meal -> MealTimeRow(meal) { editing = meal } }
                }
            }
            RulesSection(diary.plan.rules) { rules -> onChange { it.copy(plan = it.plan.copy(rules = rules)) } }
        }
        Section(texts.checkupDay) {
            Text(texts.checkupHint)
            Choices(weekDays.map(texts::weekDay), weekDays.indexOf(diary.checkupDay)) { i ->
                onChange { it.copy(checkupDay = weekDays[i]) }
            }
        }
        AboutSection()
    }
    editing?.let { meal ->
        MealTimeDialog(meal, { editing = null }) { start, end ->
            onChange { it.copy(plan = it.plan.withMealTime(meal.id, start, end)) }
            editing = null
        }
    }
}

/** The settings that both sides of the app have. */
@Composable
fun AppSections(settings: Settings, onChange: ((Settings) -> Settings) -> Unit) {
    val texts = LocalTexts.current
    Section(texts.look) {
        Choices(ThemeMode.entries.map(texts::theme), settings.theme.ordinal) { i ->
            onChange { it.copy(theme = ThemeMode.entries[i]) }
        }
    }
    Section(texts.languageTitle) {
        // Each language is written in itself, so it can be found from the other one.
        Choices(listOf("عربي", "English"), settings.language.ordinal) { i ->
            onChange { it.copy(language = Language.entries[i]) }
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
fun RulesSection(rules: Rules, onRules: (Rules) -> Unit) {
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
private fun MealTimeDialog(meal: Meal, onClose: () -> Unit, onSave: (LocalTime, LocalTime) -> Unit) {
    val texts = LocalTexts.current
    var start by remember { mutableStateOf(LocalTime.parse(meal.start)) }
    var end by remember { mutableStateOf(LocalTime.parse(meal.end)) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(texts.plan(meal.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeStepper(texts.mealFrom, start) { start = it }
                TimeStepper(texts.mealTo, end) { end = it }
            }
        },
        confirmButton = { MainButton({ onSave(start, end) }) { Text(texts.save) } },
        dismissButton = { QuietButton(onClose) { Text(texts.cancel) } },
    )
}
