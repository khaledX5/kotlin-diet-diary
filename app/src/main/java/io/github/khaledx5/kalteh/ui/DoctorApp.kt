package io.github.khaledx5.kalteh.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.khaledx5.kalteh.R
import io.github.khaledx5.kalteh.domain.Client
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Practice
import io.github.khaledx5.kalteh.domain.emptyPlan
import java.time.LocalDate

private const val CLIENTS_TAB = 0
private const val READY_TAB = 1

/** The doctor's side: clients, ready plans and settings. */
@Composable
fun DoctorApp(model: AppViewModel) {
    val texts = LocalTexts.current
    val diary by model.diary.collectAsStateWithLifecycle()
    val practice by model.practice.collectAsStateWithLifecycle()
    val incoming by model.incoming.collectAsStateWithLifecycle()
    var today by remember { mutableStateOf(LocalDate.now()) }
    var tab by rememberSaveable { mutableIntStateOf(model.place.coachTab) }
    var clientId by rememberSaveable { mutableStateOf(model.place.clientId) }
    var formId by rememberSaveable { mutableStateOf<String?>(null) }
    var readyId by rememberSaveable { mutableStateOf(model.place.readyId) }
    var mealId by rememberSaveable { mutableStateOf<String?>(null) }
    val snack = rememberMessages(model)
    val pages = rememberSaveableStateHolder()
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        onPauseOrDispose { }
    }

    LaunchedEffect(tab, clientId, readyId) {
        model.keepPlace { it.copy(coachTab = tab, clientId = clientId, readyId = readyId) }
    }

    val arrived = incoming as? Incoming.NewPlan
    val client = practice.clients.find { it.id == clientId }
    val ready = practice.readyPlans.find { it.id == readyId }
    val form = formId
    val meal = mealId
    val pageOpen = arrived != null || client != null || ready != null || form != null
    val openClient = { id: String? ->
        if (id != clientId) model.dropPhoto(PhotoKind.PLAN)
        clientId = id
    }
    val back = {
        when {
            arrived != null -> model.dropIncoming()
            meal != null -> mealId = null
            form != null -> formId = null
            clientId != null -> openClient(null)
            readyId != null -> readyId = null
            else -> tab = CLIENTS_TAB
        }
    }
    BackHandler(pageOpen || tab != CLIENTS_TAB, back)
    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = {
            if (!pageOpen) {
                val tabs = listOf(
                    R.drawable.ic_people to texts.doctor.tabClients,
                    R.drawable.ic_plan to texts.doctor.tabReady,
                    R.drawable.ic_settings to texts.tabSettings,
                )
                TabBar(tabs, tab) { tab = it }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            if (arrived != null) {
                IncomingPlanScreen(emptyPlan, arrived.sent, back, onUse = null)
                return@Box
            }
            // What is being typed on the open page is kept while a plan that arrived is looked at.
            pages.SaveableStateProvider("$clientId/$readyId") {
                when {
                    meal != null && client != null -> PlanMealScreen(client.plan, meal, { edit ->
                        model.changeClient(client.id) { it.copy(plan = edit(it.plan)) }
                    }, back)

                    meal != null && ready != null -> PlanMealScreen(ready.plan, meal, { edit ->
                        model.changePractice { all -> all.changeReadyPlan(ready.id) { it.copy(plan = edit(it.plan)) } }
                    }, back)

                    form != null -> ClientForm(model, practice, form, today, back, {
                        formId = null
                        openClient(null)
                    }) {
                        formId = null
                        openClient(it)
                    }

                    client != null -> ClientScreen(model, practice, client, today, back, { formId = client.id }) {
                        mealId = it
                    }

                    ready != null -> ReadyPlanScreen(model, ready, back) { mealId = it }

                    tab == CLIENTS_TAB -> ClientsScreen(model, practice, today, { formId = newId() }) { openClient(it) }

                    tab == READY_TAB -> ReadyPlansScreen(model, practice) { readyId = it }

                    else -> DoctorSettings(model, diary, practice)
                }
            }
        }
    }
    (incoming as? Incoming.Days)?.let { days ->
        val owner = practice.clients.find { it.id == days.clientId }
        if (owner != null) {
            DaysDialog(owner, days, model::dropIncoming) {
                model.addDays(owner.id, days.shared, today)
                mealId = null
                formId = null
                readyId = null
                openClient(owner.id)
            }
        }
    }
}

/** Says whose days they are first, because days under the wrong name would mislead the doctor. */
@Composable
private fun DaysDialog(client: Client, days: Incoming.Days, onClose: () -> Unit, onAdd: () -> Unit) {
    val texts = LocalTexts.current
    val words = texts.doctor
    val shared = days.shared
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(words.checkDays) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                Text(words.daysFor(client.name), style = MaterialTheme.typography.titleMedium)
                val from = shared.from
                val to = shared.to
                if (from != null && to != null) Text(words.daysIn(from, to, shared.days.size))
                if (shared.clientId != client.id) {
                    val warning = if (shared.client.isBlank()) words.noName else words.otherName(shared.client)
                    Text(warning, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = { MainButton(onAdd) { Text(words.add) } },
        dismissButton = { QuietButton(onClose) { Text(texts.cancel) } },
    )
}

@Composable
private fun DoctorSettings(model: AppViewModel, diary: Diary, practice: Practice) {
    val texts = LocalTexts.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(texts.tabSettings, style = MaterialTheme.typography.headlineMedium)
        Section(texts.doctor.doctorName) {
            var name by rememberSaveable { mutableStateOf(practice.doctor) }
            OutlinedTextField(
                name,
                { typed ->
                    name = typed
                    model.changePractice { it.copy(doctor = typed.trim()) }
                },
                Modifier.fillMaxWidth(),
                placeholder = { Text(texts.doctor.doctorNameHint) },
                singleLine = true,
            )
        }
        AccountSection(model)
        AppSections(diary.settings) { edit -> model.change { it.copy(settings = edit(it.settings)) } }
        AboutSection()
    }
}
