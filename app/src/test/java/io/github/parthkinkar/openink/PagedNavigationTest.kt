package io.github.parthkinkar.openink

import io.github.parthkinkar.openink.canvas.FastScrollMetrics
import io.github.parthkinkar.openink.canvas.inPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PagedNavigationTest {
    @Test fun exactPageHitNeverTreatsSideGuttersAsInkSurface() {
        assertTrue(inPage(100f, 250f, 100f, 200f, 300f, 400f))
        assertTrue(inPage(400f, 600f, 100f, 200f, 300f, 400f))
        assertFalse(inPage(99f, 250f, 100f, 200f, 300f, 400f))
        assertFalse(inPage(401f, 250f, 100f, 200f, 300f, 400f))
        assertFalse(inPage(200f, 199f, 100f, 200f, 300f, 400f))
        assertFalse(inPage(200f, 601f, 100f, 200f, 300f, 400f))
    }

    @Test fun differentPageWidthsUseTheirOwnBounds() {
        assertTrue(inPage(80f, 100f, 0f, 0f, 500f, 500f))
        assertFalse(inPage(80f, 550f, 100f, 520f, 300f, 500f))
        assertTrue(inPage(250f, 550f, 100f, 520f, 300f, 500f))
    }

    private fun metrics(fraction: Float = 0f, contentHeight: Float = 6000f) =
        FastScrollMetrics.create(100f, 700f, 600f, contentHeight, fraction, 48f)!!

    @Test fun thumbReflectsScrollProportionAndKeepsClearOfChrome() {
        val top = metrics()
        val bottom = metrics(1f)
        assertEquals(60f, top.thumbHeight, 0.001f)
        assertEquals(100f, top.thumbTop, 0.001f)
        assertEquals(700f, bottom.thumbBottom, 0.001f)
        assertEquals(370f, metrics(0.5f).thumbTop, 0.001f)
    }

    @Test fun minimumThumbRemainsUsableForVeryLongPdf() {
        val m = metrics(contentHeight = 600_000f)
        assertEquals(48f, m.thumbHeight, 0.001f)
        assertEquals(0f, m.fractionForDrag(120f, 20f), 0.001f)
        assertEquals(1f, m.fractionForDrag(700f, 20f), 0.001f)
    }

    @Test fun exactGrabPointPreventsJumpAndSupportsFullRange() {
        val m = metrics(0.75f)
        val grab = 10f
        assertEquals(0.75f, m.fractionForDrag(m.thumbTop + grab, grab), 0.001f)
        assertEquals(0f, m.fractionForDrag(-100f, grab), 0.001f)
        assertEquals(1f, m.fractionForDrag(900f, grab), 0.001f)
    }

    @Test fun noThumbWhenThereIsNoVerticalScrollOrUsableTrack() {
        assertNull(FastScrollMetrics.create(0f, 600f, 600f, 600f, 0f, 48f))
        assertNull(FastScrollMetrics.create(100f, 148.5f, 48.5f, 100f, 0f, 48f))
        assertNotNull(FastScrollMetrics.create(0f, 600f, 600f, 601f, 0f, 48f))
    }
}
