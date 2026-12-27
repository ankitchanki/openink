package io.github.parthkinkar.openink.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.parthkinkar.openink.canvas.EraserMode
import io.github.parthkinkar.openink.canvas.EraserSize
import io.github.parthkinkar.openink.canvas.FavouritePen
import io.github.parthkinkar.openink.canvas.PenType
import io.github.parthkinkar.openink.canvas.Tool
import io.github.parthkinkar.openink.canvas.WidthKind
import io.github.parthkinkar.openink.settings.FocusPaletteShortcut
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Only the three ordinary writing tools can replace the full toolbar, never editing modals. */
internal object WritingFocusMode {
    fun allowed(enabled: Boolean, tool: Tool, blocked: Boolean): Boolean =
        enabled && !blocked && (tool == Tool.PEN || tool == Tool.HIGHLIGHTER || tool == Tool.ERASER)
}

/** Equal angular spacing with twelve o'clock first. All sizes are in the same coordinate units. */
internal object RadialDockGeometry {
    fun offset(index: Int, count: Int, radius: Float): Offset {
        if (count <= 0) return Offset.Zero
        val angle = -PI / 2 + 2 * PI * index / count
        return Offset((cos(angle) * radius).toFloat(), (sin(angle) * radius).toFloat())
    }

    fun buttonSize(diameter: Float): Float = (diameter * 0.19f).coerceIn(28f, 42f)
    fun radius(diameter: Float): Float = (diameter - buttonSize(diameter)) / 2 - 9f
    fun useRing(diameter: Float): Boolean = diameter >= 152f

    fun position(pane: IntRect, anchor: Offset?, childWidth: Int, childHeight: Int, margin: Int): IntOffset {
        val x = if (anchor == null) pane.right - margin - childWidth else anchor.x.roundToInt() - childWidth / 2
        val y = if (anchor == null) pane.top + (pane.height - childHeight) / 2 else anchor.y.roundToInt() - childHeight / 2
        val left = pane.left + margin
        val top = pane.top + margin
        return IntOffset(x.coerceIn(left, (pane.right - margin - childWidth).coerceAtLeast(left)),
            y.coerceIn(top, (pane.bottom - margin - childHeight).coerceAtLeast(top)))
    }
}

/** Saved fractions of the collapsed puck's usable travel, never raw screen coordinates. */
internal data class FocusPuckPosition(val x: Float = 1f, val y: Float = 0.5f)

internal object FocusPuckGeometry {
    /** Keep the puck outside the sidebar, top controls and other reserved screen edges. */
    fun inset(pane: IntRect, left: Int, top: Int, right: Int, bottom: Int): IntRect {
        val l = (pane.left + left.coerceAtLeast(0)).coerceAtMost(pane.right)
        val t = (pane.top + top.coerceAtLeast(0)).coerceAtMost(pane.bottom)
        val r = (pane.right - right.coerceAtLeast(0)).coerceAtLeast(l)
        val b = (pane.bottom - bottom.coerceAtLeast(0)).coerceAtLeast(t)
        return IntRect(l, t, r, b)
    }

    private fun travel(size: Int, bubble: Int, margin: Int): Float =
        (size - bubble - 2 * margin).coerceAtLeast(0).toFloat()

    fun center(pane: IntRect, position: FocusPuckPosition, width: Int, height: Int, margin: Int): Offset {
        // Normally margin + half the dock. In an unusually narrow pane it is measured smaller.
        return Offset(
            pane.left + (margin + width / 2f).coerceAtMost(pane.width / 2f) +
                travel(pane.width, width, margin) * position.x.coerceIn(0f, 1f),
            pane.top + (margin + height / 2f).coerceAtMost(pane.height / 2f) +
                travel(pane.height, height, margin) * position.y.coerceIn(0f, 1f),
        )
    }

    fun move(pane: IntRect, position: FocusPuckPosition, delta: Offset, width: Int, height: Int, margin: Int): FocusPuckPosition {
        val horizontal = travel(pane.width, width, margin)
        val vertical = travel(pane.height, height, margin)
        return FocusPuckPosition(
            if (horizontal > 0f) (position.x + delta.x / horizontal).coerceIn(0f, 1f) else position.x,
            if (vertical > 0f) (position.y + delta.y / vertical).coerceIn(0f, 1f) else position.y,
        )
    }
}

