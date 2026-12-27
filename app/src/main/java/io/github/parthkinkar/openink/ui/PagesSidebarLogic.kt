package io.github.parthkinkar.openink.ui

import io.github.parthkinkar.openink.model.Page

/** A genuinely compact column; keep most of even a small pane available for reading. */
internal const val MinPagesSidebarWidth = 104f

internal fun compactPagesWidth(paneWidthDp: Float, toolbarWidthDp: Float): Float =
    ((paneWidthDp - toolbarWidthDp).coerceAtLeast(0f) * 0.34f).coerceAtMost(176f)

internal enum class PagesSidebarFilter { ALL, BOOKMARKED, HIGHLIGHTED }

internal data class SidebarPage(val index: Int, val page: Page, val highlighted: Boolean)

internal fun sidebarPages(pages: List<Page>, highlightedIds: Set<String>, filter: PagesSidebarFilter): List<SidebarPage> =
    pages.mapIndexedNotNull { index, page ->
        val highlighted = page.id in highlightedIds
        val visible = when (filter) {
            PagesSidebarFilter.ALL -> true
            PagesSidebarFilter.BOOKMARKED -> page.bookmarked
            PagesSidebarFilter.HIGHLIGHTED -> highlighted
        }
        SidebarPage(index, page, highlighted).takeIf { visible }
    }
