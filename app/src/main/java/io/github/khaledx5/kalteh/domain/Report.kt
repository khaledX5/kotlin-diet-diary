package io.github.khaledx5.kalteh.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val arabic = Locale.forLanguageTag("ar-EG-u-nu-latn")
private val dayFormat = DateTimeFormatter.ofPattern("EEEE d/M", arabic)
private val timeFormat = DateTimeFormatter.ofPattern("h:mm a", arabic)

fun dayTitle(date: LocalDate): String = date.format(dayFormat)

fun timeText(time: String): String = LocalDateTime.parse(time).format(timeFormat)

fun liters(cups: Int): String = String.format(Locale.US, "%.2f", cups * CUP_LITERS).trimEnd('0').trimEnd('.')

fun foodText(food: EatenFood) = "${food.name} (${food.amount})" + if (food.count > 1) " ×${food.count}" else ""

private fun mealLines(log: MealLog): List<String> = listOfNotNull(
    "*${log.mealName}* - ${timeText(log.time)}" + if (log.complete) " ✅" else "",
    log.foods.joinToString("، ", transform = ::foodText).ifBlank { null },
    log.other.ifBlank { null }?.let { "بره النظام: $it" },
    "جاهز أو مقلي".takeIf { log.ready },
    log.missing.joinToString("، ").ifBlank { null }?.let { "ناقص: $it" },
    log.over.joinToString("، ").ifBlank { null }?.let { "زيادة في: $it" },
)

fun dayReport(diary: Diary, date: LocalDate): String {
    val day = diary.day(date)
    val meals = diary.plan.meals.map { meal ->
        day.meals[meal.id]?.let { mealLines(it).joinToString("\n") } ?: "*${meal.name}* - مش متسجل"
    }
    val extras = day.extras.map { "${it.kind.label}: ${it.text} - ${timeText(it.time)}".replace(":  -", " -") }
    val end = listOfNotNull(
        "المياه: ${liters(day.waterCups)} لتر",
        day.weight?.let { "الوزن: $it كجم" },
        day.note.ifBlank { null }?.let { "ملاحظة: $it" },
    )
    return (listOf("📅 *${dayTitle(date)}*") + meals + (extras + end).joinToString("\n")).joinToString("\n\n")
}

/** Days before the first entry and after [today] stay out of the totals. */
fun weekReport(diary: Diary, date: LocalDate, today: LocalDate): String {
    val start = diary.days.keys.minOrNull()?.let(LocalDate::parse) ?: today
    val dates = diary.week(date).filter { it in start..today }.ifEmpty { listOf(date) }
    val days = dates.map(diary::day)
    val meals = days.flatMap { it.meals.values }
    val weights = days.mapNotNull { it.weight }
    val summary = listOfNotNull(
        "📋 *تقرير الأسبوع: ${dayTitle(dates.first())} - ${dayTitle(dates.last())}*",
        "وجبات كاملة: ${meals.count { it.complete }} من ${dates.size * diary.plan.meals.size}",
        "وجبات متسجلة: ${meals.size}",
        "أيام المياه المظبوطة: ${days.count {
            it.waterCups * CUP_LITERS >= diary.plan.rules.waterLiters
        }} من ${dates.size}",
        "جاهز أو مقلي: ${meals.count { it.ready }}",
        "سوبر ماركت: ${days.sumOf { d -> d.extras.count { it.kind == ExtraKind.SUPERMARKET } }}",
        weights.takeIf { it.isNotEmpty() }?.let {
            "الوزن: " +
                if (it.size > 1) "من ${it.first()} لـ ${it.last()} كجم" else "${it[0]} كجم"
        },
    ).joinToString("\n")
    return (listOf(summary) + dates.map { dayReport(diary, it) }).joinToString("\n\n──────────\n\n")
}