/** The very same gesture is either a tap or a drag, never both on pointer-up. */
internal class FocusPuckDrag(private val start: Offset, private val slop: Float) {
    var moved = false
        private set
    private var previous = start

    fun step(point: Offset): Offset {
        if (!moved) {
            if ((point - start).getDistance() <= slop) return Offset.Zero
            moved = true
        }
        return (point - previous).also { previous = point }
    }
}

/** The palette is anchored at the tap/pen point, independently of the movable closed puck. */
@Composable
internal fun WritingFocusDockPlacement(
    pane: IntRect, anchor: Offset?, open: Boolean,
    savedPuck: FocusPuckPosition, onSavePuck: (FocusPuckPosition) -> Unit,
    savedShortcuts: List<FocusPaletteShortcut>, onSaveShortcuts: (List<FocusPaletteShortcut>) -> Unit,
    state: ToolbarState, onPuckTap: (Offset) -> Unit, onDismiss: () -> Unit, onRestore: () -> Unit,
) {
    val density = LocalDensity.current
    val margin = with(density) { 8.dp.roundToPx() }
    val bubble = with(density) { BarButtonSize.roundToPx() }
    val collapsedWidth = with(density) { (BarButtonSize * 2).roundToPx() }
    val cardWidth = with(density) { (minOf(pane.width, pane.height) - 2 * margin).coerceAtLeast(1).toDp() }.coerceAtMost(224.dp)
    var puck by remember(savedPuck) { mutableStateOf(savedPuck) }
    val puckCenter = FocusPuckGeometry.center(pane, puck, collapsedWidth, bubble, margin)

    Layout(content = {
        WritingFocusDock(
            state = state, open = open, cardWidth = cardWidth,
            savedShortcuts = savedShortcuts, onSaveShortcuts = onSaveShortcuts,
            onToggle = { onPuckTap(puckCenter) }, onDismiss = onDismiss, onRestore = onRestore,
            onMove = { delta -> puck = FocusPuckGeometry.move(pane, puck, delta, collapsedWidth, bubble, margin) },
            onMoveEnd = { onSavePuck(puck) },
        )
    }, modifier = Modifier.fillMaxSize()) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val child = measurables.single().measure(Constraints(
            maxWidth = (pane.width - 2 * margin).coerceIn(0, width),
            maxHeight = (pane.height - 2 * margin).coerceIn(0, height),
        ))
        // Keep the short exit animation at the opening point; return the closed puck to its
        // saved position, not the pen point where the temporary palette appeared.
        val point = if (open || child.width > collapsedWidth + 1 || child.height > bubble + 1) anchor ?: puckCenter else puckCenter
        val p = RadialDockGeometry.position(pane, point, child.width, child.height, margin)
        layout(width, height) {
            child.place(p.x.coerceIn(0, (width - child.width).coerceAtLeast(0)),
                p.y.coerceIn(0, (height - child.height).coerceAtLeast(0)))
        }
    }
}

private enum class FocusSection { RING, TOOLS, COLOURS, SIZE, CUSTOMIZE }
private enum class RingAction(val label: String) {
    COLOUR("Ink colour"), SIZE("Thickness"), UNDO("Undo"), REDO("Redo"),
    RESTORE("Restore full toolbar"), CLOSE("Close quick palette"), ERASER("Eraser"), HIGHLIGHTER("Highlighter"),
    PEN("Pen"), PEN_STYLES("Pen styles & favourites"), CUSTOMIZE("Customize quick palette"),
}

/**
 * The small puck is ordinary in-place UI. The circle blocks only its own touch area, so touching
 * the surrounding paper dismisses the palette and still begins a normal stroke.
 */
