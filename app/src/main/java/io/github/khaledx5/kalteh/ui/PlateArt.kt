package io.github.khaledx5.kalteh.ui

import androidx.annotation.DrawableRes
import io.github.khaledx5.kalteh.R
import io.github.khaledx5.kalteh.domain.EatenFood
import io.github.khaledx5.kalteh.domain.FoodArt
import io.github.khaledx5.kalteh.domain.MealLog
import io.github.khaledx5.kalteh.domain.Variant
import io.github.khaledx5.kalteh.domain.artFor

private const val MAX_PIECES = 4
private const val TITLE_PIECES = 3

private val byFood = mapOf(
    "egg" to R.drawable.food_egg, "eggs" to R.drawable.food_egg,
    "yogurt" to R.drawable.food_yogurt, "rayeb" to R.drawable.food_yogurt, "milk" to R.drawable.food_yogurt,
    "tahini" to R.drawable.food_yogurt, "mashed" to R.drawable.food_rice, "honey" to R.drawable.food_foul,
    "foul" to R.drawable.food_foul, "cheese" to R.drawable.food_cheese, "cheddar" to R.drawable.food_cheese,
    "eggplant" to R.drawable.food_eggplant, "fruit" to R.drawable.food_lemon, "veg" to R.drawable.food_cucumber,
    "baladi" to R.drawable.food_bread, "siyahi" to R.drawable.food_bread, "fino" to R.drawable.food_bread,
    "half" to R.drawable.food_bread, "bread-small" to R.drawable.food_bread, "bread-big" to R.drawable.food_bread,
    "fish" to R.drawable.food_fish, "tuna" to R.drawable.food_fish, "corn" to R.drawable.food_corn,
    "popcorn" to R.drawable.food_rice, "nuts" to R.drawable.food_foul, "peanuts" to R.drawable.food_foul,
    "salad" to R.drawable.food_tomato, "cut-veg" to R.drawable.food_carrot, "okra" to R.drawable.food_greens,
    "molokhia" to R.drawable.food_greens, "zucchini" to R.drawable.food_cucumber, "peas" to R.drawable.food_greens,
)

private val bySlot = mapOf(
    "bread" to R.drawable.food_bread,
    "carb" to R.drawable.food_rice,
    "protein" to R.drawable.food_chicken,
    "small" to R.drawable.food_foul,
    "medium" to R.drawable.food_greens,
    "veg" to R.drawable.food_cucumber,
)

@DrawableRes
private fun drawableOf(art: FoodArt): Int = when (art) {
    FoodArt.BREAD -> R.drawable.food_bread
    FoodArt.CARROT -> R.drawable.food_carrot
    FoodArt.CHEESE -> R.drawable.food_cheese
    FoodArt.CHICKEN -> R.drawable.food_chicken
    FoodArt.CORN -> R.drawable.food_corn
    FoodArt.CUCUMBER -> R.drawable.food_cucumber
    FoodArt.EGG -> R.drawable.food_egg
    FoodArt.EGGPLANT -> R.drawable.food_eggplant
    FoodArt.FISH -> R.drawable.food_fish
    FoodArt.FOUL -> R.drawable.food_foul
    FoodArt.GREENS -> R.drawable.food_greens
    FoodArt.LEAF -> R.drawable.food_leaf
    FoodArt.LEMON -> R.drawable.food_lemon
    FoodArt.RICE -> R.drawable.food_rice
    FoodArt.TOMATO -> R.drawable.food_tomato
    FoodArt.YOGURT -> R.drawable.food_yogurt
}

@DrawableRes
private fun artOf(foodId: String, name: String, slotId: String, art: FoodArt?): Int =
    (art ?: artFor(name).takeIf { foodId !in byFood })?.let(::drawableOf)
        ?: byFood[foodId] ?: bySlot[slotId] ?: R.drawable.food_leaf

private fun artOf(food: EatenFood) = artOf(food.foodId, food.name, food.slotId, food.art)

/** The pictures of what was really logged: a half-logged meal leaves its part of the plate half empty. */
fun pieces(log: MealLog?): List<Int> = log?.foods.orEmpty().map(::artOf).distinct().take(MAX_PIECES)

/** A few pictures for the title of a meal: what is [eaten] first, then a food from each part in turn. */
fun titleArt(variant: Variant?, eaten: List<EatenFood> = emptyList()): List<Int> {
    val parts = variant?.slots.orEmpty().map { slot ->
        slot.options.map { artOf(it.id, it.name, slot.id, it.art) }.distinct()
    }
    val inTurn = (0 until (parts.maxOfOrNull { it.size } ?: 0)).flatMap { i -> parts.mapNotNull { it.getOrNull(i) } }
    return (eaten.map(::artOf) + inTurn).distinct().take(TITLE_PIECES)
}
