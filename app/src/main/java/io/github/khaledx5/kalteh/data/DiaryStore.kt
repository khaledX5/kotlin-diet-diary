package io.github.khaledx5.kalteh.data

import android.util.AtomicFile
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.migrated
import io.github.khaledx5.kalteh.domain.newDiary
import java.io.File
import java.io.IOException
import kotlinx.serialization.json.Json

/** The whole diary in one private JSON file. AtomicFile keeps the old copy if a write is cut short. */
class DiaryStore(private val file: File, private val updated: Boolean = false) {
    private val json = Json { ignoreUnknownKeys = true }
    private val atomic = AtomicFile(file)

    data class Loaded(val diary: Diary, val damaged: Boolean)

    fun load(): Loaded {
        if (!file.exists() && !File(file.path + ".bak").exists()) return Loaded(firstDiary(), false)
        return try {
            Loaded(json.decodeFromString(Diary.serializer(), atomic.readFully().decodeToString()).migrated(), false)
        } catch (_: IllegalArgumentException) {
            // Never write over a file that cannot be read: keep it aside first.
            file.copyTo(File(file.path + ".damaged-" + System.currentTimeMillis()))
            Loaded(newDiary(), true)
        }
    }

    /**
     * Versions up to 1.7.1 wrote no file until something was logged, but showed the built-in plan. This one writes it
     * at once, so an update without a file can only come from them, and keeps that plan.
     */
    private fun firstDiary(): Diary {
        val diary = if (updated) Diary().migrated() else newDiary()
        try {
            save(diary)
        } catch (_: IOException) {
            // The next change saves it again, and tells the user if that fails too.
        }
        return diary
    }

    @Synchronized
    @Throws(IOException::class)
    fun save(diary: Diary) {
        val out = atomic.startWrite()
        try {
            out.write(json.encodeToString(Diary.serializer(), diary).encodeToByteArray())
            atomic.finishWrite(out)
        } catch (e: IOException) {
            atomic.failWrite(out)
            throw e
        }
    }
}
