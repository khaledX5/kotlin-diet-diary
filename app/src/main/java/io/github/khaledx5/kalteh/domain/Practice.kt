package io.github.khaledx5.kalteh.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.serialization.Serializable

private const val SOON_DAYS = 7L

/** The plan as it was on the day its link or file was made. */
@Serializable
data class PlanVersion(val date: String, val plan: Plan)

/** Someone who follows a plan of this doctor. [days] are only the ones that were shared and imported. */
@Serializable
data class Client(
    val id: String,
    val name: String,
    val start: String,
    val end: String,
    val plan: Plan = emptyPlan,
    val sent: List<PlanVersion> = emptyList(),
    /** Their copy of the plan, with their own meal times. */
    val followed: Plan? = null,
    val days: Map<String, DayLog> = emptyMap(),
    val calories: Map<String, Int> = emptyMap(),
    val activity: Activity = Activity.SITTING,
    val checkupDay: DayOfWeek? = null,
    val importedOn: String? = null,
    /** When the newest imported file was made. */
    val sharedAt: String = "",
)

/** A plan to start from, for anyone. */
@Serializable
data class ReadyPlan(val id: String, val name: String, val plan: Plan = emptyPlan)

/** Everything of the doctor's side, in a file of its own beside the diary. */
@Serializable
data class Practice(
    val doctor: String = "",
    val clients: List<Client> = emptyList(),
    val readyPlans: List<ReadyPlan> = emptyList(),
) {
    fun withClient(client: Client) = copy(clients = clients.filterNot { it.id == client.id } + client)

    fun changeClient(id: String, edit: (Client) -> Client) =
        copy(clients = clients.map { if (it.id == id) edit(it) else it })

    fun withoutClient(id: String) = copy(clients = clients.filterNot { it.id == id })

    fun withReadyPlan(ready: ReadyPlan) = copy(readyPlans = readyPlans.filterNot { it.id == ready.id } + ready)

    fun changeReadyPlan(id: String, edit: (ReadyPlan) -> ReadyPlan) =
        copy(readyPlans = readyPlans.map { if (it.id == id) edit(it) else it })

    fun withoutReadyPlan(id: String) = copy(readyPlans = readyPlans.filterNot { it.id == id })
}

enum class Subscription { NOT_STARTED, ACTIVE, ENDS_SOON, ENDED }

/** The last day is still a day of the subscription. */
fun Client.subscription(today: LocalDate): Subscription {
    val last = LocalDate.parse(end)
    return when {
        last < today -> Subscription.ENDED
        LocalDate.parse(start) > today -> Subscription.NOT_STARTED
        last < today.plusDays(SOON_DAYS) -> Subscription.ENDS_SOON
        else -> Subscription.ACTIVE
    }
}

/** Counts today, so it is 1 on the last day. */
fun Client.daysLeft(today: LocalDate): Int = (ChronoUnit.DAYS.between(today, LocalDate.parse(end)) + 1).toInt()

/** Paid days are never lost: a running subscription goes on from its end, an ended one from today. */
fun Client.renewedEnd(months: Int, today: LocalDate): LocalDate =
    lastDay(maxOf(LocalDate.parse(end).plusDays(1), today), months)

/** A month from the 5th ends on the 4th, because its last day counts too. */
fun lastDay(start: LocalDate, months: Int): LocalDate = start.plusMonths(months.toLong()).minusDays(1)

/** Changes that the client has no link for yet. */
val Client.hasUnsentChanges get() = plan.meals.isNotEmpty() && sent.lastOrNull()?.plan != plan

/** Two links on one day count as one version, the newer. */
fun Client.withSentPlan(today: LocalDate): Client = if (hasUnsentChanges) {
    copy(sent = sent.filterNot { it.date == today.toString() } + PlanVersion(today.toString(), plan))
} else {
    this
}

fun Client.sentPlan(doctor: String, today: LocalDate) = SentPlan(plan, doctor, name, id, today.toString())

/** An older file only fills in the days that are missing, in whatever order the files are imported. */
fun Client.withShared(shared: SharedDays, today: LocalDate): Client {
    if (shared.madeAt < sharedAt) {
        return copy(
            days = (shared.days + days).toSortedMap().toMap(),
            calories = shared.calories + calories,
            importedOn = today.toString(),
        )
    }
    return copy(
        followed = shared.plan.takeIf { it.meals.isNotEmpty() } ?: followed,
        days = (days + shared.days).toSortedMap().toMap(),
        calories = calories + shared.calories,
        activity = shared.activity,
        checkupDay = shared.checkupDay,
        importedOn = today.toString(),
        sharedAt = shared.madeAt,
    )
}

/** The client's days as a diary, so the report and the analysis read them like the user's own. */
fun Client.diary(language: Language) = Diary(
    plan = followed ?: plan,
    days = days,
    checkupDay = checkupDay,
    settings = Settings(language = language, tracking = Tracking.FOOD, activity = activity),
    reminders = emptyList(),
    calories = calories,
)

/** What happened while one version of the plan was in use, from the days that were imported. */
data class PlanResult(
    val from: LocalDate,
    val to: LocalDate,
    val days: Int,
    val completeMeals: Int,
    val plannedMeals: Int,
    val analysis: Analysis,
)

/** One result for each version of the plan that has imported days, the oldest first. */
fun Client.planResults(today: LocalDate): List<PlanResult> {
    val lastDay = days.keys.maxOrNull()?.let(LocalDate::parse) ?: return emptyList()
    val starts = sent.map { LocalDate.parse(it.date) }
    return sent.mapIndexedNotNull { i, version ->
        val from = starts[i]
        val to = starts.getOrNull(i + 1)?.minusDays(1) ?: lastDay
        val logs = days.filterKeys { LocalDate.parse(it) in from..to }.values
        if (logs.isEmpty()) return@mapIndexedNotNull null
        val ids = version.plan.meals.map { it.id }
        PlanResult(
            from,
            minOf(to, lastDay),
            logs.size,
            logs.sumOf { log -> log.meals.count { (id, meal) -> id in ids && meal.complete } },
            logs.size * ids.size,
            analysis(diary(Language.ARABIC).copy(plan = version.plan), from, to, today),
        )
    }
}

/** One food a line, as "name: amount" or "name - amount", which is faster than a dialog for each. */
fun typedFoods(text: String, newId: () -> String): List<Food> = text.lines().mapNotNull { line ->
    val parts = line.trim().split(Regex("\\s*:\\s*|\\s+-\\s+"), limit = 2)
    val name = parts[0].trim()
    if (name.isEmpty()) null else Food(newId(), name, parts.getOrNull(1)?.trim().orEmpty().ifEmpty { "1" })
}
