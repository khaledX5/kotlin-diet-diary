package io.github.khaledx5.kalteh.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

private const val MINUTES_IN_DAY = 24 * 60

/** A part of the diary day. It may pass midnight, because the diary day turns at 5 in the morning. */
data class Hours(val from: LocalTime, val to: LocalTime) {
    operator fun contains(time: LocalTime): Boolean {
        val (minute, first, last) = listOf(time, from, to).map(::minuteOfDiaryDay)
        return if (first <= last) minute in first..last else minute >= first || minute <= last
    }

    private fun minuteOfDiaryDay(time: LocalTime) =
        Math.floorMod(time.hour * 60 + time.minute - DAY_STARTS_AT_HOUR.toInt() * 60, MINUTES_IN_DAY)
}

enum class EntryState { COMPLETE, PARTIAL, NOT_LOGGED, EXTRA }

/** What is [offPlan] stands out in red wherever the report is shown. */
data class ReportLine(val text: String, val offPlan: Boolean = false)

data class ReportEntry(
    val name: String,
    val time: String?,
    val state: EntryState,
    val lines: List<ReportLine>,
    val log: MealLog? = null,
) {
    private val isShort get() = state == EntryState.NOT_LOGGED || state == EntryState.EXTRA

    /** What fits in the title is said there, so a missed meal or a snack takes one line. */
    val title: String
        get() = when (state) {
            EntryState.NOT_LOGGED -> "$name - ${lines.joinToString { it.text }}"
            EntryState.EXTRA -> (listOf(name) + lines.map { it.text }).joinToString(": ") + " - $time"
            else -> "$name - $time"
        }
    val offPlan get() = state == EntryState.EXTRA
    val details get() = if (isShort) emptyList() else lines
}

data class ReportDay(val title: String, val entries: List<ReportEntry>, val totals: List<String>, val note: String?)

/** One report for the screen, the picture, the PDF and the copied text, so they can never differ. */
data class Report(val title: String, val hours: String?, val summary: List<String>, val days: List<ReportDay>)

private fun mealEntry(texts: Texts, log: MealLog) = ReportEntry(
    texts.plan(log.mealName),
    texts.time(log.time),
    if (log.complete) EntryState.COMPLETE else EntryState.PARTIAL,
    listOfNotNull(texts.foods(log).ifBlank { null }?.let { ReportLine(it) }) +
        log.notes.map { ReportLine(texts.note(it)) } +
        listOfNotNull(
            log.other.ifBlank { null }?.let { ReportLine(texts.offPlanLine(it), offPlan = true) },
            texts.readyTag.takeIf { log.ready }?.let { ReportLine(it) },
            log.takeIf { it.over.isNotEmpty() }?.let { ReportLine(texts.overLine(it)) },
        ),
    log,
)

internal fun Hours?.covers(time: String) = this == null || LocalDateTime.parse(time).toLocalTime() in this

private fun reportDay(diary: Diary, date: LocalDate, hours: Hours?): ReportDay {
    val texts = diary.texts
    val day = diary.day(date)
    val planned = diary.plan.meals.mapNotNull { meal ->
        val log = day.meals[meal.id]
        when {
            log != null -> mealEntry(texts, log).takeIf { hours.covers(log.time) }

            hours == null || LocalTime.parse(meal.start) in hours ->
                ReportEntry(texts.plan(meal.name), null, EntryState.NOT_LOGGED, listOf(ReportLine(texts.notLogged)))

            else -> null
        }
    }
    val planIds = diary.plan.meals.map { it.id }
    val fromOlderPlan = day.meals.filterKeys { it !in planIds }.values
        .filter { hours.covers(it.time) }.map { mealEntry(texts, it) }
    val extras = day.extras.filter { hours.covers(it.time) }.map {
        val text = listOf(it.text).filter(String::isNotBlank).map { line -> ReportLine(line) }
        ReportEntry(texts.extra(it.kind), texts.time(it.time), EntryState.EXTRA, text)
    }
    // Water, sleep, weight and the note belong to the whole day, so a part of it cannot claim them.
    val totals = listOfNotNull(
        texts.waterTotal(day.waterCups),
        day.sleep.takeIf { it.isNotEmpty() }?.let(texts::sleepLine),
        day.weight?.let(texts::weight),
    ).plus(texts.bellyLines(day.belly)).takeIf { hours == null }.orEmpty()
    val note = day.note.takeIf { it.isNotBlank() && hours == null }?.let(texts::note)
    return ReportDay(texts.day(date), planned + fromOlderPlan + extras, totals, note)
}

