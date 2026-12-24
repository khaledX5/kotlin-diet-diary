package io.github.khaledx5.kalteh.domain

import java.time.LocalDate

private fun mealLines(texts: Texts, log: MealLog): List<String> = listOfNotNull(
    "*${texts.plan(log.mealName)}* - ${texts.time(log.time)}" + if (log.complete) " ✅" else "",
    texts.foods(log).ifBlank { null },
    log.other.ifBlank { null }?.let(texts::offPlanLine),
    texts.readyTag.takeIf { log.ready },
    log.takeIf { it.missing.isNotEmpty() }?.let(texts::missingLine),
    log.takeIf { it.over.isNotEmpty() }?.let(texts::overLine),
)

private fun extraLine(texts: Texts, extra: Extra) =
    listOf(texts.extra(extra.kind), extra.text).filter { it.isNotBlank() }.joinToString(": ") +
        " - ${texts.time(extra.time)}"

fun dayReport(diary: Diary, date: LocalDate): String {
    val texts = diary.texts
    val day = diary.day(date)
    val meals = diary.plan.meals.map { meal ->
        day.meals[meal.id]?.let { mealLines(texts, it).joinToString("\n") }
            ?: "*${texts.plan(meal.name)}* - ${texts.notLogged}"
    }
    val end = listOfNotNull(
        texts.waterTotal(day.waterCups),
        day.weight?.let(texts::weight),
        day.note.ifBlank { null }?.let(texts::note),
    )
    val rest = (day.extras.map { extraLine(texts, it) } + end).joinToString("\n")
    return (listOf("📅 *${texts.day(date)}*") + meals + rest).joinToString("\n\n")
}

/** Days before the first entry and after [today] stay out of the totals. */
fun weekReport(diary: Diary, date: LocalDate, today: LocalDate): String {
    val texts = diary.texts
    val start = diary.days.keys.minOrNull()?.let(LocalDate::parse) ?: today
    val dates = diary.week(date).filter { it in start..today }.ifEmpty { listOf(date) }
    val days = dates.map(diary::day)
    val meals = days.flatMap { it.meals.values }
    val weights = days.mapNotNull { it.weight }
    val goodWaterDays = days.count { it.waterCups * CUP_LITERS >= diary.plan.rules.waterLiters }
    val marketCount = days.sumOf { day -> day.extras.count { it.kind == ExtraKind.SUPERMARKET } }
    val summary = listOfNotNull(
        "📋 *${texts.weekTitle(dates.first(), dates.last())}*",
        texts.completeMeals(meals.count { it.complete }, dates.size * diary.plan.meals.size),
        texts.loggedMeals(meals.size),
        texts.goodWaterDays(goodWaterDays, dates.size),
        texts.count(texts.readyTag, meals.count { it.ready }),
        texts.count(texts.extra(ExtraKind.SUPERMARKET), marketCount),
        when (weights.size) {
            0 -> null
            1 -> texts.weight(weights.first())
            else -> texts.weightChange(weights.first(), weights.last())
        },
    ).joinToString("\n")
    return (listOf(summary) + dates.map { dayReport(diary, it) }).joinToString("\n\n──────────\n\n")
}
