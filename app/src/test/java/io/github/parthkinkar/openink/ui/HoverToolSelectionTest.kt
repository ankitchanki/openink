package io.github.parthkinkar.openink.ui

import io.github.parthkinkar.openink.canvas.Tool
import io.github.parthkinkar.openink.settings.AppSettings
import io.github.parthkinkar.openink.settings.ToolId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HoverToolSelectionTest {
    @Test
    fun hoverModeIsOptInAndUsesHalfSecondDwell() {
        assertFalse(AppSettings().hoverToolSelection)
        assertEquals(500L, TOOL_HOVER_DWELL_MS)
    }

    @Test
    fun onlySelectsCanvasModesNeverActionButtons() {
        assertEquals(Tool.PEN, ToolId.PEN.hoverSelectionTool())
        assertEquals(Tool.HIGHLIGHTER, ToolId.HIGHLIGHTER.hoverSelectionTool())
        assertEquals(Tool.ERASER, ToolId.ERASER.hoverSelectionTool())
        assertEquals(Tool.LASSO, ToolId.LASSO.hoverSelectionTool())
        assertNull(ToolId.IMAGE.hoverSelectionTool())
        assertNull(ToolId.RULER.hoverSelectionTool())
        assertNull(ToolId.CLIPBOARD.hoverSelectionTool())
    }

    @Test
    fun exactlyPagesAndSearchAreAllowedNavigationHoverActions() {
        assertEquals(setOf(NavigationHoverTarget.PAGES, NavigationHoverTarget.SEARCH), NavigationHoverTarget.entries.toSet())
    }

    @Test
    fun oneTimerAndOneSelectionPerContinuousHover() {
        val dwell = HoverToolDwell()
        assertEquals(HoverDwellAction.START, dwell.update(hoverMotion = true, stylusInside = true, cancel = false))
        repeat(10) {
            assertEquals(HoverDwellAction.NONE, dwell.update(hoverMotion = true, stylusInside = true, cancel = false))
        }
        assertTrue(dwell.claim())
        assertFalse(dwell.claim())
        assertEquals(HoverDwellAction.NONE, dwell.update(hoverMotion = true, stylusInside = true, cancel = false))
        assertEquals(HoverDwellAction.CANCEL, dwell.update(hoverMotion = false, stylusInside = false, cancel = true))
        assertEquals(HoverDwellAction.START, dwell.update(hoverMotion = true, stylusInside = true, cancel = false))
        assertTrue(dwell.claim())
    }

    @Test
    fun leaveOrTouchBeforeTimeoutCancelsPendingSelection() {
        val dwell = HoverToolDwell()
        assertEquals(HoverDwellAction.START, dwell.update(hoverMotion = true, stylusInside = true, cancel = false))
        assertEquals(HoverDwellAction.CANCEL, dwell.update(hoverMotion = false, stylusInside = false, cancel = true))
        assertFalse(dwell.claim())
        assertEquals(HoverDwellAction.START, dwell.update(hoverMotion = true, stylusInside = true, cancel = false))
        // Even if another unpressed stylus pointer is present, any press cancels the dwell.
        assertEquals(HoverDwellAction.CANCEL, dwell.update(hoverMotion = false, stylusInside = true, cancel = true))
        assertFalse(dwell.claim())
    }

    @Test
    fun mouseFingerAndReleaseAloneDoNotArmTimer() {
        val dwell = HoverToolDwell()
        assertEquals(HoverDwellAction.CANCEL, dwell.update(hoverMotion = true, stylusInside = false, cancel = false))
        assertFalse(dwell.claim())
        assertEquals(HoverDwellAction.CANCEL, dwell.update(hoverMotion = false, stylusInside = false, cancel = true))
        assertFalse(dwell.claim())
        assertEquals(HoverDwellAction.NONE, dwell.update(hoverMotion = false, stylusInside = true, cancel = false))
        assertFalse(dwell.claim())
    }

    @Test
    fun detachingOrReplacingToolClearsPendingSelection() {
        val dwell = HoverToolDwell()
        assertEquals(HoverDwellAction.START, dwell.update(hoverMotion = true, stylusInside = true, cancel = false))
        dwell.reset()
        assertFalse(dwell.claim())
    }
}
