package io.github.khaledx5.kalteh.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.khaledx5.kalteh.data.SyncChoice
import io.github.khaledx5.kalteh.domain.Backup
import io.github.khaledx5.kalteh.domain.SyncProblem

/** Shows Google's own screen when there is one. It sits above all pages, so none that closes can lose the answer. */
@Composable
fun GoogleScreen(model: AppViewModel) {
    val screen by model.googleScreen.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(StartIntentSenderForResult()) { model.signInAnswered(it.data) }
    LaunchedEffect(screen) {
        screen?.let {
            model.googleScreenShown()
            launcher.launch(IntentSenderRequest.Builder(it).build())
        }
    }
}

/** The first screen of a new install. */
@Composable
fun SignInScreen(model: AppViewModel) {
    val words = LocalTexts.current.account
    val sync by model.sync.collectAsStateWithLifecycle()
    val signingIn by model.signingIn.collectAsStateWithLifecycle()
    val busy = sync.busy || signingIn
    PickScreen(model, words.welcome, if (busy) words.working else words.later) {
        PickCard(words.google, words.googleHint, !busy, model::signIn)
        PickCard(words.guest, words.guestHint, !busy, model::stayGuest)
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

/** A question with an answer on each card. */
@Composable
fun PickScreen(model: AppViewModel, title: String, note: String, cards: @Composable () -> Unit) {
    val snack = rememberMessages(model)
    Scaffold(snackbarHost = { SnackbarHost(snack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp, 48.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            cards()
            Text(note, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PickCard(title: String, hint: String, enabled: Boolean = true, onPick: () -> Unit) = Card(
    onPick,
    Modifier.fillMaxWidth(),
    enabled,
    colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainer),
) {
    Column(Modifier.padding(20.dp), Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The account in the settings of both sides of the app. */
@Composable
fun AccountSection(model: AppViewModel) {
    val words = LocalTexts.current.account
    val account by model.account.collectAsStateWithLifecycle()
    val sync by model.sync.collectAsStateWithLifecycle()
    val signingIn by model.signingIn.collectAsStateWithLifecycle()
    val busy = sync.busy || signingIn
    var leaving by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    Section(words.title) {
        sync.problem?.let { Text(words.problem(it), color = MaterialTheme.colorScheme.tertiary) }
        if (!account.signedIn) {
            Text(words.guestHint)
            Button(model::signIn, enabled = !busy) { Text(words.google) }
            Text(words.googleHint, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(account.name, style = MaterialTheme.typography.titleMedium)
            Text(account.email)
            Text(if (account.savedAt.isEmpty()) words.notSaved else words.saved(account.savedAt))
            when {
                sync.choice != null -> {
                    Text(words.saveWaits, color = MaterialTheme.colorScheme.tertiary)
                    Button(model::askAgain) { Text(words.pick) }
                }

                sync.problem == SyncProblem.NO_ACCESS ->
                    Button(model::signIn, enabled = !busy) { Text(words.google) }

                else -> Button(model::saveNow, enabled = !busy) { Text(words.saveNow) }
            }
            Text(words.onlyThisApp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton({ leaving = true }, enabled = !busy) { Text(words.signOut) }
            TextButton({ deleting = true }, enabled = !busy) { Text(words.deleteCopy) }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    if (leaving) {
        ConfirmDialog(words.signOut, words.signOutHint, words.signOut, { leaving = false }, model::signOut)
    }
    if (deleting) {
        ConfirmDialog(
            words.deleteCopy,
            words.deleteHint,
            LocalTexts.current.delete,
            { deleting = false },
            model::deleteCopy,
        )
    }
}

@Composable
private fun ConfirmDialog(title: String, hint: String, yes: String, onClose: () -> Unit, onYes: () -> Unit) =
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = { Text(hint) },
        confirmButton = {
            Button({
                onClose()
                onYes()
            }) { Text(yes) }
        },
        dismissButton = { TextButton(onClose) { Text(LocalTexts.current.cancel) } },
    )

/** Shown over any screen, because nothing is saved until it is answered. */
@Composable
fun TwoCopiesDialog(model: AppViewModel) {
    val sync by model.sync.collectAsStateWithLifecycle()
    val choice = sync.choice?.takeIf(SyncChoice::asking) ?: return
    val diary by model.diary.collectAsStateWithLifecycle()
    val practice by model.practice.collectAsStateWithLifecycle()
    val texts = LocalTexts.current
    val words = texts.account
    AlertDialog(
        onDismissRequest = model::putOff,
        title = { Text(words.twoCopies) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
                Text(words.copy(words.keepPhone, Backup(diary, practice)))
                Text(words.copy(words.keepDrive, choice.backup))
                Text(words.otherIsLost, color = MaterialTheme.colorScheme.tertiary)
                Button({ model.choose(true) }, Modifier.fillMaxWidth(), !sync.busy) { Text(words.keepPhone) }
                Button({ model.choose(false) }, Modifier.fillMaxWidth(), !sync.busy) { Text(words.keepDrive) }
            }
        },
        confirmButton = { TextButton(model::putOff, enabled = !sync.busy) { Text(texts.cancel) } },
    )
}
