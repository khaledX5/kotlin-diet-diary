package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.domain.Food
import io.github.khaledx5.kalteh.domain.Plan
import io.github.khaledx5.kalteh.domain.Practice
import io.github.khaledx5.kalteh.domain.ReadyPlan
import io.github.khaledx5.kalteh.domain.sampleDay

private const val ADVICE_LINES = 3

private fun adviceLines(text: String) = text.lines().map(String::trim).filter(String::isNotEmpty)

/** Every part of a plan that a doctor writes: its meals, its advice and its rules. */
@Composable
fun PlanEditor(plan: Plan, onPlan: ((Plan) -> Plan) -> Unit, onMeal: (String) -> Unit) {
    val texts = LocalTexts.current
    var editing by remember { mutableStateOf<Pair<FoodPlace, Food>?>(null) }
    if (plan.meals.isNotEmpty()) {
        val sample = remember(plan) { sampleDay(plan) }
        DayPlate(plan.meals, sample, onMeal)
        Text(texts.tapToEdit, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PlanList(plan, onMeal) { place, food -> editing = place to food }
    }
    OutlinedButton({ onMeal(newId()) }, Modifier.fillMaxWidth()) { Text(texts.addPlanMeal) }
    AdviceSection(plan.notes) { notes -> onPlan { it.copy(notes = notes) } }
    RulesSection(plan.rules) { rules -> onPlan { it.copy(rules = rules) } }
    editing?.let { (place, food) ->
        FoodDialog(food, { editing = null }) { changed ->
            onPlan { it.withFood(place, changed) }
            editing = null
        }
    }
}

@Composable
private fun AdviceSection(notes: List<String>, onNotes: (List<String>) -> Unit) {
    val texts = LocalTexts.current
    var typed by rememberSaveable { mutableStateOf(notes.joinToString("\n")) }
    // Another plan may take the place of this one while the page is open.
    LaunchedEffect(notes) { if (adviceLines(typed) != notes) typed = notes.joinToString("\n") }
    Section(texts.planNotes) {
        OutlinedTextField(
            typed,
            {
                typed = it
                onNotes(adviceLines(it))
            },
            Modifier.fillMaxWidth(),
            label = { Text(texts.doctor.adviceHint) },
            minLines = ADVICE_LINES,
        )
    }
}

/** Plans to start from, for anyone. */
@Composable
fun ReadyPlansScreen(model: AppViewModel, practice: Practice, onOpen: (String) -> Unit) {
    val texts = LocalTexts.current
    val words = texts.doctor
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text(words.tabReady, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.headlineMedium) }
        item { Text(words.readyHint) }
        item {
            Button({
                val ready = ReadyPlan(newId(), "")
                model.changePractice { it.withReadyPlan(ready) }
                onOpen(ready.id)
            }, Modifier.fillMaxWidth()) { Text(words.addReady) }
        }
        items(practice.readyPlans, { it.id }) { ready ->
            Card(
                { onOpen(ready.id) },
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(ready.name.ifBlank { words.readyName }, style = MaterialTheme.typography.titleMedium)
                    Text(words.meals(ready.plan.meals.size), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { Text("") }
    }
}

@Composable
fun ReadyPlanScreen(model: AppViewModel, ready: ReadyPlan, onBack: () -> Unit, onMeal: (String) -> Unit) {
    val texts = LocalTexts.current
    val words = texts.doctor
    var name by rememberSaveable { mutableStateOf(ready.name) }
    var deleting by remember { mutableStateOf(false) }
    val change = { edit: (ReadyPlan) -> ReadyPlan -> model.changePractice { it.changeReadyPlan(ready.id, edit) } }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PageHead(words.tabReady, onBack)
        OutlinedTextField(
            name,
            { typed ->
                name = typed
                change { it.copy(name = typed.trim()) }
            },
            Modifier.fillMaxWidth(),
            label = { Text(words.readyName) },
            singleLine = true,
        )
        PlanEditor(ready.plan, { edit -> change { it.copy(plan = edit(it.plan)) } }, onMeal)
        TextButton({ deleting = true }) { Text(words.deleteReady, color = MaterialTheme.colorScheme.tertiary) }
    }
    if (deleting) {
        ConfirmDelete(words.deleteReady, words.deleteReadyHint, { deleting = false }) {
            model.changePractice { it.withoutReadyPlan(ready.id) }
            onBack()
        }
    }
}
