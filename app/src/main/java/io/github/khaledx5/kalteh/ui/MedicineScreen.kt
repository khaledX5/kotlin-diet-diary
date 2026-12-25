package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Dose
import io.github.khaledx5.kalteh.domain.DoseUnit
import io.github.khaledx5.kalteh.domain.Medicine
import io.github.khaledx5.kalteh.domain.diaryTime
import io.github.khaledx5.kalteh.domain.doses
import io.github.khaledx5.kalteh.domain.nextDose
import io.github.khaledx5.kalteh.domain.otherDoses
import io.github.khaledx5.kalteh.domain.stepped
import io.github.khaledx5.kalteh.domain.withDose
import io.github.khaledx5.kalteh.domain.withTimesCount
import io.github.khaledx5.kalteh.domain.withoutDose
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

private const val DOSE_STEP = 0.5
private const val MAX_TIMES = 8
private val doseRange = 0.5..100.0

fun newId(): String = UUID.randomUUID().toString()

@Composable
fun MedicinesCard(model: AppViewModel, diary: Diary, date: LocalDate, today: LocalDate, onOpen: (String) -> Unit) {
    val texts = LocalTexts.current
    val now = LocalDateTime.now()
    val whenTaken = { if (date == today) now else diaryTime(date, LocalTime.now()) }
    val others = diary.otherDoses(date)
    val whenNeeded = diary.medicines.filter { it.times.isEmpty() && it.isDueOn(date) }
    Section(texts.medicines) {
        diary.doses(date).forEach { dose ->
            DoseRow(dose, dose.due < now, { onOpen(dose.medicine.id) }) {
                model.changeDay(date) { day ->
                    // Looked up again: a reminder may have answered for this dose in the meantime.
                    if (dose.key in day.doses) {
                        day.withoutDose(dose.key)
                    } else {
                        // An older day was most likely filled in later, so its own time is the better guess.
                        day.withDose(dose.key, dose.medicine, if (date == today) now else dose.due)
                    }
                }
            }
        }
        whenNeeded.forEach { medicine ->
            val taken = others.filterValues { it.medicineId == medicine.id }.keys
            Stepper(
                "${medicine.name}${texts.comma}${texts.whenNeeded}",
                "${taken.size}",
                taken.isNotEmpty(),
                onValueClick = { onOpen(medicine.id) },
            ) {
                model.changeDay(date) { day ->
                    if (it > 0) {
                        day.withDose("${medicine.id}/${newId()}", medicine, whenTaken())
                    } else {
                        day.withoutDose(taken.maxBy { key -> others.getValue(key).time })
                    }
                }
            }
        }
        others.forEach { (key, log) ->
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(texts.takenLine(log), Modifier.weight(1f), MaterialTheme.colorScheme.onSurfaceVariant)
                QuietButton({ model.changeDay(date) { it.withoutDose(key) } }, isDanger = true) { Text(texts.delete) }
            }
        }
        LineButton({ onOpen(newId()) }, icon = R.drawable.ic_add) { Text(texts.addMedicine) }
    }
}

@Composable
private fun DoseRow(dose: Dose, late: Boolean, onOpen: () -> Unit, onToggle: () -> Unit) {
    val texts = LocalTexts.current
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f).clickable(onClickLabel = texts.edit, onClick = onOpen)) {
            Text(dose.medicine.name, style = MaterialTheme.typography.titleMedium)
            val taken = dose.taken
            Text(
                when {
                    taken != null -> texts.takenAt(taken)
                    late -> texts.lateDose(dose)
                    else -> texts.doseLine(dose)
                },
                color = if (taken == null && late) colors.tertiary else colors.onSurfaceVariant,
            )
            if (dose.medicine.note.isNotBlank()) Text(dose.medicine.note, style = MaterialTheme.typography.bodySmall)
        }
        if (dose.taken ==
            null
        ) {
            MainButton(onToggle, icon = R.drawable.ic_check) { Text(texts.takeIt) }
        } else {
            QuietButton(onToggle, icon = R.drawable.ic_undo) { Text(texts.undo) }
        }
    }
}

