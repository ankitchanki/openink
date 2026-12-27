package io.github.parthkinkar.openink.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.*
import org.junit.Test

class ToolbarDropDecisionTest {
    private val bin = Rect(100f, 200f, 220f, 280f)
    private val inside = Offset(160f, 240f)

    @Test fun releasedOverMeasuredBinAfterMovementHidesTool() {
        assertTrue(ToolbarDropDecision.accepts(true, true, false, 3, inside, bin))
    }

    @Test fun longHoldAloneCannotHideEvenIfTheBinOverlapsTheSource() {
        assertFalse(ToolbarDropDecision.accepts(true, false, false, 3, inside, bin))
    }

    @Test fun releasedOutsideOrBeforeBinAppearsLeavesToolVisible() {
        assertFalse(ToolbarDropDecision.accepts(true, true, false, 3, Offset(160f, 199f), bin))
        assertFalse(ToolbarDropDecision.accepts(true, true, false, 3, inside, null))
    }

    @Test fun cancellationOrNoActiveDragCannotHide() {
        assertFalse(ToolbarDropDecision.accepts(true, true, true, 3, inside, bin))
        assertFalse(ToolbarDropDecision.accepts(false, true, false, 3, inside, bin))
    }

    @Test fun lastVisibleToolCannotBeHiddenEvenWithCorrectDrop() {
        assertFalse(ToolbarDropDecision.accepts(true, true, false, 1, inside, bin))
    }
}
