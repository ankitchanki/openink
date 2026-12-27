package io.github.parthkinkar.openink.canvas

/** Continuous document position shared by the editor's viewport and its fast-scroll thumb. */
internal object FastScrollGeometry {
    data class Range(val topOffset: Float, val bottomOffset: Float, val visibleFraction: Float) {
        fun fraction(offsetY: Float): Float =
            ((topOffset - offsetY) / (topOffset - bottomOffset)).coerceIn(0f, 1f)
        fun offset(fraction: Float): Float =
            topOffset + (bottomOffset - topOffset) * fraction.coerceIn(0f, 1f)
    }

    /** Exactly the vertical limits used by InkSurfaceView.clampViewport. No scrollbar if paper fits. */
    fun range(
        viewHeight: Float, padTop: Float, padBottom: Float,
        docTop: Float, docBottom: Float, scale: Float,
    ): Range? {
        if (scale <= 0f || !scale.isFinite()) return null
        val available = viewHeight - padTop - padBottom
        val content = (docBottom - docTop) * scale
        if (available <= 0f || !available.isFinite() || !content.isFinite() || content - available <= 1f) return null
        val top = padTop - docTop * scale
        val bottom = viewHeight - padBottom - docBottom * scale
        if (!top.isFinite() || !bottom.isFinite() || top <= bottom) return null
        return Range(top, bottom, (available / content).coerceIn(0f, 1f))
    }

    data class Track(val length: Float, val thumbLength: Float) {
        val travel get() = length - thumbLength
        fun thumbTop(fraction: Float) = travel * fraction.coerceIn(0f, 1f)
        fun draggedFraction(fraction: Float, delta: Float) =
            (fraction + delta / travel).coerceIn(0f, 1f)
    }

    /** A long PDF keeps a usable grab area, and nearly-fitting paper keeps a usable drag range. */
    fun track(length: Float, visibleFraction: Float, minThumb: Float, minTravel: Float): Track? {
        if (!length.isFinite() || !visibleFraction.isFinite() || minThumb <= 0f || minTravel <= 0f ||
            length < minThumb + minTravel
        ) return null
        return Track(length, (length * visibleFraction.coerceIn(0f, 1f)).coerceIn(minThumb, length - minTravel))
    }
}

internal data class FastScrollState(val fraction: Float, val visibleFraction: Float)
