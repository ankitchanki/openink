package io.github.parthkinkar.openink.canvas

/** Input decision for a pen-down in the empty area around a paged notebook. */
internal object GutterScroll {
    private const val EDGE_DP = 4f

    /** Keep the edge tolerance fixed in screen dp as the document zoom changes. */
    fun tolerance(density: Float, scale: Float): Float = EDGE_DP * density / scale

    /** The actual paper (including its blank margins) and a small buffer are for writing. */
    fun nearPage(
        x: Float, y: Float, left: Float, top: Float, width: Float, height: Float, tolerance: Float,
    ): Boolean = x >= left - tolerance && x <= left + width + tolerance &&
        y >= top - tolerance && y <= top + height + tolerance

    /** Keep existing finger panning; permit deliberate pull-to-add only on plain notebook gutters. */
    fun allowsPagePull(gutter: Boolean, plainNotebook: Boolean): Boolean = !gutter || plainNotebook

    /** Pen, highlighter and sticky-note placement can become gutter drags. Hardware erasers take priority. */
    fun shouldPan(tool: Tool, stylus: Boolean, erasing: Boolean, outsidePaper: () -> Boolean): Boolean =
        stylus && !erasing && (tool == Tool.PEN || tool == Tool.HIGHLIGHTER || tool == Tool.STICKY) && outsidePaper()
}
