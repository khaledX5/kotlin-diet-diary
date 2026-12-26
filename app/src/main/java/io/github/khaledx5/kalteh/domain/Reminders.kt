package io.github.khaledx5.kalteh.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.serialization.Serializable

private const val DAYS_AHEAD = 8L

/** Rings at a fixed [time], or [minutes] after the meal [afterMeal] was logged, or after any of them for [EVERY_MEAL]. */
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

/** Stands for every meal in [Reminder.afterMeal], to ring between each two of them. */
const val EVERY_MEAL = "*"

/** Rings when the next meal is due, by the gap that the plan asks for. */
fun Diary.betweenMealsReminder(id: String) =
    Reminder(id, "معاد الوجبة الجاية", afterMeal = EVERY_MEAL, minutes = maxOf(plan.rules.minHoursBetweenMeals, 1) * 60)

data class Alarm(val at: LocalDateTime, val key: String, val title: String, val text: String) {
    /** The same thing on another day is another alarm. */
    val tag get() = "${diaryDate(at)}|$key"
}

/** Stays quiet once the meal after it is logged: there is nothing left to prepare. */
private fun Diary.afterMealAlarm(reminder: Reminder, mealId: String, date: LocalDate): Alarm? {
    val logs = day(date).meals
    val log = logs[mealId] ?: return null
    val laterMeals = plan.meals.dropWhile { it.id != mealId }.drop(1)
    if (laterMeals.any { it.id in logs }) return null
    val at = LocalDateTime.parse(log.time).plusMinutes(reminder.minutes.toLong())
    val text = texts.sinceMeal(reminder.minutes, log.mealName)
    if (reminder.afterMeal != EVERY_MEAL) return Alarm(at, reminder.id, texts.plan(reminder.text), text)
    // After the last meal there is no other to wait for.
    val next = laterMeals.firstOrNull() ?: return null
    return Alarm(at, "${reminder.id}/$mealId", texts.plan(reminder.text), text + texts.comma + texts.next(next))
}

private fun Diary.alarm(reminder: Reminder, date: LocalDate): Alarm? = when {
    reminder.afterMeal == EVERY_MEAL -> plan.meals.firstNotNullOfOrNull { afterMealAlarm(reminder, it.id, date) }

    reminder.afterMeal != null -> afterMealAlarm(reminder, reminder.afterMeal, date)

    reminder.days.isNotEmpty() && date.dayOfWeek !in reminder.days -> null

    else -> diaryTime(date, LocalTime.parse(reminder.time)).let {
        Alarm(it, reminder.id, texts.plan(reminder.text), texts.time(it.toString()))
    }
}

/** Everything that rings on the diary day [date]. */
fun Diary.alarms(date: LocalDate): List<Alarm> = reminders.filter { it.on }.mapNotNull { alarm(it, date) }

fun Diary.alarmsBetween(from: LocalDateTime, to: LocalDateTime): List<Alarm> =
    generateSequence(diaryDate(from).minusDays(1)) { it.plusDays(1) }.takeWhile { it <= diaryDate(to) }
        .flatMap { alarms(it) }.filter { it.at in from..to }.sortedBy { it.at }.toList()

/** Only one moment is booked with the phone at a time; the next one is booked when it comes. */
fun Diary.nextAlarmTime(now: LocalDateTime): LocalDateTime? =
    (-1L..DAYS_AHEAD).flatMap { alarms(diaryDate(now).plusDays(it)) }.map { it.at }.filter { it > now }.minOrNull()
