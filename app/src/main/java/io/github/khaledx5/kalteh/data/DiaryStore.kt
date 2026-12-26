package io.github.khaledx5.kalteh.data

import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.migrated
import io.github.khaledx5.kalteh.domain.newDiary
import java.io.File
import java.io.IOException

/** The whole diary in one file. */
class DiaryStore(file: File) {
    private val json = JsonFile(file, Diary.serializer())

    /** Without a file it is a new user, also when the app's data was cleared after an update. */
    fun load(): Loaded<Diary> =
        if (json.exists) json.load(::newDiary).let { it.copy(value = it.value.migrated()) } else Loaded(newDiary())

    @Throws(IOException::class)
    fun save(diary: Diary) = json.save(diary)
}