/** Every medicine, also those that are not due today. */
@Composable
fun MedicineList(medicines: List<Medicine>, onOpen: (String) -> Unit) {
    val texts = LocalTexts.current
    Section(texts.medicines) {
        medicines.forEach { medicine ->
            Column(
                Modifier.fillMaxWidth().clickable(onClickLabel = texts.edit) { onOpen(medicine.id) }
                    .padding(vertical = 8.dp),
            ) {
                Text(medicine.name, style = MaterialTheme.typography.titleMedium)
                Text(texts.schedule(medicine), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        LineButton({ onOpen(newId()) }, icon = R.drawable.ic_add) { Text(texts.addMedicine) }
    }
}

@Composable
fun MedicineScreen(model: AppViewModel, diary: Diary, id: String, date: LocalDate, onDone: () -> Unit) {
    val texts = LocalTexts.current
    val saved = diary.medicines.find { it.id == id }
    var draft by remember {
        mutableStateOf(saved ?: Medicine(id, "", LocalDateTime.now().toString()).withTimesCount(1, ::newId))
    }
    FormScreen(
        if (saved == null) texts.newMedicine else saved.name,
        onDone,
        draft.name.isNotBlank(),
        {
            val ready = draft.copy(
                name = draft.name.trim(),
                note = draft.note.trim(),
                times = draft.times.sortedBy { diaryTime(date, LocalTime.parse(it.time)) },
            )
            val now = LocalDateTime.now()
            model.change { it.withMedicine(ready) }
            if (saved == null) {
                diary.withMedicine(ready).nextDose(id, now)?.let { model.tell(texts.firstDose(it, now.toLocalDate())) }
            }
            onDone()
        },
        texts.stopMedicine.takeIf { saved != null },
        {
            model.change { it.copy(medicines = it.medicines.filterNot { old -> old.id == id }) }
            onDone()
        },
    ) {
        Section(null) {
            OutlinedTextField(
                draft.name,
                { draft = draft.copy(name = it) },
                Modifier.fillMaxWidth(),
                label = { Text(texts.medicineName) },
                singleLine = true,
            )
            Stepper(
                texts.doseAmount,
                texts.dose(draft.dose, draft.unit),
                draft.dose > doseRange.start,
                draft.dose < doseRange.endInclusive,
            ) { draft = draft.copy(dose = stepped(draft.dose, it * DOSE_STEP, doseRange)) }
            Choices(DoseUnit.entries.map(texts::unit), draft.unit.ordinal) {
                draft = draft.copy(unit = DoseUnit.entries[it])
            }
        }
        Section(texts.doseTimes) {
            if (diary.settings.medicineAlarms && draft.times.isNotEmpty()) AlarmAccess()
            CountStepper(texts.timesADay, draft.times.size, 0..MAX_TIMES) {
                draft = draft.withTimesCount(it, ::newId)
            }
            if (draft.times.isEmpty()) Text(texts.whenNeededHint)
            draft.times.forEachIndexed { i, time ->
                TimeStepper(texts.doseNumber(i + 1), LocalTime.parse(time.time)) { moved ->
                    draft = draft.copy(
                        times = draft.times.map { if (it.id == time.id) it.copy(time = moved.toString()) else it },
                    )
                }
            }
        }
        Section(texts.onDays) { DaysPicker(draft.days) { draft = draft.copy(days = it) } }
        OutlinedTextField(
            draft.note,
            { draft = draft.copy(note = it) },
            Modifier.fillMaxWidth(),
            label = { Text(texts.medicineNote) },
        )
    }
}

private fun Diary.withMedicine(medicine: Medicine) = copy(
    medicines = if (medicines.any { it.id == medicine.id }) {
        medicines.map { if (it.id == medicine.id) medicine else it }
    } else {
        medicines + medicine
    },
)
