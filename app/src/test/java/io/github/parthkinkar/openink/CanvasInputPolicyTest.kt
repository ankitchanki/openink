package io.github.parthkinkar.openink

import io.github.parthkinkar.openink.canvas.CanvasInputPolicy
import io.github.parthkinkar.openink.canvas.RejectedContacts
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CanvasInputPolicyTest {
    @Test fun newAndLegacySettingsDefaultToStylusOnly() {
        assertTrue(CanvasInputPolicy.DEFAULT_STYLUS_ONLY)
        assertTrue(CanvasInputPolicy.stylusOnly(null))
        assertTrue(CanvasInputPolicy.stylusOnly(false))
        assertFalse(CanvasInputPolicy.stylusOnly(true))
    }

    @Test fun fingersNavigateWhilePenWritesByDefault() {
        assertTrue(CanvasInputPolicy.pansInsteadOfInking(true, stylus = false, viewOnly = false))
        assertFalse(CanvasInputPolicy.pansInsteadOfInking(true, stylus = true, viewOnly = false))
    }

    @Test fun fingerDrawingRequiresOptInAndViewOnlyAlwaysNavigates() {
        assertFalse(CanvasInputPolicy.pansInsteadOfInking(false, stylus = false, viewOnly = false))
        assertTrue(CanvasInputPolicy.pansInsteadOfInking(false, stylus = false, viewOnly = true))
        assertTrue(CanvasInputPolicy.pansInsteadOfInking(true, stylus = true, viewOnly = true))
    }

    private fun rejected(
        stylusOnly: Boolean = true, stylus: Boolean = false, mouse: Boolean = false,
        penDown: Boolean = false, millisSincePen: Long = 1_000L, major: Float = 12f,
    ) = CanvasInputPolicy.rejectTouch(stylusOnly, stylus, mouse, penDown, millisSincePen, major)

    @Test fun normalFingerScrollAndPinchContactsAreAccepted() {
        assertFalse(rejected())
        assertFalse(rejected(millisSincePen = 200L))
        assertFalse(rejected(major = 70f))
        assertFalse(rejected(millisSincePen = 0L, major = 20f))
    }

    @Test fun palmsAreRejectedBeforeOrDuringPenInput() {
        assertTrue(rejected(major = 80f))
        assertTrue(rejected(penDown = true))
        assertTrue(rejected(millisSincePen = 199L, major = 50f))
        assertTrue(rejected(stylusOnly = false, penDown = true))
    }

    @Test fun stylusEraserAndMouseRemainUsable() {
        assertFalse(rejected(stylus = true, penDown = true, major = 70f))
        assertFalse(rejected(mouse = true, millisSincePen = 0L, major = 80f))
    }

    @Test fun rejectedPalmStaysIgnoredUntilItsOwnLift() {
        val contacts = RejectedContacts()
        contacts.add(2)
        contacts.add(3)
        assertFalse(contacts.remove(4)) // stylus lifted first
        assertTrue(2 in contacts)
        assertTrue(3 in contacts)
        assertTrue(contacts.remove(2))
        assertFalse(2 in contacts)
        assertTrue(3 in contacts)
        contacts.clear() // CANCEL or next ACTION_DOWN
        assertTrue(contacts.isEmpty())
    }

    @Test fun explicitFingerDrawingOptInAllowsTouchWithoutPen() {
        assertFalse(rejected(stylusOnly = false, major = 60f))
        assertFalse(rejected(stylusOnly = false, millisSincePen = 0L))
    }
}