@Composable
private fun WritingFocusDock(
    state: ToolbarState, open: Boolean, cardWidth: Dp,
    savedShortcuts: List<FocusPaletteShortcut>, onSaveShortcuts: (List<FocusPaletteShortcut>) -> Unit,
    onToggle: () -> Unit, onDismiss: () -> Unit, onRestore: () -> Unit,
    onMove: (Offset) -> Unit, onMoveEnd: () -> Unit,
) {
    val c = Oi.colors
    var section by remember { mutableStateOf(FocusSection.RING) }
    var shortcuts by remember(savedShortcuts) { mutableStateOf(savedShortcuts) }
    val customize: (List<FocusPaletteShortcut>) -> Unit = { next ->
        shortcuts = next
        onSaveShortcuts(next)
    }
    val back: () -> Unit = { section = FocusSection.RING }
    val select: (() -> Unit) -> Unit = { action ->
        if (open) { action(); onDismiss() }
    }
    LaunchedEffect(open) { if (!open) section = FocusSection.RING }
    val visibility = remember { MutableTransitionState(open) }.apply { targetState = open }
    Box(contentAlignment = Alignment.Center) {
        if (!open && visibility.isIdle && !visibility.currentState) FloatingBar(dock = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MovablePuck(onToggle, onMove, onMoveEnd) {
                    Box(Modifier.size(34.dp).background(c.card, CircleShape), contentAlignment = Alignment.Center) {
                        QuickToolGlyph(state.tool, state, c.text)
                    }
                }
                BarButton(onClick = onRestore, name = "Restore full toolbar") {
                    SymIcon(Sym.Expand, size = 20.dp, tint = c.textMuted, contentDescription = "Restore full toolbar")
                }
            }
        }
        AnimatedVisibility(
            visibleState = visibility,
            enter = fadeIn(tween(120)) + scaleIn(
                spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                initialScale = 0.68f, transformOrigin = TransformOrigin.Center,
            ),
            exit = fadeOut(tween(90)) + scaleOut(tween(90), targetScale = 0.82f, transformOrigin = TransformOrigin.Center),
        ) {
            Crossfade(targetState = section, animationSpec = tween(120), label = "quick palette section") { shown ->
                // Outgoing content cannot act during the very short crossfade.
                val active = open && section == shown
                val choose: (() -> Unit) -> Unit = { action -> if (active) select(action) }
                when (shown) {
                    FocusSection.RING -> MainRing(
                        size = cardWidth, state = state, shortcuts = shortcuts,
                        onSection = { if (active) section = it },
                        onSelect = choose,
                        onClose = { if (active) onDismiss() },
                        onRestore = { if (active) onRestore() },
                    )
                    FocusSection.TOOLS -> ToolsCarousel(cardWidth, state, { if (active) back() }, choose)
                    FocusSection.COLOURS -> ColourRing(cardWidth, state, { if (active) back() }, choose)
                    FocusSection.SIZE -> SizeRing(cardWidth, state, { if (active) back() }, choose)
                    FocusSection.CUSTOMIZE -> CustomizePalette(cardWidth, shortcuts, { if (active) back() }) {
                        if (active) customize(it)
                    }
                }
            }
        }
    }
}

/**
 * A single pointer recognizer gives the drag exclusive ownership of pointer-up after slop.
 * Unlike stacking click and drag recognizers, a completed move can never open the palette.
 */
