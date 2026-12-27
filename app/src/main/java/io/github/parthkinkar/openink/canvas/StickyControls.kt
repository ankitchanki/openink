package io.github.parthkinkar.openink.canvas

import io.github.parthkinkar.openink.model.StickyElement
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Geometry shared by the on-page controls and marker dragging; independent of Android drawing. */
internal object StickyControls {
    fun buttonSize(e: StickyElement) = (e.width * 0.075f).coerceIn(9f, 18f)

    fun deleteCenter(e: StickyElement): Pair<Float, Float> {
        val s = buttonSize(e)
        return e.width / 2 - s * 2.3f to -e.height / 2 + s * 0.7f
    }

    /** Separate from fold: a hit near the two controls is assigned to the nearest one's side. */
    fun deleteHits(e: StickyElement, x: Float, y: Float, slop: Float): Boolean {
        if (e.folded) return false
        val angle = Math.toRadians(-e.rotation.toDouble())
        val dx = x - e.cx
        val dy = y - e.cy
        val lx = (dx * cos(angle) - dy * sin(angle)).toFloat()
        val ly = (dx * sin(angle) + dy * cos(angle)).toFloat()
        val (cx, cy) = deleteCenter(e)
        val s = buttonSize(e)
        return lx < e.width / 2 - s * 1.5f &&
            abs(lx - cx) <= s * 0.7f + slop && abs(ly - cy) <= s * 0.7f + slop
    }

    /** Move just the folded marker. Preserve open size, text and rotation; clamp its rotated
     * bounds to its own page if this is a paged notebook. Infinite canvases have no page limits. */
    fun movedMarker(note: StickyElement, dx: Float, dy: Float, pageWidth: Float?, pageHeight: Float?): StickyElement {
        if (!note.folded) return note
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
}
