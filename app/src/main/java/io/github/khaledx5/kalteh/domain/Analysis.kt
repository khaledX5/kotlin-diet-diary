package io.github.khaledx5.kalteh.domain

import java.time.LocalDate
import kotlin.math.roundToInt

/** How much more than at rest the body burns in a day, by the usual multipliers. */
enum class Activity(val factor: Double) { SITTING(1.2), LIGHT(1.375), MEDIUM(1.55), HARD(1.725) }

private const val REST_BASE = 370.0
private const val REST_PER_LEAN_KG = 21.6
private const val PERCENT = 100

data class WeightPoint(val date: LocalDate, val kg: Double)

/** [counted] days are fair to average: nothing the plan asks for is left unlogged. */
data class CalorieDay(val date: LocalDate, val calories: Int, val counted: Boolean, val logged: Boolean)

data class Analysis(
    val from: LocalDate,
    val to: LocalDate,
    val days: List<CalorieDay>,
    /** Everything eaten in these days, each food once. */
    val foods: List<Eaten>,
    val unknown: List<Eaten>,
    val weights: List<WeightPoint>,
    /** The last weight before these days, which the change is counted from. */
    val weightBefore: WeightPoint?,
) {
    val countedDays get() = days.count { it.counted }
    val average: Int? get() = days.filter { it.counted }.map { it.calories }.ifEmpty { null }?.average()?.roundToInt()
    val firstWeight get() = weightBefore ?: weights.firstOrNull()

    /** Null until there are two weights to compare. */
    val weightChange: Double?
        get() {
            val last = weights.lastOrNull() ?: return null
            return firstWeight?.takeIf {
                it.date < last.date
            }?.let { stepped(last.kg, -it.kg, -MAX_CHANGE..MAX_CHANGE) }
        }

    private companion object {
        const val MAX_CHANGE = 300.0
    }
}

private fun Diary.weights(): List<WeightPoint> = days.mapNotNull { (day, log) ->
    log.weight?.let { WeightPoint(LocalDate.parse(day), it) }
}.sortedBy { it.date }

/** With [hours], only what was eaten in them counts, and so does every day that has something in them. */
fun analysis(diary: Diary, from: LocalDate, to: LocalDate, today: LocalDate, hours: Hours? = null): Analysis {
    val start = diary.days.keys.minOrNull()?.let(LocalDate::parse) ?: today
    val dates = generateSequence(maxOf(from, start)) { it.plusDays(1) }.takeWhile { it <= minOf(to, today) }.toList()
    val eaten = dates.associateWith { date -> diary.day(date).eaten().filter { hours.covers(it.time) } }
    val planned = diary.plan.meals.map { it.id }
    val days = eaten.map { (date, foods) ->
        val logged = foods.isNotEmpty()
        val counted = if (hours == null) logged && diary.day(date).meals.keys.containsAll(planned) else logged
        CalorieDay(date, foods.sumOf { (diary.caloriesOfOne(it) ?: 0) * it.portions }.roundToInt(), counted, logged)
    }
    val foods = eaten.values.flatten().distinctBy { it.key }
    val (before, since) = diary.weights().filter { it.date <= to }.partition { it.date < from }
    return Analysis(
        from,
        to,
        days,
        foods,
        foods.filter { diary.caloriesOfOne(it) == null },
        since,
        before.lastOrNull(),
    )
}

/** What a body scale measured, or else worked out from fat and weight (Katch-McArdle). */
private fun Diary.restCalories(date: LocalDate): Double? {
    val body = day(date).body
    val fat = body[BodyValue.FAT_PERCENT]
    val weight = lastWeight(date)
    return body[BodyValue.DAILY_CALORIES]
        ?: if (fat != null && weight != null) REST_BASE + REST_PER_LEAN_KG * weight * (1 - fat / PERCENT) else null
}

/** A rough day of burning, by the body test nearest before the end of these days, or the first one after. */
fun Diary.burnedCalories(to: LocalDate): Int? {
    val tests = days.keys.map(LocalDate::parse).sorted().mapNotNull { date -> restCalories(date)?.let { date to it } }
    val rest = (tests.lastOrNull { it.first <= to } ?: tests.firstOrNull())?.second ?: return null
    return (rest * settings.activity.factor).roundToInt()
}