@Composable
private fun MovablePuck(
    onTap: () -> Unit, onMove: (Offset) -> Unit, onMoveEnd: () -> Unit, content: @Composable () -> Unit,
) {
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val tap by rememberUpdatedState(onTap)
    val move by rememberUpdatedState(onMove)
    val finish by rememberUpdatedState(onMoveEnd)
    val label = "Open quick writing palette; drag to move"
    Box(
        Modifier.hoverName(label).size(BarButtonSize).clip(CircleShape)
            .onGloballyPositioned { coordinates = it }
            .semantics {
                role = Role.Button
                contentDescription = label
                onClick(label = "Open quick writing palette") { tap(); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (down.isConsumed) return@awaitEachGesture
                    val start = coordinates?.takeIf { it.isAttached }?.localToRoot(down.position)
                        ?: return@awaitEachGesture
                    val gesture = FocusPuckDrag(start, viewConfiguration.touchSlop)
                    down.consume()
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.isConsumed || event.changes.any { it.id != down.id && it.pressed }) break
                            // Use root coordinates, since this widget moves under the pointer.
                            val point = coordinates?.takeIf { it.isAttached }?.localToRoot(change.position) ?: break
                            val delta = gesture.step(point)
                            if (delta != Offset.Zero) move(delta)
                            change.consume()
                            if (!change.pressed) {
                                if (!gesture.moved) tap()
                                break
                            }
                        }
                    } finally {
                        if (gesture.moved) finish()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun RadialPlate(size: Dp, content: @Composable BoxScope.() -> Unit) {
    val c = Oi.colors
    Box(
        Modifier.size(size).shadow(14.dp, CircleShape).clip(CircleShape).background(c.card)
            .border(1.dp, c.outline, CircleShape)
            .pointerInput(Unit) { detectTapGestures(onTap = {}) },
        contentAlignment = Alignment.Center,
    ) {
        // The thin interior ring is a quiet visual guide, not an additional touch target.
        Box(Modifier.size(size * 0.70f).border(1.dp, c.outline.copy(alpha = 0.75f), CircleShape))
        content()
    }
}

@Composable
private fun BoxScope.RingItem(index: Int, count: Int, size: Dp, content: @Composable () -> Unit) {
    val p = RadialDockGeometry.offset(index, count, RadialDockGeometry.radius(size.value))
    Box(Modifier.align(Alignment.Center).offset(x = p.x.dp, y = p.y.dp)) { content() }
}

@Composable
private fun RadialButton(
    label: String, size: Dp, onClick: () -> Unit, selected: Boolean = false, enabled: Boolean = true,
    icon: @Composable (Color) -> Unit,
) {
    val c = Oi.colors
    val tint = when { !enabled -> c.textFaint; selected -> c.onPrimarySoft; else -> c.text }
    Box(
        Modifier.hoverName(label).size(size).clip(CircleShape)
            .background(if (selected) c.primarySoft else c.field)
            .border(1.dp, if (selected) c.primary else c.outline, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label; this.selected = selected },
        contentAlignment = Alignment.Center,
    ) { icon(tint) }
}

@Composable
private fun MainRing(
    size: Dp, state: ToolbarState, shortcuts: List<FocusPaletteShortcut>, onSection: (FocusSection) -> Unit,
    onSelect: (() -> Unit) -> Unit, onClose: () -> Unit, onRestore: () -> Unit,
) {
    val actions = shortcuts.distinct().map { RingAction.valueOf(it.name) } +
        listOf(RingAction.RESTORE, RingAction.CLOSE, RingAction.CUSTOMIZE)
    val button = RadialDockGeometry.buttonSize(size.value).dp
    if (RadialDockGeometry.useRing(size.value)) {
        RadialPlate(size) {
            actions.forEachIndexed { index, action ->
                RingItem(index, actions.size, size) {
                    MainRingButton(action, button, state, onSection, onSelect, onClose, onRestore)
                }
            }
            RadialButton(
                "Tools and pen styles: ${writingToolLabel(state.tool)}",
                (size.value * 0.28f).coerceIn(42f, 60f).dp,
                { onSection(FocusSection.TOOLS) }, selected = true,
            ) { tint -> QuickToolGlyph(state.tool, state, tint) }
        }
    } else {
        // An unusually small split pane cannot fit a usable ring: retain every shortcut in a scrollable card.
        CompactCard(size) {
            BarPill("Tools / pen styles", Sym.InkPen, "Tools and pen styles", onClick = { onSection(FocusSection.TOOLS) })
            actions.chunked(4).forEach { row ->
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { MainRingButton(it, 34.dp, state, onSection, onSelect, onClose, onRestore) }
                }
            }
        }
    }
}

@Composable
private fun MainRingButton(
    action: RingAction, size: Dp, state: ToolbarState, onSection: (FocusSection) -> Unit,
    onSelect: (() -> Unit) -> Unit, onClose: () -> Unit, onRestore: () -> Unit,
) {
    val c = Oi.colors
    val enabled = when (action) {
        RingAction.UNDO -> state.canUndo
        RingAction.REDO -> state.canRedo
        RingAction.COLOUR -> state.tool != Tool.ERASER
        else -> true
    }
    val chosen = (action == RingAction.ERASER && state.tool == Tool.ERASER) ||
        (action == RingAction.HIGHLIGHTER && state.tool == Tool.HIGHLIGHTER) ||
        (action == RingAction.PEN && state.tool == Tool.PEN)
    val label = when (action) {
        RingAction.COLOUR -> "Ink colour #${hexColour(state.color)}"
        RingAction.SIZE -> if (state.tool == Tool.ERASER) "Eraser size" else "Thickness ${formatWidth(currentPresets(state).current)}"
        else -> action.label
    }
    RadialButton(label, size, enabled = enabled, selected = chosen, onClick = {
        when (action) {
            RingAction.COLOUR -> onSection(FocusSection.COLOURS)
            RingAction.SIZE -> onSection(FocusSection.SIZE)
            RingAction.UNDO -> onSelect(state.onUndo)
            RingAction.REDO -> onSelect(state.onRedo)
            RingAction.RESTORE -> onRestore()
            RingAction.CLOSE -> onClose()
            RingAction.ERASER -> onSelect { state.onTool(Tool.ERASER) }
            RingAction.HIGHLIGHTER -> onSelect { state.onTool(Tool.HIGHLIGHTER) }
            RingAction.PEN -> onSelect { state.onTool(Tool.PEN) }
            RingAction.PEN_STYLES -> onSection(FocusSection.TOOLS)
            RingAction.CUSTOMIZE -> onSection(FocusSection.CUSTOMIZE)
        }
    }) { tint ->
        when (action) {
            RingAction.COLOUR -> Box(Modifier.size(19.dp).background(if (enabled) state.color.inkAt(state.night) else c.textFaint, CircleShape).border(1.dp, c.outline, CircleShape))
            RingAction.SIZE -> SymIcon(Sym.LineWeight, size = 20.dp, tint = tint)
            RingAction.UNDO -> SymIcon(Sym.Undo, size = 21.dp, tint = tint)
            RingAction.REDO -> SymIcon(Sym.Redo, size = 21.dp, tint = tint)
            RingAction.RESTORE -> SymIcon(Sym.Expand, size = 21.dp, tint = tint)
            RingAction.CLOSE -> SymIcon(Sym.Close, size = 19.dp, tint = tint)
            RingAction.ERASER -> QuickToolGlyph(Tool.ERASER, state, tint)
            RingAction.HIGHLIGHTER -> QuickToolGlyph(Tool.HIGHLIGHTER, state, tint)
            RingAction.PEN -> QuickToolGlyph(Tool.PEN, state, tint)
            RingAction.PEN_STYLES -> SymIcon(Sym.InkPen, size = 20.dp, tint = tint)
            RingAction.CUSTOMIZE -> SymIcon(Sym.Tune, size = 20.dp, tint = tint)
        }
    }
}

/** Show included shortcuts first, with simple add/remove and explicit ordering controls. */
@Composable
private fun CustomizePalette(
    size: Dp, actions: List<FocusPaletteShortcut>, onBack: () -> Unit,
    onChange: (List<FocusPaletteShortcut>) -> Unit,
) {
    val c = Oi.colors
    CompactCard(size) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            BarSymChoice(Sym.ArrowBack, "Back to quick palette", false, onBack)
            Text("Customize quick palette", style = OiType.Button, color = c.text, maxLines = 2)
        }
        Text("Add or remove shortcuts and change their order. Restore and Close always stay available.",
            style = OiType.Meta, color = c.textMuted)
        for (action in actions + FocusPaletteShortcut.entries.filter { it !in actions }) {
            val index = actions.indexOf(action)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(action.label, Modifier.weight(1f), style = OiType.Meta, color = c.text)
                if (index >= 0) {
                    RadialButton("Move ${action.label} up", 28.dp,
                        { onChange(FocusPaletteShortcut.move(actions, action, -1)) }, enabled = index > 0) {
                        SymIcon(Sym.ArrowUpward, size = 15.dp, tint = it)
                    }
                    RadialButton("Move ${action.label} down", 28.dp,
                        { onChange(FocusPaletteShortcut.move(actions, action, 1)) }, enabled = index < actions.lastIndex) {
                        SymIcon(Sym.ArrowDownward, size = 15.dp, tint = it)
                    }
                }
                RadialButton(if (index >= 0) "Remove ${action.label}" else "Add ${action.label}", 28.dp,
                    { onChange(FocusPaletteShortcut.toggle(actions, action)) }) {
                    SymIcon(if (index >= 0) Sym.Close else Sym.Add, size = 17.dp, tint = it)
                }
            }
        }
        BarPill("Reset", Sym.RestartAlt, "Restore default quick palette", onClick = { onChange(FocusPaletteShortcut.defaults) })
    }
}

