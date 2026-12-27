package io.github.parthkinkar.openink.canvas

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

internal data class HoverBadgeBounds(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top
    fun contains(x: Float, y: Float) = x >= left && x < right && y >= top && y < bottom
}

/** Place to the side of the pen, flipping at an edge, never on top of the actual tip. */
internal object HoverBadgePlacement {
    fun place(x: Float, y: Float, w: Float, h: Float, gap: Float, area: HoverBadgeBounds): HoverBadgeBounds? {
        if (!area.contains(x, y) || w <= 0f || h <= 0f || area.width < w || area.height < h) return null
        val leftSpace = x - gap - area.left
        val rightSpace = area.right - x - gap
        val topSpace = y - gap - area.top
        val bottomSpace = area.bottom - y - gap
        val l: Float
        val t: Float
        when {
            rightSpace >= w || leftSpace >= w -> {
                l = if (rightSpace >= w) x + gap else x - gap - w
                t = (y - gap - h).coerceIn(area.top, area.bottom - h)
            }
            topSpace >= h || bottomSpace >= h -> {
                l = (x - w / 2f).coerceIn(area.left, area.right - w)
                t = if (topSpace >= h) y - gap - h else y + gap
            }
            else -> return null // Very small pane: skip rather than obscure the pointer.
        }
        return HoverBadgeBounds(l, t, l + w, t + h)
    }
}

internal enum class HoverBadgeSymbol { INK, ERASER, TAPE, OTHER }

/** Keep ink markers proportional to the screen nib, but never let them dominate the page. */
internal object HoverMarkerGeometry {
    fun inkDiameter(requestedPx: Float, density: Float): Float =
        (requestedPx.takeIf { it.isFinite() && it > 0f } ?: 4f * density)
            .coerceIn(4f * density, 10f * density)

    fun bounds(x: Float, y: Float, symbol: HoverBadgeSymbol, requestedPx: Float, density: Float, area: HoverBadgeBounds): HoverBadgeBounds? {
        if (!area.contains(x, y)) return null
        if (symbol == HoverBadgeSymbol.ERASER) {
            // The hollow ring marks the eraser's actual screen-space footprint: keep its
            // centre on the native pointer, including near page edges (the view clips it).
            val radius = requestedPx.takeIf { it.isFinite() && it > 0f }?.div(2f) ?: 5f * density
            return HoverBadgeBounds(x - radius, y - radius, x + radius, y + radius)
        }
        val size = if (symbol == HoverBadgeSymbol.INK) inkDiameter(requestedPx, density) else 10f * density
        // A small offset leaves the native pen pointer visible and unmodified.
        return HoverBadgePlacement.place(x, y, size, size, 6f * density, area)
    }
}

/**
 * Screen-only visual layer. It never handles input or invalidates the PDF/ink rendering layer.
 * No tool labels, width text, or tooltip cards are drawn on the writing surface.
 */
internal class StylusToolBadge(context: Context) : View(context) {
    private val d = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val rect = RectF()
    private var symbol = HoverBadgeSymbol.OTHER
    private var ink = 0
    private var placement: HoverBadgeBounds? = null
    private var clipArea: HoverBadgeBounds? = null

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        setWillNotDraw(false)
    }

    fun show(x: Float, y: Float, glyph: HoverBadgeSymbol, argb: Int, requestedPx: Float, area: HoverBadgeBounds) {
        val box = HoverMarkerGeometry.bounds(x, y, glyph, requestedPx, d, area)
        if (box == null) { clear(); return }
        if (placement == box && clipArea == area && symbol == glyph && ink == argb) return
        placement = box
        clipArea = area
        symbol = glyph
        ink = argb
        postInvalidateOnAnimation()
    }

    fun clear() {
        if (placement == null) return
        placement = null
        clipArea = null
        invalidate()
    }

    /** Paired dark/light outlines are visible on both light and dark paper, even for black ink. */
    private inline fun contrastOutline(draw: () -> Unit) {
        stroke.color = 0xEA20242B.toInt()
        stroke.strokeWidth = 1.55f * d
        draw()
        stroke.color = 0xF2FFFFFF.toInt()
        stroke.strokeWidth = .65f * d
        draw()
    }

    override fun onDraw(canvas: Canvas) {
        val box = placement ?: return
        val area = clipArea ?: return
        val saved = canvas.save()
        canvas.clipRect(area.left, area.top, area.right, area.bottom)
        rect.set(box.left, box.top, box.right, box.bottom)
        val cx = rect.centerX()
        val cy = rect.centerY()
        val radius = (minOf(rect.width(), rect.height()) / 2f - .8f * d).coerceAtLeast(.5f * d)
        when (symbol) {
            HoverBadgeSymbol.INK -> {
                fill.color = ink or 0xFF000000.toInt() // clear swatch even for translucent highlighters
                canvas.drawCircle(cx, cy, radius, fill)
                contrastOutline { canvas.drawCircle(cx, cy, radius, stroke) }
            }
            HoverBadgeSymbol.ERASER -> {
                // Hollow ring: the native S Pen dot remains visible in the middle.
                contrastOutline { canvas.drawCircle(cx, cy, radius, stroke) }
            }
            HoverBadgeSymbol.TAPE -> {
                rect.set(cx - 4f * d, cy - 2.7f * d, cx + 4f * d, cy + 2.7f * d)
                contrastOutline {
                    canvas.drawRoundRect(rect, 1.2f * d, 1.2f * d, stroke)
                    canvas.drawLine(cx + 1.5f * d, cy - 2.7f * d, cx + 1.5f * d, cy + 2.7f * d, stroke)
                }
            }
            HoverBadgeSymbol.OTHER -> {
                // Tiny neutral marker for tools without a meaningful nib footprint.
                contrastOutline { canvas.drawCircle(cx, cy, 2f * d, stroke) }
            }
        }
        canvas.restoreToCount(saved)
    }
}
