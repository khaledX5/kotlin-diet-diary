package io.github.khaledx5.kalteh.reminders

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import io.github.khaledx5.kalteh.MainActivity
import io.github.khaledx5.kalteh.R
import io.github.khaledx5.kalteh.domain.Alarm
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Texts
import io.github.khaledx5.kalteh.domain.alarms
import io.github.khaledx5.kalteh.domain.diaryDate
import io.github.khaledx5.kalteh.domain.texts
import java.time.LocalDateTime

const val REMINDER_CHANNEL = "reminders"

/** What the user sees and hears when a reminder rings. */
class ReminderNotices(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    /** Uses the alarm sound and volume, so a phone on silent still rings. */
    fun createChannel(texts: Texts) {
        val channel = NotificationChannel(REMINDER_CHANNEL, texts.reminders, NotificationManager.IMPORTANCE_HIGH)
        val sound = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        channel.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), sound)
        channel.enableVibration(true)
        manager.createNotificationChannel(channel)
    }

    fun show(alarm: Alarm, texts: Texts) {
        createChannel(texts)
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notice = Notification.Builder(context, REMINDER_CHANNEL)
            .setSmallIcon(R.drawable.ic_plan)
            .setContentTitle(alarm.title)
            .setContentText(alarm.text)
            .setCategory(Notification.CATEGORY_REMINDER)
            // Hides it on a locked phone that is set to hide private notifications.
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            // Left alone, Android folds several into one.
            .setGroup(alarm.tag)
            .setContentIntent(open)
            .setAutoCancel(true)
        manager.notify(alarm.tag, 0, notice.build())
    }

    /** A later meal that was logged, or a deleted reminder, takes the notice away. */
    fun clearAnswered(diary: Diary) {
        val today = diaryDate(LocalDateTime.now())
        val waiting = listOf(today.minusDays(1), today).flatMap(diary::alarms).map { it.tag }.toSet()
        manager.activeNotifications.filter { it.tag != null && it.tag !in waiting }.forEach {
            manager.cancel(it.tag, it.id)
        }
    }
}
