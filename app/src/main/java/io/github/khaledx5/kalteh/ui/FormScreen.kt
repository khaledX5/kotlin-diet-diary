package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek

/** The week as it is read in Egypt, starting on Saturday. */
val weekDays = List(DayOfWeek.entries.size) { DayOfWeek.SATURDAY.plus(it.toLong()) }

/** A full page for adding or changing one thing: its parts scroll, and saving stays in reach. */
@Composable
fun FormScreen(
    title: String,
    onBack: () -> Unit,
    canSave: Boolean,
    onSave: () -> Unit,
    deleteText: String? = null,
    onDelete: () -> Unit = {},
    saveText: String = LocalTexts.current.save,
    cancelText: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val texts = LocalTexts.current
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
                if (cancelText == null) TextButton(onBack) { Text(texts.back) }
            }
            content()
            deleteText?.let { TextButton(onDelete) { Text(it, color = MaterialTheme.colorScheme.tertiary) } }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 8.dp) {
            Row(Modifier.fillMaxWidth().padding(16.dp, 10.dp), Arrangement.spacedBy(8.dp)) {
                cancelText?.let { OutlinedButton(onBack, Modifier.weight(1f)) { Text(it) } }
                Button(onSave, Modifier.weight(1f), enabled = canSave) { Text(saveText) }
            }
        }
    }
}

/** No chosen day means every day. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DaysPicker(days: Set<DayOfWeek>, onDays: (Set<DayOfWeek>) -> Unit) {
    val texts = LocalTexts.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(days.isEmpty(), { onDays(emptySet()) }, { Text(texts.everyDay) })
        weekDays.forEach { day ->
            FilterChip(day in days, { onDays(if (day in days) days - day else days + day) }, {
                Text(texts.weekDay(day))
            })
        }
    }
}
