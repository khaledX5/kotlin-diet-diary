package io.github.khaledx5.kalteh.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.IOException

/** A year of days with every meal stays below this. */
private const val MAX_BYTES = 4_000_000

/** The folder that may be shared, in shared_files.xml. */
private const val SENT_FOLDER = "plans"

/** Null for a file that does not open or is far too big to come from this app. */
fun Context.readSmallFile(uri: Uri): String? = try {
    contentResolver.openInputStream(uri)?.use { input ->
        val buffer = ByteArray(MAX_BYTES + 1)
        var size = 0
        while (size < buffer.size) {
            val read = input.read(buffer, size, buffer.size - size)
            if (read < 0) break
            size += read
        }
        buffer.decodeToString(0, size).takeIf { size <= MAX_BYTES }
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

/** Null when there is no space for it. */
fun Context.writeSentFile(name: String, text: String): File? = try {
    File(cacheDir, "$SENT_FOLDER/$name").also {
        it.parentFile?.mkdirs()
        it.writeText(text)
    }
} catch (_: IOException) {
    null
}
