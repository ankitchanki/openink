package io.github.parthkinkar.openink.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeTest {
    @Test fun explicitThemesIgnoreSystemTheme() {
        for (systemDark in listOf(false, true)) {
            assertFalse(ThemeMode.LIGHT.isDark(systemDark))
            assertTrue(ThemeMode.DARK.isDark(systemDark))
            assertTrue(ThemeMode.TRUE_BLACK.isDark(systemDark))
        }
    }

    @Test fun systemThemeStillFollowsSystem() {
        assertFalse(ThemeMode.SYSTEM.isDark(false))
        assertTrue(ThemeMode.SYSTEM.isDark(true))
    }

    @Test fun savedModesRoundTripWithoutMigratingCharcoal() {
        assertEquals(ThemeMode.DARK, ThemeMode.fromStored("DARK"))
        for (mode in ThemeMode.entries) {
            assertEquals(mode, ThemeMode.fromStored(mode.name))
        }
    }

    @Test fun absentOrUnknownStoredModeDefaultsToSystem() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStored(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStored("UNKNOWN"))
    }
}
