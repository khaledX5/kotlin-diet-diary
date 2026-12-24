package io.github.khaledx5.kalteh

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import io.github.khaledx5.kalteh.ui.AppViewModel
import io.github.khaledx5.kalteh.ui.KaltEhApp
import io.github.khaledx5.kalteh.ui.KaltEhTheme

class MainActivity : ComponentActivity() {
    private val model: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { KaltEhTheme { KaltEhApp(model) } }
    }
}
