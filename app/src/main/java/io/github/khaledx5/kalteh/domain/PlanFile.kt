package io.github.khaledx5.kalteh.domain

import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlinx.serialization.Serializable

private const val KIND = "kalt-eh-plan"
private const val VERSION = 1
private const val MAX_NAME = 100

/** What one phone sends and another reads. Unknown keys are skipped, so more can be added beside the plan later. */
@Serializable
private data class PlanFile(
    val kind: String,
    val version: Int,
    val plan: Plan,
    val doctor: String = "",
    val client: String = "",
    val clientId: String = "",
    val date: String = "",
)

@Serializable
internal data class FileHead(val kind: String = "", val version: Int = 0)

/** A plan and, when a doctor made it, who sent it to whom. [clientId] comes back with the days that are shared. */
data class SentPlan(
    val plan: Plan,
    val doctor: String = "",
    val client: String = "",
    val clientId: String = "",
    val date: String = "",
)

private fun SentPlan.file() = PlanFile(KIND, VERSION, plan, doctor, client, clientId, date)

fun planFileText(sent: SentPlan): String = planJson.encodeToString(PlanFile.serializer(), sent.file())

/** The same without what can be left out, because it has to fit in a link. */
internal fun shortPlanFileText(sent: SentPlan): String = shortJson.encodeToString(PlanFile.serializer(), sent.file())

internal fun asDate(text: String): LocalDate? = try {
    LocalDate.parse(text)
} catch (_: DateTimeParseException) {
    null
}

internal fun shortName(name: String) = name.trim().take(MAX_NAME)

/** The file comes from outside, so it is checked like a pasted answer. The failure message is shown as it is. */
fun readPlanFile(text: String, texts: Texts): Result<SentPlan> {
    val head = decoded(FileHead.serializer(), text)
    if (head?.kind != KIND) return failure(texts.notPlanFile)
    if (head.version > VERSION) return failure(texts.newerPlanFile)
    val file = decoded(PlanFile.serializer(), text) ?: return failure(texts.notPlanFile)
    return checkedPlan(file.plan, texts).map {
        SentPlan(
            it.imported(),
            shortName(file.doctor),
            shortName(file.client),
            shortName(file.clientId),
            asDate(file.date)?.toString().orEmpty(),
        )
    }
}
