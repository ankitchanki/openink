package io.github.parthkinkar.openink

import io.github.parthkinkar.openink.canvas.GutterScroll
import io.github.parthkinkar.openink.canvas.Tool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GutterScrollTest {
    private fun near(x: Float, y: Float, left: Float = 100f, top: Float = 20f,
                     width: Float = 400f, height: Float = 600f, tolerance: Float = 4f) =
        GutterScroll.nearPage(x, y, left, top, width, height, tolerance)

    @Test fun actualPaperAndItsBlankMarginsRemainWritable() {
        assertTrue(near(100f, 20f))
        assertTrue(near(500f, 620f))
        assertTrue(near(101f, 300f))
        assertTrue(near(499f, 619f))
    }

    @Test fun leftRightTopBottomGuttersAreOutsidePaper() {
        assertFalse(near(95f, 300f))
        assertFalse(near(505f, 300f))
        assertFalse(near(300f, 15f))
        assertFalse(near(300f, 625f))
    }

    @Test fun smallEdgeTolerancePreservesWriting() {
        assertTrue(near(96f, 320f))
        assertTrue(near(504f, 320f))
        assertTrue(near(300f, 16f))
        assertTrue(near(300f, 624f))
        assertFalse(near(95.9f, 320f))
    }

    @Test fun edgeToleranceIsInScreenDpAtAllZoomLevels() {
        assertEquals(8f, GutterScroll.tolerance(2f, 1f), 0.001f)
        assertEquals(4f, GutterScroll.tolerance(2f, 2f), 0.001f)
        assertEquals(16f, GutterScroll.tolerance(2f, 0.5f), 0.001f)
        // A page point 3 screen dp outside its left edge is in the buffer at any scale.
        for (scale in listOf(0.5f, 1f, 2f, 4f)) {
            val offset = -150f
            val paperEdgeScreen = offset + 100f * scale
            val justOutside = (paperEdgeScreen - 3f * 2f - offset) / scale
            val farOutside = (paperEdgeScreen - 5f * 2f - offset) / scale
            assertTrue(near(justOutside, 300f, tolerance = GutterScroll.tolerance(2f, scale)))
            assertFalse(near(farOutside, 300f, tolerance = GutterScroll.tolerance(2f, scale)))
        }
    }

    @Test fun actualPageWidthNotWidestNotebookPageDefinesTheGutter() {
        // The same x coordinate can be paper on one page but the gutter on a narrow next page.
        assertTrue(near(120f, 300f, left = 100f, width = 400f))
        assertFalse(near(120f, 900f, left = 180f, top = 650f, width = 240f))
    }

    @Test fun onlyPenHighlighterAndStickyStartingOutsideCanPan() {
        for (tool in Tool.entries) {
            val allowed = tool == Tool.PEN || tool == Tool.HIGHLIGHTER || tool == Tool.STICKY
            assertEquals(allowed, GutterScroll.shouldPan(tool, stylus = true, erasing = false) { true })
            assertFalse(GutterScroll.shouldPan(tool, stylus = true, erasing = false) { false })
            assertFalse(GutterScroll.shouldPan(tool, stylus = false, erasing = false) { true })
            assertFalse(GutterScroll.shouldPan(tool, stylus = true, erasing = true) { true })
        }
    }

    @Test fun gutterPullToAddIsLimitedToPlainPagedNotebooks() {
        assertTrue(GutterScroll.allowsPagePull(gutter = true, plainNotebook = true))
        assertFalse(GutterScroll.allowsPagePull(gutter = true, plainNotebook = false))
        // Regular finger drags retain the original pull handling in either document type.
        assertTrue(GutterScroll.allowsPagePull(gutter = false, plainNotebook = true))
        assertTrue(GutterScroll.allowsPagePull(gutter = false, plainNotebook = false))
    }

    @Test fun hardwareEraserAndOtherToolsDoNotEvenCheckGutter() {
        val noCheck = { error("Gutter geometry must not be evaluated for this input") }
        assertFalse(GutterScroll.shouldPan(Tool.PEN, stylus = true, erasing = true, outsidePaper = noCheck))
        assertFalse(GutterScroll.shouldPan(Tool.LASSO, stylus = true, erasing = false, outsidePaper = noCheck))
        assertFalse(GutterScroll.shouldPan(Tool.PEN, stylus = false, erasing = false, outsidePaper = noCheck))
    }
}
