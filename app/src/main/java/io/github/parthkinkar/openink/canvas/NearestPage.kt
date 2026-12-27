package io.github.parthkinkar.openink.canvas

/**
 * Find the nearest page in the ordered, non-overlapping paged layout without walking
 * an entire imported PDF on each viewport frame. Equal distances choose the preceding
 * page, just like the former linear minByOrNull implementation.
 */
internal fun nearestPageIndex(tops: FloatArray, docY: Float, heightAt: (Int) -> Float): Int {
    if (tops.isEmpty() || !docY.isFinite()) return 0

    // First page whose top is at or below the query (lower bound).
    var lo = 0
    var hi = tops.size
    while (lo < hi) {
        val mid = lo + (hi - lo) / 2
        if (tops[mid] < docY) lo = mid + 1 else hi = mid
    }
    val next = lo
    if (next == 0) return 0
    val previous = next - 1
    if (next == tops.size) return previous

    // Only the page immediately above and immediately below can be nearest.
    val above = (docY - (tops[previous] + heightAt(previous))).coerceAtLeast(0f)
    val below = tops[next] - docY
    return if (above <= below) previous else next
}