@Composable
private fun ColourRing(size: Dp, state: ToolbarState, onBack: () -> Unit, onSelect: (() -> Unit) -> Unit) {
    val c = Oi.colors
    val colours = (listOf(state.color) + state.palette).distinct()
    val perPage = if (colours.size > 8) 7 else 8
    val pages = colours.chunked(perPage)
    var page by remember(colours) { mutableStateOf(0) }
    val current = pages[page.coerceIn(0, pages.lastIndex)]
    val choices = current.size + if (pages.size > 1) 1 else 0
    val button = RadialDockGeometry.buttonSize(size.value).dp

    @Composable
    fun Swatch(ink: Color, touch: Dp) {
        RadialButton("Ink colour #${hexColour(ink)}", touch, { onSelect { state.onColor(ink) } }, selected = ink == state.color) {
            Box(Modifier.size(touch * 0.59f).background(ink.inkAt(state.night), CircleShape).border(1.dp, c.outline, CircleShape))
        }
    }

    if (RadialDockGeometry.useRing(size.value)) RadialPlate(size) {
        current.forEachIndexed { index, ink ->
            RingItem(index, choices, size) { Swatch(ink, button) }
        }
        if (pages.size > 1) RingItem(current.size, choices, size) {
            RadialButton("More colours, page ${page + 1} of ${pages.size}", button, { page = (page + 1) % pages.size }) {
                SymIcon(Sym.ChevronRight, size = 21.dp, tint = it)
            }
        }
        RadialButton("Back to writing controls, current colour #${hexColour(state.color)}", 48.dp, onBack, selected = true) { tint ->
            Box(Modifier.size(24.dp).background(state.color.inkAt(state.night), CircleShape).border(1.5.dp, tint, CircleShape))
        }
    } else CompactCard(size) {
        BarPill("Back", Sym.ArrowBack, "Back to writing controls", onClick = onBack)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            colours.forEach { Swatch(it, 34.dp) }
        }
    }
}

