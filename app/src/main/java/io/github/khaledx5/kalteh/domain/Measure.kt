package io.github.khaledx5.kalteh.domain

import kotlin.math.floor

private const val HALF = 0.5
private const val QUARTER = 0.25
private const val FEW = 3.0
private const val MANY = 40.0
private const val MANY_STEP = 10.0
private const val ARABIC_ZERO = '٠'

/** The sheet may offer another way to say the same amount; the first one is the one that is counted. */
private val otherWay = Regex("""\s+(?:أو|or)\s+.*$""")
private val numbered = Regex("""^(\d+(?:\.\d+)?)(?:\s*-\s*(\d+(?:\.\d+)?))?\s*(\D*)$""")
private val oneAndHalf = Regex("""^(\S+) ونص$""")
private val half = Regex("""^(?:نص|half(?:\s+an?)?)(?:\s+(.*))?$""", RegexOption.IGNORE_CASE)
private val quarter = Regex("""^(?:ربع|(?:a\s+)?quarter(?:\s+of)?(?:\s+an?)?)(?:\s+(.*))?$""", RegexOption.IGNORE_CASE)

/**
 * An amount of the plan taken apart, so what was eaten can be more or less than it. "14 - 16 spoons" is [low] to [high]
 * of [unit]. An amount without a number, such as "small bowl", is one of itself and not [isNumbered].
 */
data class Measure(val low: Double, val high: Double, val unit: String, val isNumbered: Boolean = true) {
    /** Loaves and bowls are often halved, grams are not counted one by one. */
    val step: Double
        get() = when {
            low < HALF -> QUARTER
            low >= MANY -> MANY_STEP
            !isNumbered || low != floor(low) || (low <= FEW && unit.isNotEmpty()) -> HALF
            else -> 1.0
        }

    /** How many times the planned amount [eaten] is. All of the planned range is just right. */
    fun portions(eaten: Double): Double = when {
        eaten < low -> eaten / low
        eaten > high -> eaten / high
        else -> 1.0
    }

    /** The same for calories, which are known for the middle of the range. */
    fun share(eaten: Double): Double = eaten / ((low + high) / 2)

    /** One planned amount more than [eaten]. */
    fun onePortionMore(eaten: Double?): Double = if (eaten == null) low else maxOf(eaten, high) + high
}

internal fun westernDigits(text: String) =
    text.map { if (it in '٠'..'٩') '0' + (it - ARABIC_ZERO) else it }.joinToString("").replace('٫', '.')

fun measure(amount: String): Measure {
    val whole = amount.trim()
    val text = westernDigits(whole).replace(otherWay, "")
    fun of(number: Double, unit: String?) = Measure(number, number, unit.orEmpty().trim())
    numbered.find(text)?.destructured?.let { (from, to, unit) ->
        val low = from.toDouble()
        val high = to.toDoubleOrNull() ?: low
        if (low > 0 && high >= low) return Measure(low, high, unit.trim())
    }
    half.find(text)?.let { return of(HALF, it.groupValues[1]) }
    quarter.find(text)?.let { return of(QUARTER, it.groupValues[1]) }
    oneAndHalf.find(text)?.let { return of(1 + HALF, it.groupValues[1]) }
    return Measure(1.0, 1.0, whole, isNumbered = false)
}

/** The number that was eaten, in the unit of the planned amount. Days logged before it was kept have only a count. */
val EatenFood.number: Double get() = eaten ?: measure(amount).let { if (count > 1) it.high * count else it.low }

/** How many times the planned amount was eaten, for its calories. */
val EatenFood.portions: Double get() = eaten?.let { measure(amount).share(it) } ?: count.toDouble()
