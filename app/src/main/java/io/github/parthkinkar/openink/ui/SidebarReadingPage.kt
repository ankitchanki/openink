package io.github.parthkinkar.openink.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import io.github.parthkinkar.openink.canvas.PagedCanvasView
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce

/**
 * Follow the reading position once a pan/pinch settles. The live canvas keeps updating
 * immediately, but the sidebar should not scroll its lazy list and queue new page previews
 * each time a zoom gesture briefly crosses a page boundary.
 */
@OptIn(FlowPreview::class)
@Composable
internal fun rememberSettledSidebarPage(canvas: PagedCanvasView, revision: () -> Pair<Int, Int>): String? {
    val currentRevision by rememberUpdatedState(revision)
    fun readingPage() = canvas.pageIdAt(canvas.readingPlace().first)
    var pageId by remember(canvas) { mutableStateOf(readingPage()) }
    LaunchedEffect(canvas) {
        snapshotFlow { currentRevision() }
            .debounce(120L)
            .collect { pageId = readingPage() }
    }
    return pageId
}
