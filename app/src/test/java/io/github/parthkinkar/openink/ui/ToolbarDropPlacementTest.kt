package io.github.parthkinkar.openink.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.parthkinkar.openink.settings.ToolbarPosition
import org.junit.Assert.assertEquals
import org.junit.Test

class ToolbarDropPlacementTest {
    private val viewport = IntSize(1000, 700)
    private val target = IntSize(150, 64)

    @Test fun topDropAppearsBelowBothBarsNearHeldPen() {
        val both = Rect(200f, 6f, 800f, 112f)
        assertEquals(IntOffset(625, 122), ToolbarDropPlacement.position(
            ToolbarPosition.TOP, both, Offset(700f, 32f), viewport, target, 10, 8, 110))
        val single = Rect(200f, 6f, 800f, 58f)
        assertEquals(IntOffset(625, 68), ToolbarDropPlacement.position(
            ToolbarPosition.TOP, single, Offset(700f, 32f), viewport, target, 10, 8, 58))
    }

    @Test fun bottomDropAppearsAboveDock() {
        assertEquals(IntOffset(625, 516), ToolbarDropPlacement.position(
            ToolbarPosition.BOTTOM, Rect(200f, 590f, 800f, 694f), Offset(700f, 665f),
            viewport, target, 10, 8, 110))
    }

    @Test fun verticalDocksDropTowardCanvasAtHeldHeight() {
        assertEquals(IntOffset(118, 168), ToolbarDropPlacement.position(
            ToolbarPosition.LEFT, Rect(6f, 80f, 108f, 600f), Offset(32f, 200f),
            viewport, target, 10, 8, 110))
        assertEquals(IntOffset(732, 168), ToolbarDropPlacement.position(
            ToolbarPosition.RIGHT, Rect(892f, 80f, 994f, 600f), Offset(968f, 200f),
            viewport, target, 10, 8, 110))
    }

    @Test fun nearWindowEdgesTargetStaysCompletelyOnscreen() {
        val dock = Rect(0f, 6f, 999f, 112f)
        assertEquals(IntOffset(8, 122), ToolbarDropPlacement.position(
            ToolbarPosition.TOP, dock, Offset(0f, 32f), viewport, target, 10, 8, 110))
        assertEquals(IntOffset(842, 122), ToolbarDropPlacement.position(
            ToolbarPosition.TOP, dock, Offset(999f, 32f), viewport, target, 10, 8, 110))
    }

    @Test fun missingDockMeasurementUsesExpectedToolbarDepth() {
        assertEquals(IntOffset(625, 120), ToolbarDropPlacement.position(
            ToolbarPosition.TOP, null, Offset(700f, 32f), viewport, target, 10, 8, 110))
    }
}
