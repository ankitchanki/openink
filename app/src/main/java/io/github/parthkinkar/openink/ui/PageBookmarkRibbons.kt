package io.github.parthkinkar.openink.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.parthkinkar.openink.canvas.PagedCanvasView
import kotlin.math.roundToInt

/**
 * Editor chrome only: each small control is a separate hit target; there is no
 * full-page overlay intercepting ink and no modification of PDF or exported page art.
 */
@Composable
internal fun PageBookmarkRibbons(canvas: PagedCanvasView, viewportTick: Int, marksTick: Int) {
    val target = 40.dp
    val inset = 3.dp
    val density = LocalDensity.current
    val sizePx = with(density) { target.roundToPx().toFloat() }
    val insetPx = with(density) { inset.toPx() }
    val ribbons = remember(canvas, viewportTick, marksTick, sizePx, insetPx) {
        canvas.visibleBookmarkRibbons(sizePx, insetPx)
    }
    for (ribbon in ribbons) key(ribbon.pageId) {
        val label = if (ribbon.bookmarked) "Remove bookmark from page ${ribbon.pageNumber}" else "Bookmark page ${ribbon.pageNumber}"
        Box(
            Modifier.absoluteOffset {
                IntOffset(ribbon.position.x.roundToInt(), ribbon.position.y.roundToInt())
            }
                .size(target)
                .clip(CircleShape)
                .hoverName(label)
                .clickable(role = Role.Button) { canvas.togglePageBookmark(ribbon.pageId) }
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(26.dp).background(
                    if (ribbon.bookmarked) Color.White.copy(alpha = 0.9f) else Color(0x8014151A),
                    CircleShape,
                ),
                contentAlignment = Alignment.Center,
            ) {
                SymIcon(
                    Sym.Bookmark, size = 17.dp,
                    tint = if (ribbon.bookmarked) BookmarkRed else Color.White,
                    filled = ribbon.bookmarked,
                )
            }
        }
    }
}
