package io.github.parthkinkar.openink.canvas

import kotlin.math.abs

/** Geometry in screen dp, not document points. Never takes over Android's edge itself. */
internal data class PagesEdgeLayout(
    val width: Float,
    val height: Float,
    val gestureInset: Float,
    val clearTop: Float,
    val clearBottom: Float,
    val onRight: Boolean,
) {
    data class Handle(val left: Float, val top: Float, val right: Float, val bottom: Float, val onRight: Boolean) {
        fun contains(x: Float, y: Float) = x in left..right && y in top..bottom

        // The pen may cross the gap between the extreme edge and the inset handle to pick it up.
        fun keepsHover(x: Float, y: Float, screenWidth: Float): Boolean =
            y in (top - 8f)..(bottom + 8f) &&
                if (onRight) x in (left - 8f)..screenWidth else x in 0f..(right + 8f)
    }

    fun handleAt(x: Float, y: Float, inGutter: Boolean): Handle? {
        if (!inGutter || y < clearTop || y > height - clearBottom) return null
        val edgeDistance = if (onRight) width - x else x
        if (edgeDistance !in 0f..12f) return null
        val margin = maxOf(24f, gestureInset + 4f)
        val w = 28f
        val h = 56f
        val maxTop = height - clearBottom - h
        if (maxTop < clearTop || margin + w > width / 2f) return null
        val top = (y - h / 2f).coerceIn(clearTop, maxTop)
        val left = if (onRight) width - margin - w else margin
        return Handle(left, top, left + w, top + h, onRight)
    }
}

/**
 * Only a real, freshly hovered handle may capture a one-pen drag. Hover itself never navigates.
 * Android sends HOVER_EXIT just before pen contact: retain a short-lived, invisible hit target for
 * that transition, never for a move out of the edge corridor or for a finger.
 */
internal class PagesEdgeDrag {
    private var shown: PagesEdgeLayout.Handle? = null
    private var pending: PagesEdgeLayout.Handle? = null
    private var pendingUntil = 0L
    private data class Capture(val handle: PagesEdgeLayout.Handle, val pointerId: Int, val x: Float, val y: Float, var canceled: Boolean = false)
    private var capture: Capture? = null

    val visible: PagesEdgeLayout.Handle? get() = capture?.takeUnless { it.canceled }?.handle ?: shown
    val dragging: Boolean get() = capture != null
    val pointerId: Int? get() = capture?.pointerId

    fun hover(layout: PagesEdgeLayout, x: Float, y: Float, inGutter: Boolean): Boolean {
        if (dragging) return false
        clearPending()
        val previous = shown
        shown = previous?.takeIf { it.onRight == layout.onRight && it.keepsHover(x, y, layout.width) }
            ?: layout.handleAt(x, y, inGutter)
        return previous != shown
    }

    fun hoverExit(now: Long): Boolean {
        if (dragging || shown == null) return false
        pending = shown
        pendingUntil = now + HOVER_CONTACT_GRACE_MS
        shown = null
        return true
    }

    fun clearHover(): Boolean {
        val changed = shown != null
        shown = null
        clearPending()
        return changed
    }

    fun begin(stylus: Boolean, buttonDown: Boolean, x: Float, y: Float, now: Long, pointer: Int): Boolean {
        val handle = shown ?: pending?.takeIf { now <= pendingUntil }
        clearHover()
        if (!stylus || buttonDown || handle == null || !handle.contains(x, y)) return false
        capture = Capture(handle, pointer, x, y)
        return true
    }

    // Keep consuming a canceled captured gesture through the final UP/CANCEL, so a palm
    // or late mode change cannot start an unrelated stroke midway through it.
    fun invalidate() {
        clearHover()
        capture?.canceled = true
    }

    fun finish(x: Float, y: Float, pointer: Int, canceled: Boolean): Boolean {
        val drag = capture
        reset()
        if (drag == null || drag.canceled || canceled || pointer != drag.pointerId) return false
        val inward = if (drag.handle.onRight) drag.x - x else x - drag.x
        return inward >= 48f && abs(y - drag.y) <= inward * 0.65f
    }

    fun reset() {
        clearHover()
        capture = null
    }

    private fun clearPending() {
        pending = null
        pendingUntil = 0L
    }

    companion object {
        const val HOVER_CONTACT_GRACE_MS = 180L
    }
}
