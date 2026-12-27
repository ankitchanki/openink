package io.github.parthkinkar.openink

import io.github.parthkinkar.openink.model.Page
import io.github.parthkinkar.openink.model.PageStyle
import io.github.parthkinkar.openink.ui.MinPagesSidebarWidth
import io.github.parthkinkar.openink.ui.PagesSidebarFilter
import io.github.parthkinkar.openink.ui.compactPagesWidth
import io.github.parthkinkar.openink.ui.sidebarPages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PagesSidebarTest {
    private val pages = listOf(
        Page("p1", PageStyle()),
        Page("p2", PageStyle(), bookmarked = true),
        Page("p3", PageStyle()),
        Page("p4", PageStyle(), bookmarked = true),
    )
    private val highlights = setOf("p1", "p4")

    @Test fun bookmarkFilterRetainsRealNotebookIndices() {
        val list = sidebarPages(pages, highlights, PagesSidebarFilter.BOOKMARKED)
        assertEquals(listOf(1, 3), list.map { it.index })
        assertEquals(listOf("p2", "p4"), list.map { it.page.id })
        assertEquals(listOf(false, true), list.map { it.highlighted })
    }

    @Test fun highlightedFilterIsIndependentOfBookmarks() {
        val list = sidebarPages(pages, highlights, PagesSidebarFilter.HIGHLIGHTED)
        assertEquals(listOf(0, 3), list.map { it.index })
        assertEquals(listOf("p1", "p4"), list.map { it.page.id })
    }

    @Test fun reorderedPagesKeepTheirActualPositionsAndMarks() {
        val list = sidebarPages(pages.reversed(), highlights, PagesSidebarFilter.ALL)
        assertEquals(listOf("p4", "p3", "p2", "p1"), list.map { it.page.id })
        assertEquals(listOf(0, 1, 2, 3), list.map { it.index })
        assertEquals(listOf(true, false, false, true), list.map { it.highlighted })
    }

    @Test fun widthStaysCompactInPortraitLandscapeAndSplitPanes() {
        assertEquals(176f, compactPagesWidth(1200f, 0f), 0.01f)
        assertEquals(176f, compactPagesWidth(800f, 104f), 0.01f)
        assertTrue(compactPagesWidth(400f, 0f) <= 400f * 0.34f)
        assertTrue(compactPagesWidth(320f, 104f) < MinPagesSidebarWidth)
        assertEquals(0f, compactPagesWidth(0f, 52f), 0.01f)
    }
}
