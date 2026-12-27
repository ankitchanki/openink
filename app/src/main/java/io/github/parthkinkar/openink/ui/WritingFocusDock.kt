package io.github.parthkinkar.openink.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import kotlin.math.roundToInt
import io.github.parthkinkar.openink.canvas.EraserMode
import io.github.parthkinkar.openink.canvas.EraserSize
import io.github.parthkinkar.openink.canvas.PenType
import io.github.parthkinkar.openink.canvas.Tool
import io.github.parthkinkar.openink.canvas.WidthKind

/** Only the three ordinary writing tools can replace the full toolbar, never editing modals. */
internal object WritingFocusMode {
    fun allowed(enabled: Boolean, tool: Tool, blocked: Boolean): Boolean =
        enabled && !blocked && (tool == Tool.PEN || tool == Tool.HIGHLIGHTER || tool == Tool.ERASER)
}


/** Measure the small dock, then place its bubble at the tap (or the pane edge when closed). */
@Composable
internal fun WritingFocusDockPlacement(
    pane: IntRect, anchor: Offset?, open: Boolean,
    content: @Composable (paletteOnLeft: Boolean, cardWidth: Dp) -> Unit,
) {
    val density = LocalDensity.current
    val margin = with(density) { 8.dp.roundToPx() }
    val bubble = with(density) { BarButtonSize.roundToPx() }
    val cardWidth = with(density) { (pane.width - 2 * margin - bubble - 6.dp.roundToPx()).coerceAtLeast(1).toDp() }.coerceAtMost(250.dp)
    val onLeft = anchor == null || anchor.x >= pane.left + pane.width / 2f
    Layout(content = { content(onLeft, cardWidth) }, modifier = Modifier.fillMaxSize()) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val child = measurables.single().measure(Constraints(
            maxWidth = (pane.width - 2 * margin).coerceIn(0, width),
            maxHeight = (pane.height - 2 * margin).coerceIn(0, height),
        ))
        // Keep the closing animation at its original point; return the little bubble to the edge
        // when the expanded palette is gone, so the very spot just tapped can be written on again.
        val point = anchor.takeIf { open || child.width > bubble + 1 }
        val x = if (point == null) pane.right - margin - child.width else
            point.x.roundToInt() - if (onLeft) child.width - bubble / 2 else bubble / 2
        val y = if (point == null) pane.top + (pane.height - child.height) / 2 else
            point.y.roundToInt() - child.height / 2
        val minX = (pane.left + margin).coerceIn(0, width)
        val minY = (pane.top + margin).coerceIn(0, height)
        val maxX = (pane.right - margin - child.width).coerceIn(minX, width)
        val maxY = (pane.bottom - margin - child.height).coerceIn(minY, height)
        layout(width, height) { child.place(x.coerceIn(minX, maxX), y.coerceIn(minY, maxY)) }
    }
}

/**
 * One small bubble at the right edge. The palette is an ordinary small in-place overlay, not a
 * modal popup or full-screen pointer layer: a touch on the rest of the canvas dismisses the
 * palette through the surface's existing onTouched callback and keeps its original meaning.
 */
