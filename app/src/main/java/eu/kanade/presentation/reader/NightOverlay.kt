package eu.kanade.presentation.reader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlinx.coroutines.delay
import java.time.LocalTime
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Makes the pages darker and warmer between two hours of the day.
 *
 * @param dim in percent.
 * @param warmth in percent.
 */
@Composable
fun NightOverlay(
    startHour: Int,
    endHour: Int,
    dim: Int,
    warmth: Int,
    modifier: Modifier = Modifier,
) {
    val isNight by produceState(isNight(LocalTime.now(), startHour, endHour), startHour, endHour) {
        while (true) {
            val now = LocalTime.now()
            value = isNight(now, startHour, endHour)
            delay(1.minutes - now.second.seconds)
        }
    }
    if (!isNight) return

    val lightColor = lerp(Color.White, WarmLight, warmth.coerceIn(0, 100) / 100f)
    val darkness = Color.Black.copy(alpha = dim.coerceIn(0, MAX_NIGHT_DIM) / 100f)
    Canvas(modifier = modifier.fillMaxSize()) {
        // Black stays black, only the light parts change color
        drawRect(color = lightColor, blendMode = BlendMode.Multiply)
        drawRect(color = darkness)
    }
}

/** The night may start before midnight and end after it. */
internal fun isNight(now: LocalTime, startHour: Int, endHour: Int): Boolean {
    return if (startHour <= endHour) {
        now.hour in startHour..<endHour
    } else {
        now.hour >= startHour || now.hour < endHour
    }
}

/** More than this and the page can't be read any more. */
const val MAX_NIGHT_DIM = 80

private val WarmLight = Color(0xFFFFA757)
