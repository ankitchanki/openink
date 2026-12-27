package io.github.parthkinkar.openink.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import org.junit.Assert.*
import org.junit.Test

class RadialDockGeometryTest {
    @Test fun equalRingSpacingStartsAtTwelveOClock() {
        val radius = 80f
        assertEquals(0f, RadialDockGeometry.offset(0, 8, radius).x, 0.001f)
        assertEquals(-radius, RadialDockGeometry.offset(0, 8, radius).y, 0.001f)
        assertEquals(radius, RadialDockGeometry.offset(2, 8, radius).x, 0.001f)
        assertEquals(radius, RadialDockGeometry.offset(4, 8, radius).y, 0.001f)
        repeat(8) { assertEquals(radius, RadialDockGeometry.offset(it, 8, radius).getDistance(), 0.001f) }
    }

    @Test fun ringReservesAUsableHitAreaAndFallsBackOnVerySmallPanes() {
        assertFalse(RadialDockGeometry.useRing(140f))
        for (diameter in listOf(152f, 184f, 224f)) {
            assertTrue(RadialDockGeometry.useRing(diameter))
            val size = RadialDockGeometry.buttonSize(diameter)
            val radius = RadialDockGeometry.radius(diameter)
            assertTrue(radius + size / 2 <= diameter / 2)
            val spacing = (RadialDockGeometry.offset(0, 8, radius) - RadialDockGeometry.offset(1, 8, radius)).getDistance()
            assertTrue(spacing > size)
        }
    }

    @Test fun puckCentersAtPenAndClampsWithinTheActivePane() {
        val pane = IntRect(300, 0, 1100, 800)
        assertEquals(IntOffset(600, 300), RadialDockGeometry.position(pane, Offset(700f, 400f), 200, 200, 8))
        assertEquals(IntOffset(308, 8), RadialDockGeometry.position(pane, Offset(300f, 0f), 200, 200, 8))
        assertEquals(IntOffset(892, 592), RadialDockGeometry.position(pane, Offset(1100f, 800f), 200, 200, 8))
        assertEquals(IntOffset(1052, 380), RadialDockGeometry.position(pane, null, 40, 40, 8))
    }
}
