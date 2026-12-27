package io.github.parthkinkar.openink

import io.github.parthkinkar.openink.canvas.PagesEdgeDrag
import io.github.parthkinkar.openink.canvas.PagesEdgeLayout
import org.junit.Assert.*
import org.junit.Test

class PagesEdgeDragTest {
    private val layout = PagesEdgeLayout(800f, 1000f, 24f, 110f, 70f, false)

    @Test fun extremeGutterHoverShowsInsetHandleButDoesNotCapture() {
        val state = PagesEdgeDrag()
        assertFalse(state.hover(layout, 8f, 400f, false))
        assertFalse(state.hover(layout, 40f, 400f, true))
        assertFalse(state.hover(layout, 8f, 50f, true))
        assertTrue(state.hover(layout, 8f, 400f, true))
        val handle = state.visible!!
        assertTrue(handle.left >= 28f)
        assertTrue(handle.contains(40f, 400f))
        assertFalse(state.dragging)
        // Crossing the small bridge from the edge into the handle is not an exit.
        assertFalse(state.hover(layout, 21f, 400f, false))
        assertFalse(state.hover(layout, 40f, 400f, false))
        assertEquals(handle, state.visible)
        assertFalse(state.dragging)
    }

    @Test fun hoverExitOnlyAllowsBriefPenContactTransition() {
        val state = PagesEdgeDrag()
        state.hover(layout, 8f, 400f, true)
        assertTrue(state.hoverExit(100L))
        assertNull(state.visible)
        assertTrue(state.begin(true, false, 40f, 400f, 150L, 3))
        assertTrue(state.finish(110f, 410f, 3, false))
        assertFalse(state.dragging)
        state.hover(layout, 8f, 400f, true)
        state.hoverExit(100L)
        assertFalse(state.begin(true, false, 40f, 400f, 100L + PagesEdgeDrag.HOVER_CONTACT_GRACE_MS + 1L, 3))
    }

    @Test fun leavingTheHoverCorridorOrStartingOnPaperNeverCaptures() {
        val state = PagesEdgeDrag()
        state.hover(layout, 8f, 400f, true)
        assertTrue(state.hover(layout, 100f, 400f, false))
        assertNull(state.visible)
        assertFalse(state.begin(true, false, 40f, 400f, 100L, 3))
        state.hover(layout, 8f, 400f, true)
        assertFalse(state.begin(true, false, 8f, 400f, 100L, 3))
    }

    @Test fun fingerBarrelButtonTapAndVerticalWritingCannotOpenPages() {
        val state = PagesEdgeDrag()
        state.hover(layout, 8f, 400f, true)
        assertFalse(state.begin(false, false, 40f, 400f, 100L, 3))
        state.hover(layout, 8f, 400f, true)
        assertFalse(state.begin(true, true, 40f, 400f, 100L, 3))
        state.hover(layout, 8f, 400f, true)
        assertTrue(state.begin(true, false, 40f, 400f, 100L, 3))
        assertFalse(state.finish(45f, 400f, 3, false))
        state.hover(layout, 8f, 400f, true)
        assertTrue(state.begin(true, false, 40f, 400f, 100L, 3))
        assertFalse(state.finish(110f, 470f, 3, false))
    }

    @Test fun invalidationCancelsButKeepsCapturedPointerSequenceUntilRelease() {
        val state = PagesEdgeDrag()
        state.hover(layout, 8f, 400f, true)
        assertTrue(state.begin(true, false, 40f, 400f, 100L, 3))
        state.invalidate()
        assertNull(state.visible)
        assertTrue(state.dragging)
        assertFalse(state.finish(110f, 400f, 3, false))
        assertFalse(state.dragging)
        state.hover(layout, 8f, 400f, true)
        assertTrue(state.begin(true, false, 40f, 400f, 100L, 3))
        assertFalse(state.finish(110f, 400f, 3, true))
    }

    @Test fun optionalRightSidebarUsesMirroredInwardDrag() {
        val right = layout.copy(onRight = true)
        val state = PagesEdgeDrag()
        assertTrue(state.hover(right, 792f, 400f, true))
        assertTrue(state.visible!!.right <= 800f - 28f)
        assertTrue(state.begin(true, false, 760f, 400f, 100L, 3))
        assertFalse(state.finish(799f, 400f, 3, false))
        state.hover(right, 792f, 400f, true)
        assertTrue(state.begin(true, false, 760f, 400f, 100L, 3))
        assertTrue(state.finish(690f, 400f, 3, false))
    }
}
