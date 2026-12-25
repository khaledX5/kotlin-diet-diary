package io.github.khaledx5.kalteh.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri

private const val PRIVACY_PAGE = "https://khaledx5.github.io/kotlin-diet-diary/privacy/"

/** What anyone who trusts the app with their health should be able to find in it. */
@Composable
fun AboutSection() {
    val texts = LocalTexts.current
    val context = LocalContext.current
    Section(texts.about) {
        Text(texts.healthNotice)
        SoftButton({ context.openPage(PRIVACY_PAGE, texts.noBrowser) }) { Text(texts.privacyPolicy) }
    }
}

private fun Context.openPage(address: String, problem: String) = try {
    startActivity(Intent(Intent.ACTION_VIEW, address.toUri()))
} catch (_: ActivityNotFoundException) {
    Toast.makeText(this, problem, Toast.LENGTH_LONG).show()
}
