package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.domain.Client
import io.github.khaledx5.kalteh.domain.Practice
import io.github.khaledx5.kalteh.domain.Subscription
import io.github.khaledx5.kalteh.domain.hasUnsentChanges
import io.github.khaledx5.kalteh.domain.lastDay
import io.github.khaledx5.kalteh.domain.renewedEnd
import io.github.khaledx5.kalteh.domain.subscription
import java.time.LocalDate

/** Below this a search field is only in the way. */
private const val SEARCH_FROM = 6
private val monthsRange = 1..24
private val usualMonths = listOf(1, 2, 3, 6)

/** Everyone who follows a plan of the doctor; whoever has to renew first comes first. */
@Composable
fun ClientsScreen(
    model: AppViewModel,
    practice: Practice,
    today: LocalDate,
    onAdd: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val words = LocalTexts.current.doctor
    var search by rememberSaveable { mutableStateOf("") }
    val searching = practice.clients.size >= SEARCH_FROM
    val shown = practice.clients.sortedBy { it.end }
        .filter { !searching || it.name.contains(search.trim(), ignoreCase = true) }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(words.clients, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.headlineMedium)
        }
        item { Button(onAdd, Modifier.fillMaxWidth()) { Text(words.addClient) } }
        if (searching) {
            item {
                OutlinedTextField(
                    search,
                    { search = it },
                    Modifier.fillMaxWidth(),
                    label = { Text(words.findClient) },
                    singleLine = true,
                )
            }
        }
        if (shown.isEmpty()) {
            item { Text(if (practice.clients.isEmpty()) words.noClients else words.nobodyFound) }
        }
        items(shown, { it.id }) { ClientCard(model, it, today) { onOpen(it.id) } }
        item { Text("") }
    }
}

@Composable
private fun ClientCard(model: AppViewModel, client: Client, today: LocalDate, onOpen: () -> Unit) {
    val words = LocalTexts.current.doctor
    Card(
        onOpen,
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(4.dp)) {
            NameAndRenewal(model, client, today)
            SubscriptionLines(client, today)
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            when {
                client.plan.meals.isEmpty() -> Text(words.noPlan, color = muted)
                client.hasUnsentChanges -> Text(words.unsent, color = MaterialTheme.colorScheme.tertiary)
                else -> Text(words.lastSent(client.sent.last().date), color = muted)
            }
        }
    }
}

@Composable
fun NameAndRenewal(model: AppViewModel, client: Client, today: LocalDate) {
    val words = LocalTexts.current.doctor
    var renewing by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Text(
            client.name,
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        FilledTonalButton({ renewing = true }) { Text(words.renew) }
    }
    if (renewing) {
        RenewDialog(client, today, { renewing = false }) { end ->
            model.changeClient(client.id) { it.copy(end = end.toString()) }
            renewing = false
        }
    }
}

@Composable
fun SubscriptionLines(client: Client, today: LocalDate) {
    val words = LocalTexts.current.doctor
    val color = when (client.subscription(today)) {
        Subscription.ENDED -> MaterialTheme.colorScheme.error
        Subscription.ENDS_SOON -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.secondary
    }
    Text(words.subscription(client, today), color = color, style = MaterialTheme.typography.titleSmall)
    Text(words.period(client), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun RenewDialog(client: Client, today: LocalDate, onClose: () -> Unit, onRenew: (LocalDate) -> Unit) {
    val texts = LocalTexts.current
    val words = texts.doctor
    var months by rememberSaveable { mutableIntStateOf(1) }
    val end = client.renewedEnd(months, today)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("${words.renew}: ${client.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Stepper(
                    words.renewFor,
                    words.months(months),
                    months > monthsRange.first,
                    months < monthsRange.last,
                ) { months += it }
                Text(words.newEnd(end), style = MaterialTheme.typography.titleSmall)
            }
        },
        confirmButton = { Button({ onRenew(end) }) { Text(words.renew) } },
        dismissButton = { TextButton(onClose) { Text(texts.cancel) } },
    )
}

/** The name and the dates of a new client, or of the one with this [id]. */
@Composable
fun ClientForm(
    model: AppViewModel,
    practice: Practice,
    id: String,
    today: LocalDate,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val texts = LocalTexts.current
    val words = texts.doctor
    val saved = practice.clients.find { it.id == id }
    var name by rememberSaveable { mutableStateOf(saved?.name.orEmpty()) }
    var start by rememberSaveable { mutableStateOf(saved?.let { LocalDate.parse(it.start) } ?: today) }
    var end by rememberSaveable { mutableStateOf(saved?.let { LocalDate.parse(it.end) } ?: lastDay(today, 1)) }
    var deleting by remember { mutableStateOf(false) }
    FormScreen(
        if (saved == null) words.newClient else words.editClient,
        onBack,
        name.isNotBlank() && end > start,
        {
            val changed = (saved ?: Client(id, "", "", "")).let {
                it.copy(name = name.trim(), start = start.toString(), end = end.toString())
            }
            model.changePractice { it.withClient(changed) }
            onSaved(id)
        },
        words.deleteClient.takeIf { saved != null },
        { deleting = true },
    ) {
        Section(words.clientName) {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true)
        }
        Section(null) {
            DateButton(words.starts, start, null, Modifier.fillMaxWidth(), words.date(start)) { start = it }
            DateButton(words.ends, end, null, Modifier.fillMaxWidth(), words.date(end)) { end = it }
            Text(words.length)
            val chosen = usualMonths.indexOfFirst { lastDay(start, it) == end }
            Choices(usualMonths.map(words::months), chosen) { end = lastDay(start, usualMonths[it]) }
            if (end <= start) Text(words.wrongDates, color = MaterialTheme.colorScheme.error)
        }
    }
    if (deleting) {
        ConfirmDelete(words.deleteClient, words.deleteClientHint, { deleting = false }) {
            model.changePractice { it.withoutClient(id) }
            onDeleted()
        }
    }
}

@Composable
fun ConfirmDelete(title: String, hint: String, onClose: () -> Unit, onDelete: () -> Unit) {
    val texts = LocalTexts.current
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = { Text(hint) },
        confirmButton = { Button(onDelete) { Text(texts.delete) } },
        dismissButton = { TextButton(onClose) { Text(texts.cancel) } },
    )
}
