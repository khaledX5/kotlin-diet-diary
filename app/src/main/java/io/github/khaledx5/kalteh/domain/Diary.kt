package io.github.khaledx5.kalteh.domain

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/** Names and amounts are copied in, so an old day keeps its meaning after the plan changes. */
@Serializable
data class EatenFood(
    val slotId: String,
    val foodId: String,
    val name: String,
    val amount: String,
    /** Whole portions, for versions before 1.12.0, which do not know [eaten]. */
    val count: Int = 1,
    val art: FoodArt? = null,
    /** The number eaten, in the unit of the planned [amount]. Null when it is just as planned. */
    val eaten: Double? = null,
)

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
    /** Points still missing in a part that was only started, by its name. */
    val left: Map<String, Int> = emptyMap(),
    val notes: List<SlotNote> = emptyList(),
) {
    val complete get() = missing.isEmpty() && over.isEmpty() && other.isBlank()
}

enum class ExtraKind { SUPERMARKET, SUGAR, OTHER }

@Serializable
data class Extra(val kind: ExtraKind, val text: String, val time: String)

@Serializable
data class DayLog(
    val meals: Map<String, MealLog> = emptyMap(),
    val waterCups: Int = 0,
    val extras: List<Extra> = emptyList(),
    val weight: Double? = null,
    val note: String = "",
    val sleep: List<Sleep> = emptyList(),
    val body: Map<BodyValue, Double> = emptyMap(),
    /** Around the belly, in centimeters. */
    val belly: Map<BellyLine, Double> = emptyMap(),
)

/** The doctor of the plan in use, and how that doctor knows this user. */
@Serializable
data class DoctorRef(val name: String, val client: String, val clientId: String)

/**
 * Files of version 1.7.1 and before leave the plan out while it is the built-in one, so that has to stay the default
 * here. It is always written since then.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class Diary(
    @EncodeDefault val plan: Plan = defaultPlan,
    val previousPlan: Plan? = null,
    val planDate: String? = null,
    val days: Map<String, DayLog> = emptyMap(),
    val checkupDay: DayOfWeek? = null,
    val settings: Settings = Settings(),
    val reminders: List<Reminder> = defaultReminders,
    /** The user's own calories for one of a food, by [Eaten.key]. */
    val calories: Map<String, Int> = emptyMap(),
    /** Who sent the plan in use. */
    val doctor: DoctorRef? = null,
    val schema: Int = 0,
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

/** What a new user starts with: the built-in plan is one person's own sheet. */
fun newDiary() = Diary(plan = emptyPlan, settings = Settings(role = null), reminders = emptyList()).migrated()

/** The newest weight up to [date], where the next one starts from. */
fun Diary.lastWeight(date: LocalDate): Double? = days.filter { (day, log) ->
    LocalDate.parse(day) <= date && log.weight != null
}.maxByOrNull { it.key }?.value?.weight

val Diary.texts get() = Texts.of(settings.language)

const val CUP_LITERS = 0.25
const val DAY_STARTS_AT_HOUR = 5L
private const val NEXT_DAY_OPENS_AT_HOUR = 12

/** Dinner is after midnight, so the diary day turns at 5 in the morning. */
fun diaryDate(now: LocalDateTime): LocalDate = now.minusHours(DAY_STARTS_AT_HOUR).toLocalDate()

/** The newest day that can be opened: from noon on, the next one can be filled in ahead. */
fun lastOpenDate(now: LocalDateTime): LocalDate {
    val today = diaryDate(now)
    return if (now < today.atTime(NEXT_DAY_OPENS_AT_HOUR, 0)) today else today.plusDays(1)
}

/** What the sheet's rules say about [date] right now. */
fun warnings(diary: Diary, date: LocalDate): List<String> {
    val texts = diary.texts
    val rules = diary.plan.rules
    val day = diary.day(date)
    // A snack between two meals is no meal of the plan, so the gap does not count from it.
    val times = day.meals.filterKeys { !isOwnMeal(it) }.values.sortedBy { it.time }
    val gaps = times.zipWithNext().mapNotNull { (a, b) ->
        val gap = Duration.between(LocalDateTime.parse(a.time), LocalDateTime.parse(b.time)).toMinutes()
        texts.gapTooShort(a, b, rules.minHoursBetweenMeals)
            .takeIf { gap < rules.minHoursBetweenMeals * 60 }
    }
    val market = day.extras.count { it.kind == ExtraKind.SUPERMARKET }
    val sugar = day.extras.count { it.kind == ExtraKind.SUGAR }
    val ready = diary.week(date).filter { it <= date }.sumOf { d -> diary.day(d).meals.values.count { it.ready } }
    return gaps + listOfNotNull(
        texts.checkupTomorrow.takeIf { diary.isDayBeforeCheckup(date) },
        texts.marketLimit(rules.supermarketPerDay).takeIf { market > rules.supermarketPerDay },
        texts.sugarLimit(rules.sugarSpoonsPerDay).takeIf { sugar > rules.sugarSpoonsPerDay },
        texts.readyLimit(ready, rules.readyMealsPerWeek).takeIf {
            ready > 0 && ready >= rules.readyMealsPerWeek
        },
    )
}
