package io.github.khaledx5.kalteh.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
import android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
import android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
import android.provider.Settings.EXTRA_APP_PACKAGE
import android.provider.Settings.EXTRA_CHANNEL_ID
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Reminder
import io.github.khaledx5.kalteh.domain.texts
import io.github.khaledx5.kalteh.kaltEh
import io.github.khaledx5.kalteh.reminders.REMINDER_CHANNEL
import io.github.khaledx5.kalteh.reminders.ReminderNotices
import java.time.LocalTime

private val delayRange = QUARTER_HOUR..12 * 60

@Composable
fun RemindersSection(diary: Diary, onChange: ((Diary) -> Diary) -> Unit, onOpen: (String) -> Unit) {
    val texts = LocalTexts.current
    val context = LocalContext.current
    Section(texts.reminders) {
        AlarmAccess()
        if (diary.settings.tracking.medicine) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(texts.medicineAlarms, Modifier.weight(1f))
                Switch(diary.settings.medicineAlarms, { on ->
                    onChange { it.copy(settings = it.settings.copy(medicineAlarms = on)) }
                })
            }
        }
        diary.reminders.forEach { reminder ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Column(
                    Modifier.weight(1f).clickable(onClickLabel = texts.edit) { onOpen(reminder.id) }
                        .padding(vertical = 6.dp),
                ) {
                    Text(texts.plan(reminder.text), style = MaterialTheme.typography.titleMedium)
                    Text(texts.reminderTime(reminder, diary.plan), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(reminder.on, { on -> onChange { it.withReminder(reminder.copy(on = on)) } })
            }
        }
        OutlinedButton({ onOpen(newId()) }) { Text(texts.addReminder) }
        TextButton({ openSoundSettings(context, diary) }) { Text(texts.reminderSound) }
    }
}

/** Shown only while something keeps the reminders from ringing on time. */
@Composable
fun AlarmAccess() {
    val texts = LocalTexts.current
    val context = LocalContext.current
    val app = context.kaltEh
    val manager = context.getSystemService(NotificationManager::class.java)
    var allowed by remember { mutableStateOf(manager.areNotificationsEnabled()) }
    var exact by remember { mutableStateOf(app.alarms.canBeExact) }
    // Both can be changed in the phone's settings while the app waits behind them.
    LifecycleResumeEffect(Unit) {
        allowed = manager.areNotificationsEnabled()
        exact = app.alarms.canBeExact
        onPauseOrDispose { }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted
        // Android stops asking after a second refusal; its settings page still works.
        if (!granted) context.startActivity(notificationSettings(context))
    }
    if (!allowed) {
        Text(texts.remindersBlocked, color = MaterialTheme.colorScheme.tertiary)
        Button({
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                context.startActivity(notificationSettings(context))
            }
        }) { Text(texts.allowReminders) }
    } else if (!exact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Text(texts.mayRingLate, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FilledTonalButton({
            val page = Intent(ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri())
            context.startActivity(page)
        }) { Text(texts.ringOnTime) }
    }
}

private fun notificationSettings(context: Context) =
    Intent(ACTION_APP_NOTIFICATION_SETTINGS).putExtra(EXTRA_APP_PACKAGE, context.packageName)

private fun openSoundSettings(context: Context, diary: Diary) {
    ReminderNotices(context).createChannel(diary.texts)
    context.startActivity(
        Intent(ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(EXTRA_CHANNEL_ID, REMINDER_CHANNEL),
    )
}

@Composable
fun ReminderScreen(model: AppViewModel, diary: Diary, id: String, onDone: () -> Unit) {
    val texts = LocalTexts.current
    val saved = diary.reminders.find { it.id == id }
    val meals = diary.plan.meals
    val canFollowMeal = diary.settings.tracking.food && meals.isNotEmpty()
    var draft by remember { mutableStateOf(saved?.copy(text = texts.plan(saved.text)) ?: Reminder(id, "")) }
    FormScreen(
        if (saved == null) texts.newReminder else texts.plan(saved.text),
        onDone,
        draft.text.isNotBlank(),
        {
            model.change { it.withReminder(draft.copy(text = draft.text.trim())) }
            onDone()
        },
        texts.deleteReminder.takeIf { saved != null },
        {
            model.change { it.copy(reminders = it.reminders.filterNot { old -> old.id == id }) }
            onDone()
        },
    ) {
        Section(null) {
            AlarmAccess()
            OutlinedTextField(
                draft.text,
                { draft = draft.copy(text = it) },
                Modifier.fillMaxWidth(),
                label = { Text(texts.reminderText) },
                singleLine = true,
            )
            if (canFollowMeal) {
                Choices(listOf(texts.atFixedTime, texts.afterAMeal), if (draft.afterMeal == null) 0 else 1) {
                    draft = draft.copy(afterMeal = if (it == 0) null else meals.first().id)
                }
            }
        }
        if (draft.afterMeal == null) {
            Section(texts.doseTimes) {
                TimeStepper(texts.ringsAt, LocalTime.parse(draft.time)) { draft = draft.copy(time = it.toString()) }
                DaysPicker(draft.days) { draft = draft.copy(days = it) }
            }
        } else {
            Section(texts.afterWhichMeal) {
                Choices(meals.map { texts.plan(it.name) }, meals.indexOfFirst { it.id == draft.afterMeal }) {
                    draft = draft.copy(afterMeal = meals[it].id)
                }
                Stepper(
                    texts.afterHowLong,
                    texts.duration(draft.minutes),
                    draft.minutes > delayRange.first,
                    draft.minutes < delayRange.last,
                ) { draft = draft.copy(minutes = (draft.minutes + it * QUARTER_HOUR).coerceIn(delayRange)) }
                Text(texts.afterMealHint, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun Diary.withReminder(reminder: Reminder) = copy(
    reminders = if (reminders.any { it.id == reminder.id }) {
        reminders.map { if (it.id == reminder.id) reminder else it }
    } else {
        reminders + reminder
    },
)
