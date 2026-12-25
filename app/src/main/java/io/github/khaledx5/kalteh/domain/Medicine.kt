package io.github.khaledx5.kalteh.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.serialization.Serializable

enum class DoseUnit { TABLET, CAPSULE, SPOON, ML, DROP, INJECTION, PUFF, SACHET }

/** The id keeps a taken dose linked to its line when the time is moved. */
@Serializable
data class DoseTime(val id: String, val time: String)

@Serializable
data class Medicine(
    val id: String,
    val name: String,
    /** The moment it was added, so an earlier dose never looks missed and is not taken twice. */
    val since: String,
    val dose: Double = 1.0,
    val unit: DoseUnit = DoseUnit.TABLET,
    /** Empty means it is taken only when needed. */
    val times: List<DoseTime> = emptyList(),
    /** Empty means every day. */
    val days: Set<DayOfWeek> = emptySet(),
    val note: String = "",
) {
    fun isDueOn(date: LocalDate) =
        date >= diaryDate(LocalDateTime.parse(since)) && (days.isEmpty() || date.dayOfWeek in days)
}

/** Name and dose are copied in, so an old day keeps its meaning after the medicine changes. */
@Serializable
data class DoseLog(val medicineId: String, val name: String, val dose: Double, val unit: DoseUnit, val time: String)

data class Dose(val key: String, val medicine: Medicine, val due: LocalDateTime, val taken: DoseLog?)

private fun doseKey(medicine: Medicine, time: DoseTime) = "${medicine.id}/${time.id}"

/** What has to be taken on [date], in the order of the day. */
fun Diary.doses(date: LocalDate): List<Dose> {
    val taken = day(date).doses
    return medicines.filter { it.isDueOn(date) }.flatMap { medicine ->
        medicine.times.map { time ->
            val key = doseKey(medicine, time)
            Dose(key, medicine, diaryTime(date, LocalTime.parse(time.time)), taken[key])
        }
    }.filter { it.taken != null || it.due >= LocalDateTime.parse(it.medicine.since) }.sortedBy { it.due }
}

private const val DAYS_TO_NEXT_DOSE = 7L

fun Diary.nextDose(medicineId: String, now: LocalDateTime): LocalDateTime? = (0L..DAYS_TO_NEXT_DOSE)
    .flatMap { doses(diaryDate(now).plusDays(it)) }
    .firstOrNull { it.medicine.id == medicineId && it.taken == null && it.due > now }?.due

/** Taken doses that no line of the day stands for: when needed, or of a medicine changed since. */
fun Diary.otherDoses(date: LocalDate): Map<String, DoseLog> {
    val planned = doses(date).map { it.key }.toSet()
    return day(date).doses.filterKeys { it !in planned }
}

fun DayLog.withDose(key: String, medicine: Medicine, time: LocalDateTime) =
    copy(doses = doses + (key to DoseLog(medicine.id, medicine.name, medicine.dose, medicine.unit, time.toString())))

fun DayLog.withoutDose(key: String) = copy(doses = doses - key)

/**
 * For the build that has no medicines: only food is followed, so nothing of them shows or rings. Those that came with a
 * backup of the full app stay in the diary, to go back with it.
 */
fun Diary.withoutMedicines(): Diary =
    if (settings.tracking.medicine) copy(settings = settings.copy(tracking = Tracking.FOOD)) else this

private const val HOURS_BETWEEN_NEW_TIMES = 8L
private val firstDose = LocalTime.of(9, 0)

/** One more time a day, after the last one, or the last one less. */
fun Medicine.withTimesCount(count: Int, newId: () -> String): Medicine {
    if (count <= times.size) return copy(times = times.take(count))
    val next = times.lastOrNull()?.let { LocalTime.parse(it.time).plusHours(HOURS_BETWEEN_NEW_TIMES) } ?: firstDose
    return copy(times = times + DoseTime(newId(), next.toString())).withTimesCount(count, newId)
}
