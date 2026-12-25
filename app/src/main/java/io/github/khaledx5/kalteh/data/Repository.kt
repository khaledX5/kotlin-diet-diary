package io.github.khaledx5.kalteh.data

import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The one copy of a value in the process: the screens and the reminders change the same one. */
class Repository<T>(
    loaded: Loaded<T>,
    private val save: (T) -> Unit,
    private val onChange: (T) -> Unit = {},
    /** What always has to hold, for the loaded value and after every change. */
    private val rule: (T) -> T = { it },
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val _state = MutableStateFlow(rule(loaded.value))
    private val _saveFailed = MutableStateFlow(false)
    val state = _state.asStateFlow()
    val wasDamaged = loaded.damaged

    /** True from a failed save until the next good one. */
    val saveFailed = _saveFailed.asStateFlow()

    /** The returned job ends when the change is on the disk. */
    fun change(edit: (T) -> T): Job {
        _state.update { rule(edit(it)) }
        return scope.launch {
            // Always writes the newest state, so late writes cannot go back in time.
            synchronized(lock) {
                _saveFailed.value = try {
                    save(_state.value)
                    false
                } catch (_: IOException) {
                    true
                }
                onChange(_state.value)
            }
        }
    }
}
