package io.github.khaledx5.kalteh.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.round

private const val HUNDREDTHS = 100
private val firstNumber = Regex("""\d+(\.\d+)?""")

/** Reads what was typed with either decimal mark. */
fun typedNumber(text: String): Double? = text.trim().replace(',', '.').replace('٫', '.').toDoubleOrNull()

/** Rounded, so many small steps do not end in 80.30000000001. */
fun stepped(value: Double, by: Double, range: ClosedFloatingPointRange<Double>): Double =
    (round((value + by) * HUNDREDTHS) / HUNDREDTHS).coerceIn(range)

/** Moves the number inside an amount such as "10 spoons"; null when it has none or would reach zero. */
fun steppedAmount(amount: String, by: Int): String? {
    val number = firstNumber.find(amount) ?: return null
    val next = number.value.toDouble() + by
    return if (next <= 0) null else amount.replaceRange(number.range, Texts.number(next))
}

/** The moment of [time] in the diary day [date]: the hours before 5 belong to its night. */
fun diaryTime(date: LocalDate, time: LocalTime): LocalDateTime =
    (if (time.hour < DAY_STARTS_AT_HOUR) date.plusDays(1) else date).atTime(time)
