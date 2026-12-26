package io.github.khaledx5.kalteh.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val PARTY_MILLIS = 1900
private const val PIECES = 36
private const val FADE_FROM = 0.8f
private val badgeGreen = Color(0xFF3B8E3E)
private val badgePaper = Color(0xFFFFFEFA)
private val confettiColors =
    listOf(Color(0xFFF2B632), Color(0xFFE8704F), Color(0xFF6FA3C4), Color(0xFF8DBB4E), Color(0xFFB83D24))

private class Confetti(val angle: Double, val reach: Float, val color: Color, val spin: Float, val isRound: Boolean)

/** How far [from]..[to] of the whole has gone, from 0 to 1. */
private fun Float.part(from: Float, to: Float) = ((this - from) / (to - from)).coerceIn(0f, 1f)

/** Shoots past one and settles on it. */
private fun overshoot(at: Float): Float = (at - 1).let { 1 + 2.7f * it * it * it + 1.7f * it * it }

/** A check mark that draws itself on a badge in a burst of confetti. It lies over the page and takes no touches. */
@Composable
fun Celebration(onEnd: () -> Unit) {
    val time = remember { Animatable(0f) }
    val pieces = remember {
        List(PIECES) {
            Confetti(
                2 * PI * it / PIECES + Random.nextDouble(-0.1, 0.1),
                0.55f + Random.nextFloat() * 0.75f,
                confettiColors[it % confettiColors.size],
                Random.nextInt(-540, 540).toFloat(),
                it % 3 == 0,
            )
        }
    }
    LaunchedEffect(Unit) {
        time.animateTo(1f, tween(PARTY_MILLIS, easing = LinearEasing))
        onEnd()
    }
    Canvas(Modifier.fillMaxSize()) {
        val alpha = 1 - time.value.part(FADE_FROM, 1f)
        pieces.forEach { confetti(it, time.value.part(0.12f, 0.95f), alpha) }
        badge(time.value, alpha)
    }
}

private fun DrawScope.confetti(piece: Confetti, at: Float, alpha: Float) {
    if (at == 0f) return
    val flown = 1 - (1 - at) * (1 - at)
    val reach = size.minDimension * 0.55f * piece.reach * flown
    val fall = size.height * 0.16f * at * at
    val place = center + Offset((reach * cos(piece.angle)).toFloat(), (reach * sin(piece.angle)).toFloat() + fall)
    val side = 9.dp.toPx()
    rotate(piece.spin * at, place) {
        if (piece.isRound) {
            drawCircle(piece.color, side / 2, place, alpha)
        } else {
            drawRect(piece.color, place - Offset(side / 2, side / 3), Size(side, side * 0.66f), alpha)
        }
    }
}

private fun DrawScope.badge(at: Float, alpha: Float) {
    val radius = 58.dp.toPx()
    scale(overshoot(at.part(0f, 0.22f)).coerceAtLeast(0f), center) {
        drawCircle(Color.Black, radius * 1.14f, center + Offset(0f, 5.dp.toPx()), 0.18f * alpha)
        drawCircle(badgePaper, radius * 1.12f, center, alpha)
        drawCircle(badgeGreen, radius, center, alpha)
    }
    val whole = Path().apply {
        moveTo(center.x - radius * 0.46f, center.y + radius * 0.04f)
        lineTo(center.x - radius * 0.12f, center.y + radius * 0.38f)
        lineTo(center.x + radius * 0.48f, center.y - radius * 0.32f)
    }
    val measure = PathMeasure().apply { setPath(whole, false) }
    val drawn = Path()
    if (measure.getSegment(0f, measure.length * at.part(0.18f, 0.42f), drawn, true)) {
        drawPath(drawn, badgePaper, alpha, Stroke(radius * 0.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
