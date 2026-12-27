package io.github.parthkinkar.openink.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntRect
import io.github.parthkinkar.openink.settings.AppSettings
import org.junit.Assert.*
import org.junit.Test

class FocusPuckGeometryTest {
    @Test fun defaultPositionRemainsAtRightMiddle() {
        val pane = IntRect(0, 52, 1000, 800)
        val default = FocusPuckPosition()
        val c = FocusPuckGeometry.center(pane, default, 80, 40, 8)
        assertEquals(952f, c.x, .001f)
        assertEquals(426f, c.y, .001f)
        assertEquals(default.x, AppSettings().writingFocusPuckX, .001f)
        assertEquals(default.y, AppSettings().writingFocusPuckY, .001f)
    }

    @Test fun freelyMovesLeftAndUpThenClampsAtEdges() {
        val pane = IntRect(300, 52, 1000, 800)
        val moved = FocusPuckGeometry.move(pane, FocusPuckPosition(), Offset(-120f, -100f), 80, 40, 8)
        val point = FocusPuckGeometry.center(pane, moved, 80, 40, 8)
        assertEquals(832f, point.x, .01f)
        assertEquals(326f, point.y, .01f)
        val corner = FocusPuckGeometry.move(pane, moved, Offset(-10000f, 10000f), 80, 40, 8)
        assertEquals(FocusPuckPosition(0f, 1f), corner)
        assertEquals(Offset(348f, 772f), FocusPuckGeometry.center(pane, corner, 80, 40, 8))
    }

    @Test fun normalizedPositionFollowsRotationAndKeepsClearOfSidebar() {
        val pane = IntRect(0, 0, 800, 1200)
        val available = FocusPuckGeometry.inset(pane, 204, 52, 0, 0)
        assertEquals(IntRect(204, 52, 800, 1200), available)
        val saved = FocusPuckPosition(0f, 1f)
        assertEquals(Offset(252f, 1172f), FocusPuckGeometry.center(available, saved, 80, 40, 8))
        val landscape = FocusPuckGeometry.inset(IntRect(0, 0, 1200, 800), 0, 52, 204, 0)
        assertEquals(Offset(48f, 772f), FocusPuckGeometry.center(landscape, saved, 80, 40, 8))
        // Degenerate pane dimensions never lead to division by zero or NaN.
        val narrow = IntRect(0, 0, 15, 20)
        assertEquals(saved, FocusPuckGeometry.move(narrow, saved, Offset(30f, -20f), 80, 40, 8))
    }

    @Test fun shortTapNeverMovesPuckAndDragIsIrreversibleForGesture() {
        val gesture = FocusPuckDrag(Offset(50f, 50f), 8f)
        assertEquals(Offset.Zero, gesture.step(Offset(51f, 51f)))
        assertFalse(gesture.moved)
        assertEquals(Offset(10f, 0f), gesture.step(Offset(60f, 50f)))
        assertTrue(gesture.moved)
        assertEquals(Offset(-10f, 0f), gesture.step(Offset(50f, 50f)))
        assertTrue(gesture.moved)
    }
}
