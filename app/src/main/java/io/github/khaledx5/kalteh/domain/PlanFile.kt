package io.github.khaledx5.kalteh.domain

import kotlinx.serialization.Serializable

private const val KIND = "kalt-eh-plan"
private const val VERSION = 1

/** What one phone sends and another reads. Unknown keys are skipped, so more can be added beside the plan later. */
@Serializable
private data class PlanFile(val kind: String, val version: Int, val plan: Plan)

@Serializable
private data class PlanFileHead(val kind: String = "", val version: Int = 0)

fun planFileText(plan: Plan): String = planJson.encodeToString(PlanFile.serializer(), PlanFile(KIND, VERSION, plan))

/** The file comes from outside, so it is checked like a pasted answer. The failure message is shown as it is. */
fun readPlanFile(text: String, texts: Texts): Result<Plan> {
    val head = decoded(PlanFileHead.serializer(), text)
    if (head?.kind != KIND) return planFailure(texts.notPlanFile)
    if (head.version > VERSION) return planFailure(texts.newerPlanFile)
    val file = decoded(PlanFile.serializer(), text) ?: return planFailure(texts.notPlanFile)
    return checkedPlan(file.plan, texts)
}
