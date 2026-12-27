package io.github.parthkinkar.openink

import io.github.parthkinkar.openink.ui.HoverTargetBounds
import io.github.parthkinkar.openink.ui.editorHoverPreviewWidth
import io.github.parthkinkar.openink.ui.editorPreviewPageIndices
import io.github.parthkinkar.openink.ui.hoverPixelsDiffer
import io.github.parthkinkar.openink.ui.hoverBloomTransform
import io.github.parthkinkar.openink.ui.hoverPreviewWidth
import io.github.parthkinkar.openink.ui.previewPlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StylusPreviewPlacementTest {
    @Test fun landscapePreviewStaysNearPenInsteadOfFarEdge() {
        val leftPen = previewPlacement(1280f, 800f, 100f, 50f)
        val rightPen = previewPlacement(1280f, 800f, 1200f, 700f)
        assertEquals(112f, leftPen.x, 0.001f)
        assertEquals(1188f, rightPen.x + rightPen.width, 0.001f)
    }

    @Test fun portraitPreviewStaysNearPenInsteadOfFarHalf() {
        val topPen = previewPlacement(640f, 1000f, 100f, 20f)
        val bottomPen = previewPlacement(640f, 1000f, 620f, 980f)
        assertEquals(32f, topPen.y, 0.001f)
        assertEquals(968f, bottomPen.y + bottomPen.height, 0.001f)
    }

    @Test fun thumbnailBoundsAvoidCoveringHoveredTarget() {
        val target = HoverTargetBounds(50f, 160f, 170f, 340f)
        val result = previewPlacement(1280f, 800f, 108f, 240f, target)
        assertEquals(182f, result.x, 0.001f)
        assertTrue(result.x + result.width <= 1280f)

        val rightTarget = HoverTargetBounds(1100f, 300f, 1250f, 460f)
        val fromRight = previewPlacement(1280f, 800f, 1190f, 380f, rightTarget)
        assertEquals(1088f, fromRight.x + fromRight.width, 0.001f)
    }

    @Test fun fullWidthRowUsesNearestVerticalEdge() {
        val target = HoverTargetBounds(12f, 220f, 628f, 290f)
        val p = previewPlacement(640f, 1000f, 300f, 255f, target)
        assertTrue(p.y >= target.bottom || p.y + p.height <= target.top)
        assertEquals(302f, p.y, 0.001f)
    }

    @Test fun libraryBloomStaysOnHoveredTileAndClampsAtEdges() {
        val center = previewPlacement(1280f, 800f, 400f, 400f, overTarget = true)
        assertEquals(400f, center.x + center.width / 2, 0.001f)
        assertEquals(400f, center.y + center.height / 2, 0.001f)
        // Bloom stays centered when it fits; near a boundary, keep the full preview visible.
        val upper = previewPlacement(1280f, 800f, 400f, 300f, overTarget = true)
        assertEquals(12f, upper.y, 0.001f)
        assertEquals(400f, upper.x + upper.width / 2, 0.001f)
        val edge = previewPlacement(1280f, 800f, 1270f, 790f, overTarget = true)
        assertTrue(edge.x + edge.width <= 1280f)
        assertTrue(edge.y + edge.height <= 800f)
    }

    @Test fun springOvershootRemainsInsideScreen() {
        for ((w, h) in listOf(1280f to 800f, 360f to 720f, 10f to 10f)) {
            for (x in listOf(0f, w / 2, w)) for (y in listOf(0f, h / 2, h)) {
                val p = previewPlacement(w, h, x, y, overTarget = true)
                val t = hoverBloomTransform(p, w, h, x, y, 1.08f)
                val left = p.x + p.width * t.pivotX * (1 - t.scale) + t.dx
                val top = p.y + p.height * t.pivotY * (1 - t.scale) + t.dy
                assertTrue(left >= -0.001f && top >= -0.001f)
                assertTrue(left + p.width * t.scale <= w + 0.001f)
                assertTrue(top + p.height * t.scale <= h + 0.001f)
            }
        }
    }

    @Test fun previewAlwaysFits() {
        for ((w, h) in listOf(1280f to 800f, 360f to 720f, 320f to 320f, 10f to 10f)) {
            for (x in listOf(0f, w / 2, w)) for (y in listOf(0f, h / 2, h)) {
                val p = previewPlacement(w, h, x, y)
                assertTrue(p.x >= 0 && p.y >= 0)
                assertTrue(p.x + p.width <= w)
                assertTrue(p.y + p.height <= h)
            }
        }
    }

    @Test fun editorPreviewTriesTopPagesBeforeSavedPage() {
        assertEquals(listOf(0, 1, 2, 4), editorPreviewPageIndices(listOf("a", "b", "c", "d", "e"), "e"))
        assertEquals(listOf(0, 1, 2), editorPreviewPageIndices(listOf("a", "b", "c", "d"), "b"))
        assertEquals(listOf(0), editorPreviewPageIndices(listOf("a"), "deleted"))
        assertTrue(editorPreviewPageIndices(emptyList(), "deleted").isEmpty())
    }

    @Test fun uniformPaperIsNotAValidFullPreviewButInkIs() {
        val white = 0xFFFFFFFF.toInt()
        val nearWhite = 0xFFFDFDFD.toInt()
        val black = 0xFF000000.toInt()
        assertFalse(hoverPixelsDiffer(white, white))
        assertFalse(hoverPixelsDiffer(white, nearWhite))
        assertFalse(hoverPixelsDiffer(0x000000FF, 0x0000FF00))
        assertTrue(hoverPixelsDiffer(white, black))
        assertTrue(hoverPixelsDiffer(0x00000000, black))
        assertTrue(hoverPixelsDiffer(white, 0xFFFFD000.toInt()))
    }

    @Test fun fullEditorPreviewRemainsBounded() {
        assertEquals(1600, editorHoverPreviewWidth(1000f, 500f))
        assertEquals(1000, editorHoverPreviewWidth(500f, 1000f))
        assertEquals(1413, editorHoverPreviewWidth(595f, 842f))
        assertEquals(0, editorHoverPreviewWidth(1f, 100000f))
        assertEquals(0, editorHoverPreviewWidth(Float.NaN, 100f))
    }

    @Test fun bitmapSizeIsBounded() {
        assertEquals(1000, hoverPreviewWidth(1000f, 500f))
        assertEquals(700, hoverPreviewWidth(500f, 1000f))
        assertEquals(989, hoverPreviewWidth(595f, 842f)) // normal portrait
        assertTrue(hoverPreviewWidth(500f, 1000f) * 2 <= 1400)
        assertEquals(0, hoverPreviewWidth(1f, 100000f))
        assertEquals(0, hoverPreviewWidth(Float.NaN, 100f))
    }
}
