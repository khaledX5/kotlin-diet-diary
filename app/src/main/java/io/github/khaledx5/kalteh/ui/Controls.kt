package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.domain.Texts
import io.github.khaledx5.kalteh.domain.stepped
import io.github.khaledx5.kalteh.domain.typedNumber
import java.time.LocalTime
import java.util.UUID

const val QUARTER_HOUR = 15

/** One amount with − and + around it. Tapping the amount itself is for typing it, where that is possible. */
@Composable
fun Stepper(
    name: String,
    value: String,
    canLower: Boolean = true,
    canRaise: Boolean = true,
    onValueClick: (() -> Unit)? = null,
    hint: String? = null,
    onStep: (Int) -> Unit,
) {
    val texts = LocalTexts.current
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name)
            hint?.let {
                Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        StepButton("−", texts.less(name), canLower) { onStep(-1) }
        Text(
            value,
            Modifier.widthIn(min = 72.dp, max = 132.dp).semantics { contentDescription = "$name: $value" }
                .then(if (onValueClick == null) Modifier else Modifier.clickable(onClick = onValueClick)),
            color = if (onValueClick == null) Color.Unspecified else MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
        )
        StepButton("+", texts.more(name), canRaise) { onStep(1) }
    }
}

@Composable
fun CountStepper(name: String, value: Int, range: IntRange, onValue: (Int) -> Unit) =
    Stepper(name, value.toString(), value > range.first, value < range.last) { onValue(value + it) }

@Composable
fun StepButton(
    sign: String,
    label: String,
    enabled: Boolean = true,
    container: Color = MaterialTheme.colorScheme.secondaryContainer,
    onClick: () -> Unit,
) {
    val colors = IconButtonDefaults.filledTonalIconButtonColors(container)
    val touch = remember { MutableInteractionSource() }
    FilledTonalIconButton(
        onClick,
        Modifier.bouncy(touch),
        enabled,
        RoundedCornerShape(14.dp),
        colors,
        interactionSource = touch,
    ) {
        Text(
            sign,
            Modifier.clearAndSetSemantics { contentDescription = label },
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

/** A time that moves by [step] minutes, or is typed after tapping it. */
@Composable
fun TimeStepper(name: String, time: LocalTime, step: Int = QUARTER_HOUR, onTime: (LocalTime) -> Unit) {
    val texts = LocalTexts.current
    var typing by remember { mutableStateOf(false) }
    Stepper(name, texts.clock(time), onValueClick = { typing = true }) { onTime(time.plusMinutes(it * step.toLong())) }
    if (typing) {
        TimeDialog(name, time, { typing = false }) {
            onTime(it)
            typing = false
        }
    }
}

/**
 * A measured number: typed, or moved by [step]. An empty one starts from [start]. What is typed outside [range] does
 * not reach [onValue], only [onValid].
 */
@Composable
fun NumberStepper(
    name: String,
    value: Double?,
    start: Double,
    step: Double,
    range: ClosedFloatingPointRange<Double>,
    onValid: (Boolean) -> Unit = {},
    label: String = name,
    onValue: (Double?) -> Unit,
) {
    val texts = LocalTexts.current
    var typed by remember { mutableStateOf(value?.let(Texts::number).orEmpty()) }
    LaunchedEffect(value) { if (typedNumber(typed) != value) typed = value?.let(Texts::number).orEmpty() }
    val move = { by: Int ->
        onValid(true)
        onValue(if (value == null) start else stepped(value, by * step, range))
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        StepButton("−", texts.less(name), value == null || value > range.start) { move(-1) }
        OutlinedTextField(
            typed,
            {
                typed = it
                val number = typedNumber(it)?.takeIf(range::contains)
                onValid(number != null || it.isBlank())
                if (number != null || it.isBlank()) onValue(number)
            },
            Modifier.weight(1f),
            label = { Text(label) },
            isError = typed.isNotBlank() && typedNumber(typed)?.let(range::contains) != true,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        StepButton("+", texts.more(name), value == null || value < range.endInclusive) { move(1) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(title: String, start: LocalTime, onClose: () -> Unit, onPick: (LocalTime) -> Unit) {
    val texts = LocalTexts.current
    val state = rememberTimePickerState(start.hour, start.minute, is24Hour = false)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = { InAppLanguage { TimeInput(state) } },
        confirmButton = { MainButton({ onPick(LocalTime.of(state.hour, state.minute)) }) { Text(texts.ok) } },
        dismissButton = { QuietButton(onClose) { Text(texts.cancel) } },
    )
}

fun newId(): String = UUID.randomUUID().toString()
