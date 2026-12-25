package io.github.khaledx5.kalteh.domain

import java.time.LocalTime
import kotlinx.serialization.Serializable

/** The doctor's sheet as data, so a new sheet changes the app without a new build. */
@Serializable
data class Plan(
    val meals: List<Meal>,
    val rules: Rules = Rules(),
    /** Advice of the sheet that is no food, such as walking. */
    val notes: List<String> = emptyList(),
) {
    fun withMealTime(mealId: String, start: LocalTime, end: LocalTime) = copy(
        meals = meals.map { if (it.id == mealId) it.copy(start = start.toString(), end = end.toString()) else it },
    )
}

val emptyPlan = Plan(emptyList())

@Serializable
data class Meal(
    val id: String,
    val name: String,
    /** When to eat it, as 24-hour times. The end may be after midnight. */
    val start: String = "",
    val end: String = "",
    val variants: List<Variant>,
    /** Added in the app by the user, and not by a plan that was imported. */
    val byHand: Boolean = false,
)

/** One way to eat the meal, such as dinner "when hungry". */
@Serializable
data class Variant(val id: String, val name: String, val slots: List<Slot>)

/** A part of the meal that is full once the picked options add up to [need] points. */
@Serializable
data class Slot(val id: String, val name: String, val need: Int, val options: List<Food>)

/** [pending] marks a line of the sheet that waits for the doctor: it can be logged but is never suggested. */
@Serializable
data class Food(
    val id: String,
    val name: String,
    val amount: String,
    val points: Int = 1,
    val pending: Boolean = false,
    /** Null draws it by its name. */
    val art: FoodArt? = null,
    /** As in [Meal.byHand]. */
    val byHand: Boolean = false,
)

@Serializable
data class Rules(
    val waterLiters: Double = 2.0,
    val minHoursBetweenMeals: Int = 4,
    val readyMealsPerWeek: Int = 2,
    val supermarketPerDay: Int = 1,
    val sugarSpoonsPerDay: Int = 1,
)
