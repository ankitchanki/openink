package io.github.parthkinkar.openink

import io.github.parthkinkar.openink.canvas.RecallTapeGeometry
import io.github.parthkinkar.openink.canvas.RecallTapeReveal
import io.github.parthkinkar.openink.canvas.RecallTapeFade
import io.github.parthkinkar.openink.model.RecallTapeElement
import io.github.parthkinkar.openink.model.RecallTapeStyle
import io.github.parthkinkar.openink.model.TapeEdge
import io.github.parthkinkar.openink.storage.ElementCodec
import org.junit.Assert.*
import org.junit.Test

class RecallTapeTest {
    private val cover = RecallTapeElement("cover", 60f, 40f, 80f, 18f, 0f, 0x00F2C94C, TapeEdge.ZIGZAG)

    @Test fun horizontalSwipeCoversTextAndClampsToTheStartingPage() {
        val page = RecallTapeGeometry.Box(10f, 20f, 110f, 100f)
        val b = RecallTapeGeometry.dragged(20f, 25f, 140f, 25f, page)!!
        assertEquals(20f, b.left, 0.001f)
        assertEquals(20f, b.top, 0.001f)
        assertEquals(110f, b.right, 0.001f)
        assertEquals(34f, b.bottom, 0.001f)
        assertNull(RecallTapeGeometry.dragged(20f, 25f, 21f, 26f, page))
    }

    @Test fun straightStripUsesChosenThicknessAndStartingLine() {
        val page = RecallTapeGeometry.Box(0f, 0f, 200f, 100f)
        val b = RecallTapeGeometry.straightDragged(20f, 40f, 140f, 14f, page)!!
        assertEquals(120f, b.width, 0.001f)
        assertEquals(14f, b.height, 0.001f)
        assertEquals(40f, (b.top + b.bottom) / 2f, 0.001f)
        assertEquals(b, RecallTapeGeometry.straightDragged(140f, 40f, 20f, 14f, page))
        assertNull(RecallTapeGeometry.straightDragged(20f, 40f, 21f, 14f, page))
        assertEquals(48f, RecallTapeStyle(thicknessPt = 100f).thickness, 0.001f)
    }

    @Test fun reversedDragAndRotationAreHitTestedCorrectly() {
        val b = RecallTapeGeometry.dragged(80f, 50f, 20f, 30f)!!
        assertEquals(60f, b.width, 0.001f)
        assertEquals(20f, b.height, 0.001f)
        val rotated = cover.copy(rotation = 90f)
        assertTrue(RecallTapeGeometry.contains(rotated, 60f, 70f))
        assertFalse(RecallTapeGeometry.contains(rotated, 80f, 40f))
    }

    @Test fun eraserGuardCatchesFastSwipesAcrossClosedTape() {
        assertTrue(RecallTapeGeometry.intersectsSwipe(cover, 0f, 40f, 120f, 40f, 2f))
        assertFalse(RecallTapeGeometry.intersectsSwipe(cover, 0f, 18f, 120f, 18f, 2f))
        assertTrue(RecallTapeGeometry.intersectsSwipe(cover.copy(rotation = 90f), 60f, -10f, 60f, 90f, 0f))
    }

    @Test fun hoveringRevealsOnlyTemporarilyAndTapRevealIsIndependent() {
        val state = RecallTapeReveal()
        assertFalse(state.revealed("cover"))
        assertTrue(state.hover("cover"))
        assertTrue(state.revealed("cover"))
        assertFalse(state.revealed("other"))
        assertTrue(state.hover(null))
        assertFalse(state.revealed("cover"))
        state.toggle("cover")
        state.hover("other")
        state.hover(null)
        assertTrue(state.revealed("cover"))
        state.toggle("cover")
        assertFalse(state.revealed("cover"))
        state.toggle("cover")
        state.forget("cover")
        assertFalse(state.revealed("cover"))
        state.toggle("other")
        state.clear()
        assertFalse(state.revealed("other"))
    }

    @Test fun touchTargetsTopmostTapeAndDoesNotSelectOrdinaryInk() {
        val top = cover.copy(id = "top")
        assertEquals(top, RecallTapeGeometry.topmostTouched(listOf(cover, top), 60f, 40f, 60f, 40f, 1f))
        assertNull(RecallTapeGeometry.topmostTouched(listOf(cover), 200f, 200f, 200f, 200f, 1f))
    }

    @Test fun revealFadesToReadableTranslucencyAndReturnsToOpaque() {
        val fade = RecallTapeFade()
        assertEquals(255, fade.frame("cover", false, 0).alpha)
        assertEquals(255, fade.frame("cover", true, 10).alpha)
        assertTrue(fade.frame("cover", true, 85).alpha in 45..254)
        assertEquals(44, fade.frame("cover", true, 160).alpha)
        assertEquals(44, fade.frame("cover", false, 200).alpha)
        assertEquals(255, fade.frame("cover", false, 350).alpha)
    }

    @Test fun decorativeEdgesAreVisibleAlongLongHorizontalTape() {
        val edge = RecallTapeGeometry.decorativeEdge(120f, 18f)
        assertTrue(edge.amplitude >= 3f)
        assertTrue(edge.repeatCount >= 8)
    }

    @Test fun codecPersistsAllEdgesAndAlwaysMakesTapeOpaque() {
        for (edge in TapeEdge.entries) {
            val tape = cover.copy(edge = edge)
            val encoded = ElementCodec.encode(listOf(tape))
            val decoded = ElementCodec.decode(encoded).single() as RecallTapeElement
            assertEquals(tape.copy(fillArgb = tape.opaqueArgb), decoded)
            assertFalse(encoded.contains("revealed", ignoreCase = true))
            assertFalse(encoded.contains("hover", ignoreCase = true))
        }
        assertEquals(0xFFF2C94C.toInt(), RecallTapeStyle(0x00F2C94C).opaqueArgb)
    }
}
