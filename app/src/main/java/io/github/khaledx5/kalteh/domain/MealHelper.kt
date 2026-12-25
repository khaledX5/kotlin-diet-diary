package io.github.khaledx5.kalteh.domain

import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.random.Random

/** The number eaten of each picked food, in the unit of its planned amount, by slot id, then food id. */
typealias Picks = Map<String, Map<String, Double>>

/** Three thirds of a portion are a whole one. */
private const val ROUNDING = 0.01

data class SlotState(val slot: Slot, val got: Double) {
    /** Started points count as missing until they are full. */
    val left get() = ceil(slot.need - got - ROUNDING).toInt().coerceAtLeast(0)
    val over get() = got > slot.need + ROUNDING
}

private fun Slot.got(picked: Map<String, Double>) =
    options.sumOf { food -> picked[food.id]?.let { food.points * measure(food.amount).portions(it) } ?: 0.0 }

fun slotStates(variant: Variant, picks: Picks) = variant.slots.map { SlotState(it, it.got(picks[it.id].orEmpty())) }

/** Fills only what is missing, starting with what was eaten least in the last week. */
fun suggest(diary: Diary, date: LocalDate, variant: Variant, picks: Picks, random: Random = Random.Default): Picks {
    val eaten = (0L..6L).flatMap { diary.day(date.minusDays(it)).meals.values }.flatMap { it.foods }
        .groupingBy { it.name }.eachCount()
    return variant.slots.associate { slot ->
        val chosen = picks[slot.id].orEmpty().toMutableMap()
        val pool = slot.options.filterNot { it.pending }.shuffled(random).sortedBy { eaten[it.name] ?: 0 }
        var left = slot.need - slot.got(chosen)
        while (left > ROUNDING) {
            val fits = pool.filter { it.points <= left + ROUNDING }
            val next = fits.firstOrNull { it.id !in chosen } ?: fits.firstOrNull() ?: break
            chosen[next.id] = measure(next.amount).onePortionMore(chosen[next.id])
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

private fun eatenFood(slot: Slot, food: Food, number: Double): EatenFood {
    val planned = measure(food.amount)
    val isAsPlanned = number == planned.low && planned.low == planned.high
    val count = planned.portions(number).roundToInt().coerceAtLeast(1)
    return EatenFood(slot.id, food.id, food.name, food.amount, count, food.art, number.takeIf { !isAsPlanned })
}

fun mealLog(
    meal: Meal,
    variant: Variant,
    picks: Picks,
    time: String,
    other: String,
    ready: Boolean,
    notes: Map<String, String> = emptyMap(),
): MealLog {
    val states = slotStates(variant, picks)
    val foods = variant.slots.flatMap { slot ->
        slot.options.mapNotNull { food ->
            picks[slot.id]?.get(food.id)?.takeIf { it > 0 }?.let { eatenFood(slot, food, it) }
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
        // "One left of one" says nothing about a loaf that was only half eaten.
        left = states.filter { it.left > 0 && it.got > 0 && it.slot.need > 1 }.associate { it.slot.name to it.left },
        notes = slotNotes(variant, notes),
    )
}
