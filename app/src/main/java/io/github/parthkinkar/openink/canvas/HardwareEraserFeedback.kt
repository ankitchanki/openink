package io.github.parthkinkar.openink.canvas

/**
 * Temporary hardware eraser feedback, independent of the intentionally selected toolbar tool.
 * A hardware erase is latched to a contact (as the ink engine already does); hovering only
 * reflects a button/eraser tip until the stylus leaves the surface.
 */
internal class HardwareEraserFeedback(private val onChanged: (Boolean) -> Unit) {
    private var hovering = false
    private var erasing = false
    private var published = false

    fun hover(active: Boolean) {
        hovering = active
        publish()
    }

    fun beginContact(hardwareErase: Boolean) {
        hovering = false
        erasing = hardwareErase
        publish()
    }

    fun clear() {
        hovering = false
        erasing = false
        publish()
    }

    private fun publish() {
        val active = hovering || erasing
        if (published != active) {
            published = active
            onChanged(active)
        }
    }
}
