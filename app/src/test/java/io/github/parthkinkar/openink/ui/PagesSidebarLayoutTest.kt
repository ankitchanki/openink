package io.github.parthkinkar.openink.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PagesSidebarLayoutTest {
    @Test fun phoneKeepsTwoThirdsOfScreenForEditor() {
        for (screen in listOf(320, 360, 411, 540)) {
            assertTrue(pagesSidebarWidthDp(screen) * 3 <= screen)
            assertTrue(pagesSidebarWidthDp(screen) >= 100)
        }
    }

    @Test fun tabletUsesNarrowSingleColumnRatherThanGrowingWithScreen() {
        for (screen in listOf(600, 800, 1200, 1600)) {
            assertEquals(200, pagesSidebarWidthDp(screen))
        }
    }

    @Test fun transientZeroWidthIsSafe() {
        assertEquals(0, pagesSidebarWidthDp(0))
        assertEquals(0, pagesSidebarWidthDp(-1))
    }
}
