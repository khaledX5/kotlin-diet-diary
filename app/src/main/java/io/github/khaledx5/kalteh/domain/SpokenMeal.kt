package io.github.khaledx5.kalteh.domain

import kotlin.math.floor

/** What was understood of [said], to be checked by the user before it is saved. */
data class SpokenMeal(
    val said: String,
    val variant: Variant,
    val foods: List<SpokenPick>,
    /** Foods that are in no part of the meal. */
    val offPlan: List<OffPlanFood>,
) {
    val other get() = offPlan.map { it.text }
    val picks: Picks get() = addedTo(emptyMap())

    /** Another egg is one more; "foul" said twice without an amount is the same foul. */
    fun addedTo(before: Picks): Picks = foods.fold(before) { picks, food ->
        val slot = picks[food.slotId].orEmpty()
        val had = slot[food.foodId]
        val number = when {
            had == null -> food.number
            food.isCounted -> had + food.number
            else -> had
        }
        picks + (food.slotId to slot + (food.foodId to number))
    }
}

/** A food that was said and is not in the meal. [text] is all that was said of it, [amount] is ready for a plan. */
data class OffPlanFood(val text: String, val name: String, val amount: String)

/** [isCounted] is false when the planned amount stands in for one that was not said, or not in its unit. */
data class SpokenPick(val slotId: String, val foodId: String, val number: Double, val isCounted: Boolean)

/** [number] is null when only a unit was said, or nothing. */
private data class Quantity(
    val number: Double? = null,
    val unit: SpokenUnit? = null,
    val words: List<String> = emptyList(),
    val unitName: String = "",
) {
    /** As it is written in a plan. */
    val amount get() = "${Texts.number(number ?: 1.0)} $unitName".trim()
    val isCount get() = unit == null && (number == null || number == floor(number))

    fun with(word: SpokenWord): Quantity {
        val said = word.number ?: 2.0.takeIf { word.isDual }
        val sum = (said ?: number ?: 1.0) + word.plus
        return Quantity(
            sum.takeIf { said != null || number != null || word.plus > 0 },
            unit ?: word.unit,
            words + word.text,
            unitName.ifEmpty { word.unit?.let { if (word.isDual) it.one else word.text }.orEmpty() },
        )
    }
}

private class Choice(val slotId: String, val food: Food, val names: List<List<String>>)

/** [choice] is null for what is not in the meal. */
private data class SpokenItem(val choice: Choice?, val words: List<String>, val quantity: Quantity? = null) {
    val text get() = (quantity?.words.orEmpty() + words).joinToString(" ")
}

private class Match(val choice: Choice, val length: Int)

/** "Cheddar or Turkish" and "nuts and peanuts" are found by either name, in both languages. */
private fun namesOf(name: String): List<List<String>> = listOfNotNull(name, englishPlanWords[name]).flatMap { full ->
    val oneByOne = full.substringAfter(':').replace(Regex("""\s(?:أو|او|or)\s"""), ", ")
    spokenWords(oneByOne).fold(emptyList<List<String>>()) { names, word ->
        if (word.startsNew || names.isEmpty()) {
            names + listOf(listOf(word.stem))
        } else {
            names.dropLast(1) + listOf(names.last() + word.stem)
        }
    }
}

private fun choices(variant: Variant) =
    variant.slots.flatMap { slot -> slot.options.map { Choice(slot.id, it, namesOf(it.name)) } }

/** Finds the foods of one stretch of words that has no "and" in it. */
private class StretchReader(private val choices: List<Choice>, private val words: List<SpokenWord>) {
    private val items = mutableListOf<SpokenItem>()
    private var amount: Quantity? = null

    /** Whether the last item still takes in words that no food is known by. */
    private var isOpen = false

    fun read(): List<SpokenItem> {
        var at = 0
        while (at < words.size) at += if (words[at].isNo) 1 + leftOut(at + 1) else take(at)
        amount?.let(::placeLastAmount)
        return items
    }

    /** How many words from [at] on name the one thing that was not eaten. */
    private fun leftOut(at: Int): Int {
        amount = null
        isOpen = false
        val amounts = words.drop(at).takeWhile { it.number != null || it.unit != null }.size
        val food = at + amounts
        if (food >= words.size) return amounts
        val length = match(food)?.length ?: 1
        return amounts + length + words.drop(food + length).takeWhile { it.describes && !it.startsNew }.size
    }

    /** Returns how many words were used. */
    private fun take(at: Int): Int {
        val word = words[at]
        val next = words.getOrNull(at + 1)
        if (isBreadBefore(word, next) || isMeatOf(word, words.getOrNull(at - 1), next)) return 1
        if (isRicePudding(word, next)) {
            add(SpokenItem(null, listOfNotNull(word.text, next?.text), amount), open = true)
            return 2
        }
        val match = match(at)
        when {
            match != null -> {
                val used = words.subList(at, at + match.length)
                val dual = 2.0.takeIf { used.first().isDual }
                val plus = used.sumOf { it.plus }
                val quantity = when {
                    amount != null -> amount?.let {
                        it.copy(
                            number = if (plus >
                                0
                            ) {
                                (it.number ?: 1.0) + plus
                            } else {
                                it.number
                            },
                        )
                    }

                    dual != null || plus > 0 -> Quantity((dual ?: 1.0) + plus)

                    else -> null
                }
                add(SpokenItem(match.choice, used.map { it.text }, quantity), open = false)
                return match.length
            }

            word.number != null || word.unit != null -> {
                amount = (amount ?: Quantity()).with(word)
                isOpen = false
            }

            isOpen -> items += items.removeAt(items.lastIndex).let { it.copy(words = it.words + word.text) }

            // "A small spoon of honey", "grilled chicken".
            word.describes && (amount != null || items.isNotEmpty()) -> Unit

            else -> add(SpokenItem(null, listOf(word.text), amount), open = true)
        }
        return 1
    }