@Composable
private fun SizeRing(size: Dp, state: ToolbarState, onBack: () -> Unit, onSelect: (() -> Unit) -> Unit) {
    val button = RadialDockGeometry.buttonSize(size.value).dp
    val erasing = state.tool == Tool.ERASER
    val choices = if (erasing) EraserSize.entries.size + 1 else currentPresets(state).values.size

    @Composable
    fun Choice(index: Int, touch: Dp) {
        if (erasing && index == EraserSize.entries.size) {
            val label = if (state.eraserMode == EraserMode.PARTIAL) "Partial" else "Whole"
            RadialButton("Eraser mode: $label. Toggle", touch, {
                onSelect { state.onEraserMode(if (state.eraserMode == EraserMode.PARTIAL) EraserMode.STROKE else EraserMode.PARTIAL) }
            }) { tint -> Text(if (state.eraserMode == EraserMode.PARTIAL) "P" else "W", style = OiType.Button, color = tint) }
        } else if (erasing) {
            val eraser = EraserSize.entries[index]
            RadialButton("${eraser.name.lowercase()} eraser", touch, { onSelect { state.onEraserSize(eraser) } }, selected = state.eraserSize == eraser) { tint ->
                Box(Modifier.size((7 + 6 * index).dp).border(1.5.dp, tint, CircleShape))
            }
        } else {
            val kind = currentWidthKind(state)
            val presets = state.widths.getValue(kind)
            val value = presets.values[index]
            RadialButton("Thickness ${formatWidth(value)}", touch, { onSelect { state.onWidths(kind, presets.pick(index)) } }, selected = presets.shown == index) { tint ->
                Box(Modifier.size((6 + 4 * index).dp).background(tint, CircleShape))
            }
        }
    }

    if (RadialDockGeometry.useRing(size.value)) RadialPlate(size) {
        repeat(choices) { index -> RingItem(index, choices, size) { Choice(index, button) } }
        val hint = if (erasing) state.eraserSize.name.lowercase() else formatWidth(currentPresets(state).current)
        RadialButton("Back to writing controls. Current size $hint", 52.dp, onBack, selected = true) { tint ->
            Text(hint, style = OiType.Meta.copy(fontSize = 10.sp), color = tint, maxLines = 1)
        }
    } else CompactCard(size) {
        BarPill("Back", Sym.ArrowBack, "Back to writing controls", onClick = onBack)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(choices) { Choice(it, 34.dp) }
        }
    }
}

