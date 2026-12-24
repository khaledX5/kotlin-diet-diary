package io.github.khaledx5.kalteh

import android.app.Application
import android.content.Context
import io.github.khaledx5.kalteh.data.DiaryRepository
import io.github.khaledx5.kalteh.reminders.ReminderAlarms
import java.io.File

class KaltEhApplication : Application() {
    val alarms by lazy { ReminderAlarms(this) }
    val diaries by lazy { DiaryRepository(File(filesDir, "diary.json"), wasUpdated(), alarms::book) }

    private fun wasUpdated() = packageManager.getPackageInfo(packageName, 0).run { firstInstallTime != lastUpdateTime }
}

val Context.kaltEh get() = applicationContext as KaltEhApplication
