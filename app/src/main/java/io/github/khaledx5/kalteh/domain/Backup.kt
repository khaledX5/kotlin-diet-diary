package io.github.khaledx5.kalteh.domain

import java.security.MessageDigest
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val BACKUP_KIND = "kalt-eh-backup"
private const val BACKUP_VERSION = 1
private val backupJson = Json { ignoreUnknownKeys = true }

/** Everything the app knows, as one file. Photos stay on the phone. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class Backup(
    val diary: Diary,
    val practice: Practice = Practice(),
    val savedAt: String = "",
    @EncodeDefault val kind: String = BACKUP_KIND,
    @EncodeDefault val version: Int = BACKUP_VERSION,
) {
    /** The same for the same content, whenever it was saved. */
    fun digest(): String = MessageDigest.getInstance("SHA-256")
        .digest(backupText(copy(savedAt = "")).encodeToByteArray())
        .joinToString("") { "%02x".format(it) }
}

fun backupText(backup: Backup): String = backupJson.encodeToString(Backup.serializer(), backup)

/** Null for a file that is cut, is something else, or was made by a newer version of the app. */
fun readBackup(text: String): Backup? = try {
    backupJson.decodeFromString(Backup.serializer(), text)
        .takeIf { it.kind == BACKUP_KIND && it.version <= BACKUP_VERSION }
        ?.let { it.copy(diary = it.diary.migrated()) }
} catch (_: IllegalArgumentException) {
    null
}
