package io.github.parthkinkar.openink

import io.github.parthkinkar.openink.canvas.HardwareEraserFeedback
import org.junit.Assert.assertEquals
import org.junit.Test

class HardwareEraserFeedbackTest {
    private val changes = mutableListOf<Boolean>()
    private val feedback = HardwareEraserFeedback(changes::add)

    @Test fun hoverButtonPressAndReleaseOnlyNotifyTransitions() {
        feedback.hover(false)
        feedback.hover(true)
        feedback.hover(true)
        feedback.hover(false)
        feedback.hover(false)
        assertEquals(listOf(true, false), changes)
    }

    @Test fun hardwareContactDoesNotFlickerOnHoverToTouchTransition() {
        feedback.hover(true)
        feedback.beginContact(true)
        feedback.hover(false)
        assertEquals(listOf(true), changes)
        feedback.clear()
        assertEquals(listOf(true, false), changes)
    }

    @Test fun hardwareTipWorksEvenWithoutHoverEvents() {
        feedback.beginContact(true)
        feedback.clear()
        assertEquals(listOf(true, false), changes)
    }

    @Test fun normalContactAndLostFocusCannotLeaveTemporaryEraserActive() {
        feedback.hover(true)
        feedback.beginContact(false)
        feedback.hover(true)
        feedback.clear()
        feedback.clear()
        assertEquals(listOf(true, false, true, false), changes)
    }
}
