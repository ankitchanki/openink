package io.github.parthkinkar.openink.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.parthkinkar.openink.settings.ToolId
import io.github.parthkinkar.openink.settings.ToolbarPosition
import kotlin.math.roundToInt

/** Release, not the hold itself, commits a visibility change. */
internal object ToolbarDropDecision {
    fun accepts(active: Boolean, moved: Boolean, cancelled: Boolean, visibleCount: Int, position: Offset, target: Rect?): Boolean =
        active && moved && !cancelled && visibleCount > 1 && target?.contains(position) == true
}

/** One drag shared between the source toolbar button and the dock-independent drop overlay. */
internal class ToolbarDragState {
    var tool by mutableStateOf<ToolId?>(null)
        private set
    var pointer by mutableStateOf(Offset.Zero)
        private set
    var target by mutableStateOf<Rect?>(null)
        private set
    private var origin = Offset.Zero
    val startPoint: Offset get() = origin
    /** Root-coordinate rectangle of both the main drawing bar and its optional settings bar. */
    var dockBounds by mutableStateOf<Rect?>(null)
        private set
    private var moved = false
    private var minimumMovement = 0f

    fun begin(id: ToolId, point: Offset, touchSlop: Float): Boolean {
        if (tool != null) return false
        origin = point
        pointer = point
        target = null
        moved = false
        minimumMovement = touchSlop
        tool = id
        return true
    }

    fun updateDockBounds(bounds: Rect) {
        dockBounds = bounds.takeIf { it.width > 0f && it.height > 0f }
    }

    fun updateTarget(bounds: Rect) {
        if (tool != null) target = bounds
    }

    fun move(id: ToolId, point: Offset) {
        if (tool != id) return
        pointer = point
        if ((point - origin).getDistance() > minimumMovement) moved = true
    }

    fun finish(id: ToolId, point: Offset, visibleCount: Int): Boolean {
        if (tool != id) return false
        move(id, point)
        val accepted = ToolbarDropDecision.accepts(true, moved, false, visibleCount, point, target)
        cancel()
        return accepted
    }

    fun cancel(id: ToolId? = null) {
        if (id != null && tool != id) return
        tool = null
        target = null
        moved = false
    }
}

/**
 * A single recognizer owns a button's tap and hold/drag. A pre-hold movement cancels the tap so
 * the dock can scroll. After a hold it captures only the original pointer; merely releasing,
 * multi-touch, cancellation, and releasing outside the measured bin all leave the tool visible.
 */
@Composable
internal fun DragHideToolButton(
    label: String, id: ToolId, count: Int, drag: ToolbarDragState,
    modifier: Modifier, onClick: () -> Unit, onHide: () -> Unit, icon: @Composable () -> Unit,
) {
    val click by rememberUpdatedState(onClick)
    val hide by rememberUpdatedState(onHide)
    val visibleCount by rememberUpdatedState(count)
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val haptic = LocalHapticFeedback.current
    fun root(point: Offset): Offset? = coordinates?.takeIf { it.isAttached }?.localToRoot(point)

    Box(
        modifier
            .hoverName(label)
            .size(BarButtonSize)
            .clip(CircleShape)
            .alpha(if (drag.tool == id) 0.35f else 1f)
            .onGloballyPositioned { coordinates = it }
            .pointerInput(id, drag) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    var local = down.position
                    val shortTap: Boolean? = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        var released = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            local = change.position
                            if (change.isConsumed || event.changes.any { it.id != down.id && it.pressed } ||
                                (local - down.position).getDistance() > viewConfiguration.touchSlop) break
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
                        if (shortTap) click()
                        return@awaitEachGesture
                    }
                    if (visibleCount <= 1 || !drag.begin(id, root(local) ?: return@awaitEachGesture, viewConfiguration.touchSlop)) return@awaitEachGesture
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.isConsumed || event.changes.any { it.id != down.id && it.pressed }) break
                            val point = root(change.position) ?: break
                            if (!change.pressed) {
                                val isUp = change.changedToUp()
                                change.consume()
                                if (isUp && drag.finish(id, point, visibleCount)) hide()
                                break
                            }
                            drag.move(id, point)
                            change.consume()
                        }
                    } finally {
                        drag.cancel(id)
                    }
                }
            }
            .semantics {
                role = Role.Button
                contentDescription = label
                onClick("Select $label") { click(); true }
                // An explicitly chosen accessibility action is equivalent to a successful drop.
                customActions = if (visibleCount > 1) listOf(CustomAccessibilityAction("Hide $label") {
                    if (visibleCount <= 1) false else { hide(); true }
                }) else emptyList()
            },
        contentAlignment = Alignment.Center,
    ) { icon() }
}

/**
 * Keep the bin one small gap into the canvas from the actual combined toolbar bounds. On the
 * parallel axis it is centered near the held tool, not the screen center and not the moving pen.
 * All rectangle/point inputs here use the overlay's local coordinate system.
 */
