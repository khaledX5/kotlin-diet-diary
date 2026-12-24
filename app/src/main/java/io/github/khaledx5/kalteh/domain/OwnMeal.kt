package io.github.khaledx5.kalteh.domain

import java.time.LocalDate

private const val OWN = "own-"
private const val REMEMBERED_DAYS = 30L
private const val REMEMBERED_FOODS = 8

/** Meals the user adds beside the plan, such as snacks, live with the others under an id of this shape. */
fun ownMealId(unique: String) = OWN + unique

fun isOwnMeal(id: String) = id.startsWith(OWN)

val DayLog.ownMeals get() = meals.filterKeys(::isOwnMeal).toList().sortedBy { (_, log) -> log.time }

fun ownMealLog(name: String, foods: Map<String, Int>, time: String) = MealLog(
    name,
    OWN,
    time,
    foods.filterValues {
        it > 0
    }.map { (food, count) -> EatenFood(OWN, food, food, "", count) },
)

private fun Diary.recentOwnMeals(date: LocalDate) =
    (0L..REMEMBERED_DAYS).flatMap { day(date.minusDays(it)).ownMeals }.map { (_, log) -> log }

private fun List<String>.mostUsed() = groupingBy {
    it
}.eachCount().entries.sortedByDescending { it.value }.map { it.key }

/** What was eaten in such meals lately, so it is typed only once. */
fun Diary.usualOwnFoods(date: LocalDate): List<String> =
    recentOwnMeals(date).flatMap { it.foods }.map { it.name }.mostUsed().take(REMEMBERED_FOODS)

fun Diary.usualOwnNames(date: LocalDate): List<String> = recentOwnMeals(date).map { it.mealName }.mostUsed()