    private fun add(item: SpokenItem, open: Boolean) {
        items += item
        amount = null
        isOpen = open
    }

    private fun match(at: Int): Match? {
        val word = words[at]
        val isAmount = word.number != null || word.unit != null
        val best = choices.flatMap { choice -> choice.names.map { choice to it } }.mapNotNull { (choice, name) ->
            val length = lengthOf(name, at)
            // "كوباية شاي" may be the name of a food, "كوباية" alone is a unit.
            val counts = length > 0 && (!isAmount || (length > 1 && length == name.size))
            if (counts) Triple(choice, name, length) else null
        }.maxWithOrNull(
            compareBy({ it.third }, { words[at].means(it.second.first(), true) }, { it.third - it.second.size }),
        )
        return best?.let { Match(it.first, it.third) } ?: kindOf(word).takeIf { !isAmount }
    }

    /** How many words from [at] on are words of [name]. */
    private fun lengthOf(name: List<String>, at: Int): Int {
        if (words[at].describes) return 0
        val left = name.toMutableList()
        return words.drop(at).withIndex().takeWhile { (i, word) ->
            val found = left.find { word.means(it, loosely = i > 0 || !isOpen) }
            found != null && left.remove(found)
        }.size
    }

    private fun kindOf(word: SpokenWord): Match? {
        val (kind, _) = foodKinds.find { (_, members) -> word.isOneOf(members) } ?: return null
        return choices.find { choice -> choice.names.any { name -> name.any(kind::contains) } }
            ?.let { Match(it, 1) }
    }

    /** An amount with no food after it belongs to the one before it: "eggs, two". */
    private fun placeLastAmount(amount: Quantity) {
        val last = items.lastOrNull()
        when {
            last != null && last.quantity == null -> items[items.lastIndex] = last.copy(quantity = amount)

            amount.unit == SpokenUnit.LOAF ->
                items += StretchReader(choices, spokenWords("عيش")).read().map { it.copy(quantity = amount) }

            amount.unit != null -> items += SpokenItem(null, emptyList(), amount)
        }
    }
}

private fun items(said: String, choices: List<Choice>): List<SpokenItem> {
    val stretches = spokenWords(said).fold(emptyList<List<SpokenWord>>()) { all, word ->
        if (word.startsNew || all.isEmpty()) all + listOf(listOf(word)) else all.dropLast(1) + listOf(all.last() + word)
    }
    return stretches.flatMap { StretchReader(choices, it).read() }
}

/** The number that was said, when it is in the unit of the plan; the planned amount when it is not. */
private fun pickOf(choice: Choice, said: Quantity?): SpokenPick {
    val planned = measure(choice.food.amount)
    val unit = spokenWords(planned.unit).firstNotNullOfOrNull { it.unit }
    val isSameUnit = when (said?.unit) {
        null -> unit == null || (said != null && unit in wholeUnits)
        unit -> true
        else -> unit == null && said.unit in wholeUnits
    }
    val number = if (said != null && isSameUnit) said.number ?: 1.0 else planned.low
    return SpokenPick(choice.slotId, choice.food.id, number, isSameUnit)
}

private fun read(said: String, variant: Variant): SpokenMeal {
    val items = items(said, choices(variant))
    return SpokenMeal(
        said,
        variant,
        items.mapNotNull { item -> item.choice?.let { pickOf(it, item.quantity) } },
        items.filter { it.choice == null }.map { item ->
            OffPlanFood(item.text, item.words.joinToString(" ").ifEmpty { item.text }, item.quantity?.amount ?: "1")
        }.distinctBy { it.text },
    )
}

/**
 * Reads a meal from the [guesses] of what was said, the most likely first. The guess and the variant that hold most
 * foods win, then those that leave the fewest parts of the meal empty, then the first. Null when nothing was said.
 */
fun readSpokenMeal(guesses: List<String>, variants: List<Variant>): SpokenMeal? =
    guesses.map { it.trim() }.filter { it.isNotEmpty() }
        .flatMap { said -> variants.map { read(said, it) } }
        .maxWithOrNull(
            compareBy(
                { spoken -> spoken.picks.values.sumOf { it.size } },
                { spoken -> -slotStates(spoken.variant, spoken.picks).count { it.got == 0.0 } },
            ),
        )

/** Reads a snack, whose foods are free: [usual] ones and common ones keep the name they are known by. */
fun readSpokenFoods(said: String, usual: List<String>): Map<String, Int> {
    val choices = (usual + countedFoods).distinct().map { Choice("", Food(it, it, ""), namesOf(it)) }
    return items(said, choices).fold(emptyMap()) { foods, item ->
        val isCount = item.quantity?.isCount ?: true
        val name = if (isCount) item.choice?.food?.name ?: item.words.joinToString(" ") else item.text
        val count = item.quantity?.number?.takeIf { isCount }?.toInt() ?: 1
        foods + (name to (foods[name] ?: 0) + count)
    }
}
