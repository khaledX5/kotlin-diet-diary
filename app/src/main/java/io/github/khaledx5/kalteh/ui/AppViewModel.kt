package io.github.khaledx5.kalteh.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.khaledx5.kalteh.data.DiaryStore
import io.github.khaledx5.kalteh.domain.DayLog
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Plan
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
    private val store = DiaryStore(File(app.filesDir, "diary.json"))
    private val loaded = store.load()
    private val _diary = MutableStateFlow(loaded.diary)
    private val _message = MutableStateFlow(
        "ملف التسجيل كان تالف، فبدأت واحد جديد واحتفظت بالقديم.".takeIf { loaded.damaged },
    )
    private val _photo = MutableStateFlow(photoFile.takeIf { it.exists() }?.lastModified())
    val diary = _diary.asStateFlow()
    val message = _message.asStateFlow()

    /** Changes with every new photo, so the screen reloads it. */
    val photo = _photo.asStateFlow()
    val photoFile get() = File(getApplication<Application>().filesDir, "plan/plan.jpg")

    fun tell(text: String?) = _message.update { text }

    fun change(edit: (Diary) -> Diary) {
        _diary.update(edit)
        // The store is synchronized and always writes the newest state, so late writes cannot go back in time.
        viewModelScope.launch(Dispatchers.IO) {
            try {
                synchronized(store) { store.save(_diary.value) }
            } catch (_: IOException) {
                tell("الحفظ مانفعش. اتأكد إن فيه مساحة على الموبايل.")
            }
        }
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
        if (saved) _photo.value = System.currentTimeMillis() else tell("الصورة ماتفتحتش. جرّب صورة تانية.")
    }
}
