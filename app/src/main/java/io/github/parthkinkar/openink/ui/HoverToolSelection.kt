package io.github.parthkinkar.openink.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize
import io.github.parthkinkar.openink.canvas.Tool
import io.github.parthkinkar.openink.settings.ToolId
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Keep this a deliberate dwell, rather than selecting every tool the pen passes over. */
internal const val TOOL_HOVER_DWELL_MS = 500L

/**
 * Only tools that change the editor mode can be selected by hovering. A button that opens
 * a picker, toggles the ruler, pastes, exports, or otherwise performs an action is never invoked.
 */
internal fun ToolId.hoverSelectionTool(): Tool? = when (this) {
    ToolId.PEN, ToolId.TAPE, ToolId.HIGHLIGHTER, ToolId.ERASER, ToolId.LASSO, ToolId.SHAPE,
    ToolId.TEXT, ToolId.LASER, ToolId.STICKY, ToolId.TABLE, ToolId.SPACE -> canvasTool()
    ToolId.IMAGE, ToolId.RULER, ToolId.CLIPBOARD -> null
}

internal enum class HoverDwellAction { START, CANCEL, NONE }

/** One uninterrupted entry may fire only once; no second timer as the cursor moves. */
internal class HoverToolDwell {
    private var inside = false
    private var pending = false

    fun update(hoverMotion: Boolean, stylusInside: Boolean, cancel: Boolean): HoverDwellAction {
        if (cancel || !stylusInside) {
            reset()
            return HoverDwellAction.CANCEL
        }
        if (!hoverMotion || inside) return HoverDwellAction.NONE
        inside = true
        pending = true
        return HoverDwellAction.START
    }

    /** Called only after the timer; returns false if the hover already fired or was cancelled. */
    fun claim(): Boolean {
        if (!pending) return false
        pending = false
        return true
    }

    fun reset() {
        inside = false
        pending = false
    }
}

/**
 * Independent from hover names and thumbnail previews: this is opt-in, stylus only, and
 * does not consume any changes or alter normal tap / long-press behaviour.
 */
internal fun Modifier.selectToolOnStylusHover(id: ToolId, onSelect: ((Tool) -> Unit)?): Modifier {
    val tool = id.hoverSelectionTool() ?: return this
    return if (onSelect == null) this else this then HoverActionElement(tool) { onSelect(tool) }
}

/** The only action-button exceptions: non-destructive open-only navigation panels (never AI). */
internal enum class NavigationHoverTarget { PAGES, SEARCH }

internal fun Modifier.openNavigationOnStylusHover(target: NavigationHoverTarget, onOpen: (() -> Unit)?): Modifier =
    if (onOpen == null) this else this then HoverActionElement(target, onOpen)

private data class HoverActionElement(val target: Any, val action: () -> Unit) :
    ModifierNodeElement<HoverActionNode>() {
    override fun create() = HoverActionNode(target, action)
    override fun update(node: HoverActionNode) = node.update(target, action)
    override fun InspectorInfo.inspectableProperties() { name = "stylusHoverDwell" }
}

private class HoverActionNode(
    private var target: Any,
    private var action: () -> Unit,
) : Modifier.Node(), PointerInputModifierNode {
    private val dwell = HoverToolDwell()
    private var waiting: Job? = null

    fun update(target: Any, action: () -> Unit) {
        // A reordered toolbar can reuse this modifier for a different control. Cancel the old
        // hover timer; ordinary recompositions just update the callback without rearming it.
        if (target != this.target) stop()
        this.target = target
        this.action = action
    }

    override fun onPointerEvent(event: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pass != PointerEventPass.Initial) return
        val stylus = event.changes.firstOrNull { it.type == PointerType.Stylus && !it.pressed }
        val inside = stylus != null &&
            stylus.position.x >= 0f && stylus.position.x < bounds.width &&
            stylus.position.y >= 0f && stylus.position.y < bounds.height
        val cancel = event.type == PointerEventType.Exit || event.type == PointerEventType.Press ||
            event.changes.any { it.pressed }
        val motion = event.type == PointerEventType.Enter || event.type == PointerEventType.Move
        when (dwell.update(motion, inside, cancel)) {
            HoverDwellAction.START -> {
                waiting?.cancel()
                waiting = coroutineScope.launch {
                    delay(TOOL_HOVER_DWELL_MS)
                    if (isAttached && dwell.claim()) action()
                }
            }
            HoverDwellAction.CANCEL -> stop()
            HoverDwellAction.NONE -> Unit
        }
    }

    override fun onCancelPointerInput() = stop()
    override fun onDetach() = stop()

    private fun stop() {
        waiting?.cancel()
        waiting = null
        dwell.reset()
    }
}
