package io.github.khaledx5.kalteh.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeParseException
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

private const val KIND = "kalt-eh-days"
private const val VERSION = 1
private const val MAX_DAYS = 400
private val firstDate = LocalDate.of(2000, 1, 1)
private const val MAX_CUPS = 100
private const val MAX_ITEMS = 100
private const val MAX_COUNT = 1000
private val soundNumbers = 0.01..100_000.0
private const val MAX_TEXT = 2000
private val soundWeights = 1.0..500.0
private val soundBodyValues = 0.0..20_000.0

/** Logged days on their way to the doctor. A day in the range with nothing logged is there too, empty. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class SharedDays(
    @EncodeDefault val kind: String = KIND,
    @EncodeDefault val version: Int = VERSION,
    val client: String = "",
    val clientId: String = "",
    val plan: Plan = emptyPlan,
    val days: Map<String, DayLog> = emptyMap(),
    val calories: Map<String, Int> = emptyMap(),
    val activity: Activity = Activity.SITTING,
    val checkupDay: DayOfWeek? = null,
    /** When the file was made, to tell an older one from a newer. */
    val madeAt: String = "",
) {
    val from get() = days.keys.minOrNull()?.let(LocalDate::parse)
    val to get() = days.keys.maxOrNull()?.let(LocalDate::parse)
}

/** Null when nothing was logged in these days. Sleep stays on the phone: the doctor is not shown it. */
fun Diary.sharedDays(from: LocalDate, to: LocalDate, today: LocalDate, now: LocalDateTime): SharedDays? {
    val first = days.keys.minOrNull()?.let(LocalDate::parse) ?: return null
    val dates = generateSequence(maxOf(from, first)) { it.plusDays(1) }.takeWhile { it <= minOf(to, today) }
    val shared = dates.associate { it.toString() to day(it).copy(sleep = emptyList()) }
    if (shared.values.all { it == DayLog() }) return null
    val keys = shared.values.flatMap { it.eaten() }.map { it.key }.toSet()
    return SharedDays(
        client = doctor?.client.orEmpty(),
        clientId = doctor?.clientId.orEmpty(),
        plan = plan,
        days = shared,
        calories = calories.filterKeys { it in keys },
        activity = settings.activity,
        checkupDay = checkupDay,
        madeAt = now.toString(),
    )
}

fun sharedDaysText(shared: SharedDays): String = shortJson.encodeToString(SharedDays.serializer(), shared)

fun isSharedDays(text: String) = decoded(FileHead.serializer(), text)?.kind == KIND

/** Everything in it is checked, because one bad time or date would close the app on every later opening. */
fun readSharedDays(text: String, texts: Texts, today: LocalDate): Result<SharedDays> {
    val head = decoded(FileHead.serializer(), text)
    if (head?.kind != KIND) return failure(texts.doctor.notDaysFile)
    if (head.version > VERSION) return failure(texts.doctor.newerDaysFile)
    val shared = decoded(SharedDays.serializer(), text) ?: return failure(texts.doctor.notDaysFile)
    val fits = shared.days.size in 1..MAX_DAYS &&
        shared.days.all { (day, log) ->
            asDate(day)?.takeIf { it in firstDate..today.plusDays(1) }?.toString() == day &&
                log.isSound()
        }
    if (!fits) return failure(texts.doctor.notDaysFile)
    val plan = if (shared.plan.meals.isEmpty()) {
        emptyPlan
    } else {
        checkedPlan(shared.plan, texts).getOrElse { return Result.failure(it) }
    }
    return Result.success(
        shared.copy(
            client = shortName(shared.client),
            clientId = shortName(shared.clientId),
            plan = plan,
            madeAt = shared.madeAt.takeIf(::isTime).orEmpty(),
            calories = shared.calories.filterValues { it in calorieRange },
        ),
    )
}

private fun isTime(text: String) = try {
    LocalDateTime.parse(text)
    true
} catch (_: DateTimeParseException) {
    false
}

private fun DayLog.isSound(): Boolean {
    val foods = meals.values.flatMap { it.foods }
    val notes = meals.values.flatMap { it.notes }
    val words = listOf(note) + extras.map { it.text } + meals.values.flatMap { listOf(it.mealName, it.other) } +
        foods.flatMap { listOf(it.name, it.amount) } + notes.flatMap { listOf(it.slotName, it.text) }
    return waterCups in 0..MAX_CUPS && (weight == null || weight in soundWeights) &&
        body.values.all { it in soundBodyValues } && belly.values.all { it in bellyRange } && meals.size <= MAX_ITEMS &&
        extras.size <= MAX_ITEMS &&
        foods.size <= MAX_ITEMS && notes.size <= MAX_ITEMS &&
        foods.all { it.count in 1..MAX_COUNT && (it.eaten == null || it.eaten in soundNumbers) } &&
        words.all { it.length <= MAX_TEXT } &&
        meals.values.all { isTime(it.time) } && extras.all { isTime(it.time) }
}
