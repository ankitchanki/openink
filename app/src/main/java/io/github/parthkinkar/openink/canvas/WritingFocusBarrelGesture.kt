package io.github.parthkinkar.openink.canvas

internal enum class BarrelHoverAction { PASS, CAPTURE, OPEN }

/**
 * A short press and release in hover opens the focus palette. Wait for release: a button held
 * while lowering the S Pen to the paper must remain the existing barrel eraser, not a menu.
 */
internal class WritingFocusBarrelGesture {
    private var downAt: Long? = null
    private var blockedUntilUp = false
    private var lastOpen: Long? = null

    fun cancel(primaryPressed: Boolean) {
        blockedUntilUp = primaryPressed || downAt != null
        downAt = null
    }

    fun observe(eligible: Boolean, primaryPressed: Boolean, timeMs: Long): BarrelHoverAction {
        if (!eligible) {
            cancel(primaryPressed)
            return BarrelHoverAction.PASS
        }
        if (blockedUntilUp) {
            if (!primaryPressed) blockedUntilUp = false
            return BarrelHoverAction.PASS
        }
        if (primaryPressed) {
            if (downAt == null) downAt = timeMs
            return BarrelHoverAction.CAPTURE
        }
        val start = downAt ?: return BarrelHoverAction.PASS
        downAt = null
        val elapsed = timeMs - start
        val previous = lastOpen
        if (elapsed in 0L..450L && (previous == null || timeMs - previous >= 180L)) {
            lastOpen = timeMs
            return BarrelHoverAction.OPEN
        }
        return BarrelHoverAction.CAPTURE
    }
}
