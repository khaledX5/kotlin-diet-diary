package io.github.khaledx5.kalteh.domain

import kotlinx.serialization.Serializable

/** The doctor's sheet as data, so a new sheet changes the app without a new build. */
@Serializable
data class Plan(val meals: List<Meal>, val rules: Rules = Rules())

@Serializable
data class Meal(val id: String, val name: String, val time: String, val variants: List<Variant>)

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
)

@Serializable
data class Rules(
    val waterLiters: Double = 2.0,
    val minHoursBetweenMeals: Int = 4,
    val readyMealsPerWeek: Int = 2,
    val supermarketPerDay: Int = 1,
    val sugarSpoonsPerDay: Int = 1,
)