@Composable
internal fun WritingFocusDock(
    state: ToolbarState, open: Boolean, paletteOnLeft: Boolean, cardWidth: Dp,
    onToggle: () -> Unit, onDismiss: () -> Unit, onRestore: () -> Unit,
) {
    val c = Oi.colors
    val label = if (open) "Close quick writing palette" else "Open quick writing palette"
    val origin = TransformOrigin(if (paletteOnLeft) 1f else 0f, 0.5f)
    val palette: @Composable () -> Unit = {
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(tween(110)) + scaleIn(tween(110), initialScale = 0.94f, transformOrigin = origin),
            exit = fadeOut(tween(80)) + scaleOut(tween(80), targetScale = 0.97f, transformOrigin = origin),
        ) {
            Box(Modifier.padding(start = if (paletteOnLeft) 0.dp else 6.dp, end = if (paletteOnLeft) 6.dp else 0.dp)) {
                FloatingBar(dock = true) {
                    Column(
                        // Consume taps only in the little card's gaps; never on the surrounding paper.
                        Modifier.widthIn(max = cardWidth)
                            .pointerInput(Unit) { detectTapGestures(onTap = {}) }
                            .verticalScroll(rememberScrollState())
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf(Tool.PEN, Tool.HIGHLIGHTER, Tool.ERASER).forEach { tool ->
                                BarChoice(
                                    writingToolLabel(tool), tool == state.tool,
                                    onClick = { if (open) { state.onTool(tool); onDismiss() } },
                                ) { tint -> QuickToolGlyph(tool, state, tint) }
                            }
                            BarDivider(vertical = false)
                            BarButton(onClick = { if (open) { state.onUndo(); onDismiss() } }, enabled = state.canUndo, name = "Undo") {
                                SymIcon(Sym.Undo, size = 21.dp, tint = if (state.canUndo) c.text else c.textFaint, contentDescription = "Undo")
                            }
                            BarButton(onClick = { if (open) { state.onRedo(); onDismiss() } }, enabled = state.canRedo, name = "Redo") {
                                SymIcon(Sym.Redo, size = 21.dp, tint = if (state.canRedo) c.text else c.textFaint, contentDescription = "Redo")
                            }
                        }
                        if (state.tool == Tool.PEN) {
                            Text("Pen styles · ${state.penType.label}", style = OiType.Meta, color = c.textMuted, modifier = Modifier.padding(start = 4.dp))
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                PenType.entries.forEach { pen ->
                                    BarChoice(pen.label, selected = pen == state.penType, onClick = {
                                        if (open) { state.onPenType(pen); onDismiss() }
                                    }) { tint -> PenTypeIcon(pen, tint, state.penColor(pen).inkAt(state.night)) }
                                }
                                if (state.favouritePens.isNotEmpty()) BarDivider(vertical = false)
                                state.favouritePens.forEach { favourite ->
                                    BarChoice("Favourite ${favourite.type.label}", selected = favourite == state.penInUse, onClick = {
                                        if (open) { state.onFavouritePen(favourite); onDismiss() }
                                    }) { tint -> PenTypeIcon(favourite.type, tint, state.favouriteColor(favourite).inkAt(state.night)) }
                                }
                            }
                        }
                        if (state.tool != Tool.ERASER) {
                            Text("Ink colour", style = OiType.Meta, color = c.textMuted, modifier = Modifier.padding(start = 4.dp))
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                (listOf(state.color) + state.palette).distinct().forEach { ink ->
                                    val hex = "%06X".format(ink.toArgb() and 0xFFFFFF)
                                    Box(Modifier.semantics { contentDescription = "Ink colour #$hex" }) {
                                        ColorDot(ink.inkAt(state.night), selected = ink == state.color, size = 36.dp) {
                                            if (open) { state.onColor(ink); onDismiss() }
                                        }
                                    }
                                }
                            }
                            val kind = if (state.tool == Tool.HIGHLIGHTER) WidthKind.HIGHLIGHTER else state.penType.kind
                            val presets = state.widths.getValue(kind)
                            Text("Thickness · ${formatWidth(presets.current)}", style = OiType.Meta, color = c.textMuted, modifier = Modifier.padding(start = 4.dp))
                            Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                presets.values.forEachIndexed { i, value ->
                                    BarChoice("Thickness ${formatWidth(value)}", selected = presets.shown == i, onClick = {
                                        if (open) { state.onWidths(kind, presets.pick(i)); onDismiss() }
                                    }) { tint -> Box(Modifier.size((6 + i * 4).dp).background(tint, CircleShape)) }
                                }
                            }
                        } else {
                            Text("Eraser size", style = OiType.Meta, color = c.textMuted, modifier = Modifier.padding(start = 4.dp))
                            Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                EraserSize.entries.forEachIndexed { i, size ->
                                    BarChoice("${size.name.lowercase()} eraser", selected = size == state.eraserSize, onClick = {
                                        if (open) { state.onEraserSize(size); onDismiss() }
                                    }) { tint -> Box(Modifier.size((7 + 6 * i).dp).border(1.5.dp, tint, CircleShape)) }
                                }
                                BarPill(
                                    text = if (state.eraserMode == EraserMode.PARTIAL) "Partial" else "Whole",
                                    sym = null, label = "Toggle eraser mode", onClick = {
                                        if (open) {
                                            state.onEraserMode(if (state.eraserMode == EraserMode.PARTIAL) EraserMode.STROKE else EraserMode.PARTIAL)
                                            onDismiss()
                                        }
                                    },
                                )
                            }
                        }
                        BarPill("Restore full toolbar", Sym.Expand, "Restore full toolbar", onClick = { if (open) onRestore() })
                    }
                }
            }
        }
    }
    val bubble: @Composable () -> Unit = {
        FloatingBar(dock = true) {
            BarButton(onClick = onToggle, name = label) {
                Box(
                    Modifier.size(34.dp).background(if (open) c.primarySoft else c.card, CircleShape)
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) {
                    QuickToolGlyph(state.tool, state, if (open) c.onPrimarySoft else c.text)
                }
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (paletteOnLeft) { palette(); bubble() } else { bubble(); palette() }
    }
}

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
