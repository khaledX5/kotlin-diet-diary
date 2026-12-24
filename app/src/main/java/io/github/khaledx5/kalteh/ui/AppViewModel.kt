package io.github.khaledx5.kalteh.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.khaledx5.kalteh.domain.DayLog
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Plan
import io.github.khaledx5.kalteh.domain.texts
import io.github.khaledx5.kalteh.kaltEh
import java.io.File
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val diaries = app.kaltEh.diaries
    private val _message = MutableStateFlow(diaries.diary.value.texts.damagedFile.takeIf { diaries.wasDamaged })
    private val _photo = MutableStateFlow(photoFile.takeIf { it.exists() }?.lastModified())
    val diary = diaries.diary
    val message = _message.asStateFlow()

    /** Changes with every new photo, so the screen reloads it. */
    val photo = _photo.asStateFlow()
    val photoFile get() = File(getApplication<Application>().filesDir, "plan/plan.jpg")

    init {
        // Also books the reminders again if the phone dropped them.
        app.kaltEh.alarms.book(diary.value)
        viewModelScope.launch { diaries.saveFailed.collect { if (it) tell(diary.value.texts.saveFailed) } }
    }

    fun tell(text: String?) = _message.update { text }

    fun change(edit: (Diary) -> Diary) {
        diaries.change(edit)
    }

    fun changeDay(date: LocalDate, edit: (DayLog) -> DayLog) = change { it.withDay(date, edit) }

    fun usePlan(plan: Plan, today: LocalDate) =
        change { it.copy(plan = plan, previousPlan = it.plan, planDate = today.toString()) }

    fun keepPhoto(uri: Uri) = viewModelScope.launch {
        val saved = withContext(Dispatchers.IO) {
            try {
                photoFile.parentFile?.mkdirs()
                val input = getApplication<Application>().contentResolver.openInputStream(uri)
                input?.use { from -> photoFile.outputStream().use(from::copyTo) } != null
            } catch (_: IOException) {
                false
            } catch (_: SecurityException) {
                false
            }
        }
        if (saved) _photo.value = System.currentTimeMillis() else tell(diary.value.texts.photoFailed)
    }
}
