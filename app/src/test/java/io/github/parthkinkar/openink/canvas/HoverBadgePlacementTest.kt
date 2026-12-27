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
}
