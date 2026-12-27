package io.github.parthkinkar.openink.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.parthkinkar.openink.canvas.PagedCanvasView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext

/** Non-modal page navigator. Full Page Organizer remains the place for bulk edits and reordering. */
@Composable
internal fun PagesSidebar(
    canvas: PagedCanvasView,
    tick: Int,
    currentPageId: String?,
    onRight: Boolean,
    onMoveSide: () -> Unit,
    onClose: () -> Unit,
    onOpenPage: (Int) -> Unit,
    onOrganizer: (outline: Boolean) -> Unit,
    showOutlineShortcut: Boolean,
    modifier: Modifier = Modifier,
) {
    val c = Oi.colors
    var filter by remember(canvas) { mutableStateOf(PagesSidebarFilter.ALL) }
    val pages = remember(canvas, tick) { canvas.pageList() }
    val highlighted = remember(canvas, tick) { canvas.highlightedPageIds() }
    val shown = remember(pages, highlighted, filter) { sidebarPages(pages, highlighted, filter) }
    val current = remember(shown, currentPageId) { shown.indexOfFirst { it.page.id == currentPageId } }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = current.coerceAtLeast(0))
    // On filtering, land at the current page when it passes the filter, otherwise start at the top.
    LaunchedEffect(filter) {
        if (shown.isNotEmpty()) list.scrollToItem(current.coerceAtLeast(0))
    }
    // Follow document navigation without constantly snapping while somebody browses the sidebar.
    LaunchedEffect(currentPageId) {
        if (current >= 0 && !list.isScrollInProgress && list.layoutInfo.visibleItemsInfo.none { it.key == currentPageId }) {
            list.scrollToItem(current)
        }
    }

    Surface(
        modifier = modifier.fillMaxHeight(),
        shape = RoundedCornerShape(18.dp),
        color = c.card,
        contentColor = c.text,
        shadowElevation = 10.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, c.outline),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Pages", style = OiType.LabelStrong.copy(fontSize = 12.sp),
                    color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 3.dp),
                )
                OiIconButton(
                    if (onRight) Sym.ArrowBack else Sym.ArrowForward,
                    if (onRight) "Move Pages sidebar to left" else "Move Pages sidebar to right",
                    onMoveSide, size = 30.dp, iconSize = 17.dp, background = Color.Transparent,
                )
                OiIconButton(Sym.Close, "Close Pages sidebar", onClose, size = 30.dp, iconSize = 17.dp, background = Color.Transparent)
            }
            // Keep navigation actions in one row. Fit all five on the standard-width sidebar;
            // on a particularly narrow split pane, scroll the row instead of shrinking the icons.
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 5.dp)) {
                val count = if (showOutlineShortcut) 5 else 4
                val buttonWidth = ((maxWidth.value - 2f * (count - 1)) / count).toInt().coerceIn(31, 42).dp
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
                ) {
                    SidebarAction(Sym.GridView, "All pages", filter == PagesSidebarFilter.ALL, buttonWidth) { filter = PagesSidebarFilter.ALL }
                    SidebarAction(Sym.Bookmark, "Bookmarked pages", filter == PagesSidebarFilter.BOOKMARKED, buttonWidth) { filter = PagesSidebarFilter.BOOKMARKED }
                    SidebarAction(Sym.InkHighlighter, "Highlighted pages", filter == PagesSidebarFilter.HIGHLIGHTED, buttonWidth) { filter = PagesSidebarFilter.HIGHLIGHTED }
                    SidebarAction(Sym.GridOn, "Full Page Organizer", false, buttonWidth) { onOrganizer(false) }
                    if (showOutlineShortcut) SidebarAction(Sym.MenuBook, "PDF Outline (search chapters)", false, buttonWidth) { onOrganizer(true) }
                }
            }
            Text(
                "${shown.size}/${pages.size}",
                color = c.textMuted, style = OiType.Meta.copy(fontSize = 10.sp),
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 4.dp),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.outline))
            if (shown.isEmpty()) {
                Text(
                    if (filter == PagesSidebarFilter.BOOKMARKED) "No bookmarks" else if (filter == PagesSidebarFilter.HIGHLIGHTED) "No highlights" else "No pages",
                    style = OiType.Meta, color = c.textMuted, modifier = Modifier.padding(10.dp),
                )
            } else {
                LazyColumn(
                    state = list,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(7.dp),
                ) {
                    items(shown, key = { it.page.id }) { entry ->
                        SidebarThumbnail(
                            canvas, entry, tick, entry.page.id == currentPageId,
                            onOpen = {
                                // Resolve the live position by ID: deleting/reordering a page never
                                // lets a filtered index send the reader to another page.
                                val index = canvas.pageList().indexOfFirst { it.id == entry.page.id }
                                if (index >= 0) onOpenPage(index)
                            },
                            onBookmark = {
                                val index = canvas.pageList().indexOfFirst { it.id == entry.page.id }
                                if (index >= 0) canvas.setBookmarked(index, !entry.page.bookmarked)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SidebarAction(sym: String, label: String, selected: Boolean, width: Dp, onClick: () -> Unit) {
    val c = Oi.colors
    Box(
        Modifier.width(width).height(36.dp).clip(RoundedCornerShape(9.dp))
            .background(if (selected) c.primarySoft else c.field)
            .hoverName(label).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        SymIcon(sym, size = 19.dp, tint = if (selected) c.onPrimarySoft else c.textMuted, filled = selected, contentDescription = label)
    }
}

@Composable
private fun SidebarThumbnail(
    canvas: PagedCanvasView,
    entry: SidebarPage,
    tick: Int,
    current: Boolean,
    onOpen: () -> Unit,
    onBookmark: () -> Unit,
) {
    val c = Oi.colors
    val page = entry.page
    val number = entry.index + 1
    val bitmap by produceState<ImageBitmap?>(null, canvas, page.id, tick) {
        val job = canvas.pageThumbnailJob(page.id) ?: return@produceState
        val width = hoverPreviewWidth(page.style.width, page.style.height).coerceAtMost(220)
        if (width == 0) return@produceState
        value = try {
            withContext(thumbnailThread) { job(thumbnailRenderer, width).asImageBitmap() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val shape = RoundedCornerShape(8.dp)
        // Real page shape is preserved inside a bounded cover, even for extremely tall/wide custom pages.
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.78f).clip(shape).background(c.desk)
                .border(if (current) 2.dp else 1.dp, if (current) c.primary else c.outline, shape)
                .stylusPreview("Page $number") {
                    val job = canvas.pageThumbnailJob(page.id) ?: return@stylusPreview null
                    val w = hoverPreviewWidth(page.style.width, page.style.height)
                    if (w == 0) null else withContext(thumbnailThread) { job(thumbnailRenderer, w).asImageBitmap() }
                }
                .clickable(onClick = onOpen),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.fillMaxSize().padding(5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.aspectRatio(page.style.width / page.style.height)
                        .clip(RoundedCornerShape(3.dp)).background(Color(page.style.paperArgb)),
                ) {
                    bitmap?.let {
                        Image(it, contentDescription = "Page $number", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                    }
                }
            }
            OiIconButton(
                Sym.Bookmark, if (page.bookmarked) "Remove bookmark from page $number" else "Bookmark page $number",
                onBookmark, modifier = Modifier.align(Alignment.TopEnd).padding(3.dp), size = 33.dp, iconSize = 18.dp,
                background = if (page.bookmarked) Color.White.copy(alpha = 0.92f) else Color(0x8014151A),
                tint = if (page.bookmarked) BookmarkRed else Color.White, filled = page.bookmarked,
            )
            if (entry.highlighted) {
                Box(
                    Modifier.align(Alignment.BottomStart).padding(4.dp).size(24.dp)
                        .clip(RoundedCornerShape(6.dp)).background(Color(0xFFFFE26A)),
                    contentAlignment = Alignment.Center,
                ) {
                    SymIcon(Sym.InkHighlighter, size = 16.dp, tint = Color(0xFF493600), contentDescription = "Highlighted page")
                }
            }
        }
        Text(
            if (page.bookmarkName.isBlank()) "$number" else "$number · ${page.bookmarkName}",
            color = if (current) c.primary else c.textMuted,
            style = OiType.Meta.copy(fontSize = 12.sp),
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}
