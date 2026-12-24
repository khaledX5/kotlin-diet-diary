package io.github.khaledx5.kalteh.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.domain.DayLog
import io.github.khaledx5.kalteh.domain.Meal
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

// The plate is china in both themes, so what is written on it is always dark.
private val china = Color(0xFFFFFEFA)
private val chinaInner = Color(0xFFF0F1E0)
private val chinaLine = Color(0xFFCBD0B2)
val plateInk = Color(0xFF26331C)
private val plateInkSoft = Color(0xFF55633F)

/** With more parts than these, what is in them gets smaller. */
private const val ROOMY_PARTS = 3

/** Where each piece sits inside its part, as a share of the plate's width. */
private val spots = listOf(-0.075f to -0.065f, 0.075f to -0.045f, -0.05f to 0.07f, 0.085f to 0.08f)

private fun sectorAngle(index: Int, count: Int) = (-90.0 + 360.0 * (index + 0.5) / count) * PI / 180

@Composable
fun PlateBase(parts: Int, modifier: Modifier = Modifier) {
    val shadow = Color.Black.copy(alpha = 0.16f)
    Canvas(modifier.fillMaxSize()) {
        val r = size.width * 0.475f
        val inner = r * 0.74f
        drawCircle(shadow, r * 0.985f, center + Offset(r * 0.03f, r * 0.045f))
        drawCircle(china, r)
        drawCircle(chinaInner, inner)
        if (parts > 1) {
            val dash = PathEffect.dashPathEffect(floatArrayOf(1f, 9.dp.toPx()))
            repeat(parts) {
                val a = (-90.0 + 360.0 * it / parts) * PI / 180
                val end = center + Offset((cos(a) * inner).toFloat(), (sin(a) * inner).toFloat())
                drawLine(chinaLine, center, end, 3.dp.toPx(), StrokeCap.Round, dash)
            }
        }
    }
}

/** One part per meal. Each logged food drops into its own part. Without [onMeal] it is only a picture. */
@Composable
fun DayPlate(meals: List<Meal>, day: DayLog, onMeal: ((String) -> Unit)?, modifier: Modifier = Modifier) {
    val texts = LocalTexts.current
    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(1f), Alignment.Center) {
        val w = maxWidth
        val scale = if (meals.size > ROOMY_PARTS) ROOMY_PARTS.toFloat() / meals.size else 1f
        PlateBase(meals.size)
        meals.forEachIndexed { i, meal ->
            val log = day.meals[meal.id]
            val art = pieces(log)
            val angle = sectorAngle(i, meals.size)
            val reach = if (meals.size == 1) 0.dp else w * 0.225f
            val state = if (log ==
                null
            ) {
                texts.plateEmpty(meal)
            } else if (log.complete) {
                texts.plateComplete
            } else {
                texts.plateIncomplete
            }
            val tap = if (onMeal == null) Modifier else Modifier.clickable { onMeal(meal.id) }
            Box(
                Modifier.absoluteOffset(reach * cos(angle).toFloat(), reach * sin(angle).toFloat())
                    .size(w * 0.36f * scale).clip(CircleShape).then(tap)
                    .clearAndSetSemantics {
                        contentDescription = texts.plan(meal.name) + texts.comma + state
                        if (onMeal != null) {
                            onClick(texts.open) {
                                onMeal(meal.id)
                                true
                            }
                        }
                    },
                Alignment.Center,
            ) {
                if (art.isEmpty()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val crowded = meals.size > ROOMY_PARTS
                        Text(
                            texts.plan(meal.name),
                            color = plateInk,
                            style = with(MaterialTheme.typography) { if (crowded) titleSmall else titleLarge },
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (log == null) texts.mealTime(meal) else texts.logged,
                            color = plateInkSoft,
                            style = with(MaterialTheme.typography) { if (crowded) bodySmall else bodyMedium },
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                art.forEachIndexed { k, res ->
                    key(res) {
                        val (x, y) = if (art.size == 1) 0f to 0f else spots[k]
                        FoodPiece(
                            res,
                            w * (
                                if (art.size ==
                                    1
                                ) {
                                    0.25f
                                } else {
                                    0.17f
                                }
                                ) * scale,
                            w * x * scale,
                            w * y * scale,
                            k * 90L,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FoodPiece(res: Int, size: Dp, x: Dp, y: Dp, wait: Long, fall: Dp = 36.dp) {
    val drop = remember { Animatable(0f) }
    LaunchedEffect(res) {
        delay(wait)
        drop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
    }
    Image(
        painterResource(res),
        null,
        Modifier.absoluteOffset(x, y).size(size).graphicsLayer {
            alpha = (drop.value * 2).coerceIn(0f, 1f)
            translationY = -fall.toPx() * (1 - drop.value)
            scaleX = 0.7f + 0.3f * drop.value
            scaleY = scaleX
        },
    )
}
