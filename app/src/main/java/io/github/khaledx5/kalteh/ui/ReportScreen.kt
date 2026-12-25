package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.EntryState
import io.github.khaledx5.kalteh.domain.Hours
import io.github.khaledx5.kalteh.domain.Report
import io.github.khaledx5.kalteh.domain.ReportDay
import io.github.khaledx5.kalteh.domain.ReportEntry
import io.github.khaledx5.kalteh.domain.readSharedDays
import io.github.khaledx5.kalteh.domain.report
import io.github.khaledx5.kalteh.domain.sharedDays
import io.github.khaledx5.kalteh.domain.sharedDaysText
import io.github.khaledx5.kalteh.domain.text
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val CHOSEN_DAYS = 3
private const val DAYS_FILE = "diet-days.json"
private const val COPIED_SHOWS_MS = 2000L
private val defaultHours = Hours(LocalTime.of(12, 0), LocalTime.of(23, 0))

@Composable
fun ReportScreen(diary: Diary, date: LocalDate, today: LocalDate, onDate: (LocalDate) -> Unit, model: AppViewModel) {
    val texts = LocalTexts.current
    var kind by rememberSaveable { mutableStateOf(0) }
    var from by rememberSaveable { mutableStateOf(today.minusDays(6)) }
    var to by rememberSaveable { mutableStateOf(today) }
    var someHours by rememberSaveable { mutableStateOf(false) }
    var start by rememberSaveable { mutableStateOf(defaultHours.from) }
    var end by rememberSaveable { mutableStateOf(defaultHours.to) }
    val (first, last) = when (kind) {
        0 -> date to date
        1 -> diary.week(date).let { it.first() to it.last() }
        2 -> diary.week(date.minusDays(7)).let { it.first() to it.last() }
        else -> minOf(from, to) to maxOf(from, to)
    }
    val report = report(diary, first, last, today, Hours(start, end).takeIf { someHours })
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            Arrangement.spacedBy(12.dp),
        ) {
            Choices(listOf(texts.thisDay, texts.week, texts.weekBefore, texts.chosenDays), kind) { kind = it }
            if (kind == CHOSEN_DAYS) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DateButton(texts.mealFrom, from, today, Modifier.weight(1f)) { from = it }
                    DateButton(texts.mealTo, to, today, Modifier.weight(1f)) { to = it }
                }
            } else {
                DateBar(date, today, onDate)
            }
            Choices(listOf(texts.wholeDay, texts.someHours), if (someHours) 1 else 0) { someHours = it == 1 }
            if (someHours) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeButton(texts.mealFrom, start, Modifier.weight(1f)) { start = it }
                    TimeButton(texts.mealTo, end, Modifier.weight(1f)) { end = it }
                }
            }
            if (report.summary.isNotEmpty()) Section(report.title) { report.summary.forEach { Text(it) } }
            if (first != last && !someHours) SendDaysSection(model, diary, first, last, today)
            report.days.forEach { DayCard(it) }
        }
        ShareBar(report, model::tell)
    }
}

/** The same days as data, for a doctor who uses the app too. */
@Composable
private fun SendDaysSection(model: AppViewModel, diary: Diary, first: LocalDate, last: LocalDate, today: LocalDate) {
    val texts = LocalTexts.current
    val context = LocalContext.current
    Section(null) {
        FilledTonalButton({
            val shared = diary.sharedDays(first, last, today, LocalDateTime.now())
            val text = shared?.let(::sharedDaysText).orEmpty()
            if (shared == null) {
                model.tell(texts.nothingLogged)
            } else if (readSharedDays(text, texts, today).isFailure) {
                // The doctor's phone runs the same check and would refuse it.
                model.tell(texts.doctor.tooManyDays)
            } else {
                model.writeFile(DAYS_FILE, { text }) {
                    shareFiles(context, listOf(it), JSON_MIME, texts.doctor.sendDays)
                }
            }
        }) { Text(texts.doctor.sendDays) }
        Text(texts.doctor.sendDaysHint, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun DayCard(day: ReportDay) = Section(day.title) {
    day.entries.forEach { EntryText(it) }
    day.totals.forEach { Text(it, color = MaterialTheme.colorScheme.secondary) }
    day.note?.let { Text(it) }
}

@Composable
private fun EntryText(entry: ReportEntry) = Column {
    val colors = MaterialTheme.colorScheme
    val done = if (entry.state == EntryState.COMPLETE) " ✅" else ""
    Text(
        entry.title + done,
        color = if (entry.offPlan) colors.error else Color.Unspecified,
        style = MaterialTheme.typography.titleSmall,
    )
    entry.details.forEach { Text(it.text, color = if (it.offPlan) colors.error else colors.onSurfaceVariant) }
}

@Composable
private fun ShareBar(report: Report, tell: (String) -> Unit) {
    val texts = LocalTexts.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        delay(COPIED_SHOWS_MS)
        copied = false
    }
    fun send(format: ReportFormat) {
        working = true
        scope.launch {
            try {
                val files = withContext(Dispatchers.IO) { writeReport(context, report, texts, format) }
                shareFiles(context, files, format.mime, texts.shareReport)
            } catch (_: IOException) {
                tell(texts.reportFailed)
            } finally {
                working = false
            }
        }
    }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(texts.shareReport, style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            Button({ send(ReportFormat.PICTURE) }, Modifier.weight(1f), !working) { Text(texts.asPicture) }
            FilledTonalButton({ send(ReportFormat.PDF) }, Modifier.weight(1f), !working) { Text(texts.asPdf) }
            OutlinedButton({
                copyText(context, texts.tabReport, report.text())
                copied = true
            }, Modifier.weight(1.4f)) { Text(if (copied) texts.copied else texts.copyText, maxLines = 1) }
        }
    }
}

@Composable
fun TimeButton(label: String, time: LocalTime, modifier: Modifier, onPick: (LocalTime) -> Unit) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton({ open = true }, modifier) { Text("$label ${LocalTexts.current.clock(time)}") }
    if (open) {
        TimeDialog(label, time, { open = false }) {
            onPick(it)
            open = false
        }
    }
}

private const val LAST_YEAR = 2100

private val LocalDate.utcMillis get() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateButton(
    label: String,
    date: LocalDate,
    last: LocalDate?,
    modifier: Modifier,
    written: String = LocalTexts.current.day(date),
    onPick: (LocalDate) -> Unit,
) {
    val texts = LocalTexts.current
    var open by remember { mutableStateOf(false) }
    OutlinedButton({ open = true }, modifier) { Text("$label $written") }
    if (!open) return
    val state = remember {
        val untilLast = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = last == null || utcTimeMillis <= last.utcMillis

            override fun isSelectableYear(year: Int) = year <= (last?.year ?: LAST_YEAR)
        }
        DatePickerState(texts.locale, date.utcMillis, selectableDates = untilLast)
    }
    DatePickerDialog(
        onDismissRequest = { open = false },
        confirmButton = {
            Button({
                state.selectedDateMillis?.let {
                    onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                }
                open = false
            }) { Text(texts.ok) }
        },
        dismissButton = { TextButton({ open = false }) { Text(texts.cancel) } },
    ) { InAppLanguage { DatePicker(state, showModeToggle = false) } }
}
