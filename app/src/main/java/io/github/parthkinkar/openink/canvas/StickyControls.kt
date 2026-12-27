package io.github.parthkinkar.openink.canvas

import io.github.parthkinkar.openink.model.StickyElement
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Geometry shared by the on-page controls and marker dragging; independent of Android drawing. */
internal object StickyControls {
    fun buttonSize(e: StickyElement) = minOf((e.width * 0.075f).coerceIn(9f, 18f), e.width / 5f)

    fun deleteCenter(e: StickyElement): Pair<Float, Float> {
        val s = buttonSize(e)
        return e.width / 2 - s * 2.3f to -e.height / 2 + s * 0.7f
    }

    fun moveCenter(e: StickyElement): Pair<Float, Float> {
        val s = buttonSize(e)
        return e.width / 2 - s * 3.9f to -e.height / 2 + s * 0.7f
    }

    private fun localPoint(e: StickyElement, x: Float, y: Float): Pair<Float, Float> {
        val angle = Math.toRadians(-e.rotation.toDouble())
        val dx = x - e.cx
        val dy = y - e.cy
        return (dx * cos(angle) - dy * sin(angle)).toFloat() to
            (dx * sin(angle) + dy * cos(angle)).toFloat()
    }

    /** Open note's dedicated drag handle; never takes the fold button or X's hit area. */
    fun moveHits(e: StickyElement, x: Float, y: Float, slop: Float): Boolean {
        if (e.folded) return false
        val (lx, ly) = localPoint(e, x, y)
        val (cx, cy) = moveCenter(e)
        val s = buttonSize(e)
        return lx < e.width / 2 - s * 3.1f &&
            abs(lx - cx) <= s * 0.7f + slop && abs(ly - cy) <= s * 0.7f + slop
    }

    /** Separate from fold and move control: adjacent targets are mutually exclusive. */
    fun deleteHits(e: StickyElement, x: Float, y: Float, slop: Float): Boolean {
        if (e.folded) return false
        val (lx, ly) = localPoint(e, x, y)
        val (cx, cy) = deleteCenter(e)
        val s = buttonSize(e)
        return lx >= e.width / 2 - s * 3.1f && lx < e.width / 2 - s * 1.5f &&
            abs(lx - cx) <= s * 0.7f + slop && abs(ly - cy) <= s * 0.7f + slop
    }

    /** Move a folded marker or expanded note without changing its text, size or rotation.
     * Clamp its rotated bounds to its own page; infinite canvases have no page limits. */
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
        return note.copy(
            cx = fit(note.cx + dx, extentX, pageWidth),
            cy = fit(note.cy + dy, extentY, pageHeight),
        )
    }

    // Existing folded-marker callers remain explicit about the gesture they are performing.
    fun movedMarker(note: StickyElement, dx: Float, dy: Float, pageWidth: Float?, pageHeight: Float?): StickyElement =
        if (note.folded) movedNote(note, dx, dy, pageWidth, pageHeight) else note
}
