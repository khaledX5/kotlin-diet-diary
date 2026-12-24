package io.github.khaledx5.kalteh.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.khaledx5.kalteh.domain.DayLog
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Plan
import io.github.khaledx5.kalteh.domain.planFileText
import io.github.khaledx5.kalteh.domain.readPlanFile
import io.github.khaledx5.kalteh.domain.texts
import io.github.khaledx5.kalteh.domain.withNewPlan
import io.github.khaledx5.kalteh.domain.withPlan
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

private const val MAX_PLAN_BYTES = 1_000_000

/** In a folder that may be shared, in shared_files.xml. */
private const val PLAN_FILE = "plans/diet-plan.json"

/** The paths are the ones that may be shared, in shared_files.xml. */
enum class PhotoKind(val path: String) { PLAN("plan/plan.jpg"), BODY("body/body.jpg") }

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val diaries = app.kaltEh.diaries
    private val _message = MutableStateFlow(diaries.diary.value.texts.damagedFile.takeIf { diaries.wasDamaged })
    private val _photos = MutableStateFlow(
        PhotoKind.entries.filter { photoFile(it).exists() }.associateWith { photoFile(it).lastModified() },
    )
    val diary = diaries.diary
    val message = _message.asStateFlow()

    /** Changes with every new photo, so the screen reloads it. */
    val photos = _photos.asStateFlow()

    init {
        // Also books the reminders again if the phone dropped them.
        app.kaltEh.alarms.book(diary.value)
        viewModelScope.launch { diaries.saveFailed.collect { if (it) tell(diary.value.texts.saveFailed) } }
    }

    fun photoFile(kind: PhotoKind) = File(getApplication<Application>().filesDir, kind.path)

    fun tell(text: String?) = _message.update { text }

    fun change(edit: (Diary) -> Diary) {
        diaries.change(edit)
    }

    fun changeDay(date: LocalDate, edit: (DayLog) -> DayLog) = change { it.withDay(date, edit) }

    fun usePlan(plan: Plan, today: LocalDate) = change { it.withNewPlan(plan, today) }

    /** A change by hand, which is not worth losing the plan before the last new one. */
    fun editPlan(today: LocalDate, edit: (Plan) -> Plan) = change { it.withPlan(edit(it.plan), today) }

    fun readPlan(uri: Uri, onPlan: (Plan) -> Unit) = viewModelScope.launch {
        val texts = diary.value.texts
        val text = withContext(Dispatchers.IO) { readText(uri) }
        readPlanFile(text.orEmpty(), texts).fold(onPlan) { tell(it.message) }
    }

    fun writePlan(onFile: (File) -> Unit) = viewModelScope.launch {
        val file = withContext(Dispatchers.IO) {
            try {
                File(getApplication<Application>().cacheDir, PLAN_FILE).also {
                    it.parentFile?.mkdirs()
                    it.writeText(planFileText(diary.value.plan))
                }
            } catch (_: IOException) {
                null
            }
        }
        if (file == null) tell(diary.value.texts.shareFailed) else onFile(file)
    }

    /** Null for a file that does not open or is far too big to be a plan. */
    private fun readText(uri: Uri): String? = try {
        getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(MAX_PLAN_BYTES + 1)
            var size = 0
            while (size < buffer.size) {
                val read = input.read(buffer, size, buffer.size - size)
                if (read < 0) break
                size += read
            }
            buffer.decodeToString(0, size).takeIf { size <= MAX_PLAN_BYTES }
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IllegalStateException) {
        null
    } catch (_: UnsupportedOperationException) {
        // Other apps serve the file, and some fail in their own ways.
        null
    }

    fun keepPhoto(kind: PhotoKind, uri: Uri) = viewModelScope.launch {
        val photoFile = photoFile(kind)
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
        if (saved) {
            _photos.update { it + (kind to System.currentTimeMillis()) }
        } else {
            tell(diary.value.texts.photoFailed)
        }
    }
}
