package io.github.parthkinkar.openink.canvas

import io.github.parthkinkar.openink.model.StickyElement
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Geometry shared by the on-page controls and editing overlay; independent of Android drawing. */
internal object StickyControls {
    enum class Edge { TOP, BOTTOM }
    private enum class Action(val slot: Float) { MOVE(4f), FOLD(2.4f), DELETE(0.8f) }

    fun buttonSize(e: StickyElement) = minOf((e.width * 0.075f).coerceIn(9f, 18f), e.width / 5f, e.height / 5f)

    // Three equal and evenly spaced targets, move / minus / X, below the top resize grip.
    private fun center(e: StickyElement, action: Action): Pair<Float, Float> {
        val s = buttonSize(e)
        return e.width / 2 - s * action.slot to -e.height / 2 + s * 1.55f
    }
    fun moveCenter(e: StickyElement) = center(e, Action.MOVE)
    fun foldCenter(e: StickyElement) = center(e, Action.FOLD)
    fun deleteCenter(e: StickyElement) = center(e, Action.DELETE)

    private fun localPoint(e: StickyElement, x: Float, y: Float): Pair<Float, Float> {
        val angle = Math.toRadians(-e.rotation.toDouble())
        val dx = x - e.cx
        val dy = y - e.cy
        return (dx * cos(angle) - dy * sin(angle)).toFloat() to
            (dx * sin(angle) + dy * cos(angle)).toFloat()
    }

    fun contains(e: StickyElement, x: Float, y: Float): Boolean {
        val (lx, ly) = localPoint(e, x, y)
        return abs(lx) <= e.width / 2 && abs(ly) <= e.height / 2
    }

    private fun actionHits(e: StickyElement, x: Float, y: Float, slop: Float, action: Action): Boolean {
        if (e.folded) return false
        val (lx, ly) = localPoint(e, x, y)
        val (cx, cy) = center(e, action)
        val s = buttonSize(e)
        // Restrict the vertical band to leave the top edge grip unambiguous even at low zoom.
        return ly >= -e.height / 2 + s * 0.8f &&
            abs(lx - cx) < s * 0.8f && abs(ly - cy) <= s * 0.7f + minOf(slop, s * 0.3f)
    }
    fun moveHits(e: StickyElement, x: Float, y: Float, slop: Float) = actionHits(e, x, y, slop, Action.MOVE)
    fun foldHits(e: StickyElement, x: Float, y: Float, slop: Float) = actionHits(e, x, y, slop, Action.FOLD)
    fun deleteHits(e: StickyElement, x: Float, y: Float, slop: Float) = actionHits(e, x, y, slop, Action.DELETE)

    fun gripHalfWidth(e: StickyElement) = minOf(e.width * 0.21f, 18f)

    /** Small centred grip on each edge, never in the action row or folded marker. */
    fun resizeEdgeAt(e: StickyElement, x: Float, y: Float, slop: Float): Edge? {
        if (e.folded) return null
        val (lx, ly) = localPoint(e, x, y)
        val s = buttonSize(e)
        if (abs(lx) > gripHalfWidth(e) + minOf(slop, s * 0.45f)) return null
        val edgeDepth = s * 0.65f
        val outside = minOf(slop, s * 0.5f)
        return when {
            ly >= -e.height / 2 - outside && ly <= -e.height / 2 + edgeDepth -> Edge.TOP
            ly >= e.height / 2 - edgeDepth && ly <= e.height / 2 + outside -> Edge.BOTTOM
            else -> null
        }
    }

    /**
     * Resize along the note's rotated vertical axis; the opposite edge stays fixed. [minHeight]
     * includes the wrapped text height and padding; shrinking therefore never hides text.
     * Only the base/actual height and centre change, not width, style or content.
     */
    fun resizedNote(
        note: StickyElement, edge: Edge, dx: Float, dy: Float, minHeight: Float,
        pageWidth: Float?, pageHeight: Float?,
    ): StickyElement {
        if (note.folded) return note
        val a = Math.toRadians(note.rotation.toDouble())
        val c = cos(a).toFloat()
        val s = sin(a).toFloat()
        val ux = -s
        val uy = c
        val sign = if (edge == Edge.BOTTOM) 1f else -1f
        val vx = ux * sign
        val vy = uy * sign
        val fixedX = note.cx - vx * note.height / 2
        val fixedY = note.cy - vy * note.height / 2
        val requested = note.height + dx * vx + dy * vy
        val min = minHeight.coerceAtLeast(1f)
        var maximum = Float.POSITIVE_INFINITY
        fun bound(start: Float, velocity: Float, limit: Float?) {
            if (limit == null) return
            if (start !in -0.001f..(limit + 0.001f)) {
                // A pre-existing oversize note cannot expand farther from an already-overflowing edge.
                maximum = minOf(maximum, note.height)
                return
            }
            if (velocity > 0.00001f) maximum = minOf(maximum, (limit - start) / velocity)
            else if (velocity < -0.00001f) maximum = minOf(maximum, -start / velocity)
        }
        // Both moving-edge corners must remain on the same page.
        for (side in listOf(-1f, 1f)) {
            bound(fixedX + c * note.width / 2 * side, vx, pageWidth)
            bound(fixedY + s * note.width / 2 * side, vy, pageHeight)
        }
        // The text is preserved even if an old note is larger than an unusually tiny page.
        val height = requested.coerceIn(min, maximum.coerceAtLeast(min))
        if (abs(height - note.height) < 0.001f) return note
        return note.copy(cx = fixedX + vx * height / 2, cy = fixedY + vy * height / 2,
            height = height, baseHeight = height)
    }

    /** Move without changing text, size or rotation; keep on original page when it has bounds. */
    fun movedNote(note: StickyElement, dx: Float, dy: Float, pageWidth: Float?, pageHeight: Float?): StickyElement {
        val angle = Math.toRadians(note.rotation.toDouble())
        val c = abs(cos(angle)).toFloat()
        val s = abs(sin(angle)).toFloat()
        val extentX = (note.width * c + note.height * s) / 2f
        val extentY = (note.width * s + note.height * c) / 2f
        fun fit(value: Float, extent: Float, limit: Float?): Float {
            if (limit == null) return value
            return if (limit < 2 * extent) limit / 2 else value.coerceIn(extent, limit - extent)
        }
        return note.copy(cx = fit(note.cx + dx, extentX, pageWidth), cy = fit(note.cy + dy, extentY, pageHeight))
    }

    fun movedMarker(note: StickyElement, dx: Float, dy: Float, pageWidth: Float?, pageHeight: Float?): StickyElement =
        if (note.folded) movedNote(note, dx, dy, pageWidth, pageHeight) else note
}
