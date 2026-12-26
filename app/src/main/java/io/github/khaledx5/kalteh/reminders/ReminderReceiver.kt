package io.github.khaledx5.kalteh.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.khaledx5.kalteh.domain.alarmsBetween
import io.github.khaledx5.kalteh.domain.texts
import io.github.khaledx5.kalteh.kaltEh
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

const val ACTION_RING = "io.github.khaledx5.kalteh.RING"
private const val MISSED_WHILE_OFF_MINUTES = 60L

/** Rings, and books again after a restart or a clock change. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.kaltEh
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val at = intent.getStringExtra(EXTRA_AT)?.let(LocalDateTime::parse)
                when (intent.action) {
                    ACTION_RING -> ring(context, at)

                    Intent.ACTION_BOOT_COMPLETED ->
                        ring(context, LocalDateTime.now().minusMinutes(MISSED_WHILE_OFF_MINUTES))

                    else -> app.alarms.book(app.diaries.state.value, afterRinging = true)
                }
            } finally {
                pending.finish()
            }
        }
    }

    private fun ring(context: Context, from: LocalDateTime?) {
        val app = context.kaltEh
        val diary = app.diaries.state.value
        val notices = ReminderNotices(context)
        from?.let { diary.alarmsBetween(it, LocalDateTime.now()) }?.forEach { notices.show(it, diary.texts) }
        app.alarms.book(diary, afterRinging = true)
    }
}
