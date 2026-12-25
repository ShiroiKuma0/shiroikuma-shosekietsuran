package com.aryan.reader.whitebear

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlinx.coroutines.delay

// shiroikuma fork: the brightness swipe on the left third for the PDF viewer. The book readers
// have theirs within their own gesture layer, in EpubReaderScreen.kt; step and look are the same.

/** What a finger that went down on the left third is doing. */
internal enum class WhiteBearSwipe { UNDECIDED, BRIGHTNESS, LEFT_ALONE }

/** Decided once the finger has moved [dx], [dy] in [heldMs]; after a long press it is selecting. */
internal fun whiteBearSwipe(dx: Float, dy: Float, slop: Float, heldMs: Long, longPressMs: Long): WhiteBearSwipe = when {
    heldMs >= longPressMs -> WhiteBearSwipe.LEFT_ALONE
    abs(dx) > slop && abs(dx) >= abs(dy) -> WhiteBearSwipe.LEFT_ALONE
    abs(dy) > slop -> WhiteBearSwipe.BRIGHTNESS
    else -> WhiteBearSwipe.UNDECIDED
}

/** Whole steps in [travel], up being brighter, and the travel left over. */
internal fun whiteBearSwipeSteps(travel: Float, step: Float): Pair<Int, Float> {
    val steps = (travel / step).toInt()
    return -steps to travel - steps * step
}

/** The readout over the page while swiping. */
internal class WhiteBearReadout {
    var text by mutableStateOf<String?>(null)
        private set
    var tick by mutableIntStateOf(0)
        private set

    fun show(value: String) {
        text = value
        tick++
    }

    fun hide() {
        text = null
    }
}

/**
 * A vertical swipe that starts on the left third: [onStep] is told how many percent. It leaves
 * alone a second finger, a long press, the second tap of a zoom, and all while [busy].
 */
internal fun Modifier.whiteBearBrightnessSwipe(
    enabled: Boolean,
    key: Any?,
    busy: () -> Boolean,
    onStep: (Int) -> Unit,
): Modifier =
    if (!enabled) this else pointerInput(key) {
        // One percent per step: at night a single percent is visible.
        val step = 8.dp.toPx()
        val slop = viewConfiguration.touchSlop
        var lastTapMs = Long.MIN_VALUE / 2
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val secondTap = down.uptimeMillis - lastTapMs < viewConfiguration.doubleTapTimeoutMillis
            var state = if (secondTap || down.position.x >= size.width / 3f || busy()) {
                WhiteBearSwipe.LEFT_ALONE
            } else {
                WhiteBearSwipe.UNDECIDED
            }
            var travel = 0f
            var lastY = down.position.y
            var moved = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                val held = change.uptimeMillis - down.uptimeMillis
                val dx = change.position.x - down.position.x
                val dy = change.position.y - down.position.y
                if (abs(dx) > slop || abs(dy) > slop) moved = true
                if (!change.pressed) {
                    // Consumed, so that the end of a swipe is no tap on the page.
                    if (state == WhiteBearSwipe.BRIGHTNESS) change.consume()
                    else if (!moved && held < viewConfiguration.longPressTimeoutMillis) lastTapMs = change.uptimeMillis
                    break
                }
                if (state == WhiteBearSwipe.UNDECIDED) {
                    state = if (event.changes.size > 1) WhiteBearSwipe.LEFT_ALONE
                    else whiteBearSwipe(dx, dy, slop, held, viewConfiguration.longPressTimeoutMillis)
                    lastY = change.position.y
                }
                if (state == WhiteBearSwipe.BRIGHTNESS) {
                    event.changes.forEach { it.consume() }
                    val (steps, rest) = whiteBearSwipeSteps(travel + change.position.y - lastY, step)
                    lastY = change.position.y
                    travel = rest
                    if (steps != 0) onStep(steps)
                }
            }
        }
    }

/** Shows [readout] in the middle of the page and lets it go again. */
@Composable
internal fun WhiteBearReadoutOverlay(readout: WhiteBearReadout) {
    LaunchedEffect(readout.tick) {
        if (readout.text != null) {
            delay(650)
            readout.hide()
        }
    }
    readout.text?.let { WhiteBearSwipeReadout(it) }
}

/** Translucent yellow text with a black outline, readable over any page. */
@Composable
internal fun WhiteBearSwipeReadout(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold, fontSize = 44.sp)
        Text(text, style = style.copy(drawStyle = Stroke(width = 12f)), color = Color.Black.copy(alpha = 0.7f))
        Text(text, style = style, color = Color(0xFFFFFF00).copy(alpha = 0.85f))
    }
}
