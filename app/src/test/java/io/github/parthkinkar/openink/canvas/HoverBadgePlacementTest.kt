package io.github.parthkinkar.openink.canvas

import org.junit.Assert.*
import org.junit.Test

class HoverBadgePlacementTest {
    private val pane = HoverBadgeBounds(200f, 52f, 1000f, 800f)
    @Test fun badgeIsClearOfNativeTipAndInsideAvailablePane() {
        val b = HoverBadgePlacement.place(500f, 400f, 120f, 24f, 15f, pane)!!
        assertEquals(HoverBadgeBounds(515f, 361f, 635f, 385f), b)
        assertFalse(b.contains(500f, 400f))
    }
    @Test fun rightAndBottomEdgesFlipOrClampWithoutOcclusion() {
        val b = HoverBadgePlacement.place(995f, 795f, 120f, 24f, 15f, pane)!!
        assertTrue(b.left >= pane.left && b.right <= pane.right)
        assertTrue(b.top >= pane.top && b.bottom <= pane.bottom)
        assertFalse(b.contains(995f, 795f))
        assertEquals(980f, b.right, .01f)
    }
    @Test fun narrowPaneUsesVerticalSpaceAndAvoidsPointer() {
        val narrow = HoverBadgeBounds(0f, 0f, 150f, 500f)
        val b = HoverBadgePlacement.place(75f, 100f, 120f, 24f, 15f, narrow)!!
        assertEquals(HoverBadgeBounds(15f, 61f, 135f, 85f), b)
        assertFalse(b.contains(75f, 100f))
    }
    @Test fun hidesOverReservedChromeOrWhereBadgeCannotFit() {
        assertNull(HoverBadgePlacement.place(100f, 400f, 120f, 24f, 15f, pane))
        assertNull(HoverBadgePlacement.place(10f, 10f, 120f, 24f, 15f, HoverBadgeBounds(0f,0f,20f,20f)))
    }

    @Test fun inkDotTracksNibWidthWithinTinyScreenBounds() {
        assertEquals(4f, HoverMarkerGeometry.inkDiameter(1f, 1f), .001f)
        assertEquals(6f, HoverMarkerGeometry.inkDiameter(6f, 1f), .001f)
        assertEquals(10f, HoverMarkerGeometry.inkDiameter(100f, 1f), .001f)
        assertEquals(8f, HoverMarkerGeometry.inkDiameter(Float.NaN, 2f), .001f)
    }

    @Test fun inkAndTapeMarkersAvoidNativePointerWithNoLargeLabelArea() {
        for (symbol in listOf(HoverBadgeSymbol.INK, HoverBadgeSymbol.TAPE, HoverBadgeSymbol.OTHER)) {
            val marker = HoverMarkerGeometry.bounds(995f, 795f, symbol, 40f, 1f, pane)!!
            assertTrue(marker.width <= 10f && marker.height <= 10f)
            assertFalse(marker.contains(995f, 795f))
            assertTrue(marker.left >= pane.left && marker.right <= pane.right)
            assertTrue(marker.top >= pane.top && marker.bottom <= pane.bottom)
        }
    }

    @Test fun eraserRingIsCentredOnPointerAndUsesActualDiameterEvenAtEdge() {
        val b = HoverMarkerGeometry.bounds(995f, 400f, HoverBadgeSymbol.ERASER, 44f, 1f, pane)!!
        assertEquals(HoverBadgeBounds(973f, 378f, 1017f, 422f), b)
        // The drawing view clips this accurate footprint against the visible pane.
        assertEquals(995f, (b.left + b.right) / 2f, .001f)
        assertEquals(400f, (b.top + b.bottom) / 2f, .001f)
        assertEquals(44f, b.width, .001f)
    }

    @Test fun markersAreSuppressedOutsideTheWritablePane() {
        for (symbol in HoverBadgeSymbol.entries) {
            assertNull(HoverMarkerGeometry.bounds(100f, 400f, symbol, 44f, 1f, pane))
        }
    }
}
