package io.github.parthkinkar.openink

import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import io.github.parthkinkar.openink.ui.BelowCluster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClusterPanelPositionTest {
    private val anchor = IntRect(706, 6, 762, 58)
    private val window = IntSize(768, 1024)
    private val popup = IntSize(312, 630)
    private val shadowRoom = 24

    @Test fun portraitOpenSettingsPlacesMenuBelowBothToolbars() {
        val gap = 8 + 52
        val pos = BelowCluster(true, gap, shadowRoom).calculatePosition(anchor, window, LayoutDirection.Ltr, popup)
        val menuTop = pos.y + shadowRoom
        assertTrue(menuTop > anchor.bottom + 52)
        assertEquals(anchor.right, pos.x + popup.width - shadowRoom)
    }

    @Test fun normalMenuKeepsItsExistingAnchorSpacing() {
        val pos = BelowCluster(true, 8, shadowRoom).calculatePosition(anchor, window, LayoutDirection.Ltr, popup)
        assertEquals(anchor.bottom + 8, pos.y + shadowRoom)
    }
}
