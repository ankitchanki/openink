package io.github.parthkinkar.openink.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.parthkinkar.openink.OpeninkApp
import io.github.parthkinkar.openink.canvas.AssetCache
import io.github.parthkinkar.openink.canvas.Brushes
import io.github.parthkinkar.openink.canvas.PagePainter
import io.github.parthkinkar.openink.model.NotebookKind
import io.github.parthkinkar.openink.model.NotebookMeta
import io.github.parthkinkar.openink.storage.DiskDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi

/** How long the pen rests over a card before its preview shows; the same as for button names. */
internal const val PREVIEW_DELAY_MS = 500L

private class PreviewRequest(
    val owner: Any,
    val title: String,
    val point: Offset,
    val load: suspend () -> ImageBitmap?,
)

private class PreviewState {
    var current by mutableStateOf<PreviewRequest?>(null)
        private set

    fun enter(request: PreviewRequest) {
        if (current?.owner !== request.owner) current = request
    }

    fun leave(owner: Any) {
        if (current?.owner === owner) current = null
    }
}

private val LocalPreview = staticCompositionLocalOf<PreviewState?> { null }

/**
 * Non-interactive overlay in the existing Compose tree (not a focusable Popup).
 * Its contents have no pointer handlers, so clicks, drags and hover hit-testing
 * continue to reach the original controls beneath it.
 * With the switch in Settings off, the cards don't listen to the pen at all.
 */
@Composable
internal fun StylusPreviewHost(
    modifier: Modifier = Modifier,
    content: @Composable BoxWithConstraintsScope.() -> Unit,
) {
    val app = LocalContext.current.applicationContext as OpeninkApp
    val settings by app.settings.state.collectAsState()
    val state = remember { PreviewState() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        CompositionLocalProvider(LocalPreview provides state.takeIf { settings.hoverPreviews }) { content(this@BoxWithConstraints) }
        val request = state.current
        if (request != null) key(request) {
            val bitmap by produceState<ImageBitmap?>(null, request) {
                delay(PREVIEW_DELAY_MS)
                value = try {
                    request.load()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null // Unreadable or deleted notebook: no misleading/stale preview.
                }
            }
            bitmap?.let { image ->
                val localPoint = request.point - origin
                val density = LocalDensity.current.density
                val p = previewPlacement(maxWidth.value, maxHeight.value, localPoint.x / density, localPoint.y / density)
                val c = Oi.colors
                val shape = RoundedCornerShape(14.dp)
                Column(
                    Modifier.absoluteOffset(p.x.dp, p.y.dp).size(p.width.dp, p.height.dp)
                        .shadow(12.dp, shape).clip(shape).background(c.card)
                        .border(1.dp, c.outline, shape).padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(request.title, color = c.text, style = OiType.LabelStrong,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
                    Box(Modifier.weight(1f).fillMaxWidth().background(c.desk), contentAlignment = Alignment.Center) {
                        Image(image, contentDescription = null, contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(3.dp))
                    }
                }
            }
        }
    }
}

/**
 * Listen to non-contact stylus hover only, without consuming any pointer changes.
 * Press, exit, disposal, or disabling the target clear the preview; ordinary taps
 * and drag-to-reorder continue to use the existing handlers.
 */
@Composable
internal fun Modifier.stylusPreview(
    title: String,
    enabled: Boolean = true,
    load: suspend () -> ImageBitmap?,
): Modifier {
    val host = LocalPreview.current ?: return this
    val owner = remember { Any() }
    val currentTitle by rememberUpdatedState(title)
    val currentLoad by rememberUpdatedState(load)
    var anchor by remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(host, owner, enabled) {
        onDispose { host.leave(owner) }
    }
    if (!enabled) return this
    return this.onGloballyPositioned { anchor = it.positionInRoot() }
        .pointerInput(host, owner) {
            try {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val stylus = event.changes.firstOrNull { it.type == PointerType.Stylus && !it.pressed }
                        when {
                            event.type == PointerEventType.Exit || event.changes.any { it.pressed } ->
                                host.leave(owner)
                            stylus != null && host.current?.owner !== owner &&
                                (event.type == PointerEventType.Enter || event.type == PointerEventType.Move) ->
                                host.enter(PreviewRequest(owner, currentTitle, anchor + stylus.position, currentLoad))
                        }
                    }
                }
            } finally {
                host.leave(owner)
            }
        }
}

// One bounded rendering queue for notebook hover previews. Never hold the shared disk
// dispatcher while opening a PDF page, decoding a bitmap, or rendering annotations.
@OptIn(ExperimentalCoroutinesApi::class)
private val notebookPreviewThread = Dispatchers.Default.limitedParallelism(1)

/** Render the notebook's actual first page, including PDF and saved annotations, off the main thread. */
@Composable
internal fun Modifier.notebookStylusPreview(notebook: NotebookMeta, enabled: Boolean = true): Modifier {
    val app = LocalContext.current.applicationContext as OpeninkApp
    return stylusPreview(notebook.title, enabled) { renderNotebookHoverPreview(app, notebook) }
}

/** Shared, bounded raster path for the small library hover and large read-only editor preview. */
internal suspend fun renderNotebookHoverPreview(
    app: OpeninkApp,
    notebook: NotebookMeta,
    large: Boolean = false,
): ImageBitmap? {
    val store = app.notebookStore
    return renderPreviewOffDisk<ImageBitmap>(DiskDispatcher, notebookPreviewThread) read@{
        if (notebook.kind == NotebookKind.CANVAS) {
            // Infinite canvases already have a bounded overview, not a fixed first page.
            val thumbnail = store.thumbnailFile(notebook.id)
            val render = { BitmapFactory.decodeFile(thumbnail.path)?.asImageBitmap() }
            render
        } else {
            val pages = store.readInfo(notebook.id).pages
            // A recent notebook's large view should show where it was last left on this tablet.
            // The ordinary library hover retains its existing first-page behavior.
            val recentPage = if (large) app.viewStates.get(notebook.id)?.regionKey else null
            val page = pages.firstOrNull { it.id == recentPage } ?: pages.firstOrNull() ?: return@read null
            val assets = store.assetsDir(notebook.id)
            val width = if (large) editorHoverPreviewWidth(page.style.width, page.style.height)
                else hoverPreviewWidth(page.style.width, page.style.height)
            if (width == 0) return@read null
            val strokes = store.readStrokes(notebook.id, page.id)
            val elements = store.readPageElements(notebook.id, page.id)
            val render = {
                PagePainter.renderThumbnail(
                    page.style,
                    strokes,
                    elements,
                    AssetCache(assets).blocking,
                    Brushes.createOffscreenRenderer(),
                    width,
                    page.pdf?.let { assets to it },
                ).asImageBitmap()
            }
            render
        }
    }
}
