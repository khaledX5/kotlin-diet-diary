package io.github.khaledx5.kalteh

import android.app.Application
import android.content.Context
import io.github.khaledx5.kalteh.data.AccountSync
import io.github.khaledx5.kalteh.data.DiaryStore
import io.github.khaledx5.kalteh.data.GoogleAccess
import io.github.khaledx5.kalteh.data.JsonFile
import io.github.khaledx5.kalteh.data.Loaded
import io.github.khaledx5.kalteh.data.Repository
import io.github.khaledx5.kalteh.domain.Account
import io.github.khaledx5.kalteh.domain.Place
import io.github.khaledx5.kalteh.domain.Practice
import io.github.khaledx5.kalteh.reminders.ReminderAlarms
import java.io.File

class KaltEhApplication : Application() {
    val alarms by lazy { ReminderAlarms(this) }
    val diaries by lazy {
        val store = DiaryStore(File(filesDir, "diary.json"))
        Repository(store.load(), store::save, alarms::book)
    }

    /** The doctor's side, which most phones never write. */
    val practices by lazy {
        val file = JsonFile(File(filesDir, "practice.json"), Practice.serializer())
        Repository(if (file.exists) file.load(::Practice) else Loaded(Practice()), file::save)
    }

    val accounts by lazy {
        val file = JsonFile(File(filesDir, "account.json"), Account.serializer())
        Repository(if (file.exists) file.load(::Account) else Loaded(Account()), file::save)
    }

    /** Not worth a word to the user when it is damaged: the app then opens on today. */
    val places by lazy {
        val file = JsonFile(File(filesDir, "place.json"), Place.serializer())
        Repository(if (file.exists) file.load(::Place) else Loaded(Place()), file::save)
    }
    val google by lazy { GoogleAccess(this) }
    val sync by lazy { AccountSync(accounts, diaries, practices, { google.open(it) }) }
}

val Context.kaltEh get() = applicationContext as KaltEhApplication
