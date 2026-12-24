package io.github.khaledx5.kalteh.domain

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters
import kotlinx.serialization.Serializable

/** Names and amounts are copied in, so an old day keeps its meaning after the plan changes. */
@Serializable
data class EatenFood(val slotId: String, val foodId: String, val name: String, val amount: String, val count: Int = 1)

@Serializable
data class MealLog(
    val mealName: String,
    val variantId: String,
    val time: String,
    val foods: List<EatenFood> = emptyList(),
    val other: String = "",
    val ready: Boolean = false,
    val missing: List<String> = emptyList(),
    val over: List<String> = emptyList(),
) {
    val complete get() = missing.isEmpty() && over.isEmpty() && other.isBlank()
}

enum class ExtraKind(val label: String) {
    SUPERMARKET(
        "سوبر ماركت",
    ),
    SUGAR("معلقة سكر أو عسل"),
    OTHER("حاجة بره النظام"),
}

@Serializable
data class Extra(val kind: ExtraKind, val text: String, val time: String)

@Serializable
data class DayLog(
    val meals: Map<String, MealLog> = emptyMap(),
    val waterCups: Int = 0,
    val extras: List<Extra> = emptyList(),
    val weight: Double? = null,
    val note: String = "",
)

@Serializable
data class Diary(
    val plan: Plan = defaultPlan,
    val previousPlan: Plan? = null,
    val planDate: String? = null,
    val days: Map<String, DayLog> = emptyMap(),
    val checkupDay: DayOfWeek? = null,
) {
    fun day(date: LocalDate) = days[date.toString()] ?: DayLog()

    fun withDay(date: LocalDate, change: (DayLog) -> DayLog) =
        copy(days = days + (date.toString() to change(day(date))))

    /** The seven days that start on the check-up day; without one, the last seven days. */
    fun week(date: LocalDate): List<LocalDate> {
        val first = checkupDay?.let { date.with(TemporalAdjusters.previousOrSame(it)) } ?: date.minusDays(6)
        return (0L..6L).map(first::plusDays)
    }

    fun isDayBeforeCheckup(date: LocalDate) = checkupDay != null && date.plusDays(1).dayOfWeek == checkupDay
}

const val CUP_LITERS = 0.25
private const val DAY_STARTS_AT_HOUR = 5L

/** Dinner is after midnight, so the diary day turns at 5 in the morning. */
fun diaryDate(now: LocalDateTime): LocalDate = now.minusHours(DAY_STARTS_AT_HOUR).toLocalDate()

/** What the sheet's rules say about [date] right now. */
fun warnings(diary: Diary, date: LocalDate): List<String> {
    val rules = diary.plan.rules
    val day = diary.day(date)
    val times = day.meals.values.sortedBy { it.time }
    val gaps = times.zipWithNext().mapNotNull { (a, b) ->
        val gap = Duration.between(LocalDateTime.parse(a.time), LocalDateTime.parse(b.time)).toMinutes()
        "بين ${a.mealName} و${b.mealName} أقل من ${rules.minHoursBetweenMeals} ساعات"
            .takeIf { gap < rules.minHoursBetweenMeals * 60 }
    }
    val market = day.extras.count { it.kind == ExtraKind.SUPERMARKET }
    val sugar = day.extras.count { it.kind == ExtraKind.SUGAR }
    val ready = diary.week(date).filter { it <= date }.sumOf { d -> diary.day(d).meals.values.count { it.ready } }
    return gaps + listOfNotNull(
        "بكرة المتابعة: النهارده من غير سوبر ماركت".takeIf { diary.isDayBeforeCheckup(date) },
        "السوبر ماركت ${rules.supermarketPerDay} بس في اليوم".takeIf { market > rules.supermarketPerDay },
        "السكر والعسل ${rules.sugarSpoonsPerDay} م.ص بس في اليوم".takeIf { sugar > rules.sugarSpoonsPerDay },
        "الجاهز والمقلي وصل $ready من ${rules.readyMealsPerWeek} الأسبوع ده".takeIf {
            ready >= rules.readyMealsPerWeek
        },
    )
}
