package io.github.khaledx5.kalteh.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.github.khaledx5.kalteh.domain.Analysis
import io.github.khaledx5.kalteh.domain.Client
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.PlanResult
import io.github.khaledx5.kalteh.domain.analysis
import io.github.khaledx5.kalteh.domain.burnedCalories
import io.github.khaledx5.kalteh.domain.diary
import io.github.khaledx5.kalteh.domain.planResults
import io.github.khaledx5.kalteh.domain.report
import java.time.LocalDate

/** What the imported days say: the weight, each plan's result, and any week in full. */
@Composable
fun FollowUp(model: AppViewModel, client: Client, today: LocalDate) {
    val texts = LocalTexts.current
    ImportDays(model, client)
    val first = client.days.keys.minOrNull()?.let(LocalDate::parse) ?: return
    val last = client.days.keys.maxOrNull()?.let(LocalDate::parse) ?: return
    val diary = remember(client, texts) { client.diary(texts.language) }
    ClientWeight(remember(diary, today) { analysis(diary, first, last, today) })
    val results = remember(client, today) { client.planResults(today) }
    if (results.isNotEmpty()) {
        Section(texts.doctor.planResults) {
            Text(texts.doctor.planResultsHint, color = MaterialTheme.colorScheme.onSurfaceVariant)
            results.asReversed().forEach { ResultLines(it) }
        }
    }
    ClientWeek(model, client, diary, first, last, today)
}

@Composable
private fun ClientWeight(all: Analysis) {
    val texts = LocalTexts.current
    val words = texts.doctor
    Section(words.weight) {
        if (all.weightChange == null) {
            all.weights.lastOrNull()?.let { Text(texts.weightOn(it)) }
            Text(words.oneWeightOnly, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Section
        }
        Text(words.weightMoved(all.weightChange), style = MaterialTheme.typography.headlineSmall)
        Text(texts.weightFromTo(all.weights.first(), all.weights.last()))
        WeightChart(all.weights, texts)
    }
}

@Composable
private fun ResultLines(result: PlanResult) {
    val words = LocalTexts.current.doctor
    Text(words.resultDays(result), style = MaterialTheme.typography.titleSmall)
    Text(words.weightMoved(result.analysis.weightChange), color = MaterialTheme.colorScheme.secondary)
    Text(words.kept(result))
    result.analysis.average?.takeIf { result.analysis.unknown.isEmpty() }?.let { Text(words.average(it)) }
}

@Composable
private fun ClientWeek(
    model: AppViewModel,
    client: Client,
    diary: Diary,
    first: LocalDate,
    last: LocalDate,
    today: LocalDate,
) {
    val texts = LocalTexts.current
    var dateText by rememberSaveable(last) { mutableStateOf(last.toString()) }
    val date = LocalDate.parse(dateText)
    val week = diary.week(date)
    val result = analysis(diary, week.first(), week.last(), today)
    val report = report(diary, week.first(), week.last(), today)
    PeriodBar(texts.daysRange(week.first(), week.last()), week.last() < last) { by ->
        val moved = date.plusWeeks(by)
        if (diary.week(moved).last() >= first) dateText = minOf(moved, last).toString()
    }
    if (report.summary.isNotEmpty()) Section(report.title) { report.summary.forEach { Text(it) } }
    if (result.days.any { it.logged }) {
        CaloriesSection(result, diary.burnedCalories(week.last()))
        key(client.id, week) {
            FoodCaloriesSection(diary, result) { edit ->
                model.changeClient(client.id) { it.copy(calories = edit(it.diary(texts.language)).calories) }
            }
        }
    }
    report.days.forEach { DayCard(it) }
}

@Composable
private fun CaloriesSection(result: Analysis, burned: Int?) {
    val texts = LocalTexts.current
    val words = texts.doctor
    var picked by remember(result.from) { mutableStateOf<LocalDate?>(null) }
    Section(words.eaten) {
        if (result.unknown.isEmpty()) {
            val average = result.average
            Text(average?.let(words::average) ?: words.noAverage, style = MaterialTheme.typography.titleSmall)
        } else {
            Text(words.unknownFoods(result.unknown.size), color = MaterialTheme.colorScheme.tertiary)
        }
        CalorieChart(result.days, burned, picked, texts) { picked = it }
        Text(result.days.find { it.date == picked }?.let(texts::calorieDay) ?: texts.tapADay)
    }
}
