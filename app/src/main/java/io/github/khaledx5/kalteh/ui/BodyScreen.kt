package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.R
import io.github.khaledx5.kalteh.domain.BodyTest
import io.github.khaledx5.kalteh.domain.BodyValue
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Sleep
import io.github.khaledx5.kalteh.domain.bodyPrompt
import io.github.khaledx5.kalteh.domain.lastBelly
import io.github.khaledx5.kalteh.domain.lastSleep
import io.github.khaledx5.kalteh.domain.lastWeight
import io.github.khaledx5.kalteh.domain.parseBodyTest
import io.github.khaledx5.kalteh.domain.weightIsDue
import io.github.khaledx5.kalteh.domain.weightRange
import io.github.khaledx5.kalteh.domain.withBodyTest
import java.time.LocalDate
import java.time.LocalTime

private const val FIRST_WEIGHT = 80.0
private const val WEIGHT_STEP = 0.1
private const val MAX_SLEEPS = 5

@Composable
fun SleepCard(diary: Diary, date: LocalDate, onSleep: (List<Sleep>) -> Unit) {
    val texts = LocalTexts.current
    val sleeps = diary.day(date).sleep
    Section(
        if (sleeps.isEmpty()) texts.sleep else texts.slept(sleeps.sumOf { it.minutes }),
        sticker = { StickerArt(R.drawable.sticker_moon, STICKER_SIZE) },
    ) {
        CountStepper(texts.sleepCount, sleeps.size, 0..MAX_SLEEPS) { count ->
            onSleep(if (count < sleeps.size) sleeps.take(count) else sleeps + newSleep(diary, date, sleeps))
        }
        sleeps.forEachIndexed { i, sleep ->
            val change = { new: Sleep -> onSleep(sleeps.mapIndexed { k, old -> if (k == i) new else old }) }
            TimeStepper(texts.sleptAt, LocalTime.parse(sleep.from)) { change(sleep.copy(from = it.toString())) }
            TimeStepper(texts.wokeAt, LocalTime.parse(sleep.to)) { change(sleep.copy(to = it.toString())) }
        }
    }
}

/** The first one is the night, the ones after it are naps. */
private fun newSleep(diary: Diary, date: LocalDate, sleeps: List<Sleep>) =
    if (sleeps.isEmpty()) diary.lastSleep(date) else Sleep("16:00", "17:00")

@Composable
fun WeightAndNote(model: AppViewModel, diary: Diary, date: LocalDate, onBody: () -> Unit) {
    val texts = LocalTexts.current
    val day = diary.day(date)
    var note by remember(date) { mutableStateOf(day.note) }
    val last = diary.lastWeight(date.minusDays(1))
    Section(texts.weightAndNotes, sticker = { StickerArt(R.drawable.sticker_scale, STICKER_SIZE) }) {
        if (diary.weightIsDue(date)) Text(texts.weightDue, color = MaterialTheme.colorScheme.tertiary)
        key(date) {
            DayWeight(day.weight, last) { model.changeDay(date) { d -> d.copy(weight = it) } }
        }
        last?.let { Text(texts.weightBefore(it, day.weight), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        key(date, day.belly) {
            BellyPart(
                day.belly,
                diary.lastBelly(date),
                model.bellyDrafts[date],
                { if (it == null) model.bellyDrafts -= date else model.bellyDrafts[date] = it },
            ) { belly -> model.changeDay(date) { it.copy(belly = belly) } }
        }
        if (day.body.isNotEmpty()) Text(texts.bodyLine(day.body))
        val isNew = day.body.isEmpty()
        LineButton(onBody, icon = if (isNew) R.drawable.ic_add else R.drawable.ic_edit) {
            Text(if (isNew) texts.addBodyTest else texts.editBodyTest)
        }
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

/** The weight counts for the day only once it is saved. After that it is shown, to be changed or removed. */
@Composable
private fun DayWeight(saved: Double?, last: Double?, onWeight: (Double?) -> Unit) {
    val texts = LocalTexts.current
    var changing by rememberSaveable { mutableStateOf(false) }
    if (saved != null && !changing) {
        Text(texts.weight(saved), style = MaterialTheme.typography.headlineSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LineButton({ changing = true }, icon = R.drawable.ic_edit) { Text(texts.changeWeight) }
            QuietButton({ onWeight(null) }, isDanger = true) { Text(texts.removeWeight) }
        }
        return
    }
    var typed by rememberSaveable { mutableStateOf(saved) }
    var valid by rememberSaveable { mutableStateOf(true) }
    WeightStepper(typed, last, { valid = it }) { typed = it }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MainButton(
            {
                onWeight(typed)
                changing = false
            },
            enabled = valid && typed != null,
        ) { Text(texts.saveWeight) }
        if (changing) QuietButton({ changing = false }) { Text(texts.cancel) }
    }
}

@Composable
private fun WeightStepper(
    weight: Double?,
    last: Double?,
    onValid: (Boolean) -> Unit = {},
    onWeight: (Double?) -> Unit,
) = NumberStepper(
    LocalTexts.current.weightLabel,
    weight,
    last ?: FIRST_WEIGHT,
    WEIGHT_STEP,
    weightRange,
    onValid,
    onValue = onWeight,
)

/** The numbers of one body test, typed or read from its photo, seen by the user before they are saved. */
@Composable
fun BodyScreen(model: AppViewModel, diary: Diary, openedOn: LocalDate, today: LocalDate, onDone: () -> Unit) {
    val texts = LocalTexts.current
    var date by remember { mutableStateOf(openedOn) }
    var weight by remember { mutableStateOf(diary.day(openedOn).weight) }
    var values by remember { mutableStateOf(diary.day(openedOn).body) }
    val hadTest = diary.day(openedOn).body.isNotEmpty()
    FormScreen(
        texts.bodyTest,
        onDone,
        weight != null || values.isNotEmpty(),
        {
            model.change { it.withBodyTest(openedOn, BodyTest(date, weight, values)) }
            onDone()
        },
        texts.deleteBodyTest.takeIf { hadTest },
        {
            model.changeDay(openedOn) { it.copy(body = emptyMap()) }
            onDone()
        },
    ) {
        Section(texts.fromPhoto) {
            PhotoReading(model, PhotoKind.BODY, bodyPrompt, texts.stepBodyPhoto, texts.pasteNumbers) { answer ->
                val test = parseBodyTest(answer)
                if (test == null) {
                    model.tell(texts.noNumbersInAnswer)
                } else {
                    val testDate = test.date?.takeIf { it <= today } ?: date
                    // A weight of another day does not belong to this test.
                    weight = test.weight ?: weight.takeIf { testDate == date }
                    values = values + test.values
                    date = testDate
                    model.tell(texts.checkNumbers)
                }
            }
        }
        Section(texts.numbers) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Stepper(texts.testDate, texts.day(date), canRaise = date < today) { date = date.plusDays(it.toLong()) }
            }
            WeightStepper(weight, diary.lastWeight(date)) { weight = it }
            BodyValue.entries.forEach { value ->
                NumberStepper(texts.body(value), values[value], value.start, value.step, value.range) {
                    values = if (it == null) values - value else values + (value to it)
                }
            }
            if (values.isNotEmpty()) QuietButton({ values = emptyMap() }) { Text(texts.clearNumbers) }
        }
    }
}
