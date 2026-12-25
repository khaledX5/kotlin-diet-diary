package io.github.khaledx5.kalteh.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.github.khaledx5.kalteh.domain.Meal
import io.github.khaledx5.kalteh.domain.Plan
import io.github.khaledx5.kalteh.domain.SentPlan
import io.github.khaledx5.kalteh.domain.addedByHand
import io.github.khaledx5.kalteh.domain.planChanges
import io.github.khaledx5.kalteh.domain.ruleLines
import io.github.khaledx5.kalteh.domain.sampleDay
import io.github.khaledx5.kalteh.domain.withAddedByHand

/** A plan from a link or a file, beside the one in use. Without [onUse] it is only a look at it. */
@Composable
fun IncomingPlanScreen(current: Plan, sent: SentPlan, onDrop: () -> Unit, onUse: (() -> Unit)?) {
    val texts = LocalTexts.current
    val words = texts.doctor
    val plan = remember(current, sent) { sent.plan.withAddedByHand(current) }
    val sample = remember(sent) { sampleDay(plan) }
    BackHandler(onBack = onDrop)
    FormScreen(
        words.planArrived,
        onDrop,
        canSave = true,
        onSave = onUse ?: onDrop,
        saveText = if (onUse == null) texts.back else words.usePlan,
        cancelText = words.dropPlan.takeIf { onUse != null },
    ) {
        val to = words.to(sent.client, sent.date)
        if (sent.doctor.isNotBlank() || to.isNotBlank()) {
            Section(null) {
                if (sent.doctor.isNotBlank()) {
                    Text(words.from(sent.doctor), style = MaterialTheme.typography.titleMedium)
                }
                if (to.isNotBlank()) Text(to)
            }
        }
        if (onUse == null) {
            Text(words.doctorLooks)
        } else if (current.meals.isNotEmpty()) {
            KeptByHand(current.addedByHand(texts))
            ChangesSection(current, plan, isAllNew = sent.plan.meals.none { it.id in current.meals.map(Meal::id) })
        }
        DayPlate(plan.meals, sample, onMeal = null)
        PlanNotes(plan.notes)
        PlanList(plan, onMeal = null, onFood = null)
        Section(texts.rules) { ruleLines(plan.rules, texts).values.forEach { Text(it) } }
    }
}

@Composable
private fun ChangesSection(current: Plan, new: Plan, isAllNew: Boolean) {
    val texts = LocalTexts.current
    val words = texts.doctor
    val changes = remember(current, new) { planChanges(current, new, texts) }
    Section(words.whatChanged) {
        when {
            changes.isEmpty() -> Text(words.samePlan)

            // Two plans of different origin differ in every line, which tells nothing.
            isAllNew -> Text(words.allNew)

            else -> changes.forEach { Text(it) }
        }
        Text(words.logsStay, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
