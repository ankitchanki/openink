package io.github.parthkinkar.openink

import io.github.parthkinkar.openink.canvas.PageRibbonPlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageRibbonPlacementTest {
    private fun position(left: Float, top: Float, right: Float, bottom: Float) =
        PageRibbonPlacement.atTopRight(left, top, right, bottom, 1000f, 800f, 40f, 3f)

    @Test fun anchorsEachPageToItsOwnCorner() {
        assertEquals(PageRibbonPlacement.Position(857f, 23f), position(100f, 20f, 900f, 380f))
        assertEquals(PageRibbonPlacement.Position(757f, 423f), position(200f, 420f, 800f, 790f))
    }

    @Test fun horizontalPanAndVerticalScrollMoveWithPage() {
        assertEquals(PageRibbonPlacement.Position(657f, 143f), position(-100f, 140f, 700f, 700f))
        assertEquals(PageRibbonPlacement.Position(657f, 43f), position(-100f, 40f, 700f, 600f))
    }

    @Test fun offScreenCornerDoesNotFloatOverWriting() {
        assertNull(position(100f, -50f, 900f, 700f))
        assertNull(position(200f, 40f, 1100f, 700f))
        assertNull(position(100f, 780f, 900f, 1400f))
    }

    @Test fun zoomedOutTinyPageDoesNotCoverAdjacentPages() {
        assertNull(position(100f, 100f, 130f, 300f))
        assertNull(position(100f, 100f, 300f, 130f))
    }
}
