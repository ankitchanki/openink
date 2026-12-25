package io.github.parthkinkar.openink.canvas

/** Hit-test actual page bounds, not the closest page (used for object placement). */
internal fun inPage(
    docX: Float, docY: Float, left: Float, top: Float, width: Float, height: Float,
): Boolean = docX >= left && docX <= left + width && docY >= top && docY <= top + height

/** A proportional scroll thumb, with a minimum usable touch height for very long documents. */
internal data class FastScrollMetrics(
    val trackTop: Float,
    val trackBottom: Float,
    val thumbTop: Float,
    val thumbHeight: Float,
) {
    val thumbBottom: Float get() = thumbTop + thumbHeight

    /** Keep the pen/finger's grab point on the thumb, instead of jumping on contact. */
    fun fractionForDrag(pointerY: Float, grabOffset: Float): Float =
        ((pointerY - grabOffset - trackTop) / (trackBottom - trackTop - thumbHeight)).coerceIn(0f, 1f)

    companion object {
        fun create(
            trackTop: Float,
            trackBottom: Float,
            viewportHeight: Float,
            contentHeight: Float,
            offsetFraction: Float,
            minimumThumbHeight: Float,
        ): FastScrollMetrics? {
            val trackHeight = trackBottom - trackTop
            if (viewportHeight <= 0f || contentHeight <= viewportHeight || trackHeight <= minimumThumbHeight + 1f) return null
            // Leave a nonzero drag distance even with only a little overflow.
            val thumbHeight = (trackHeight * viewportHeight / contentHeight)
                .coerceIn(minimumThumbHeight, trackHeight - 1f)
            val thumbTop = trackTop + (trackHeight - thumbHeight) * offsetFraction.coerceIn(0f, 1f)
            return FastScrollMetrics(trackTop, trackBottom, thumbTop, thumbHeight)
        }
    }
}
