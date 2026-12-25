package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.R
import io.github.khaledx5.kalteh.domain.Activity
import io.github.khaledx5.kalteh.domain.Analysis
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Eaten
import io.github.khaledx5.kalteh.domain.Hours
import io.github.khaledx5.kalteh.domain.analysis
import io.github.khaledx5.kalteh.domain.burnedCalories
import io.github.khaledx5.kalteh.domain.calorieRange
import io.github.khaledx5.kalteh.domain.caloriesOfOne
import io.github.khaledx5.kalteh.domain.withCalories
import io.github.khaledx5.kalteh.domain.withEstimates
import java.time.LocalDate
import java.time.LocalTime

private const val WEEK = 0
private const val MONTH = 1
private const val CHOSEN = 2
private const val FIRST_CALORIES = 100.0
private const val CALORIE_STEP = 10.0
private val calories = calorieRange.first.toDouble()..calorieRange.last.toDouble()

private fun Diary.period(kind: Int, date: LocalDate): Pair<LocalDate, LocalDate> = if (kind == MONTH) {
    date.withDayOfMonth(1) to date.withDayOfMonth(date.lengthOfMonth())
} else {
    week(date).let { it.first() to it.last() }
}

private fun LocalDate.moved(kind: Int, by: Long) = if (kind == MONTH) plusMonths(by) else plusWeeks(by)

/** Weight and calories over a week, a month or chosen days, optionally only at some hours. */
@Composable
fun AnalysisScreen(diary: Diary, today: LocalDate, onChange: ((Diary) -> Diary) -> Unit, onBody: () -> Unit) {
    val texts = LocalTexts.current
    var kind by rememberSaveable { mutableStateOf(WEEK) }
    var date by rememberSaveable { mutableStateOf(today) }
    var from by rememberSaveable { mutableStateOf(today.minusDays(6)) }
    var to by rememberSaveable { mutableStateOf(today) }
    var someHours by rememberSaveable { mutableStateOf(false) }
    var start by rememberSaveable { mutableStateOf(LocalTime.of(12, 0)) }
    var end by rememberSaveable { mutableStateOf(LocalTime.of(23, 0)) }
    val (first, last) = if (kind == CHOSEN) minOf(from, to) to maxOf(from, to) else diary.period(kind, date)
    val hours = Hours(start, end).takeIf { someHours }
    val result = analysis(diary, first, last, today, hours)
    val before = if (kind == CHOSEN) {
        null
    } else {
        diary.period(kind, date.moved(kind, -1)).let { (a, b) -> analysis(diary, a, b, today, hours).average }
    }
    val food = diary.settings.tracking.food
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        Text(texts.tabAnalysis, style = MaterialTheme.typography.headlineMedium)
        Choices(listOf(texts.week, texts.month, texts.chosenDays), kind) { kind = it }
        if (kind == CHOSEN) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DateButton(texts.mealFrom, from, today, Modifier.weight(1f)) { from = it }
                DateButton(texts.mealTo, to, today, Modifier.weight(1f)) { to = it }
            }
        } else {
            PeriodBar(if (kind == MONTH) texts.monthOf(first) else texts.daysRange(first, last), last < today) {
                date = minOf(date.moved(kind, it), today)
            }
        }
        if (food) {
            Choices(listOf(texts.wholeDay, texts.someHours), if (someHours) 1 else 0) { someHours = it == 1 }
            if (someHours) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeButton(texts.mealFrom, start, Modifier.weight(1f)) { start = it }
                    TimeButton(texts.mealTo, end, Modifier.weight(1f)) { end = it }
                }
            }
        }
        WeightSection(result)
        if (food) {
            val burned = diary.burnedCalories(last).takeIf { hours == null }
            EatenSection(result, before, burned, hours)
            if (hours == null) BurnedSection(diary, burned, result.average, onChange, onBody)
            key(first, last, hours) { FoodCaloriesSection(diary, result, onChange) }
        }
    }
}

@Composable
fun PeriodBar(title: String, canGoOn: Boolean, onMove: (Long) -> Unit) {
    val texts = LocalTexts.current
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        StickerButton(texts.dayBefore, Towards.START) { onMove(-1) }
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        StickerButton(texts.dayAfter, Towards.END, enabled = canGoOn) { onMove(1) }
    }
}

