package io.github.khaledx5.kalteh.domain

import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.DataFormatException
import java.util.zip.Deflater
import java.util.zip.Inflater

/** The page in docs/plan. What follows the # stays in the browser: the page's server never sees the plan. */
const val LINK_PAGE = "https://khaledx5.github.io/kotlin-diet-diary/plan/"

/** What the button of that page opens. */
const val APP_LINK = "kalteh://plan/"

private const val MAX_UNPACKED = 1_000_000
private const val BUFFER = 8192
private val carried = Regex("(?:${Regex.escape("$LINK_PAGE#")}|${Regex.escape(APP_LINK)})([A-Za-z0-9_-]+)")

/** The link carries the plan itself, so nothing is stored anywhere and a changed plan needs a new link. */
fun planLink(sent: SentPlan): String = "$LINK_PAGE#" + pack(shortPlanFileText(sent))

/** [text] may be a whole message with the link inside. */
fun readPlanLink(text: String, texts: Texts): Result<SentPlan> {
    val packed = carried.find(text)?.groupValues?.get(1) ?: return failure(texts.noLink)
    val file = unpack(packed) ?: return failure(texts.cutLink)
    return readPlanFile(file, texts)
}

private fun pack(text: String): String {
    val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
    try {
        deflater.setInput(text.encodeToByteArray())
        deflater.finish()
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER)
        while (!deflater.finished()) out.write(buffer, 0, deflater.deflate(buffer))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
    } finally {
        deflater.end()
    }
}

/** Null for a link that was cut, or that would unpack into far more than a plan. */
private fun unpack(packed: String): String? {
    val inflater = Inflater(true)
    return try {
        inflater.setInput(Base64.getUrlDecoder().decode(packed))
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER)
        while (!inflater.finished()) {
            val count = inflater.inflate(buffer)
            if (count == 0 || out.size() + count > MAX_UNPACKED) return null
            out.write(buffer, 0, count)
        }
        out.toByteArray().decodeToString()
    } catch (_: DataFormatException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } finally {
        inflater.end()
    }
}
