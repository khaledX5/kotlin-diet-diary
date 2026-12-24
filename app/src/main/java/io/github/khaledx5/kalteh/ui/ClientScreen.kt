package io.github.khaledx5.kalteh.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.domain.Client
import io.github.khaledx5.kalteh.domain.Plan
import io.github.khaledx5.kalteh.domain.Practice
import io.github.khaledx5.kalteh.domain.ReadyPlan
import io.github.khaledx5.kalteh.domain.checkedPlan
import io.github.khaledx5.kalteh.domain.emptyPlan
import io.github.khaledx5.kalteh.domain.hasUnsentChanges
import io.github.khaledx5.kalteh.domain.planChanges
import io.github.khaledx5.kalteh.domain.planFileText
import io.github.khaledx5.kalteh.domain.planLink
import io.github.khaledx5.kalteh.domain.sentPlan
import io.github.khaledx5.kalteh.domain.starterPlan
import io.github.khaledx5.kalteh.domain.withSentPlan
import java.time.LocalDate

private const val NO_WAY = -1
private const val READY = 0
private const val OTHER_CLIENT = 1
private const val PHOTO = 2
private const val WRITTEN = 3

@Composable
fun PageHead(title: String, onBack: () -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
        TextButton(onBack) { Text(LocalTexts.current.back) }
    }

/** One client: the plan to write and send, and what came of it. */
@Composable
fun ClientScreen(
    model: AppViewModel,
    practice: Practice,
    client: Client,
    today: LocalDate,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onMeal: (String) -> Unit,
) {
    val words = LocalTexts.current.doctor
    var part by rememberSaveable { mutableIntStateOf(0) }
    var offer by remember { mutableStateOf<Plan?>(null) }
    val setPlan = { edit: (Plan) -> Plan -> model.changeClient(client.id) { it.copy(plan = edit(it.plan)) } }
    offer?.let { plan ->
        val replaces = words.replacesClientPlan.takeIf { client.plan.meals.isNotEmpty() }
        PlanPreview(plan, words.checkPlanHint, replaces, { offer = null }) {
            setPlan { plan }
            offer = null
        }
        return
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onBack) { Text(LocalTexts.current.back) }
        Section(null) {
            NameAndRenewal(model, client, today)
            SubscriptionLines(client, today)
            TextButton(onEdit) { Text(words.editClient) }
        }
        Choices(listOf(words.plan, words.followUp), part) { part = it }
        if (part == 1) {
            FollowUp(model, client, today)
        } else {
            if (client.plan.meals.isNotEmpty()) SendSection(model, practice, client, today)
            StartSection(model, practice, client, { onMeal(newId()) }) { offer = it }
            PlanEditor(client.plan, setPlan, onMeal)
            if (client.plan.meals.isNotEmpty()) {
                OutlinedButton({
                    model.changePractice {
                        it.withReadyPlan(ReadyPlan(newId(), words.planOf(client.name), client.plan))
                    }
                    model.tell(words.savedAsReady)
                }, Modifier.fillMaxWidth()) { Text(words.saveAsReady) }
            }
        }
    }
}

/** Where a plan can come from, so nobody has to start with an empty page. */
@Composable
private fun StartSection(
    model: AppViewModel,
    practice: Practice,
    client: Client,
    onWrite: () -> Unit,
    onOffer: (Plan) -> Unit,
) {
    val texts = LocalTexts.current
    val words = texts.doctor
    val hasPlan = client.plan.meals.isNotEmpty()
    var way by rememberSaveable { mutableIntStateOf(if (hasPlan) NO_WAY else READY) }
    Section(if (hasPlan) words.startOver else words.startFrom) {
        Choices(words.ways, way) { way = if (it == way) NO_WAY else it }
        when (way) {
            READY -> {
                FilledTonalButton({ onOffer(starterPlan(texts.language)) }) { Text(words.starter) }
                Text(words.starterHint, color = MaterialTheme.colorScheme.onSurfaceVariant)
                practice.readyPlans.filter { it.plan.meals.isNotEmpty() }.forEach { ready ->
                    FilledTonalButton({ onOffer(ready.plan) }) { Text(ready.name.ifBlank { words.readyName }) }
                }
            }

            OTHER_CLIENT -> {
                val others = practice.clients.filter { it.id != client.id && it.plan.meals.isNotEmpty() }
                if (others.isEmpty()) Text(words.noOtherPlans)
                others.forEach { other ->
                    FilledTonalButton({ onOffer(other.plan) }) { Text(words.planOf(other.name)) }
                }
            }

            PHOTO -> PlanFromPhoto(model, emptyPlan) { onOffer(it.plan) }

            WRITTEN -> {
                Text(texts.writeHint)
                Button(onWrite) { Text(texts.addPlanMeal) }
            }
        }
    }
}

@Composable
private fun SendSection(model: AppViewModel, practice: Practice, client: Client, today: LocalDate) {
    val texts = LocalTexts.current
    val words = texts.doctor
    val context = LocalContext.current
    val last = client.sent.lastOrNull()
    val sent = client.sentPlan(practice.doctor, today)
    // The other phone runs the same check, so a plan that it would refuse is not sent.
    val send = { share: () -> Unit ->
        checkedPlan(client.plan, texts).fold({
            model.changeClient(client.id) { it.withSentPlan(today) }
            share()
        }, { model.tell(it.message) })
    }
    Section(words.sendTitle) {
        if (last != null) Text(words.lastSent(last.date), color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (last != null && client.hasUnsentChanges) {
            Text(words.changesSince, style = MaterialTheme.typography.titleSmall)
            remember(last, client.plan) { planChanges(last.plan, client.plan, texts) }.forEach { Text(it) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({
                send {
                    val message = words.message(client.name, practice.doctor, planLink(sent))
                    shareText(context, words.planOf(client.name), message)
                }
            }) { Text(words.sendLink) }
            OutlinedButton({
                send {
                    // A folder for each client, so a slow mail app never reads the plan of the next one.
                    model.writeFile("${client.id}/$PLAN_FILE", { planFileText(sent) }) {
                        shareFiles(context, listOf(it), JSON_MIME, words.planOf(client.name))
                    }
                }
            }) { Text(words.sendFile) }
        }
        Text(words.sendHint, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ImportDays(model: AppViewModel, client: Client) {
    val words = LocalTexts.current.doctor
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { model.readFile(it, client.id) }
    }
    Section(null) {
        Button({ pick.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth()) { Text(words.importDays) }
        client.importedOn?.let { Text(words.imported(it)) }
        Text(words.importHint, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
