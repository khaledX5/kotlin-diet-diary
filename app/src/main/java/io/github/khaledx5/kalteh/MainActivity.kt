package io.github.khaledx5.kalteh

import android.app.UiModeManager
import android.content.ContentResolver
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.khaledx5.kalteh.domain.ThemeMode
import io.github.khaledx5.kalteh.domain.texts
import io.github.khaledx5.kalteh.ui.AppViewModel
import io.github.khaledx5.kalteh.ui.KaltEhApp
import io.github.khaledx5.kalteh.ui.KaltEhTheme

class MainActivity : ComponentActivity() {
    private val model: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Neither turning the phone nor coming back from the recent apps opens the same plan again.
        val again = savedInstanceState != null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (!again) open(intent)
        setContent {
            val diary by model.diary.collectAsStateWithLifecycle()
            val mode = diary.settings.theme
            val dark = when (mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(mode) { matchLaunchScreen(mode) }
            LaunchedEffect(dark) {
                val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(bars, bars)
            }
            KaltEhTheme(dark, diary.texts) { KaltEhApp(model) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        open(intent)
    }

    /** A plan link, or a file that was tapped in a chat. */
    private fun open(intent: Intent) {
        val uri = intent.data?.takeIf { intent.action == Intent.ACTION_VIEW } ?: return
        if (uri.scheme == ContentResolver.SCHEME_CONTENT) model.readFile(uri) else model.readLink(uri.toString())
    }

    /** Android draws the first frame before the app runs, so it has to know the chosen look too. */
    private fun matchLaunchScreen(mode: ThemeMode) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        getSystemService(UiModeManager::class.java).setApplicationNightMode(
            when (mode) {
                ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
            },
        )
    }
}