@Composable
private fun WeightSection(result: Analysis) = Section(LocalTexts.current.weightTitle) {
    val texts = LocalTexts.current
    val change = result.weightChange
    if (change == null) {
        result.weights.lastOrNull()?.let { Text(texts.weightOn(it)) }
        Text(texts.needTwoWeights, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return@Section
    }
    val points = (listOfNotNull(result.weightBefore) + result.weights)
    Text(texts.weightMoved(change), style = MaterialTheme.typography.headlineSmall)
    Text(texts.weightFromTo(points.first(), points.last()), color = MaterialTheme.colorScheme.onSurfaceVariant)
    WeightChart(points, texts)
}

@Composable
private fun EatenSection(result: Analysis, before: Int?, burned: Int?, hours: Hours?) =
    Section(LocalTexts.current.eatenTitle) {
        val texts = LocalTexts.current
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        if (result.days.none { it.logged }) {
            Text(texts.nothingLogged)
            return@Section
        }
        var picked by remember(result.from, result.to) { mutableStateOf<LocalDate?>(null) }
        val average = result.average
        if (average == null) {
            Text(texts.noFullDays)
        } else {
            Text(texts.aboutCalories(average), style = MaterialTheme.typography.headlineSmall)
            Text(
                if (hours ==
                    null
                ) {
                    texts.averageOf(result.countedDays, result.days.size)
                } else {
                    texts.averageInHours(hours)
                },
            )
            before?.let { Text(texts.averageBefore(it), color = muted) }
        }
        if (result.unknown.isNotEmpty()) {
            Text(texts.tooLow(result.unknown.size), color = MaterialTheme.colorScheme.tertiary)
        }
        CalorieChart(result.days, burned, picked, texts) { picked = it }
        val day = result.days.find { it.date == picked }
        Text(
            day?.let(texts::calorieDay) ?: texts.tapADay,
            color = if (day ==
                null
            ) {
                muted
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
        if (hours == null && result.days.any { it.logged && !it.counted }) Text(texts.fadedDays, color = muted)
        if (burned != null) Text(texts.dashedLine(burned), color = muted)
    }

@Composable
private fun BurnedSection(
    diary: Diary,
    burned: Int?,
    average: Int?,
    onChange: ((Diary) -> Diary) -> Unit,
    onBody: () -> Unit,
) = Section(LocalTexts.current.burnedTitle) {
    val texts = LocalTexts.current
    if (burned == null) {
        Text(texts.needBodyTest)
        LineButton(onBody, icon = R.drawable.ic_add) { Text(texts.addBodyTest) }
        return@Section
    }
    Text(texts.aboutCalories(burned), style = MaterialTheme.typography.headlineSmall)
    average?.let { Text(texts.balance(it - burned)) }
    Text(texts.activityTitle)
    Choices(Activity.entries.map(texts::activity), diary.settings.activity.ordinal) { i ->
        onChange { it.copy(settings = it.settings.copy(activity = Activity.entries[i])) }
    }
    Text(texts.onlyEstimates, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun FoodCaloriesSection(diary: Diary, result: Analysis, onChange: ((Diary) -> Diary) -> Unit) {
    val texts = LocalTexts.current
    var all by rememberSaveable { mutableStateOf(false) }
    // Kept as it was on opening, so a food does not leave the list while its number is being typed.
    val asked = remember { result.unknown }
    if (result.foods.isEmpty()) return
    Section(texts.foodCalories) {
        if (asked.isNotEmpty()) {
            Text(texts.askCalories)
            asked.forEach { FoodCalories(diary, it, onChange) }
        }
        QuietButton({ all = !all }) { Text(if (all) texts.hideFoods else texts.editFoods) }
        if (!all) return@Section
        Text(texts.portionsHint, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val known = result.foods - asked.toSet()
        known.forEach { key(it.key) { FoodCalories(diary, it, onChange) } }
        if (known.any { it.key in diary.calories }) {
            QuietButton({ onChange { it.withEstimates(known) } }) { Text(texts.backToEstimates) }
        }
    }
}

@Composable
private fun FoodCalories(diary: Diary, food: Eaten, onChange: ((Diary) -> Diary) -> Unit) = NumberStepper(
    LocalTexts.current.oneOf(food),
    diary.caloriesOfOne(food)?.toDouble(),
    FIRST_CALORIES,
    CALORIE_STEP,
    calories,
) { typed ->
    // An emptied field is about to get another number, so the old one stays until then.
    typed?.let { number -> onChange { it.withCalories(food, number.toInt()) } }
}
