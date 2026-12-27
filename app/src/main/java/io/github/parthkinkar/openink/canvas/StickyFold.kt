package io.github.parthkinkar.openink.canvas

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import io.github.parthkinkar.openink.model.Element
import io.github.parthkinkar.openink.model.StickyElement
import kotlin.math.cos
import kotlin.math.sin

/**
 * Folding sticky notes: the fold button on an open note, the small marker of a folded one, and the
 * short animation between them. What folding does to the note itself is in [StickyElement].
 */
object StickyFold {

    /** Open notes as they are, folded ones opened: how exports show them, so no text is missing. */
    fun opened(elements: List<Element>): List<Element> =
        if (elements.none { it is StickyElement && it.folded }) elements
        else elements.map { if (it is StickyElement) it.opened() else it }

    /** Side of the fold button, in points: it sits in the note's margin. */
    private fun buttonSize(e: StickyElement) = StickyControls.buttonSize(e)

    /**
     * Whether a point (the note's region coordinates) is on what folds or opens the note: the whole
     * marker, or the button in the top-right corner. [slop] = extra points around it.
     */
    fun hits(e: StickyElement, x: Float, y: Float, slop: Float): Boolean {
        val a = Math.toRadians(-e.rotation.toDouble())
        val dx = x - e.cx
        val dy = y - e.cy
        val lx = (dx * cos(a) - dy * sin(a)).toFloat()
        val ly = (dx * sin(a) + dy * cos(a)).toFloat()
        if (e.folded) return kotlin.math.abs(lx) <= e.width / 2 + slop && kotlin.math.abs(ly) <= e.height / 2 + slop
        return StickyControls.foldHits(e, x, y, slop)
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** The mark colour on a note: dark on light notes, light on dark ones. */
    private fun markOn(fillArgb: Int): Int {
        val light = 0.299 * Color.red(fillArgb) + 0.587 * Color.green(fillArgb) + 0.114 * Color.blue(fillArgb)
        return if (light > 110) 0x99000000.toInt() else 0xB3FFFFFF.toInt()
    }

    /** Three equal, evenly spaced controls and top/bottom grips (screen only). */
    fun drawButton(canvas: Canvas, e: StickyElement, showDelete: Boolean = false, hovered: Boolean = false) {
        val s = buttonSize(e)
        canvas.save()
        canvas.translate(e.cx, e.cy)
        canvas.rotate(e.rotation)
        val mark = markOn(e.fillArgb)
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = s * 0.14f
        if (hovered) {
            paint.style = Paint.Style.STROKE
            paint.color = mark
            paint.strokeWidth = s * 0.10f
            canvas.drawRoundRect(-e.width / 2, -e.height / 2, e.width / 2, e.height / 2, s * .2f, s * .2f, paint)
        }
        fun target(x: Float, y: Float, draw: () -> Unit) {
            paint.style = Paint.Style.FILL
            paint.color = (mark and 0x00FFFFFF) or 0x28000000
            canvas.drawCircle(x, y, s * .67f, paint)
            paint.color = mark
            paint.strokeWidth = s * .14f
            paint.style = Paint.Style.STROKE
            draw()
        }
        val (fx, fy) = StickyControls.foldCenter(e)
        target(fx, fy) {
            canvas.drawLine(fx - s * .28f, fy, fx + s * .28f, fy, paint)
        }
        if (showDelete) {
            val (mx, my) = StickyControls.moveCenter(e)
            target(mx, my) {
                paint.style = Paint.Style.FILL
                for (col in -1..0) for (row in -1..1) {
                    canvas.drawCircle(mx + (col + 0.5f) * s * .33f, my + row * s * .29f, s * .09f, paint)
                }
            }
            val (dx, dy) = StickyControls.deleteCenter(e)
            target(dx, dy) {
                canvas.drawLine(dx - s * .27f, dy - s * .27f, dx + s * .27f, dy + s * .27f, paint)
                canvas.drawLine(dx - s * .27f, dy + s * .27f, dx + s * .27f, dy - s * .27f, paint)
            }
            // A distinct horizontal grip on each paper edge, centred left-to-right.
            paint.style = Paint.Style.FILL
            paint.color = mark
            val half = StickyControls.gripHalfWidth(e)
            for (sign in listOf(-1f, 1f)) {
                val y = sign * (e.height / 2 - s * .25f)
                canvas.drawRoundRect(-half, y - s * .13f, half, y + s * .13f, s * .13f, s * .13f, paint)
            }
        }
        canvas.restore()
    }

    /** A folded note: a little square of its colour with a turned corner; lines on it if it holds text. */
    fun drawMarker(canvas: Canvas, e: StickyElement) {
        val s = e.width
        canvas.save()
        canvas.translate(e.cx, e.cy)
        canvas.rotate(e.rotation)
        canvas.translate(-s / 2, -s / 2)
        val f = s * 0.3f
        val r = s * 0.12f
        val paper = Path().apply {
            moveTo(r, 0f); lineTo(s - r, 0f); quadTo(s, 0f, s, r); lineTo(s, s - f); lineTo(s - f, s)
            lineTo(r, s); quadTo(0f, s, 0f, s - r); lineTo(0f, r); quadTo(0f, 0f, r, 0f); close()
        }
        paint.style = Paint.Style.FILL
        paint.color = e.fillArgb
        paint.setShadowLayer(1.6f, 0f, 0.8f, 0x55000000)
        canvas.drawPath(paper, paint)
        paint.clearShadowLayer()
        val mark = markOn(e.fillArgb)
        paint.color = (mark and 0x00FFFFFF) or (0x40 shl 24)
        canvas.drawPath(Path().apply { moveTo(s, s - f); lineTo(s - f, s - f); lineTo(s - f, s); close() }, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        // A thin edge, so a white or pale marker still shows on white paper.
        paint.strokeWidth = s * 0.035f
        canvas.drawPath(paper, paint)
        if (e.text.isNotBlank()) {
            paint.color = mark
            paint.strokeWidth = s * 0.07f
            for ((i, end) in floatArrayOf(0.76f, 0.76f, 0.54f).withIndex()) {
                val y = s * (0.27f + i * 0.2f)
                canvas.drawLine(s * 0.24f, y, s * end, y, paint)
            }
        }
        canvas.restore()
    }

    /** Between folded ([openness] 0) and open (1): the open note, shrunk towards its top-left corner. */
    fun drawBetween(canvas: Canvas, open: StickyElement, openness: Float) {
        val marker = open.fold()
        val (x, y) = open.topLeft()
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(open.rotation)
        canvas.scale(
            marker.width / open.width + (1 - marker.width / open.width) * openness,
            marker.height / open.height + (1 - marker.height / open.height) * openness,
        )
        canvas.rotate(-open.rotation)
        canvas.translate(-x, -y)
        ElementPainter.draw(canvas, open, null)
        canvas.restore()
    }
}
