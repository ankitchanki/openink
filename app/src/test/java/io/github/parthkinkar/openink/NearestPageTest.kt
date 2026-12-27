package io.github.parthkinkar.openink

import io.github.parthkinkar.openink.canvas.nearestPageIndex
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NearestPageTest {
    @Test fun emptySingleAndMixedPages() {
        assertEquals(0, nearestPageIndex(floatArrayOf(), 100f) { error("No page") })
        assertEquals(0, nearestPageIndex(floatArrayOf(0f), 900f) { 500f })

        val tops = floatArrayOf(0f, 108f, 336f)
        val heights = floatArrayOf(80f, 200f, 400f)
        fun page(y: Float) = nearestPageIndex(tops, y) { heights[it] }
        assertEquals(0, page(-40f))
        assertEquals(0, page(80f))
        assertEquals(0, page(94f)) // midpoint of a gap: earlier page wins
        assertEquals(1, page(94.01f))
        assertEquals(1, page(108f))
        assertEquals(1, page(322f))
        assertEquals(2, page(322.01f))
        assertEquals(2, page(2000f))
    }

    @Test fun matchesLinearNearestAcrossLongMixedSizePdf() {
        val random = Random(2026)
        val heights = FloatArray(1500) { random.nextInt(190, 1600).toFloat() }
        val tops = FloatArray(heights.size)
        for (i in 1 until tops.size) tops[i] = tops[i - 1] + heights[i - 1] + 28f
        fun reference(y: Float): Int = tops.indices.minByOrNull { i ->
            val top = tops[i]
            val bottom = top + heights[i]
            if (y in top..bottom) 0f else minOf(abs(y - top), abs(y - bottom))
        } ?: 0
        val checks = mutableListOf(-500f, 0f, tops.last() + heights.last() + 500f)
        for (i in 0 until tops.lastIndex) {
            checks += tops[i]
            checks += tops[i] + heights[i]
            checks += tops[i] + heights[i] + 14f
            checks += tops[i] + heights[i] + 15f
        }
        repeat(1000) { checks += random.nextFloat() * tops.last() }
        for (y in checks) assertEquals("At y=$y", reference(y), nearestPageIndex(tops, y) { heights[it] })
    }

    @Test fun lookupNearEndDoesNotReadAllPageHeights() {
        val tops = FloatArray(100_000) { it * 128f }
        var heightReads = 0
        val page = nearestPageIndex(tops, tops.last() - 2f) { heightReads++; 100f }
        assertEquals(tops.lastIndex, page)
        assertTrue("Only the preceding candidate height is needed", heightReads <= 1)
    }
}
