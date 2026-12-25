package io.github.khaledx5.kalteh.domain

import java.util.UUID

/** What the user added to the plan with their own hands outlives every plan that is imported after it. */
fun Plan.withAddedByHand(old: Plan): Plan {
    val (own, imported) = old.meals.partition { it.byHand }
    val filled = imported.mapNotNull { it.onlyByHand() }.fold(this) { plan, meal -> plan.withFoodsOf(meal) }
    return own.fold(filled) { plan, meal -> plan.withMeal(meal) }
}

/** The same in words, to be seen before the import is used. */
fun Plan.addedByHand(texts: Texts): List<String> = meals.flatMap { meal ->
    val name = texts.plan(meal.name)
    if (meal.byHand) return@flatMap listOf(name)
    meal.foods().filter { it.byHand }.map { "$name: ${texts.plan(it.name)}" }.distinct()
}

/** A plan from outside was typed by someone else, or is at least imported now. */
internal fun Plan.imported() = marked(meal = { false }, food = { false })

/** Before the marks were kept, only the ids told what was typed in the app from what was read from a sheet. */
internal fun Plan.markedByIds() = marked(meal = { isTyped(it.id) }, food = { isTyped(it.id) })

private fun isTyped(id: String) = try {
    UUID.fromString(id).toString() == id
} catch (_: IllegalArgumentException) {
    false
}

private fun Meal.foods() = variants.flatMap { it.slots }.flatMap { it.options }

private fun Plan.marked(meal: (Meal) -> Boolean, food: (Food) -> Boolean) = mapFoods { it.copy(byHand = food(it)) }
    .let { plan -> plan.copy(meals = plan.meals.map { it.copy(byHand = meal(it)) }) }

private fun Meal.onlyByHand(): Meal? {
    val parts = variants.map { variant -> variant.copy(slots = variant.slots.mapNotNull { it.onlyByHand() }) }
    return copy(variants = parts.filter { it.slots.isNotEmpty() }).takeIf { it.variants.isNotEmpty() }
}

/** What is left of the part must still be enough to fill it. */
private fun Slot.onlyByHand(): Slot? = options.filter { it.byHand }.takeIf { it.isNotEmpty() }?.let { own ->
    copy(options = own, need = minOf(need, own.sumOf { it.points }))
}

/** The place of the same name, because the same id may mean another thing in the plan of someone else. */
private fun <T> List<T>.placeOf(name: String, id: String, nameOf: (T) -> String, idOf: (T) -> String): Int? =
    indexOfFirst { nameOf(it).trim() == name.trim() }.takeIf { it >= 0 }
        ?: indexOfFirst { idOf(it) == id }.takeIf { it >= 0 }

private fun Plan.withFoodsOf(own: Meal): Plan {
    val at = meals.placeOf(own.name, own.id, Meal::name, Meal::id) ?: return withMeal(own)
    return copy(meals = meals.replaced(at) { meal -> own.variants.fold(meal) { m, variant -> m.withFoodsOf(variant) } })
}

private fun Meal.withFoodsOf(own: Variant): Meal {
    val at = variants.placeOf(own.name, own.id, Variant::name, Variant::id) ?: 0
    return copy(
        variants = variants.replaced(at) { variant ->
            own.slots.fold(variant) { v, slot -> v.withFoodsOf(slot) }
        },
    )
}

private fun Variant.withFoodsOf(own: Slot): Variant {
    val at = slots.placeOf(own.name, own.id, Slot::name, Slot::id) ?: return copy(slots = slots + own)
    return copy(slots = slots.replaced(at) { slot -> own.options.fold(slot) { s, food -> s.withOwn(food) } })
}

/** A food that the new plan has too keeps the amount of the new plan, and is still the user's. */
private fun Slot.withOwn(food: Food): Slot {
    val at = options.placeOf(food.name, food.id, Food::name, Food::id) ?: return copy(options = options + food)
    return copy(options = options.replaced(at) { it.copy(byHand = true) })
}