private fun summary(diary: Diary, dates: List<LocalDate>, reportDays: List<ReportDay>, hours: Hours?): List<String> {
    val texts = diary.texts
    val days = dates.map(diary::day)
    val logs = reportDays.flatMap { it.entries }.mapNotNull { it.log }
    val market = days.flatMap { it.extras }.count { it.kind == ExtraKind.SUPERMARKET && hours.covers(it.time) }
    val lastWeight = days.mapNotNull { it.weight }.lastOrNull().takeIf { hours == null }
    return listOfNotNull(
        texts.loggedMeals(logs.size),
        texts.count(texts.readyTag, logs.count { it.ready }),
        texts.count(texts.extra(ExtraKind.SUPERMARKET), market),
        lastWeight?.let(texts::lastWeight),
    ) + if (hours == null) bellySummary(diary, dates) else emptyList()
}

/** Counted from the last measure before these days, or else from the first one in them. */
private fun bellySummary(diary: Diary, dates: List<LocalDate>): List<String> {
    val before = diary.lastBelly(dates.first())
    return BellyLine.entries.mapNotNull { line ->
        val measures = dates.mapNotNull { diary.day(it).belly[line] }
        if (measures.isEmpty()) return@mapNotNull null
        diary.texts.bellyOverDays(line, before[line] ?: measures.first(), measures.last())
    }
}

/** Of several days, those before the first entry and after [today] stay out, so the totals are fair. */
fun report(diary: Diary, from: LocalDate, to: LocalDate, today: LocalDate, hours: Hours? = null): Report {
    val texts = diary.texts
    val hoursText = hours?.let { texts.hoursLine(it) }
    if (from == to) return Report(texts.dayTitle, hoursText, emptyList(), listOf(reportDay(diary, from, hours)))
    val start = diary.days.keys.minOrNull()?.let(LocalDate::parse) ?: today
    val dates = generateSequence(maxOf(from, start)) { it.plusDays(1) }.takeWhile { it <= minOf(to, today) }.toList()
    if (dates.isEmpty()) return Report(texts.rangeTitle(from, to), hoursText, listOf(texts.nothingLogged), emptyList())
    val days = dates.map { reportDay(diary, it, hours) }
    return Report(texts.rangeTitle(dates.first(), dates.last()), hoursText, summary(diary, dates, days, hours), days)
}

/** Copied text has no colors, so a red mark stands for the red. */
private const val RED_MARK = "🔴 "

private fun ReportEntry.text(): String = when (state) {
    EntryState.EXTRA -> RED_MARK + title

    EntryState.NOT_LOGGED -> title.replaceFirst(name, "*$name*")

    else -> (
        listOf("*$title*" + if (state == EntryState.COMPLETE) " ✅" else "") +
            details.map { if (it.offPlan) RED_MARK + it.text else it.text }
        ).joinToString("\n")
}

/** The stars make a chat app show the word in bold. */
fun Report.text(): String {
    val head = listOfNotNull("📋 *$title*", hours) + summary
    val parts = days.map { day ->
        (
            listOf("📅 *${day.title}*") + day.entries.map { it.text() } +
                (day.totals + listOfNotNull(day.note)).joinToString("\n")
            )
            .filter { it.isNotBlank() }.joinToString("\n\n")
    }
    return (listOf(head.joinToString("\n")) + parts).joinToString("\n\n──────────\n\n")
}
