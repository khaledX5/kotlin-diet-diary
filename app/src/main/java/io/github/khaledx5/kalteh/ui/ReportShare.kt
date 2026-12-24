package io.github.khaledx5.kalteh.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withScale
import io.github.khaledx5.kalteh.domain.Report
import io.github.khaledx5.kalteh.domain.Texts
import java.io.File
import java.io.IOException

private const val A4_WIDTH = 595
private const val A4_HEIGHT = 842

/** A week fits in one picture; more days continue in the next one. */
private const val PICTURE_MAX_HEIGHT = 6000

enum class ReportFormat(val mime: String) { PICTURE("image/png"), PDF("application/pdf") }

/** Writes the report into the cache in place of the one before it. Slow: call it away from the main thread. */
fun writeReport(context: Context, report: Report, texts: Texts, format: ReportFormat): List<File> {
    val folder = File(context.cacheDir, "reports")
    folder.deleteRecursively()
    if (!folder.mkdirs()) throw IOException("cannot create $folder")
    val painter = ReportPainter(context, texts)
    return when (format) {
        ReportFormat.PICTURE -> writePictures(painter, report, folder)
        ReportFormat.PDF -> listOf(writePdf(painter, report, File(folder, "diet-report.pdf")))
    }
}

private fun writePictures(painter: ReportPainter, report: Report, folder: File) =
    painter.pages(report, PICTURE_MAX_HEIGHT, fixed = false).mapIndexed { i, page ->
        val bitmap = createBitmap(PAGE_WIDTH, page.height)
        try {
            page.draw(Canvas(bitmap))
            File(folder, "diet-report-${i + 1}.png").also { file ->
                val written = file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                if (!written) throw IOException("cannot write $file")
            }
        } finally {
            bitmap.recycle()
        }
    }

private fun writePdf(painter: ReportPainter, report: Report, file: File): File {
    val scale = A4_WIDTH.toFloat() / PAGE_WIDTH
    val document = PdfDocument()
    try {
        painter.pages(report, (A4_HEIGHT / scale).toInt(), fixed = true).forEachIndexed { i, content ->
            val page = document.startPage(PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, i + 1).create())
            page.canvas.withScale(scale, scale) { content.draw(this) }
            document.finishPage(page)
        }
        file.outputStream().use(document::writeTo)
    } finally {
        document.close()
    }
    return file
}

fun shareFiles(context: Context, files: List<File>, mime: String, title: String) {
    val uris = files.map { FileProvider.getUriForFile(context, "${context.packageName}.files", it) }
    val send = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.single())
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
    }
    send.setType(mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, uris.first()).apply {
        uris.drop(1).forEach { addItem(ClipData.Item(it)) }
    }
    context.startActivity(Intent.createChooser(send, title))
}

/** Any chat or mail app can take it; [subject] is for mail. */
fun shareText(context: Context, subject: String, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain")
        .putExtra(Intent.EXTRA_SUBJECT, subject).putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, subject))
}

fun copyText(context: Context, title: String, text: String) =
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(title, text))
