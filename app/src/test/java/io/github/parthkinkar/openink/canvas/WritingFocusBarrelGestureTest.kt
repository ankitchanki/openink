package io.github.parthkinkar.openink.canvas

import org.junit.Assert.*
import org.junit.Test

class WritingFocusBarrelGestureTest {
    @Test fun shortHoverClickOpensOnlyOnReleaseAndIgnoresDuplicateEvents() {
        val g = WritingFocusBarrelGesture()
        assertEquals(BarrelHoverAction.CAPTURE, g.observe(true, true, 100L))
        assertEquals(BarrelHoverAction.CAPTURE, g.observe(true, true, 115L))
        assertEquals(BarrelHoverAction.OPEN, g.observe(true, false, 160L))
        assertEquals(BarrelHoverAction.PASS, g.observe(true, false, 170L))
    }

    @Test fun heldBarrelUsedForContactErasingNeverOpensMenu() {
        val g = WritingFocusBarrelGesture()
        g.observe(true, true, 100L)
        g.cancel(primaryPressed = true) // contact
        assertEquals(BarrelHoverAction.PASS, g.observe(false, true, 170L))
        assertEquals(BarrelHoverAction.PASS, g.observe(true, true, 210L))
        assertEquals(BarrelHoverAction.PASS, g.observe(true, false, 230L))
        assertEquals(BarrelHoverAction.CAPTURE, g.observe(true, true, 500L))
        assertEquals(BarrelHoverAction.OPEN, g.observe(true, false, 550L))
    }

    @Test fun disabledModeAndLongHoverHoldDoNotOpen() {
        val g = WritingFocusBarrelGesture()
        assertEquals(BarrelHoverAction.PASS, g.observe(false, true, 100L))
        assertEquals(BarrelHoverAction.PASS, g.observe(false, false, 150L))
        g.observe(true, true, 400L)
        assertEquals(BarrelHoverAction.CAPTURE, g.observe(true, false, 900L))
    }

    @Test fun aBarrelAlreadyHeldWhenEnteringHoverCannotOpen() {
        val g = WritingFocusBarrelGesture()
        g.cancel(primaryPressed = true)
        assertEquals(BarrelHoverAction.PASS, g.observe(true, true, 100L))
        assertEquals(BarrelHoverAction.PASS, g.observe(true, false, 120L))
    }

    @Test fun rapidDuplicatePressReleasePairWithinDebounceDoesNotOpenTwice() {
        val g = WritingFocusBarrelGesture()
        g.observe(true, true, 100L)
        assertEquals(BarrelHoverAction.OPEN, g.observe(true, false, 120L))
        g.observe(true, true, 125L)
        assertEquals(BarrelHoverAction.CAPTURE, g.observe(true, false, 140L))
    }
}
