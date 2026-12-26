package io.github.khaledx5.kalteh.domain

import java.time.LocalDate
import java.time.LocalTime

private const val MINUTES_IN_HOUR = 60
private const val MINUTES_IN_DAY = 24 * MINUTES_IN_HOUR

fun <T> List<T>.replaced(index: Int, change: (T) -> T) = mapIndexed { i, v -> if (i == index) change(v) else v }

/** Minutes from the turn of the diary day, so a dinner after midnight comes last. */
private fun Meal.minuteOfDiaryDay(): Int {
    val time = LocalTime.parse(start).minusHours(DAY_STARTS_AT_HOUR)
    return time.hour * MINUTES_IN_HOUR + time.minute
}

fun Plan.inOrder() = copy(meals = meals.sortedBy { it.minuteOfDiaryDay() })

/** The usual gap rule must not warn about the very times that the plan asks for. */
fun Plan.withFittingGap(): Plan {
    val starts = inOrder().meals.map { it.minuteOfDiaryDay() }
    val shortest = starts.zipWithNext { a, b -> b - a }.minOrNull() ?: MINUTES_IN_DAY
    return copy(
        rules = rules.copy(minHoursBetweenMeals = minOf(rules.minHoursBetweenMeals, shortest / MINUTES_IN_HOUR)),
    )
}

/** Adds [food] to one part of a meal. A part that has one of that name already keeps it as it is. */
fun Plan.withFoodIn(mealId: String, variantId: String, slotId: String, food: Food) = copy(
    meals = meals.map { meal ->
        if (meal.id != mealId) return@map meal
        meal.copy(
            variants = meal.variants.map { variant ->
                if (variant.id != variantId) return@map variant
                variant.copy(
                    slots = variant.slots.map { slot ->
                        val isNew = slot.id == slotId && slot.options.none { it.name.trim() == food.name.trim() }
                        if (isNew) slot.copy(options = slot.options + food) else slot
                    },
                )
            },
        )
    },
)

/** Adds [meal], or puts it in the place of the one with its id. */
fun Plan.withMeal(meal: Meal): Plan = if (meals.any { it.id == meal.id }) {
    copy(meals = meals.map { if (it.id == meal.id) meal else it }).inOrder()
} else {
    copy(meals = meals + meal).inOrder().withFittingGap()
}

fun Plan.withoutMeal(id: String) = copy(meals = meals.filterNot { it.id == id })

/**
 * Changes the plan and what depends on it: a reminder follows its meal to the one with the same name, and is switched
 * off when there is none, because it could never ring.
 */
fun Diary.withPlan(plan: Plan, today: LocalDate): Diary {
    val names = this.plan.meals.associate { it.id to it.name }
    val moved = reminders.map { reminder ->
        val mealId = reminder.afterMeal
        if (mealId == null || mealId == EVERY_MEAL || plan.meals.any { it.id == mealId }) return@map reminder
        val same = plan.meals.find { it.name == names[mealId] }
        if (same == null) reminder.copy(on = false) else reminder.copy(afterMeal = same.id)
    }
    return copy(plan = plan, planDate = today.toString(), reminders = moved)
}

/** Takes a whole other plan, with what was added by hand to the one before it, which is kept to be brought back. */
fun Diary.withNewPlan(plan: Plan, today: LocalDate) = withPlan(plan.withAddedByHand(this.plan), today).copy(
    previousPlan =
        this.plan.takeIf { it.meals.isNotEmpty() } ?: previousPlan,
)

/** A plan from outside. One that names its sender also says whom the days go back to. */
fun Diary.withSentPlan(sent: SentPlan, today: LocalDate): Diary {
    val from = DoctorRef(sent.doctor, sent.client, sent.clientId).takeIf { sent.clientId.isNotEmpty() }
    // The same link again must not push out the plan before it.
    val followed = if (sent.plan.withAddedByHand(plan) == plan) this else withNewPlan(sent.plan, today)
    return followed.copy(
        doctor = from ?: doctor,
        settings = settings.copy(role = Role.FOLLOWER),
    )
}

/** Logged meals that the plan no longer has, so they can still be seen and deleted. */
fun Diary.mealsOutsidePlan(day: DayLog): Map<String, MealLog> {
    val planned = plan.meals.map { it.id }
    return day.meals.filterKeys { it !in planned && !isOwnMeal(it) }
}
