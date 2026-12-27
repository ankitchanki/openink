package io.github.parthkinkar.openink.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/** A whole step of travel in either direction. Values clamp rather than wrapping at the ends. */
internal object SecondaryScrub {
    fun steps(delta: Float, distancePerStep: Float): Int =
        if (!delta.isFinite() || !distancePerStep.isFinite() || distancePerStep <= 0f) 0
        else (delta / distancePerStep).toInt()

    /** Right and up increase thickness; left and down decrease. Ignore the minor axis. */
    fun widthDelta(dx: Float, dy: Float): Float =
        if (!dx.isFinite() || !dy.isFinite()) 0f else if (abs(dx) >= abs(dy)) dx else -dy

    fun index(start: Int, offset: Int, count: Int): Int =
        if (count <= 0) 0 else (start.toLong() + offset).coerceIn(0L, count - 1L).toInt()

    /** Match the existing −/+ slider even when starting at an off-grid preset like 1.35 pt. */
    fun width(start: Float, offset: Int, min: Float, max: Float, step: Float): Float {
        val initial = start.coerceIn(min, max)
        if (offset == 0 || !step.isFinite() || step <= 0f) return initial
        val at = initial / step
        val origin = if (offset > 0) floor(at + 0.01f) else ceil(at - 0.01f)
        return ((origin.toDouble() + offset) * step).coerceIn(min.toDouble(), max.toDouble()).toFloat()
    }

    fun commit(released: Boolean, changed: Boolean): Boolean = released && changed
    fun widthChanged(before: Float, after: Float): Boolean = abs(before - after) > 0.001f
}

/**
 * One recognizer owns this secondary control's tap and hold-slide. No change occurs on a mere
 * hold, release without movement, pre-hold scroll, multi-touch, or cancellation. Once the hold
 * activates, only the original pointer is tracked until lift, even if it leaves the chip bounds.
 * The main toolbar's drag-to-hide and the document's ink gestures do not participate.
 */
@Composable
internal fun Modifier.secondaryScrubGesture(
    label: String,
    tapLabel: String,
    stepDistance: Dp,
    onTap: () -> Unit,
    onBegin: () -> Unit,
    onSteps: (Int) -> Unit,
    onFinish: (released: Boolean) -> Unit,
    actions: List<CustomAccessibilityAction> = emptyList(),
    twoAxis: Boolean = false,
): Modifier {
    val tap by rememberUpdatedState(onTap)
    val begin by rememberUpdatedState(onBegin)
    val steps by rememberUpdatedState(onSteps)
    val finish by rememberUpdatedState(onFinish)
    val haptic = LocalHapticFeedback.current
    val distance = with(LocalDensity.current) { stepDistance.toPx() }
    return this.pointerInput(distance, twoAxis) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.isConsumed) return@awaitEachGesture
            down.consume()
            var position = down.position
            val shortTap: Boolean? = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                var released = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    position = change.position
                    if (change.isConsumed || event.changes.any { it.id != down.id && it.pressed } ||
                        (position - down.position).getDistance() > viewConfiguration.touchSlop) break
                    if (!change.pressed) {
                        released = change.changedToUp()
                        if (released) change.consume()
                        break
                    }
                    val final = awaitPointerEvent(PointerEventPass.Final)
                    if (final.changes.any { it.id == down.id && it.isConsumed }) break
                }
                released
            }
            if (shortTap != null) {
                if (shortTap) tap()
                return@awaitEachGesture
            }

            val start = position
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            var released = false
            var last = 0
            try {
                begin()
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed || event.changes.any { it.id != down.id && it.pressed }) break
                    val travel = change.position - start
                    val delta = if (twoAxis) SecondaryScrub.widthDelta(travel.x, travel.y) else travel.x
                    val at = SecondaryScrub.steps(delta, distance)
                    if (at != last) {
                        last = at
                        steps(at)
                    }
                    if (!change.pressed) {
                        released = change.changedToUp()
                        change.consume()
                        break
                    }
                    change.consume()
                }
            } finally {
                // Always clear the transient choice. Only a genuine up may commit it.
                finish(released)
            }
        }
    }.semantics {
        role = Role.Button
        contentDescription = label
        onClick(tapLabel) { tap(); true }
        customActions = actions
    }
}

/** A nonfocusable preview floats beside the bar and does not change its width, scroll or focus. */
@Composable
internal fun SecondaryScrubPreview(
    vertical: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Oi.colors
    val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
    val shape = RoundedCornerShape(18.dp)
    Popup(
        popupPositionProvider = remember(vertical, gap) { BesideBar(vertical, gap) },
        properties = PopupProperties(focusable = false, dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Column(
            Modifier.padding(12.dp)
                .shadow(10.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(shape).background(c.card).border(1.dp, c.outline, shape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            content = content,
        )
    }
}
