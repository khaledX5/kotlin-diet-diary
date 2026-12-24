package io.github.khaledx5.kalteh.ui

import android.animation.ValueAnimator
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.R
import kotlinx.coroutines.delay

private const val LOADING_MILLIS = 2100L
private const val STILL_MILLIS = 500L
private const val PIECE_GAP_MILLIS = 190L

private class Piece(val res: Int, val x: Float, val y: Float, val size: Float)

private val pieces = listOf(
    Piece(R.drawable.food_bread, 0.16f, -0.14f, 0.27f),
    Piece(R.drawable.food_greens, -0.17f, -0.12f, 0.25f),
    Piece(R.drawable.food_tomato, -0.09f, 0.16f, 0.22f),
    Piece(R.drawable.food_egg, 0.12f, 0.08f, 0.21f),
    Piece(R.drawable.food_cucumber, 0.24f, 0.02f, 0.13f),
    Piece(R.drawable.food_leaf, 0.06f, 0.22f, 0.15f),
)

/** The plate fills up piece by piece, then the day opens. */
@Composable
fun LoadingScreen(onDone: () -> Unit) {
    val texts = LocalTexts.current
    val done by rememberUpdatedState(onDone)
    val moving = ValueAnimator.areAnimatorsEnabled()
    LaunchedEffect(Unit) {
        delay(if (moving) LOADING_MILLIS else STILL_MILLIS)
        done()
    }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        Arrangement.Center,
        Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(Modifier.widthIn(max = 420.dp).fillMaxWidth(0.88f).aspectRatio(1f), Alignment.Center) {
            val w = maxWidth
            PlateBase(1)
            pieces.forEachIndexed { i, p ->
                FoodPiece(p.res, w * p.size, w * p.x, w * p.y, if (moving) 150 + i * PIECE_GAP_MILLIS else 0, w * 0.6f)
            }
        }
        Text(
            texts.appName,
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.displayMedium,
        )
        Text(
            texts.loading,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}
