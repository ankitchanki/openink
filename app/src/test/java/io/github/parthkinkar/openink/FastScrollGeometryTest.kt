package io.github.parthkinkar.openink

import io.github.parthkinkar.openink.canvas.FastScrollGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FastScrollGeometryTest {
    @Test fun fittingPaperHasNoScrollRange() {
        assertNull(FastScrollGeometry.range(800f, 56f, 44f, 0f, 700f, 1f))
        assertNull(FastScrollGeometry.range(800f, 56f, 44f, 0f, 500f, 1f))
        assertNull(FastScrollGeometry.range(100f, 70f, 40f, 0f, 800f, 1f))
    }

    @Test fun exactViewportOffsetsRespectPaddingZoomAndOrigin() {
        val range = FastScrollGeometry.range(800f, 60f, 40f, 10f, 2010f, 2f)!!
        assertEquals(40f, range.offset(0f), 0.01f)
        assertEquals(-3260f, range.offset(1f), 0.01f)
        assertEquals(-1610f, range.offset(0.5f), 0.01f)
        assertEquals(0.175f, range.visibleFraction, 0.0001f)
        assertEquals(0.5f, range.fraction(-1610f), 0.0001f)
        assertEquals(0f, range.fraction(100f), 0.0001f)
        assertEquals(1f, range.fraction(-5000f), 0.0001f)
        assertEquals(40f, range.offset(-1f), 0.01f)
        assertEquals(-3260f, range.offset(2f), 0.01f)
    }

    @Test fun hugeDocumentsRetainGrabAreaAndReachBothEnds() {
        val track = FastScrollGeometry.track(600f, 0.001f, 48f, 16f)!!
        assertEquals(48f, track.thumbLength, 0.01f)
        assertEquals(552f, track.travel, 0.01f)
        assertEquals(0f, track.thumbTop(0f), 0.01f)
        assertEquals(276f, track.thumbTop(0.5f), 0.01f)
        assertEquals(552f, track.thumbTop(1f), 0.01f)
        assertEquals(1f, track.draggedFraction(0.5f, 999f), 0.0001f)
        assertEquals(0.75f, track.draggedFraction(1f, -138f), 0.0001f)
        assertEquals(0f, track.draggedFraction(0.5f, -999f), 0.0001f)
    }

    @Test fun nearlyFittingPaperKeepsSomeThumbTravel() {
        val track = FastScrollGeometry.track(100f, 0.99f, 48f, 16f)!!
        assertEquals(84f, track.thumbLength, 0.01f)
        assertEquals(16f, track.travel, 0.01f)
        assertEquals(0.5f, track.draggedFraction(0f, 8f), 0.0001f)
        assertNull(FastScrollGeometry.track(50f, 0.4f, 48f, 16f))
        assertNotNull(FastScrollGeometry.track(64f, 0.4f, 48f, 16f))
    }
}
