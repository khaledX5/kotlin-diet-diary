package io.github.khaledx5.kalteh.ui

import android.content.res.Configuration
import android.view.ContextThemeWrapper
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.R
import io.github.khaledx5.kalteh.domain.Language
import io.github.khaledx5.kalteh.domain.Texts

private val lightColors = lightColorScheme(
    primary = Color(0xFFB83D24), onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E3A6), onPrimaryContainer = Color(0xFF26331C),
    secondary = Color(0xFF3B6E31), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3E3A6), onSecondaryContainer = Color(0xFF26331C),
    tertiary = Color(0xFF94460A), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFBE3A0), onTertiaryContainer = Color(0xFF4A3300),
    background = Color(0xFFE3EBCB), onBackground = Color(0xFF26331C),
    surface = Color(0xFFE3EBCB), onSurface = Color(0xFF26331C),
    surfaceVariant = Color(0xFFD6E0B8), onSurfaceVariant = Color(0xFF4E5B39),
    surfaceContainer = Color(0xFFFFFFFF), surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFEDF2DD), outline = Color(0xFF8A9871), outlineVariant = Color(0xFFC3D0A2),
)

private val darkColors = darkColorScheme(
    primary = Color(0xFFFF9C80), onPrimary = Color(0xFF4F1306),
    primaryContainer = Color(0xFF45562A), onPrimaryContainer = Color(0xFFE3EBCB),
    secondary = Color(0xFFA5D08A), onSecondary = Color(0xFF16300F),
    secondaryContainer = Color(0xFF45562A), onSecondaryContainer = Color(0xFFE3EBCB),
    tertiary = Color(0xFFF7C77A), onTertiary = Color(0xFF402A00),
    tertiaryContainer = Color(0xFF5A4310), onTertiaryContainer = Color(0xFFFBE3A0),
    background = Color(0xFF1A2112), onBackground = Color(0xFFE6ECD6),
    surface = Color(0xFF1A2112), onSurface = Color(0xFFE6ECD6),
    surfaceVariant = Color(0xFF38442A), onSurfaceVariant = Color(0xFFBECAA6),
    surfaceContainer = Color(0xFF273019), surfaceContainerHigh = Color(0xFF2E3820),
    surfaceContainerHighest = Color(0xFF38442A), outline = Color(0xFF87946F), outlineVariant = Color(0xFF5C6B45),
)

private val shapes =
    Shapes(
        small = RoundedCornerShape(16.dp),
        medium = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(30.dp),
    )

@OptIn(ExperimentalTextApi::class)
private fun cairo(weight: FontWeight) =
    Font(R.font.cairo, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val family =
    FontFamily(cairo(FontWeight.Normal), cairo(FontWeight.Medium), cairo(FontWeight.SemiBold), cairo(FontWeight.Bold))

private fun TextStyle.cairo(weight: FontWeight? = null) = copy(fontFamily = family, fontWeight = weight ?: fontWeight)

private val type = Typography().run {
    copy(
        headlineLarge = headlineLarge.cairo(FontWeight.Bold),
        headlineMedium = headlineMedium.cairo(FontWeight.Bold), headlineSmall = headlineSmall.cairo(FontWeight.Bold),
        titleLarge = titleLarge.cairo(FontWeight.Bold), titleMedium = titleMedium.cairo(FontWeight.Bold),
        titleSmall = titleSmall.cairo(FontWeight.Bold), bodyLarge = bodyLarge.cairo(), bodyMedium = bodyMedium.cairo(),
        bodySmall = bodySmall.cairo(), labelLarge = labelLarge.cairo(FontWeight.SemiBold),
        labelMedium = labelMedium.cairo(), labelSmall = labelSmall.cairo(),
        displayMedium = displayMedium.cairo(
            FontWeight.Bold,
        ),
    )
}

val LocalTexts = staticCompositionLocalOf { Texts.of(Language.ARABIC) }

@Composable
fun KaltEhTheme(dark: Boolean, texts: Texts, content: @Composable () -> Unit) {
    val direction = if (texts.language == Language.ARABIC) LayoutDirection.Rtl else LayoutDirection.Ltr
    MaterialTheme(if (dark) darkColors else lightColors, shapes, type) {
        CompositionLocalProvider(LocalLayoutDirection provides direction, LocalTexts provides texts, content = content)
    }
}

/** Ready-made pickers bring their own words in the phone's language: this gives them the app's language. */
@Composable
fun InAppLanguage(content: @Composable () -> Unit) {
    val base = LocalContext.current
    val configuration = LocalConfiguration.current
    val locale = LocalTexts.current.locale
    val localized = remember(base, configuration, locale) {
        val changed = Configuration(configuration).apply { setLocale(locale) }
        ContextThemeWrapper(base, 0).apply { applyOverrideConfiguration(changed) }
    }
    CompositionLocalProvider(
        LocalContext provides localized,
        LocalConfiguration provides localized.resources.configuration,
        content = content,
    )
}
