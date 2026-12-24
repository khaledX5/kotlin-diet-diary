package io.github.khaledx5.kalteh.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.serialization.Serializable

private const val DAYS_AHEAD = 8L

/** Rings at a fixed [time], or [minutes] after the meal [afterMeal] was logged. */
@Serializable
data class Reminder(
    val id: String,
    val text: String,
    val time: String = "09:00",
    val days: Set<DayOfWeek> = emptySet(),
    val afterMeal: String? = null,
    val minutes: Int = 240,
    val on: Boolean = true,
)

val defaultReminders = listOf(Reminder("prepare-lunch", "حضّر الغدا", afterMeal = "breakfast"))

data class Alarm(val at: LocalDateTime, val key: String, val title: String, val text: String, val dose: Dose? = null) {
    /** The same thing on another day is another alarm. */
    val tag get() = "${diaryDate(at)}|$key"
}

private fun Diary.doseAlarms(date: LocalDate) = if (settings.tracking.medicine && settings.medicineAlarms) {
    doses(date).filter { it.taken == null }.map {
        Alarm(it.due, it.key, texts.timeFor(it.medicine), texts.dose(it.medicine.dose, it.medicine.unit), it)
    }
} else {
    emptyList()
}

/** Stays quiet once the meal after it is logged: there is nothing left to prepare. */
private fun Diary.afterMealAlarm(reminder: Reminder, date: LocalDate): Alarm? {
    val logs = day(date).meals
    val log = logs[reminder.afterMeal] ?: return null
    val laterMeals = plan.meals.dropWhile { it.id != reminder.afterMeal }.drop(1)
    if (!settings.tracking.food || laterMeals.any { it.id in logs }) return null
    val at = LocalDateTime.parse(log.time).plusMinutes(reminder.minutes.toLong())
    return Alarm(at, reminder.id, texts.plan(reminder.text), texts.sinceMeal(reminder.minutes, log.mealName))
}

private fun Diary.alarm(reminder: Reminder, date: LocalDate): Alarm? = when {
    reminder.afterMeal != null -> afterMealAlarm(reminder, date)

    reminder.days.isNotEmpty() && date.dayOfWeek !in reminder.days -> null

    else -> diaryTime(date, LocalTime.parse(reminder.time)).let {
        Alarm(it, reminder.id, texts.plan(reminder.text), texts.time(it.toString()))
    }
}

/** Everything that rings on the diary day [date], answered doses left out. */
fun Diary.alarms(date: LocalDate): List<Alarm> =
    doseAlarms(date) + reminders.filter { it.on }.mapNotNull { alarm(it, date) }

fun Diary.alarmsBetween(from: LocalDateTime, to: LocalDateTime): List<Alarm> =
    generateSequence(diaryDate(from).minusDays(1)) { it.plusDays(1) }.takeWhile { it <= diaryDate(to) }
        .flatMap { alarms(it) }.filter { it.at in from..to }.sortedBy { it.at }.toList()

/** Only one moment is booked with the phone at a time; the next one is booked when it comes. */
fun Diary.nextAlarmTime(now: LocalDateTime): LocalDateTime? =
    (-1L..DAYS_AHEAD).flatMap { alarms(diaryDate(now).plusDays(it)) }.map { it.at }.filter { it > now }.minOrNull()
