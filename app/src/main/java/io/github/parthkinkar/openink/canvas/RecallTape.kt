package io.github.parthkinkar.openink.canvas

import io.github.parthkinkar.openink.model.RecallTapeElement
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Editor-only reveal state. A normal reopen or a saved/exported page always has closed tape. */
internal class RecallTapeReveal {
    private val tapped = mutableSetOf<String>()
    private var hovered: String? = null

    fun revealed(id: String): Boolean = id == hovered || id in tapped

    fun hover(id: String?): Boolean {
        if (hovered == id) return false
        hovered = id
        return true
    }

    /** Tapping an explicitly opened cover closes it; tapping a covered one leaves it open. */
    fun toggle(id: String) {
        if (!tapped.remove(id)) tapped.add(id)
        hovered = null
    }

    fun forget(id: String) {
        tapped.remove(id)
        if (hovered == id) hovered = null
    }

    fun clear() {
        tapped.clear()
        hovered = null
    }
}

/** Short alpha transition keeps the tape visible while exposing the answer. */
internal class RecallTapeFade {
    data class Frame(val alpha: Int, val animating: Boolean)
    private data class Transition(val from: Int, val to: Int, val at: Long)
    private val entries = mutableMapOf<String, Transition>()
    private fun value(t: Transition, now: Long): Frame {
        val progress = ((now - t.at).toFloat() / 150f).coerceIn(0f, 1f)
        return Frame((t.from + (t.to - t.from) * progress).toInt().coerceIn(0, 255), progress < 1f)
    }
    fun frame(id: String, revealed: Boolean, now: Long): Frame {
        val target = if (revealed) 44 else 255
        val previous = entries[id]
        if (previous == null && !revealed) return Frame(255, false)
        val t = if (previous == null || previous.to != target) {
            Transition(previous?.let { value(it, now).alpha } ?: 255, target, now).also { entries[id] = it }
        } else previous
        val frame = value(t, now)
        if (!frame.animating && !revealed) entries.remove(id)
        return frame
    }
    fun forget(id: String) { entries.remove(id) }
    fun clear() { entries.clear() }
}

internal object RecallTapeGeometry {
    /** Pick the topmost cover, including a currently transparent reveal, without touching its answer. */
    fun topmostTouched(tapes: List<RecallTapeElement>, ax: Float, ay: Float, bx: Float, by: Float, radius: Float): RecallTapeElement? =
        tapes.asReversed().firstOrNull { intersectsSwipe(it, ax, ay, bx, by, radius) }

    data class EdgeShape(val amplitude: Float, val repeatCount: Int)
    fun decorativeEdge(width: Float, height: Float): EdgeShape =
        EdgeShape(minOf(5f, width / 8f, height * 0.22f).coerceAtLeast(0f),
            (width / 10f).toInt().coerceIn(1, 120))

    data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val width get() = right - left
        val height get() = bottom - top
    }

    /** A horizontal swipe has a small useful tape height; dragging a rectangle sets both dimensions. */
    fun dragged(x0: Float, y0: Float, x1: Float, y1: Float, page: Box? = null): Box? {
        if (!listOf(x0, y0, x1, y1).all { it.isFinite() }) return null
        val dx = abs(x1 - x0)
        val dy = abs(y1 - y0)
        if (maxOf(dx, dy) < 4f) return null
        val cx = (x0 + x1) / 2
        val cy = (y0 + y1) / 2
        val w = if (dx < 4f) 16f else dx
        val h = if (dy < 4f) 18f else dy
        val b = Box(
            maxOf(cx - w / 2, page?.left ?: -Float.MAX_VALUE),
            maxOf(cy - h / 2, page?.top ?: -Float.MAX_VALUE),
            minOf(cx + w / 2, page?.right ?: Float.MAX_VALUE),
            minOf(cy + h / 2, page?.bottom ?: Float.MAX_VALUE),
        )
        return b.takeIf { it.width >= 2f && it.height >= 2f }
    }

    /** Fixed-height straight text strip: vertical hand drift cannot create a huge rectangle. */
    fun straightDragged(x0: Float, y0: Float, x1: Float, thickness: Float, page: Box? = null): Box? {
        if (!listOf(x0, y0, x1, thickness).all { it.isFinite() } || abs(x1 - x0) < 4f) return null
        val h = thickness.coerceIn(8f, 48f)
        val b = Box(
            maxOf(minOf(x0, x1), page?.left ?: -Float.MAX_VALUE),
            maxOf(y0 - h / 2, page?.top ?: -Float.MAX_VALUE),
            minOf(maxOf(x0, x1), page?.right ?: Float.MAX_VALUE),
            minOf(y0 + h / 2, page?.bottom ?: Float.MAX_VALUE),
        )
        return b.takeIf { it.width >= 2f && it.height >= 2f }
    }

    /** Hit test in the original element's frame, including lasso rotation. */
    fun contains(tape: RecallTapeElement, x: Float, y: Float): Boolean {
        val (lx, ly) = local(tape, x, y)
        return abs(lx) <= tape.width / 2 && abs(ly) <= tape.height / 2
    }

    /** Conservative eraser guard: protect un-revealed answers even during a fast swipe. */
    fun intersectsSwipe(tape: RecallTapeElement, ax: Float, ay: Float, bx: Float, by: Float, radius: Float): Boolean {
        val (x0, y0) = local(tape, ax, ay)
        val (x1, y1) = local(tape, bx, by)
        var enter = 0f
        var exit = 1f
        fun slab(start: Float, delta: Float, half: Float): Boolean {
            if (abs(delta) < 1e-6f) return abs(start) <= half
            val t0 = (-half - start) / delta
            val t1 = (half - start) / delta
            enter = maxOf(enter, minOf(t0, t1))
            exit = minOf(exit, maxOf(t0, t1))
            return enter <= exit
        }
        val r = radius.coerceAtLeast(0f)
        return slab(x0, x1 - x0, tape.width / 2 + r) && slab(y0, y1 - y0, tape.height / 2 + r)
    }

    private fun local(tape: RecallTapeElement, x: Float, y: Float): Pair<Float, Float> {
        val a = Math.toRadians(-tape.rotation.toDouble())
        val c = cos(a).toFloat()
        val s = sin(a).toFloat()
        val dx = x - tape.cx
        val dy = y - tape.cy
        return dx * c - dy * s to dx * s + dy * c
    }
}
