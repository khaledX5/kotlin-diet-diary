package io.github.khaledx5.kalteh.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.khaledx5.kalteh.R
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val PHOTO_MAX_SIDE = 1600

/** Three steps: pick a photo, send it with [prompt] to an app that reads photos, paste its answer. */
@Composable
fun PhotoReading(
    model: AppViewModel,
    photo: PhotoKind,
    prompt: String,
    firstStep: String,
    pasteText: String,
    onAnswer: (String) -> Unit,
) {
    val texts = LocalTexts.current
    val context = LocalContext.current
    val file = model.photoFile(photo)
    val stamps by model.photos.collectAsStateWithLifecycle()
    val stamp = stamps[photo]
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { model.keepPhoto(photo, it) }
    }
    val picture by produceState<Bitmap?>(null, stamp) {
        value = if (stamp == null) null else withContext(Dispatchers.IO) { decode(file) }
    }
    Text(firstStep)
    SoftButton({
        pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }, icon = R.drawable.ic_photo) {
        Text(if (picture == null) texts.pickPhoto else texts.changePhoto)
    }
    picture?.let {
        Image(
            it.asImageBitmap(),
            texts.pickedPhoto,
            Modifier.fillMaxWidth().heightIn(max = 420.dp),
            contentScale = ContentScale.Fit,
        )
    }
    Text(texts.stepSend)
    SoftButton({
        sendPhoto(context, file, prompt, texts.sendPhoto)
    }, enabled = picture != null, icon = R.drawable.ic_share) {
        Text(texts.sendPhoto)
    }
    Text(texts.stepPaste)
    MainButton({ onAnswer(clipboardText(context)) }, icon = R.drawable.ic_paste) { Text(pasteText) }
}

private fun decode(file: File): Bitmap? = try {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            val side = maxOf(info.size.width, info.size.height)
            decoder.setTargetSampleSize((side / PHOTO_MAX_SIDE).coerceAtLeast(1))
        }
    } else {
        BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = 2 })
    }
} catch (_: IOException) {
    null
}

fun clipboardText(context: Context): String = context.getSystemService(ClipboardManager::class.java).primaryClip
    ?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()

private fun sendPhoto(context: Context, photo: File, prompt: String, title: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(title, prompt))
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", photo)
    val send = Intent(Intent.ACTION_SEND).setType("image/*")
        .putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_TEXT, prompt)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, uri)
    context.startActivity(Intent.createChooser(send, title))
}
