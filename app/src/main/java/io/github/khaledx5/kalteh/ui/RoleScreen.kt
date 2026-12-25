package io.github.khaledx5.kalteh.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.github.khaledx5.kalteh.domain.Role

/** The one question of a new install. Nothing changes the answer later, so it has to be confirmed. */
@Composable
fun RoleScreen(model: AppViewModel) {
    val words = LocalTexts.current.doctor
    var chosen by rememberSaveable { mutableStateOf<Role?>(null) }
    PickScreen(model, words.whoAreYou, words.chosenOnce) {
        Role.entries.forEach { role -> PickCard(words.role(role), words.roleHint(role)) { chosen = role } }
    }
    chosen?.let { role ->
        AlertDialog(
            onDismissRequest = { chosen = null },
            title = { Text(words.role(role)) },
            text = { Text(words.chosenOnce) },
            confirmButton = {
                MainButton({ model.change { it.copy(settings = it.settings.copy(role = role)) } }) { Text(words.goOn) }
            },
            dismissButton = { QuietButton({ chosen = null }) { Text(LocalTexts.current.cancel) } },
        )
    }
}
