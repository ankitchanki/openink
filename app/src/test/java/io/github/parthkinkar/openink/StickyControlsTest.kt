package io.github.parthkinkar.openink

import io.github.parthkinkar.openink.canvas.StickyControls
import io.github.parthkinkar.openink.canvas.StickyFold
import io.github.parthkinkar.openink.model.StickyElement
import io.github.parthkinkar.openink.storage.ElementCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class StickyControlsTest {
    private fun note(rotation: Float = 0f) = StickyElement(
        "a", 180f, 200f, 180f, 140f, rotation, "Study note", 16f, 0xFF000000.toInt(), 0xFFFFE08A.toInt(),
    )

    @Test fun draggingKeepsNoteFoldedAndMovesOpenNoteWithoutChangingIt() {
        val open = note(27f)
        val folded = open.fold()
        val moved = StickyControls.movedMarker(folded, 51f, -13f, null, null)
        assertTrue(moved.folded)
        assertEquals(open.copy(cx = open.cx + 51f, cy = open.cy - 13f).cx, moved.opened().cx, 0.001f)
        assertEquals(open.cy - 13f, moved.opened().cy, 0.001f)
        assertEquals(open.copy(cx = 0f, cy = 0f), moved.opened().copy(cx = 0f, cy = 0f))
        val persisted = ElementCodec.decode(ElementCodec.encode(listOf(moved))).single() as StickyElement
        assertTrue(persisted.folded)
        assertEquals(moved.cx, persisted.cx, 0.01f)
        assertEquals(moved.cy, persisted.cy, 0.01f)
        assertEquals(moved.text, persisted.text)
    }

    @Test fun rotatedMarkerCannotMovePastOwnPage() {
        val marker = note(45f).fold()
        val moved = StickyControls.movedMarker(marker, -1000f, 1000f, 400f, 500f)
        val extent = (12f * kotlin.math.sqrt(2f))
        assertEquals(extent, moved.cx, 0.001f)
        assertEquals(500f - extent, moved.cy, 0.001f)
        val tinyPage = StickyControls.movedMarker(marker, 10f, -10f, 10f, 20f)
        assertEquals(5f, tinyPage.cx, 0.001f)
        assertEquals(10f, tinyPage.cy, 0.001f)
    }

    @Test fun openNoteMovesWithoutFoldingOrLosingItsTextAndStaysOnItsPage() {
        val e = note(30f)
        val freely = StickyControls.movedNote(e, 25f, -12f, null, null)
        assertEquals(e.copy(cx = e.cx + 25f, cy = e.cy - 12f), freely)
        val moved = StickyControls.movedNote(e, -1000f, 1000f, 400f, 500f)
        val a = Math.toRadians(e.rotation.toDouble())
        val extentX = (e.width * cos(a).toFloat() + e.height * sin(a).toFloat()) / 2f
        val extentY = (e.width * sin(a).toFloat() + e.height * cos(a).toFloat()) / 2f
        assertEquals(extentX, moved.cx, 0.001f)
        assertEquals(500f - extentY, moved.cy, 0.001f)
        assertEquals(e.copy(cx = 0f, cy = 0f), moved.copy(cx = 0f, cy = 0f))
        assertFalse(moved.folded)
    }

    @Test fun emptyNoteCanFoldAndSurviveSaving() {
        val folded = note().copy(text = "").fold()
        val decoded = ElementCodec.decode(ElementCodec.encode(listOf(folded))).single() as StickyElement
        assertTrue(decoded.folded)
        assertEquals("", decoded.text)
        assertEquals(folded.openWidth, decoded.openWidth, 0.001f)
        assertEquals(folded.openHeight, decoded.openHeight, 0.001f)
    }

    @Test fun xIsSeparateFromFoldAndNotPresentWhenFolded() {
        for (rotation in listOf(0f, 35f, 90f, -130f)) {
            val e = note(rotation)
            val a = Math.toRadians(rotation.toDouble())
            fun doc(x: Float, y: Float): Pair<Float, Float> =
                (e.cx + (x * cos(a) - y * sin(a)).toFloat()) to
                    (e.cy + (x * sin(a) + y * cos(a)).toFloat())
            val s = StickyControls.buttonSize(e)
            val (deleteX, deleteY) = StickyControls.deleteCenter(e)
            val (dx, dy) = doc(deleteX, deleteY)
            val (fx, fy) = doc(e.width / 2 - s * .7f, -e.height / 2 + s * .7f)
            assertTrue(StickyControls.deleteHits(e, dx, dy, 2f))
            assertFalse(StickyFold.hits(e, dx, dy, 2f))
            assertTrue(StickyFold.hits(e, fx, fy, 2f))
            assertFalse(StickyControls.deleteHits(e, fx, fy, 20f))
            assertFalse(StickyControls.deleteHits(e.fold(), dx, dy, 20f))
            val (moveX, moveY) = StickyControls.moveCenter(e)
            val (mx, my) = doc(moveX, moveY)
            assertTrue(StickyControls.moveHits(e, mx, my, 2f))
            assertFalse(StickyControls.deleteHits(e, mx, my, 20f))
            assertFalse(StickyControls.moveHits(e, dx, dy, 20f))
            assertFalse(StickyControls.moveHits(e, fx, fy, 20f))
            assertFalse(StickyControls.moveHits(e.fold(), mx, my, 20f))
        }
    }
}
