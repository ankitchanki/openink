package io.github.parthkinkar.openink.canvas

import org.junit.Assert.*
import org.junit.Test

class WritingFocusTapTest {
    @Test fun quickStationaryTapAllowsDigitizerJitter() {
        val tap = WritingFocusTap(100f, 100f, 0L, density = 2f)
        tap.moved(101f, 99f)
        assertTrue(tap.endsAsTap(100.5f, 100.5f, 140L))
    }

    @Test fun strokeReturningToItsStartCannotOpenPalette() {
        val tap = WritingFocusTap(100f, 100f, 0L, density = 2f)
        tap.moved(105f, 100f)
        assertFalse(tap.endsAsTap(100f, 100f, 120L))
    }

    @Test fun heldDotOrMovingPenUpIsInkNotPaletteTap() {
        assertFalse(WritingFocusTap(0f, 0f, 0L, 1f).endsAsTap(0f, 0f, 181L))
        assertFalse(WritingFocusTap(0f, 0f, 0L, 1f).endsAsTap(3f, 0f, 90L))
    }

    @Test fun toleranceIsInScreenDpNotDocumentZoom() {
        assertFalse(WritingFocusTap(0f, 0f, 0L, 1f).endsAsTap(2f, 0f, 90L))
        assertTrue(WritingFocusTap(0f, 0f, 0L, 2f).endsAsTap(2f, 0f, 90L))
    }
}
