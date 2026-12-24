package io.github.khaledx5.kalteh.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.nextAlarmTime
import java.time.LocalDateTime
import java.time.ZoneId

const val EXTRA_AT = "at"

/** Books the next moment of the diary's reminders with the phone. */
class ReminderAlarms(private val context: Context) {
    private val manager = context.getSystemService(AlarmManager::class.java)
    private val notices = ReminderNotices(context)
    private var booked: LocalDateTime? = null

    /** Without the user's permission Android may ring some minutes late. */
    val canBeExact get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()

    fun book(diary: Diary) = book(diary, afterRinging = false)

    @Synchronized
    fun book(diary: Diary, afterRinging: Boolean) {
        notices.clearAnswered(diary)
        val now = LocalDateTime.now()
        // Its moment has come and it is on its way: booking the next one now would swallow it.
        if (!afterRinging && booked?.let { it <= now } == true) return
        val next = diary.nextAlarmTime(now)
        booked = next
        if (next == null) {
            manager.cancel(intent(null))
            return
        }
        val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val intent = intent(next)
        try {
            if (canBeExact) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent)
                return
            }
        } catch (_: SecurityException) {
            // The permission was taken back between the question and the booking.
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent)
    }

    private fun intent(at: LocalDateTime?): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, ReminderReceiver::class.java).setAction(ACTION_RING).putExtra(EXTRA_AT, at?.toString()),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
