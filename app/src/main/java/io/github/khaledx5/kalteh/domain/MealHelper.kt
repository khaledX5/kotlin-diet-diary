package io.github.khaledx5.kalteh.domain

import java.time.LocalDate
import kotlin.random.Random

/** Picked amounts by slot id, then food id. */
typealias Picks = Map<String, Map<String, Int>>

data class SlotState(val slot: Slot, val got: Int) {
    val left get() = (slot.need - got).coerceAtLeast(0)
    val over get() = got > slot.need
}

fun slotStates(variant: Variant, picks: Picks) = variant.slots.map { slot ->
    val picked = picks[slot.id].orEmpty()
    SlotState(slot, slot.options.sumOf { it.points * (picked[it.id] ?: 0) })
}

/** Fills only what is missing, starting with what was eaten least in the last week. */
fun suggest(diary: Diary, date: LocalDate, variant: Variant, picks: Picks, random: Random = Random.Default): Picks {
    val eaten = (0L..6L).flatMap { diary.day(date.minusDays(it)).meals.values }.flatMap { it.foods }
        .groupingBy { it.name }.eachCount()
    return variant.slots.associate { slot ->
        val chosen = picks[slot.id].orEmpty().toMutableMap()
        val pool = slot.options.filterNot { it.pending }.shuffled(random).sortedBy { eaten[it.name] ?: 0 }
        var left = slot.need - slot.options.sumOf { it.points * (chosen[it.id] ?: 0) }
        while (left > 0) {
            val fits = pool.filter { it.points <= left }
            val next = fits.firstOrNull { (chosen[it.id] ?: 0) == 0 } ?: fits.firstOrNull() ?: break
            chosen[next.id] = (chosen[next.id] ?: 0) + 1
            left -= next.points
        }
        slot.id to chosen.toMap()
    }
}

/** A day that follows [plan] to the letter, to show how it looks on the plate. */
fun sampleDay(plan: Plan): DayLog {
    val nothingEaten = Diary(plan = plan)
    val day = LocalDate.ofEpochDay(0)
    return DayLog(
        plan.meals.associate { meal ->
            val variant = meal.variants.first()
            val picks = suggest(nothingEaten, day, variant, emptyMap(), Random(0))
            meal.id to mealLog(meal, variant, picks, day.atStartOfDay().toString(), "", false)
        },
    )
}

fun mealLog(meal: Meal, variant: Variant, picks: Picks, time: String, other: String, ready: Boolean): MealLog {
    val states = slotStates(variant, picks)
    val foods = variant.slots.flatMap { slot ->
        slot.options.mapNotNull { food ->
            picks[slot.id]?.get(food.id)?.takeIf {
                it > 0
            }?.let { EatenFood(slot.id, food.id, food.name, food.amount, it, food.art) }
        }
    }
    return MealLog(
        meal.name,
        variant.id,
        time,
        foods,
        other.trim(),
        ready,
        missing = states.filter { it.left > 0 }.map { it.slot.name },
        over = states.filter { it.over }.map { it.slot.name },
        left = states.filter { it.left > 0 && it.got > 0 }.associate { it.slot.name to it.left },
    )
}
