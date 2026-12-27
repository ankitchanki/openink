package io.github.parthkinkar.openink.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.parthkinkar.openink.canvas.FastScrollGeometry
import io.github.parthkinkar.openink.canvas.PagedCanvasView
import kotlin.math.roundToInt

/** A tiny editor-only rail; just its current thumb is a drag target. */
@Composable
internal fun FastPageScrollbar(canvas: PagedCanvasView, viewportTick: Int, modifier: Modifier = Modifier) {
    val state = remember(canvas, viewportTick) { canvas.fastScrollState() } ?: return
    val density = LocalDensity.current
    val c = Oi.colors
    var dragging by remember(canvas) { mutableStateOf(false) }
    BoxWithConstraints(modifier.fillMaxHeight().width(28.dp)) {
        val track = with(density) {
            FastScrollGeometry.track(maxHeight.toPx(), state.visibleFraction, 48.dp.toPx(), 16.dp.toPx())
        } ?: return@BoxWithConstraints
        val thumbTop = track.thumbTop(state.fraction)
        val thumbHeight = with(density) { track.thumbLength.toDp() }

        // A passive track: no pointer modifier here, so page gestures outside the thumb are untouched.
        Box(
            Modifier.align(Alignment.CenterEnd).padding(end = 7.dp)
                .width(2.dp).fillMaxHeight()
                .background(c.textMuted.copy(alpha = if (dragging) 0.4f else 0.18f), RoundedCornerShape(1.dp)),
        )
        Box(
            Modifier.absoluteOffset { IntOffset(0, thumbTop.roundToInt()) }
                .fillMaxWidth().height(thumbHeight)
                .semantics {
                    contentDescription = "Fast page scroll"
                    progressBarRangeInfo = ProgressBarRangeInfo(state.fraction, 0f..1f)
                    setProgress { canvas.seekFastScroll(it) }
                }
                .pointerInput(canvas, track.travel) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        var fraction = canvas.fastScrollState()?.fraction ?: return@awaitEachGesture
                        dragging = true
                        try {
                            // Stop any existing fling as soon as we catch the thumb.
                            canvas.seekFastScroll(fraction)
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                val dy = change.positionChange().y
                                if (dy.isFinite() && dy != 0f) {
                                    fraction = track.draggedFraction(fraction, dy)
                                    canvas.seekFastScroll(fraction)
                                }
                                change.consume()
                            }
                        } finally {
                            dragging = false
                        }
                    }
                },
        ) {
            Box(
                Modifier.align(Alignment.CenterEnd).padding(end = if (dragging) 4.dp else 5.dp)
                    .width(if (dragging) 8.dp else 6.dp).fillMaxHeight()
                    .background(c.primary.copy(alpha = if (dragging) 1f else 0.82f), RoundedCornerShape(4.dp)),
            )
        }
    }
}
