package io.github.parthkinkar.openink.ui

import io.github.parthkinkar.openink.canvas.Tool
import org.junit.Assert.*
import org.junit.Test

class WritingFocusModeTest {
    @Test fun neverReplacesNormalToolbarUnlessOptedIn() {
        Tool.entries.forEach {
            assertFalse(WritingFocusMode.allowed(enabled = false, tool = it, blocked = false))
        }
    }

    @Test fun onlyPenHighlighterAndEraserCanUseCompactDock() {
        val writing = setOf(Tool.PEN, Tool.HIGHLIGHTER, Tool.ERASER)
        Tool.entries.forEach {
            assertEquals(it in writing, WritingFocusMode.allowed(enabled = true, tool = it, blocked = false))
        }
    }

    @Test fun fullToolbarRemainsAvailableDuringEditingOrModalWork() {
        Tool.entries.forEach {
            assertFalse(WritingFocusMode.allowed(enabled = true, tool = it, blocked = true))
        }
    }
}
