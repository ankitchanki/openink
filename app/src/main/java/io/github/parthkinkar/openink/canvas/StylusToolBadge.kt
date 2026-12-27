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

internal enum class HoverBadgeSymbol { INK, ERASER, NONE }

/**
 * Screen-only visual layer. It never handles input or invalidates the PDF/ink rendering layer,
 * and doesn't modify Android's native S Pen cursor.
 */
internal class StylusToolBadge(context: Context) : View(context) {
    private val d = resources.displayMetrics.density
    private val textSizePx = 11f * resources.displayMetrics.scaledDensity
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF7F8FC.toInt()
        textSize = textSizePx
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.1f * d
        strokeCap = Paint.Cap.ROUND
    }
    private val rect = RectF()
    private var label: String? = null
    private var symbol = HoverBadgeSymbol.NONE
    private var ink = 0
    private var placement: HoverBadgeBounds? = null

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        setWillNotDraw(false)
    }

    fun show(x: Float, y: Float, text: String, glyph: HoverBadgeSymbol, argb: Int, area: HoverBadgeBounds) {
        val iconWidth = if (glyph == HoverBadgeSymbol.NONE) 0f else 19f * d
        val w = 16f * d + iconWidth + textPaint.measureText(text)
        val h = maxOf(24f * d, textPaint.fontSpacing + 7f * d)
        val box = HoverBadgePlacement.place(x, y, w, h, 15f * d, area)
        if (box == null) { clear(); return }
        if (placement == box && label == text && symbol == glyph && ink == argb) return
        placement = box
        label = text
        symbol = glyph
        ink = argb
        postInvalidateOnAnimation()
    }

    fun clear() {
        if (placement == null) return
        placement = null
        label = null
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val box = placement ?: return
        val text = label ?: return
        rect.set(box.left, box.top, box.right, box.bottom)
        fill.color = 0xEC242832.toInt()
        canvas.drawRoundRect(rect, 11f * d, 11f * d, fill)
        stroke.color = 0xB0F0F2FA.toInt()
        canvas.drawRoundRect(rect, 11f * d, 11f * d, stroke)
        val cy = rect.centerY()
        var tx = box.left + 8f * d
        when (symbol) {
            HoverBadgeSymbol.INK -> {
                fill.color = ink or 0xFF000000.toInt() // swatch remains readable for translucent highlighters
                canvas.drawCircle(tx + 6f * d, cy, 5f * d, fill)
                canvas.drawCircle(tx + 6f * d, cy, 5f * d, stroke)
                tx += 19f * d
            }
            HoverBadgeSymbol.ERASER -> {
                val center = tx + 6f * d
                canvas.save()
                canvas.rotate(-40f, center, cy)
                canvas.drawRoundRect(center - 5f * d, cy - 3.5f * d, center + 5f * d, cy + 3.5f * d, 1.5f * d, 1.5f * d, stroke)
                canvas.drawLine(center + 1.4f * d, cy - 3.5f * d, center + 1.4f * d, cy + 3.5f * d, stroke)
                canvas.restore()
                tx += 19f * d
            }
            HoverBadgeSymbol.NONE -> Unit
        }
        val fm = textPaint.fontMetrics
        canvas.drawText(text, tx, cy - (fm.ascent + fm.descent) / 2f, textPaint)
    }
}
