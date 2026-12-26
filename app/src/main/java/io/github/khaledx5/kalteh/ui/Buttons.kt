package io.github.khaledx5.kalteh.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.R

private val corner = 16.dp
private val lipHeight = 4.dp
private val touchHeight = 48.dp
private const val LIP_SHADE = 0.28f
private const val FADED_FILL = 0.1f
private const val FADED_INK = 0.45f

/** [lip] is the edge a button stands on, and sinks into when it is pressed. Without one it lies flat. */
private class ButtonLook(val fill: Color, val ink: Color, val lip: Color? = null, val line: Color? = null)

/** The one thing to do on a screen. */
@Composable
fun MainButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
    content: @Composable RowScope.() -> Unit,
) = with(MaterialTheme.colorScheme) {
    PressButton(onClick, modifier, enabled, icon, ButtonLook(primary, onPrimary, shaded(primary)), content)
}

/** A step that helps with the main one. */
@Composable
fun SoftButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
    content: @Composable RowScope.() -> Unit,
) = with(MaterialTheme.colorScheme) {
    // On a dark card a darker edge would not be seen.
    val isDark = surface.luminance() < 0.5f
    val lip = if (isDark) lerp(secondaryContainer, Color.White, LIP_SHADE) else shaded(secondaryContainer)
    val look = ButtonLook(secondaryContainer, onSecondaryContainer, lip)
    PressButton(onClick, modifier, enabled, icon, look, content)
}

/** A step that helps too, beside a [SoftButton] that it must not be taken for. */
@Composable
fun SunnyButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
    content: @Composable RowScope.() -> Unit,
) = with(MaterialTheme.colorScheme) {
    val isDark = surface.luminance() < 0.5f
    val lip = if (isDark) lerp(tertiaryContainer, Color.White, LIP_SHADE) else shaded(tertiaryContainer)
    PressButton(onClick, modifier, enabled, icon, ButtonLook(tertiaryContainer, onTertiaryContainer, lip), content)
}

/** One of many of its kind, such as adding another. */
@Composable
fun LineButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
    content: @Composable RowScope.() -> Unit,
) = with(MaterialTheme.colorScheme) {
    PressButton(onClick, modifier, enabled, icon, ButtonLook(surfaceContainer, onSurface, outline, outline), content)
}

/** What is seldom needed, or takes something away when [isDanger]. */
@Composable
fun QuietButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isDanger: Boolean = false,
    @DrawableRes icon: Int? = if (isDanger) R.drawable.ic_delete else null,
    content: @Composable RowScope.() -> Unit,
) = with(MaterialTheme.colorScheme) {
    val look = if (isDanger) {
        ButtonLook(primary.copy(FADED_FILL), primary)
    } else {
        ButtonLook(surfaceContainerHighest, secondary)
    }
    PressButton(onClick, modifier, enabled, icon, look, content)
}

private fun shaded(color: Color) = lerp(color, Color.Black, LIP_SHADE)

@Composable
private fun PressButton(
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    @DrawableRes icon: Int?,
    look: ButtonLook,
    content: @Composable RowScope.() -> Unit,
) {
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val sink by animateFloatAsState(
        if (pressed) 1f else 0f,
        spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "sink",
    )
    val colors = MaterialTheme.colorScheme
    val lip = look.lip?.takeIf { enabled }
    val lipSpace = if (look.lip == null) 0.dp else lipHeight
    Box(
        modifier.bouncy(touch).drawBehind {
            if (lip == null) return@drawBehind
            val drop = lipHeight.toPx()
            drawRoundRect(lip, Offset(0f, drop), Size(size.width, size.height - drop), CornerRadius(corner.toPx()))
        }.padding(bottom = lipSpace),
        // A button that was made wide is wide all the way.
        propagateMinConstraints = true,
    ) {
        Surface(
            onClick,
            Modifier.graphicsLayer { translationY = sink.coerceIn(0f, 1f) * lipSpace.toPx() },
            enabled,
            RoundedCornerShape(corner),
            if (enabled) look.fill else colors.onSurface.copy(FADED_FILL),
            if (enabled) look.ink else colors.onSurface.copy(FADED_INK),
            border = look.line?.takeIf { enabled }?.let { BorderStroke(1.5.dp, it) },
            interactionSource = touch,
        ) {
            Row(
                Modifier.heightIn(min = touchHeight).padding(horizontal = 16.dp, vertical = 8.dp),
                Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                Alignment.CenterVertically,
            ) {
                icon?.let { Icon(painterResource(it), null, Modifier.size(18.dp)) }
                ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
            }
        }
    }
}

/** Grows a little under a mouse, shrinks under a finger, and springs back. */
@Composable
fun Modifier.bouncy(touch: InteractionSource): Modifier {
    val pressed by touch.collectIsPressedAsState()
    val hovered by touch.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        if (pressed) {
            0.96f
        } else if (hovered) {
            1.04f
        } else {
            1f
        },
        spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "scale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** One of some choices. The chosen one is full of color and has a mark, so it is not known by color alone. */
@Composable
fun ChoiceChip(selected: Boolean, onClick: () -> Unit, text: String) {
    val colors = MaterialTheme.colorScheme
    val touch = remember { MutableInteractionSource() }
    val fill by animateColorAsState(if (selected) colors.secondary else colors.surfaceContainer, label = "fill")
    Surface(
        selected,
        onClick,
        Modifier.bouncy(touch),
        shape = RoundedCornerShape(corner),
        color = fill,
        contentColor = if (selected) colors.onSecondary else colors.onSurface,
        border = BorderStroke(1.5.dp, if (selected) colors.secondary else colors.outline),
        interactionSource = touch,
    ) {
        Row(
            Modifier.heightIn(min = 42.dp).padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedVisibility(selected) {
                Icon(painterResource(R.drawable.ic_check), null, Modifier.padding(end = 6.dp).size(16.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}
