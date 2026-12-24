package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.domain.CalorieDay
import io.github.khaledx5.kalteh.domain.Texts
import io.github.khaledx5.kalteh.domain.WeightPoint
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.floor

private const val CALORIE_GRID = 500
private const val MAX_GRID_LINES = 4
private const val MAX_DAY_LABELS = 7
private const val BAR_SHARE = 0.6f
private val chartHeight = 180.dp
private val maxBar = 24.dp
private val labelSpace = 22.dp

/** Kept free of bars for the numbers of the scale. */
private val scaleSpace = 36.dp

private class Ink(val text: TextStyle, val grid: Color, val measurer: TextMeasurer)

@Composable
private fun ink() = Ink(
    MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
    MaterialTheme.colorScheme.outlineVariant,
    rememberTextMeasurer(),
)

/** Days run the way the language is read, so in Arabic the first one is on the right. */
private fun slotOf(x: Float, width: Float, scale: Float, count: Int, rtl: Boolean): Int {
    val fromStart = (if (rtl) width - x else x) - scale
    return (fromStart / (width - scale) * count).toInt().coerceIn(0, count - 1)
}

private fun DrawScope.center(index: Int, count: Int): Float {
    val fromStart = scaleSpace.toPx() + (size.width - scaleSpace.toPx()) * (index + 0.5f) / count
    return if (layoutDirection == LayoutDirection.Rtl) size.width - fromStart else fromStart
}

private fun DrawScope.label(ink: Ink, text: String, x: Float, y: Float) {
    val measured = ink.measurer.measure(text, ink.text)
    val left = (x - measured.size.width / 2).coerceIn(0f, size.width - measured.size.width)
    drawText(measured, topLeft = Offset(left, y))
}

private fun DrawScope.gridLine(ink: Ink, y: Float, text: String) {
    drawLine(ink.grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
    val measured = ink.measurer.measure(text, ink.text)
    val x = if (layoutDirection == LayoutDirection.Rtl) size.width - measured.size.width else 0f
    drawText(measured, topLeft = Offset(x, y - measured.size.height))
}

private fun DrawScope.dayLabels(ink: Ink, dates: List<LocalDate>) {
    val every = ceil(dates.size / MAX_DAY_LABELS.toFloat()).toInt().coerceAtLeast(1)
    dates.forEachIndexed { i, date ->
        if (i % every == 0) {
            label(ink, "${date.dayOfMonth}/${date.monthValue}", center(i, dates.size), size.height - labelSpace.toPx())
        }
    }
}

/** Calories a day. Faded bars are days with something still unlogged; the dashed line is what the body burns. */
@Composable
fun CalorieChart(days: List<CalorieDay>, burned: Int?, selected: LocalDate?, texts: Texts, onDay: (LocalDate) -> Unit) {
    val ink = ink()
    val bar = MaterialTheme.colorScheme.secondary
    val pale = MaterialTheme.colorScheme.outlineVariant
    val marked = MaterialTheme.colorScheme.onSurface
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shown by rememberUpdatedState(days)
    val pick by rememberUpdatedState(onDay)
    val spoken = days.filter { it.logged }.joinToString { texts.calorieDay(it) }
    Canvas(
        Modifier.fillMaxWidth().height(chartHeight).semantics { contentDescription = spoken }.pointerInput(rtl) {
            detectTapGestures {
                pick(shown[slotOf(it.x, size.width.toFloat(), scaleSpace.toPx(), shown.size, rtl)].date)
            }
        },
    ) {
        val top = maxOf(days.maxOf { it.calories }, burned ?: 0, CALORIE_GRID)
        val step = ceil(top / (CALORIE_GRID * MAX_GRID_LINES).toFloat()).toInt() * CALORIE_GRID
        val high = ceil(top / step.toFloat()) * step
        val floor = size.height - labelSpace.toPx() - 4.dp.toPx()
        val ceiling = labelSpace.toPx()
        fun y(value: Int) = floor - (floor - ceiling) * value / high
        for (value in 0..high.toInt() step step) gridLine(ink, y(value), if (value == 0) "" else "$value")
        val width = minOf(maxBar.toPx(), (size.width - scaleSpace.toPx()) / days.size * BAR_SHARE)
        days.forEachIndexed { i, day ->
            if (day.calories == 0) return@forEachIndexed
            val x = center(i, days.size)
            val color = when {
                day.date == selected -> marked
                day.counted -> bar
                else -> pale
            }
            drawColumn(x - width / 2, y(day.calories), width, floor, color)
        }
        burned?.let {
            drawLine(
                ink.text.color,
                Offset(0f, y(it)),
                Offset(size.width, y(it)),
                1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
            )
        }
        dayLabels(ink, days.map { it.date })
    }
}

/** Round only at the end that carries the value. */
private fun DrawScope.drawColumn(left: Float, top: Float, width: Float, bottom: Float, color: Color) {
    val round = CornerRadius(4.dp.toPx())
    val column = Path().apply {
        addRoundRect(RoundRect(Rect(Offset(left, top), Size(width, bottom - top)), round, round))
    }
    drawPath(column, color)
}

/** At least two weights. The scale starts near the lowest one, as a few kilos matter here. */
@Composable
fun WeightChart(points: List<WeightPoint>, texts: Texts) {
    val ink = ink()
    val color = MaterialTheme.colorScheme.secondary
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val spoken = points.joinToString { texts.weightOn(it) }
    Canvas(Modifier.fillMaxWidth().height(chartHeight).semantics { contentDescription = spoken }) {
        val low = floor(points.minOf { it.kg } - 0.5)
        val high = ceil(points.maxOf { it.kg } + 0.5)
        val bottom = size.height - labelSpace.toPx() - 4.dp.toPx()
        val top = labelSpace.toPx()
        val first = points.first().date
        val span = ChronoUnit.DAYS.between(first, points.last().date).toFloat()
        val side = 24.dp.toPx()
        fun place(point: WeightPoint): Offset {
            val along = side + (size.width - 2 * side) * ChronoUnit.DAYS.between(first, point.date) / span
            val x = if (layoutDirection == LayoutDirection.Rtl) size.width - along else along
            return Offset(x, bottom - ((bottom - top) * (point.kg - low) / (high - low)).toFloat())
        }
        listOf(low, high).forEach {
            gridLine(ink, bottom - ((bottom - top) * (it - low) / (high - low)).toFloat(), Texts.number(it))
        }
        points.map(::place).zipWithNext { a, b -> drawLine(color, a, b, 2.dp.toPx(), StrokeCap.Round) }
        points.forEach {
            drawCircle(surface, 6.dp.toPx(), place(it))
            drawCircle(color, 4.dp.toPx(), place(it))
        }
        listOf(points.first(), points.last()).forEach {
            val at = place(it)
            label(ink, Texts.number(it.kg), at.x, at.y - 24.dp.toPx())
            label(ink, "${it.date.dayOfMonth}/${it.date.monthValue}", at.x, size.height - labelSpace.toPx())
        }
    }
}