internal object ToolbarDropPlacement {
    fun position(
        toolbar: ToolbarPosition, dock: Rect?, held: Offset, viewport: IntSize,
        target: IntSize, gap: Int, margin: Int, fallbackInset: Int,
    ): IntOffset {
        val desiredX = when (toolbar) {
            ToolbarPosition.TOP, ToolbarPosition.BOTTOM -> held.x - target.width / 2f
            ToolbarPosition.LEFT -> (dock?.right ?: fallbackInset.toFloat()) + gap
            ToolbarPosition.RIGHT -> (dock?.left ?: (viewport.width - fallbackInset).toFloat()) - gap - target.width
        }
        val desiredY = when (toolbar) {
            ToolbarPosition.TOP -> (dock?.bottom ?: fallbackInset.toFloat()) + gap
            ToolbarPosition.BOTTOM -> (dock?.top ?: (viewport.height - fallbackInset).toFloat()) - gap - target.height
            ToolbarPosition.LEFT, ToolbarPosition.RIGHT -> held.y - target.height / 2f
        }
        val maxX = (viewport.width - target.width).coerceAtLeast(0)
        val maxY = (viewport.height - target.height).coerceAtLeast(0)
        val minX = margin.coerceIn(0, maxX)
        val minY = margin.coerceIn(0, maxY)
        return IntOffset(
            desiredX.roundToInt().coerceIn(minX, (maxX - margin).coerceAtLeast(minX)),
            desiredY.roundToInt().coerceIn(minY, (maxY - margin).coerceAtLeast(minY)),
        )
    }
}

/**
 * Root-level visual feedback, with no touch interception. The target is measured and placed
 * directly beside the actual toolbar; its hit rectangle and pointer both use root coordinates.
 */
@Composable
internal fun ToolbarToolDropOverlay(
    drag: ToolbarDragState, state: ToolbarState, toolbar: ToolbarPosition, fallbackInset: Dp,
) {
    val c = Oi.colors
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val radius = with(density) { 24.dp.toPx() }
    val gap = with(density) { 10.dp.roundToPx() }
    val margin = with(density) { 8.dp.roundToPx() }
    val fallback = with(density) { fallbackInset.roundToPx() }
    val over = drag.tool != null && drag.target?.contains(drag.pointer) == true
    val emphasis by animateFloatAsState(if (over) 1.12f else 1f, tween(100), label = "drop emphasis")
    val targetColor by animateColorAsState(if (over) c.danger else c.outline, tween(100), label = "drop target")
    Box(Modifier.fillMaxSize().onGloballyPositioned { rootOrigin = it.positionInRoot() }) {
        Layout(
            modifier = Modifier.fillMaxSize(),
            content = {
                AnimatedVisibility(
                    visible = drag.tool != null,
                    enter = fadeIn(tween(120)) + scaleIn(tween(120), initialScale = 0.84f),
                    exit = fadeOut(tween(90)) + scaleOut(tween(90), targetScale = 0.9f),
                ) {
                    Row(
                        Modifier.onGloballyPositioned { drag.updateTarget(it.boundsInRoot()) }
                            .shadow(12.dp, RoundedCornerShape(28.dp))
                            .clip(RoundedCornerShape(28.dp)).background(c.card)
                            .border(2.dp, targetColor, RoundedCornerShape(28.dp))
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(32.dp).graphicsLayer { scaleX = emphasis; scaleY = emphasis }, contentAlignment = Alignment.Center) {
                            SymIcon(Sym.Delete, size = 28.dp, tint = if (over) c.danger else c.textMuted, contentDescription = "Hide tool drop target")
                        }
                        Text(if (over) "Release to hide" else "Drop to hide", style = OiType.Button, color = if (over) c.danger else c.text)
                    }
                }
            },
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val child = measurables.firstOrNull()?.measure(Constraints(
                maxWidth = (width - 2 * margin).coerceAtLeast(0),
                maxHeight = (height - 2 * margin).coerceAtLeast(0),
            ))
            val localDock = drag.dockBounds?.let { bounds ->
                Rect(bounds.left - rootOrigin.x, bounds.top - rootOrigin.y,
                    bounds.right - rootOrigin.x, bounds.bottom - rootOrigin.y)
            }
            val at = child?.let {
                ToolbarDropPlacement.position(toolbar, localDock, drag.startPoint - rootOrigin,
                    IntSize(width, height), IntSize(it.width, it.height), gap, margin, fallback)
            }
            layout(width, height) { if (child != null && at != null) child.place(at.x, at.y) }
        }
        drag.tool?.let { tool ->
            Box(
                Modifier.offset {
                    IntOffset((drag.pointer.x - rootOrigin.x - radius).roundToInt(), (drag.pointer.y - rootOrigin.y - radius).roundToInt())
                }.size(48.dp).shadow(10.dp, CircleShape).clip(CircleShape)
                    .background(c.primarySoft).border(1.5.dp, c.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) { with(state) { ToolGlyph(tool, c.onPrimarySoft) } }
        }
    }
}
