package io.github.khaledx5.kalteh.data

import android.util.AtomicFile
import java.io.File
import java.io.IOException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/** What was read, and whether the file was [damaged] and had to be put aside. */
data class Loaded<T>(val value: T, val damaged: Boolean = false)

/** One value in one private JSON file. AtomicFile keeps the old copy if a write is cut short. */
class JsonFile<T>(private val file: File, private val serializer: KSerializer<T>) {
    private val json = Json { ignoreUnknownKeys = true }
    private val atomic = AtomicFile(file)
    val exists get() = file.exists() || File(file.path + ".bak").exists()

    fun load(empty: () -> T): Loaded<T> = try {
        Loaded(json.decodeFromString(serializer, atomic.readFully().decodeToString()))
    } catch (_: IllegalArgumentException) {
        // Never write over a file that cannot be read: keep it aside first.
        file.copyTo(File(file.path + ".damaged-" + System.currentTimeMillis()))
        Loaded(empty(), damaged = true)
    }

    @Synchronized
    @Throws(IOException::class)
    fun save(value: T) {
        val out = atomic.startWrite()
        try {
            out.write(json.encodeToString(serializer, value).encodeToByteArray())
            atomic.finishWrite(out)
        } catch (e: IOException) {
            atomic.failWrite(out)
            throw e
        }
    }
}