/** One small carousel, with the same actual brush samples as the normal pen picker. */
@Composable
private fun ToolsCarousel(size: Dp, state: ToolbarState, onBack: () -> Unit, onSelect: (() -> Unit) -> Unit) {
    val c = Oi.colors
    CompactCard(size) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            BarSymChoice(Sym.ArrowBack, "Back to writing controls", false, onBack)
            Text("Tools & pen styles", style = OiType.Button, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(Tool.PEN, Tool.HIGHLIGHTER, Tool.ERASER).forEach { tool ->
                RadialButton(writingToolLabel(tool), 38.dp, { onSelect { state.onTool(tool) } }, selected = tool == state.tool) { tint ->
                    QuickToolGlyph(tool, state, tint)
                }
            }
        }
        Text("Pen styles · swipe", style = OiType.Meta, color = c.textMuted)
        LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(PenType.entries) { pen ->
                val ink = state.penColor(pen)
                val preview = if (pen == state.penType) state.penInUse else
                    FavouritePen(pen, ink.toArgb(), state.widths.getValue(pen.kind).current, state.lineStyle, state.nibAngle).clean()
                PenStyleTile(pen.label, preview, ink.inkAt(state.night), state.tool == Tool.PEN && pen == state.penType) {
                    onSelect { state.onTool(Tool.PEN); state.onPenType(pen) }
                }
            }
            items(state.favouritePens) { favourite ->
                PenStyleTile("Saved ${favourite.type.label}", favourite, state.favouriteColor(favourite).inkAt(state.night),
                    state.tool == Tool.PEN && favourite == state.penInUse) {
                    onSelect { state.onTool(Tool.PEN); state.onFavouritePen(favourite) }
                }
            }
        }
    }
}

@Composable
private fun PenStyleTile(label: String, pen: FavouritePen, ink: Color, selected: Boolean, onClick: () -> Unit) {
    val c = Oi.colors
    val shape = RoundedCornerShape(14.dp)
    val fill = if (selected) c.primarySoft else c.field
    val tint = if (selected) c.onPrimarySoft else c.text
    Column(
        Modifier.width(78.dp).clip(shape).background(fill)
            .border(1.dp, if (selected) c.primary else c.outline, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label; this.selected = selected }
            .padding(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PenTypeIcon(pen.type, tint, ink, size = 22.dp)
        InkSample(pen, ink, Modifier.size(width = 58.dp, height = 20.dp), dpPerPoint = 2f, maxInk = 6.dp)
        Text(label, style = OiType.Meta.copy(fontSize = 10.5.sp), color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CompactCard(size: Dp, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val c = Oi.colors
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.width(size).shadow(12.dp, shape).clip(shape).background(c.card).border(1.dp, c.outline, shape)
            .pointerInput(Unit) { detectTapGestures(onTap = {}) }.verticalScroll(rememberScrollState()).padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

private fun currentWidthKind(state: ToolbarState): WidthKind =
    if (state.tool == Tool.HIGHLIGHTER) WidthKind.HIGHLIGHTER else state.penType.kind

private fun currentPresets(state: ToolbarState) = state.widths.getValue(currentWidthKind(state))
private fun hexColour(color: Color): String = "%06X".format(color.toArgb() and 0xFFFFFF)
private fun formatWidth(width: Float): String = "${"%.2f".format(java.util.Locale.US, width).trimEnd('0').trimEnd('.')} pt"
private fun writingToolLabel(tool: Tool): String = when (tool) {
    Tool.PEN -> "Pen"
    Tool.HIGHLIGHTER -> "Highlighter"
    else -> "Eraser"
}

@Composable
private fun QuickToolGlyph(tool: Tool, state: ToolbarState, tint: Color) {
    when (tool) {
        Tool.PEN -> PenTypeIcon(state.penType, tint, state.penColor(state.penType).inkAt(state.night))
        Tool.HIGHLIGHTER -> if (state.tool == tool) HighlighterIcon(tint, state.color.inkAt(state.night))
            else SymIcon(Sym.InkHighlighter, size = 21.dp, tint = tint)
        else -> EraserIcon(tint, Color(0xFFF08CA0))
    }
}
