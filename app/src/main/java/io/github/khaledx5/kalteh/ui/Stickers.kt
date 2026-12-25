package io.github.khaledx5.kalteh.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.R
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

// A sticker is printed paper, so like the plate it looks the same in both themes.
private val paper = Color(0xFFFFFEFA)
private val shade = Color(0xFF26331C)
private val waterColor = Color(0xFF6FA3C4)
private const val SHADE_ALPHA = 0.22f
private const val OUTLINE_STEPS = 16
private val titlePaper = Color(0xFFFBE3A0)
private val TITLE_ART_SIZE = 46.dp
private const val DAY_TILT = -2.5f
private const val BUTTON_TILT = 2f

private class DayLook(val color: Color, @param:DrawableRes val art: Int)

/** Every day of the week has its own color and food, so it is known before it is read. */
private val dayLooks = mapOf(
    DayOfWeek.SATURDAY to DayLook(Color(0xFFF9C9B6), R.drawable.food_tomato),
    DayOfWeek.SUNDAY to DayLook(Color(0xFFFBE3A0), R.drawable.food_egg),
    DayOfWeek.MONDAY to DayLook(Color(0xFFFAD3A2), R.drawable.food_carrot),
    DayOfWeek.TUESDAY to DayLook(Color(0xFFCFE5A8), R.drawable.food_cucumber),
    DayOfWeek.WEDNESDAY to DayLook(Color(0xFFF7EC9C), R.drawable.food_lemon),
    DayOfWeek.THURSDAY to DayLook(Color(0xFFC3DEEA), R.drawable.food_fish),
    DayOfWeek.FRIDAY to DayLook(Color(0xFFF3CFAE), R.drawable.food_chicken),
)

/** Jumps to one and springs back to rest at zero, swinging past it a little. */
private suspend fun Animatable<Float, AnimationVector1D>.kick() {
    snapTo(1f)
    animateTo(0f, spring(Spring.DampingRatioHighBouncy, Spring.StiffnessMediumLow))
}

/** A button that sinks under the finger, grows under a mouse and springs back. [towards] is where its arrow points. */
@Composable
fun StickerButton(
    text: String,
    towards: Towards,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val hovered by touch.collectIsHoveredAsState()
    val bouncy = spring<Float>(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)
    val scale by animateFloatAsState(
        if (pressed) {
            0.9f
        } else if (hovered) {
            1.08f
        } else {
            1f
        },
        bouncy,
        label = "scale",
    )
    val lean by animateFloatAsState(if (pressed || hovered) 1f else 0f, bouncy, label = "lean")
    val kick = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val side = if (towards == Towards.START) 1 else -1
    Surface(
        {
            scope.launch { kick.kick() }
            onClick()
        },
        modifier.alpha(if (enabled) 1f else 0.4f).graphicsLayer {
            scaleX = scale - 0.1f * kick.value
            scaleY = scaleX
            rotationZ = side * (BUTTON_TILT * (1 - lean) + 5f * kick.value)
        },
        enabled,
        MaterialTheme.shapes.small,
        colors.secondaryContainer,
        colors.onSecondaryContainer,
        shadowElevation = if (enabled) 4.dp else 0.dp,
        border = BorderStroke(3.dp, paper),
        interactionSource = touch,
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            Arrangement.spacedBy(6.dp),
            Alignment.CenterVertically,
        ) {
            val arrow = @Composable { Arrow(towards, colors.primary) { lean + kick.value } }
            if (towards == Towards.START) arrow()
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            if (towards == Towards.END) arrow()
        }
    }
}

enum class Towards { START, END }

@Composable
fun BackButton(onBack: () -> Unit) = StickerButton(LocalTexts.current.back, Towards.START, onClick = onBack)

