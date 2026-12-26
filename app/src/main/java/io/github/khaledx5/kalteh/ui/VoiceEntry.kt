package io.github.khaledx5.kalteh.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.R
import io.github.khaledx5.kalteh.domain.OffPlanFood
import io.github.khaledx5.kalteh.domain.Texts

/** What came of the last recording, to be checked against what was meant. */
data class Heard(val said: String, val foundFood: Boolean, val offPlan: List<OffPlanFood> = emptyList())

/**
 * Listens through the speech app of the phone, so this app needs no microphone permission and never holds a sound.
 * [onGuesses] gets what may have been said, the most likely first.
 */
@Composable
fun VoiceButton(model: AppViewModel, heard: Heard?, modifier: Modifier = Modifier, onGuesses: (List<String>) -> Unit) {
    val texts = LocalTexts.current
    val listen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val guesses = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty()
            .filter { it.isNotBlank() }
        if (result.resultCode == Activity.RESULT_OK && guesses.isNotEmpty()) onGuesses(guesses)
    }
    SunnyButton({
        try {
            listen.launch(speechIntent(texts))
        } catch (_: ActivityNotFoundException) {
            model.tell(texts.noSpeechApp)
        }
    }, modifier, icon = R.drawable.ic_mic) {
        Text(if (heard == null) texts.sayMeal else texts.sayMore)
    }
}

/** [onOffPlan] opens a food that is not in the plan, to choose where it goes. */
@Composable
fun HeardCard(heard: Heard, onOffPlan: (OffPlanFood) -> Unit = {}) {
    val texts = LocalTexts.current
    Section(null, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(texts.heard(heard.said), style = MaterialTheme.typography.titleMedium)
        if (heard.offPlan.isNotEmpty()) {
            Text(texts.heardOffPlan)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                heard.offPlan.forEach { food ->
                    LineButton({ onOffPlan(food) }, icon = R.drawable.ic_add) { Text(food.text) }
                }
            }
            Text(texts.offPlanLeft, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            if (heard.foundFood) texts.checkHeard else texts.heardNoFood,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun speechIntent(texts: Texts) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, texts.speechLanguage)
    .putExtra(RecognizerIntent.EXTRA_PROMPT, texts.speechExample)
