package io.github.parthkinkar.openink.canvas

/**
 * A deliberately stationary, short stylus tap. Track excursion rather than just the final point:
 * a quick loop or a writing stroke that returns to its start can never become a palette tap.
 * The very small screen-space tolerance accommodates digitizer jitter, not a handwriting stroke.
 */
internal class WritingFocusTap(
    val x: Float, val y: Float, private val downMs: Long, density: Float,
) {
    private val distanceSquared = (1.75f * density) * (1.75f * density)
    private var stationary = true

    fun moved(x: Float, y: Float) {
        if (!stationary) return
        val dx = x - this.x
        val dy = y - this.y
        if (dx * dx + dy * dy > distanceSquared) stationary = false
    }

    fun endsAsTap(x: Float, y: Float, upMs: Long): Boolean {
        moved(x, y)
        return stationary && upMs - downMs in 0L..180L
    }
}
