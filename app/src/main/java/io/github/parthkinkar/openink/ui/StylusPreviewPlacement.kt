package io.github.parthkinkar.openink.ui

import kotlin.math.abs
import kotlin.math.min

/** All dimensions are in dp, relative to the preview host. */
internal data class StylusPreviewPlacement(
    val x: Float, val y: Float, val width: Float, val height: Float,
)

/** The actual hovered control, not a guessed screen half. */
internal data class HoverTargetBounds(val left: Float, val top: Float, val right: Float, val bottom: Float)

/**
 * Put the preview immediately beside the nearest usable edge of the target. Prefer a side that
 * leaves the pen and its target uncovered, clamp within the host, and only overlap if no side fits.
 * Candidate order breaks ties toward a side on wide displays and toward above/below in portrait.
 */
internal fun previewPlacement(
    w: Float,
    h: Float,
    penX: Float,
    penY: Float,
    target: HoverTargetBounds? = null,
    overTarget: Boolean = false,
): StylusPreviewPlacement {
    if (!w.isFinite() || !h.isFinite() || w <= 0f || h <= 0f) {
        return StylusPreviewPlacement(0f, 0f, 0f, 0f)
    }
    val margin = min(12f, min(w, h) / 8f)
    val wide = w >= h
    val width = min(420f, if (wide) w / 2 - 2 * margin else w - 2 * margin).coerceAtLeast(0f)
    val height = min(600f, if (wide) h - 2 * margin else h / 2 - 2 * margin).coerceAtLeast(0f)
    val x = if (penX.isFinite()) penX.coerceIn(0f, w) else w / 2
    val y = if (penY.isFinite()) penY.coerceIn(0f, h) else h / 2
    val t = target?.takeIf {
        it.left.isFinite() && it.top.isFinite() && it.right.isFinite() && it.bottom.isFinite()
    }?.let {
        HoverTargetBounds(
            minOf(it.left, it.right, x).coerceIn(0f, w),
            minOf(it.top, it.bottom, y).coerceIn(0f, h),
            maxOf(it.left, it.right, x).coerceIn(0f, w),
            maxOf(it.top, it.bottom, y).coerceIn(0f, h),
        )
    } ?: HoverTargetBounds(x, y, x, y)

    fun at(left: Float, top: Float) = StylusPreviewPlacement(
        left.coerceIn(margin, (w - margin - width).coerceAtLeast(margin)),
        top.coerceIn(margin, (h - margin - height).coerceAtLeast(margin)),
        width, height,
    )

    // The library's card previews intentionally bloom over the hovered tile (noninteractive).
    // Other surfaces keep their nearby non-overlapping popovers where a side fits.
    if (overTarget) return at(x - width / 2, y - height / 2)

    val right = at(t.right + margin, y - height / 2)
    val left = at(t.left - margin - width, y - height / 2)
    val below = at(x - width / 2, t.bottom + margin)
    val above = at(x - width / 2, t.top - margin - height)
    val candidates = if (wide) listOf(right, left, below, above) else listOf(below, above, right, left)

    fun coversPen(p: StylusPreviewPlacement) =
        x in p.x..(p.x + p.width) && y in p.y..(p.y + p.height)
    fun overlap(p: StylusPreviewPlacement): Float =
        (min(p.x + p.width, t.right) - maxOf(p.x, t.left)).coerceAtLeast(0f) *
            (min(p.y + p.height, t.bottom) - maxOf(p.y, t.top)).coerceAtLeast(0f)
    fun distance(p: StylusPreviewPlacement): Float {
        val dx = maxOf(p.x - x, x - p.x - p.width, 0f)
        val dy = maxOf(p.y - y, y - p.y - p.height, 0f)
        return dx * dx + dy * dy
    }
    return candidates.minWith(compareBy<StylusPreviewPlacement>({ coversPen(it) }, { overlap(it) }, { distance(it) }))
}

/** Graphics-layer transform for a short bloom centered on the pen's origin. */
internal data class HoverBloomTransform(
    val scale: Float, val pivotX: Float, val pivotY: Float, val dx: Float, val dy: Float,
)

internal fun hoverBloomTransform(
    p: StylusPreviewPlacement, hostWidth: Float, hostHeight: Float,
    penX: Float, penY: Float, requestedScale: Float,
): HoverBloomTransform {
    if (p.width <= 0f || p.height <= 0f) return HoverBloomTransform(1f, 0.5f, 0.5f, 0f, 0f)
    val pivotX = ((penX - p.x) / p.width).coerceIn(0f, 1f)
    val pivotY = ((penY - p.y) / p.height).coerceIn(0f, 1f)
    // A small spring overshoot is allowed, never large enough to exceed the display.
    val scale = requestedScale.coerceIn(0.45f,
        minOf(1.08f, hostWidth / p.width, hostHeight / p.height).coerceAtLeast(1f))
    val left = p.x + (1 - scale) * p.width * pivotX
    val top = p.y + (1 - scale) * p.height * pivotY
    val dx = left.coerceIn(0f, (hostWidth - p.width * scale).coerceAtLeast(0f)) - left
    val dy = top.coerceIn(0f, (hostHeight - p.height * scale).coerceAtLeast(0f)) - top
    return HoverBloomTransform(scale, pivotX, pivotY, dx, dy)
}

/** Limit allocations even for abnormally tall or wide imported PDF pages. */
internal fun hoverPreviewWidth(width: Float, height: Float): Int =
    boundedPreviewWidth(width, height, 1000, 1400)

/** Sharper large editor preview; still at most one 1600 × 2000 pixel bitmap. */
internal fun editorHoverPreviewWidth(width: Float, height: Float): Int =
    boundedPreviewWidth(width, height, 1600, 2000)

private fun boundedPreviewWidth(width: Float, height: Float, maxWidth: Int, maxHeight: Int): Int {
    if (!width.isFinite() || !height.isFinite() || width <= 0 || height <= 0) return 0
    // If even a 1px-wide preview exceeds the height cap, don't attempt to allocate it.
    return min(maxWidth.toDouble(), maxHeight.toDouble() * width.toDouble() / height.toDouble()).toInt()
}

/** Look at the actual top pages first; use the last saved page only as another bounded fallback. */
internal fun editorPreviewPageIndices(pageIds: List<String>, savedPageId: String?): List<Int> {
    val top = (0 until minOf(3, pageIds.size)).toList()
    val saved = savedPageId?.let(pageIds::indexOf)?.takeIf { it >= 0 }
    return (top + listOfNotNull(saved)).distinct()
}

/** Distinguish a single-colour / transparent bitmap from visible ink or document content. */
internal fun hoverPixelsDiffer(a: Int, b: Int): Boolean {
    val aa = a ushr 24
    val ba = b ushr 24
    if (aa <= 8 && ba <= 8) return false
    if (abs(aa - ba) > 12) return true
    return abs(((a ushr 16) and 255) - ((b ushr 16) and 255)) > 12 ||
        abs(((a ushr 8) and 255) - ((b ushr 8) and 255)) > 12 ||
        abs((a and 255) - (b and 255)) > 12
}
