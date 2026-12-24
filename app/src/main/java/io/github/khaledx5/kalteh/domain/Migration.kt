package io.github.khaledx5.kalteh.domain

private const val CURRENT_SCHEMA = 1
private const val UNKNOWN_START = "12:00"
private val answeredTrays = setOf("pizza", "roqaq", "goulash", "samosa")

/** Brings a diary saved by an older version up to date, once. */
fun Diary.migrated(): Diary = if (schema >= CURRENT_SCHEMA) {
    this
} else {
    copy(plan = plan.migrated(), previousPlan = previousPlan?.migrated(), schema = CURRENT_SCHEMA)
}

/** Version 0 had no real meal times, and the tray amounts waited for the doctor. */
private fun Plan.migrated(): Plan {
    val known = defaultPlan.meals.associateBy { it.id }
    val trays = defaultPlan.meals.flatMap { it.variants }.flatMap { it.slots }.flatMap { it.options }
        .filter { it.id in answeredTrays }.associateBy { it.id }
    return mapFoods { food -> trays[food.id]?.takeIf { food.pending } ?: food }.let { plan ->
        plan.copy(
            meals = plan.meals.map { meal ->
                val start = meal.start.ifBlank { known[meal.id]?.start ?: UNKNOWN_START }
                meal.copy(start = start, end = meal.end.ifBlank { known[meal.id]?.end ?: start })
            },
        )
    }
}

private fun Plan.mapFoods(change: (Food) -> Food) = copy(
    meals = meals.map { meal ->
        meal.copy(
            variants = meal.variants.map { variant ->
                variant.copy(slots = variant.slots.map { it.copy(options = it.options.map(change)) })
            },
        )
    },
)