/** [push] moves it on in its own direction. */
@Composable
private fun Arrow(towards: Towards, color: Color, push: () -> Float) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val sign = if ((towards == Towards.START) == isRtl) 1 else -1
    Canvas(Modifier.size(14.dp)) {
        val shift = sign * push() * 5.dp.toPx()
        val tip = Offset(center.x + sign * size.width * 0.4f + shift, center.y)
        val back = -sign * size.width * 0.38f
        val head = Path().apply {
            moveTo(tip.x + back, tip.y - size.height * 0.36f)
            lineTo(tip.x, tip.y)
            lineTo(tip.x + back, tip.y + size.height * 0.36f)
        }
        val stroke = 3.dp.toPx()
        drawLine(color, tip, tip.copy(x = tip.x + 2.1f * back), stroke, StrokeCap.Round)
        drawPath(head, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** The day by its name with the date under it. Another day slides in from its own side, and a tap makes it dance. */
@Composable
fun DaySticker(date: LocalDate, today: LocalDate, modifier: Modifier = Modifier) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(modifier, Alignment.Center) {
        AnimatedContent(
            date,
            transitionSpec = {
                val side = if ((targetState > initialState) == isRtl) -1 else 1
                val slide = spring<IntOffset>(
                    Spring.DampingRatioLowBouncy,
                    Spring.StiffnessMediumLow,
                )
                (slideInHorizontally(slide) { side * it } + fadeIn())
                    .togetherWith(slideOutHorizontally { -side * it } + fadeOut())
                    .using(SizeTransform(clip = false))
            },
            contentAlignment = Alignment.Center,
            label = "day",
        ) { DayPaper(it, it == today) }
    }
}

@Composable
private fun DayPaper(date: LocalDate, isToday: Boolean) {
    val texts = LocalTexts.current
    val look = dayLooks.getValue(date.dayOfWeek)
    val dance = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { dance.kick() }
    Box(
        Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
            .graphicsLayer {
                rotationZ = DAY_TILT + 7f * dance.value
                scaleX = 1 + 0.08f * dance.value
                scaleY = scaleX
            }
            .pointerInput(Unit) { detectTapGestures { scope.launch { dance.kick() } } },
    ) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = look.color,
            contentColor = plateInk,
            border = BorderStroke(4.dp, paper),
            shadowElevation = 5.dp,
        ) {
            Column(
                Modifier.padding(horizontal = 22.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (isToday) Text(texts.today, style = MaterialTheme.typography.labelMedium)
                Text(
                    texts.dayName(date),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
                Text(texts.dayAndMonth(date), style = MaterialTheme.typography.titleSmall, maxLines = 1)
            }
        }
        StickerArt(look.art, 38.dp, Modifier.align(Alignment.TopEnd).outside(), tilt = 12f)
    }
}

/** The name of the open page on a sticker, with small pictures of what is in it stuck beside it. */
@Composable
fun TitleSticker(title: String, modifier: Modifier = Modifier, art: List<Int> = emptyList()) {
    val dance = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { dance.kick() }
    Row(modifier.padding(vertical = 4.dp), Arrangement.spacedBy((-9).dp), Alignment.CenterVertically) {
        Surface(
            Modifier.weight(1f, fill = false)
                .graphicsLayer {
                    rotationZ = DAY_TILT + 6f * dance.value
                    scaleX = 1 + 0.06f * dance.value
                    scaleY = scaleX
                }
                .pointerInput(Unit) { detectTapGestures { scope.launch { dance.kick() } } },
            shape = MaterialTheme.shapes.small,
            color = titlePaper,
            contentColor = plateInk,
            border = BorderStroke(4.dp, paper),
            shadowElevation = 5.dp,
        ) {
            Text(
                title,
                Modifier.padding(horizontal = 20.dp, vertical = 10.dp).semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        art.forEachIndexed { i, res ->
            key(res) { StickerArt(res, TITLE_ART_SIZE, tilt = if (i % 2 == 0) 10f else -10f) }
        }
    }
}

/** Half over the corner it sits on. */
@Composable
private fun Modifier.outside(): Modifier {
    val side = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    return graphicsLayer {
        translationX = side * size.width * 0.3f
        translationY = -size.height * 0.34f
    }
}

/** A picture cut out with a white edge. It pops in, and a tap makes it dance. */
@Composable
fun StickerArt(@DrawableRes res: Int, size: Dp, modifier: Modifier = Modifier, tilt: Float = -8f) {
    val painter = painterResource(res)
    val pop = remember { Animatable(0f) }
    val dance = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
    }
    Canvas(
        modifier.size(size)
            .graphicsLayer {
                scaleX = pop.value * (1 + 0.2f * dance.value)
                scaleY = scaleX
                rotationZ = tilt - 60f * (1 - pop.value) + 20f * dance.value
            }
            .pointerInput(Unit) { detectTapGestures { scope.launch { dance.kick() } } },
    ) {
        val edge = this.size.minDimension * 0.07f
        inset(edge) {
            val inner = this.size
            fun stamp(x: Float, y: Float, tint: Color, alpha: Float = 1f) =
                translate(x, y) { with(painter) { draw(inner, alpha, ColorFilter.tint(tint)) } }
            stamp(edge * 0.3f, edge * 1.2f, shade, SHADE_ALPHA)
            repeat(OUTLINE_STEPS) {
                val angle = 2 * PI * it / OUTLINE_STEPS
                stamp((edge * cos(angle)).toFloat(), (edge * sin(angle)).toFloat(), paper)
            }
            with(painter) { draw(inner) }
        }
    }
}

/** A glass that holds what was drunk of the day's water, and splashes with every cup. */
@Composable
fun WaterGlass(share: Float, modifier: Modifier = Modifier) {
    val level by animateFloatAsState(
        share.coerceIn(0f, 1f),
        spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow),
        label = "water",
    )
    val shake = remember { Animatable(0f) }
    LaunchedEffect(share) { shake.kick() }
    val edge = MaterialTheme.colorScheme.outline
    Canvas(modifier.size(46.dp, 54.dp).graphicsLayer { rotationZ = 9f * shake.value }) {
        val line = 3.dp.toPx()
        val glass = glassPath(size, line)
        drawPath(glass, paper)
        clipPath(glass) {
            val top = size.height * (1 - 0.86f * level.coerceIn(0f, 1f))
            val wave = 5.dp.toPx() * shake.value
            val water = Path().apply {
                moveTo(0f, top + wave)
                quadraticTo(size.width / 4, top - wave, size.width / 2, top)
                quadraticTo(size.width * 3 / 4, top + wave, size.width, top - wave)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            if (level > 0f) drawPath(water, waterColor)
        }
        drawPath(glass, edge, style = Stroke(line, join = StrokeJoin.Round))
    }
}

private fun glassPath(size: Size, line: Float) = Path().apply {
    moveTo(line, line)
    lineTo(size.width - line, line)
    lineTo(size.width * 0.84f, size.height - line)
    lineTo(size.width * 0.16f, size.height - line)
    close()
}
