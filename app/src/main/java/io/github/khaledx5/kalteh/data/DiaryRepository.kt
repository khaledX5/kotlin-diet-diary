package io.github.khaledx5.kalteh.data

import io.github.khaledx5.kalteh.domain.Diary
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The one diary of the process: the screens and the reminders change the same copy. */
class DiaryRepository(file: File, updated: Boolean, private val onChange: (Diary) -> Unit) {
    private val store = DiaryStore(file, updated)
    private val loaded = store.load()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _diary = MutableStateFlow(loaded.diary)
    private val _saveFailed = MutableStateFlow(false)
    val diary = _diary.asStateFlow()
    val wasDamaged = loaded.damaged

    /** True from a failed save until the next good one. */
    val saveFailed = _saveFailed.asStateFlow()

    /** The returned job ends when the change is on the disk. */
    fun change(edit: (Diary) -> Diary): Job {
        _diary.update(edit)
        return scope.launch {
            // Always writes the newest state, so late writes cannot go back in time.
            synchronized(store) {
                _saveFailed.value = try {
                    store.save(_diary.value)
                    false
                } catch (_: IOException) {
                    true
                }
                onChange(_diary.value)
            }
        }
    }
}
