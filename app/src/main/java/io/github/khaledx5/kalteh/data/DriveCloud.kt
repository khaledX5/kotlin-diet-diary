package io.github.khaledx5.kalteh.data

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val FILE_NAME = "kalt-eh.json"
private const val JSON_TYPE = "application/json; charset=UTF-8"
private const val COPY_FIELDS = "id,modifiedTime"
private const val TIMEOUT_MS = 20_000
private const val MAX_COPY_BYTES = 30_000_000

/** The hidden folder that Google Drive keeps for this app alone. The app cannot see any other file of the user. */
class DriveCloud(private val token: String, private val host: String = "https://www.googleapis.com") : Cloud {

    override fun user(): Cloud.User = call("GET", "/drive/v3/about?fields=user").pick {
        val user = it["user"]?.jsonObject ?: throw badAnswer()
        val email = user.text("emailAddress")
        Cloud.User(email, user["displayName"]?.jsonPrimitive?.content ?: email)
    }

    override fun find(): Cloud.Copy? {
        val name = URLEncoder.encode("name = '$FILE_NAME' and trashed = false", "UTF-8")
        val path = "/drive/v3/files?spaces=appDataFolder&orderBy=modifiedTime%20desc&fields=files($COPY_FIELDS)&q=$name"
        return call("GET", path).pick {
            val files = it["files"]?.jsonArray ?: throw badAnswer()
            files.firstOrNull()?.jsonObject?.asCopy()
        }
    }

    override fun read(copy: Cloud.Copy) = call("GET", "/drive/v3/files/${copy.id}?alt=media")

    override fun write(old: Cloud.Copy?, text: String): Cloud.Copy {
        if (old != null) {
            val path = "/upload/drive/v3/files/${old.id}?uploadType=media&fields=$COPY_FIELDS"
            return call("PATCH", path, JSON_TYPE, text).pick { it.asCopy() }
        }
        val edge = UUID.randomUUID().toString()
        val about = """{"name":"$FILE_NAME","parents":["appDataFolder"]}"""
        val body =
            listOf(about, text).joinToString("") { "--$edge\r\nContent-Type: $JSON_TYPE\r\n\r\n$it\r\n" } + "--$edge--"
        val path = "/upload/drive/v3/files?uploadType=multipart&fields=$COPY_FIELDS"
        return call("POST", path, "multipart/related; boundary=$edge", body).pick { it.asCopy() }
    }

    override fun delete(copy: Cloud.Copy) {
        call("DELETE", "/drive/v3/files/${copy.id}")
    }

    private fun call(method: String, path: String, type: String? = null, body: String? = null): String {
        val connection = URL(host + path).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            // HttpURLConnection has no PATCH of its own, and Google reads it from the header.
            connection.requestMethod = if (method == "PATCH") "POST" else method
            if (method == "PATCH") connection.setRequestProperty("X-HTTP-Method-Override", method)
            connection.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                val bytes = body.encodeToByteArray()
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", type)
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { it.write(bytes) }
            }
            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_UNAUTHORIZED) throw AccessEnded()
            if (code !in 200..299) throw IOException("Google Drive answered $code")
            return connection.inputStream.use { it.readUpTo(MAX_COPY_BYTES) }
        } finally {
            connection.disconnect()
        }
    }
}

private fun InputStream.readUpTo(limit: Int): String {
    val all = ByteArrayOutputStream()
    val part = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val read = read(part)
        if (read < 0) return all.toByteArray().decodeToString()
        all.write(part, 0, read)
        if (all.size() > limit) throw IOException("The answer is too long")
    }
}

private fun badAnswer() = IOException("Google Drive sent an answer the app cannot read")

private fun <T> String.pick(from: (JsonObject) -> T): T = try {
    from(Json.parseToJsonElement(this).jsonObject)
} catch (_: IllegalArgumentException) {
    throw badAnswer()
}

private fun JsonObject.text(key: String) = this[key]?.jsonPrimitive?.content ?: throw badAnswer()

private fun JsonObject.asCopy() = Cloud.Copy(text("id"), text("modifiedTime"))
