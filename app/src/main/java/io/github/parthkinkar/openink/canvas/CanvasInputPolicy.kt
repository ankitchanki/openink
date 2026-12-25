package io.github.parthkinkar.openink.canvas

/**
 * Input defaults shared by the editor and both canvas types. The old "stylusOnly=false"
 * was written even when the user had never changed the setting. Start safely on upgrade,
 * retaining the ability to explicitly opt into finger (or mouse) drawing.
 */
internal object CanvasInputPolicy {
    const val DEFAULT_STYLUS_ONLY = true
    // Match the existing multi-finger tap heuristic (~11 mm) away from the pen.
    // Use a stricter threshold when a pen is hovering; ordinary narrow fingers
    // should still be able to scroll even when the pen is held nearby.
    const val PALM_TOUCH_MAJOR_DP = 70f
    const val NEAR_PEN_TOUCH_MAJOR_DP = 40f
    const val PEN_HOVER_GRACE_MS = 200L

    fun stylusOnly(fingerDrawingOptIn: Boolean?) = fingerDrawingOptIn != true

    fun pansInsteadOfInking(stylusOnly: Boolean, stylus: Boolean, viewOnly: Boolean) =
        viewOnly || (stylusOnly && !stylus)

    /** A broad touch or a touch alongside the pen is more likely a resting hand than a scroll. */
    fun rejectTouch(
        stylusOnly: Boolean,
        stylus: Boolean,
        mouse: Boolean,
        penDown: Boolean,
        millisSincePen: Long,
        touchMajorDp: Float,
    ): Boolean =
        !stylus && !mouse && (penDown || (stylusOnly &&
            (touchMajorDp > PALM_TOUCH_MAJOR_DP ||
                (millisSincePen in 0 until PEN_HOVER_GRACE_MS && touchMajorDp > NEAR_PEN_TOUCH_MAJOR_DP))))
}

/** A rejected contact never becomes a valid touch merely because the stylus lifted. */
internal class RejectedContacts {
    private val ids = mutableSetOf<Int>()
    operator fun contains(id: Int) = id in ids
    fun add(id: Int) { ids.add(id) }
    fun remove(id: Int) = ids.remove(id)
    fun clear() = ids.clear()
    fun isEmpty() = ids.isEmpty()
    fun isNotEmpty() = ids.isNotEmpty()
}
