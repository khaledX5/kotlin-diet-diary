package io.github.khaledx5.kalteh.data

import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.migrated
import io.github.khaledx5.kalteh.domain.newDiary
import java.io.File
import java.io.IOException

/** The whole diary in one file. */
class DiaryStore(file: File, private val updated: Boolean = false) {
    private val json = JsonFile(file, Diary.serializer())

    fun load(): Loaded<Diary> {
        if (!json.exists) return Loaded(firstDiary())
        return json.load(::newDiary).let { it.copy(value = it.value.migrated()) }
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

    @Throws(IOException::class)
    fun save(diary: Diary) = json.save(diary)
}
