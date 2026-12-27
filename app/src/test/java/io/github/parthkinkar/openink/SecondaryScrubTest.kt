package io.github.parthkinkar.openink

import io.github.parthkinkar.openink.ui.SecondaryScrub
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecondaryScrubTest {
    @Test fun deadZoneStepAndReversalAreSymmetric() {
        assertEquals(0, SecondaryScrub.steps(27.9f, 28f))
        assertEquals(0, SecondaryScrub.steps(-27.9f, 28f))
        assertEquals(1, SecondaryScrub.steps(28f, 28f))
        assertEquals(-1, SecondaryScrub.steps(-28f, 28f))
        assertEquals(2, SecondaryScrub.steps(65f, 28f))
        assertEquals(-2, SecondaryScrub.steps(-65f, 28f))
        assertEquals(0, SecondaryScrub.steps(0f, 28f))
        assertEquals(0, SecondaryScrub.steps(Float.NaN, 28f))
        assertEquals(0, SecondaryScrub.steps(28f, 0f))
    }

    @Test fun dominantWidthTravelSupportsAllFourDirections() {
        assertEquals(20f, SecondaryScrub.widthDelta(20f, 3f), 0f)
        assertEquals(20f, SecondaryScrub.widthDelta(3f, -20f), 0f)
        assertEquals(-20f, SecondaryScrub.widthDelta(-20f, 3f), 0f)
        assertEquals(-20f, SecondaryScrub.widthDelta(-3f, 20f), 0f)
        assertEquals(0f, SecondaryScrub.widthDelta(Float.NaN, 2f), 0f)
    }

    @Test fun widthTravelReversalAndClampingMatchNumericStep() {
        fun value(dx: Float, dy: Float) = SecondaryScrub.width(
            1.1f, SecondaryScrub.steps(SecondaryScrub.widthDelta(dx, dy), 8f), .1f, 20f, .1f,
        )
        assertEquals(1.3f, value(1f, -16f), .0001f)
        assertEquals(.9f, value(-16f, 2f), .0001f)
        assertEquals(1.1f, value(0f, 0f), .0001f)
        assertEquals(20f, value(1f, -2000f), .0001f)
        assertEquals(.1f, value(0f, 2000f), .0001f)
    }

    @Test fun penIndexClampsAtEndsRatherThanWrapping() {
        assertEquals(0, SecondaryScrub.index(1, -100, 4))
        assertEquals(3, SecondaryScrub.index(1, 100, 4))
        assertEquals(2, SecondaryScrub.index(1, 1, 4))
        assertEquals(1, SecondaryScrub.index(1, 0, 4))
        assertEquals(3, SecondaryScrub.index(3, Int.MAX_VALUE, 4))
    }

    @Test fun offGridWidthKeepsExactValueAtRestAndSnapsByMovementDirection() {
        assertEquals(1.35f, SecondaryScrub.width(1.35f, 0, 0.1f, 20f, 0.1f), 0.0001f)
        assertEquals(1.4f, SecondaryScrub.width(1.35f, 1, 0.1f, 20f, 0.1f), 0.0001f)
        assertEquals(1.3f, SecondaryScrub.width(1.35f, -1, 0.1f, 20f, 0.1f), 0.0001f)
        assertEquals(1.5f, SecondaryScrub.width(1.4f, 1, 0.1f, 20f, 0.1f), 0.0001f)
        assertEquals(0.1f, SecondaryScrub.width(1.35f, -1000, 0.1f, 20f, 0.1f), 0.0001f)
        assertEquals(20f, SecondaryScrub.width(1.35f, 1000, 0.1f, 20f, 0.1f), 0.0001f)
        assertEquals(12f, SecondaryScrub.width(11f, 1, 2f, 60f, 1f), 0.0001f)
    }

    @Test fun onlyReleasedChangedGestureCommits() {
        assertFalse(SecondaryScrub.commit(false, true))
        assertFalse(SecondaryScrub.commit(true, false))
        assertTrue(SecondaryScrub.commit(true, true))
        assertFalse(SecondaryScrub.widthChanged(1.35f, 1.35f))
        assertTrue(SecondaryScrub.widthChanged(1.35f, 1.4f))
    }
}
