package io.github.parthkinkar.openink.canvas

/** Placement of editor-only bookmark controls, in canvas-local screen pixels. */
internal object PageRibbonPlacement {
    data class Position(val x: Float, val y: Float)

    /**
     * Keep the hit target at the actual page corner. If it is off-screen or the paper is
     * too small to fit it, don't float it over the text or another page instead.
     */
    fun atTopRight(
        pageLeft: Float, pageTop: Float, pageRight: Float, pageBottom: Float,
        viewportWidth: Float, viewportHeight: Float, size: Float, inset: Float,
    ): Position? {
        if (size <= 0f || inset < 0f ||
            pageRight - pageLeft < size + 2 * inset ||
            pageBottom - pageTop < size + 2 * inset
        ) return null
        val x = pageRight - inset - size
        val y = pageTop + inset
        return if (x >= 0f && y >= 0f && x + size <= viewportWidth && y + size <= viewportHeight) {
            Position(x, y)
        } else null
    }
}
