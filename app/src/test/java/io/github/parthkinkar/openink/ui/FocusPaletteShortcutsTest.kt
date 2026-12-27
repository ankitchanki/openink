package io.github.parthkinkar.openink.ui

import io.github.parthkinkar.openink.settings.FocusPaletteShortcut
import org.junit.Assert.*
import org.junit.Test

class FocusPaletteShortcutsTest {
    @Test fun defaultsArePreservedForNewInstallAndEmptyIsDeliberate() {
        assertEquals(FocusPaletteShortcut.defaults, FocusPaletteShortcut.decode(null))
        assertTrue(FocusPaletteShortcut.decode("").isEmpty())
        assertEquals(FocusPaletteShortcut.defaults, FocusPaletteShortcut.decode(FocusPaletteShortcut.encode(FocusPaletteShortcut.defaults)))
    }
    @Test fun customizationCanAddRemoveAndReorderWithoutDuplicates() {
        val pen = FocusPaletteShortcut.PEN
        val defaults = FocusPaletteShortcut.defaults
        val added = FocusPaletteShortcut.toggle(defaults, pen)
        assertEquals(pen, added.last())
        assertEquals(defaults, FocusPaletteShortcut.toggle(added, pen))
        val moved = FocusPaletteShortcut.move(added, pen, -1)
        assertEquals(pen, moved[moved.lastIndex - 1])
        assertEquals(moved, FocusPaletteShortcut.decode(FocusPaletteShortcut.encode(moved)))
        assertEquals(listOf(pen), FocusPaletteShortcut.decode("PEN,PEN,UNKNOWN"))
    }
    @Test fun fullRingHasRoomForAllAvailableShortcutsAndFixedControls() {
        val count = FocusPaletteShortcut.entries.size + 3 // restore, close, customize
        for (diameter in listOf(152f, 184f, 224f)) {
            val radius = RadialDockGeometry.radius(diameter)
            val spacing = (RadialDockGeometry.offset(0, count, radius) - RadialDockGeometry.offset(1, count, radius)).getDistance()
            assertTrue(spacing > RadialDockGeometry.buttonSize(diameter))
        }
    }
}
