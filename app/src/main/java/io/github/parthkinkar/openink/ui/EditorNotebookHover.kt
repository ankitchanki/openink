package io.github.parthkinkar.openink.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.parthkinkar.openink.OpeninkApp
import io.github.parthkinkar.openink.model.NotebookKind
import io.github.parthkinkar.openink.model.NotebookMeta
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal data class EditorNotebookHoverRequest(val owner: Any, val notebook: NotebookMeta)

/** Only the active editor's notebook switcher can request this preview, never the split picker. */
internal class EditorNotebookHoverState {
    var current by mutableStateOf<EditorNotebookHoverRequest?>(null)
        private set

    fun enter(owner: Any, notebook: NotebookMeta) {
        if (current?.owner !== owner) current = EditorNotebookHoverRequest(owner, notebook)
    }

    fun leave(owner: Any) {
        if (current?.owner === owner) current = null
    }

    fun clear() { current = null }
}

internal val LocalEditorNotebookHover = staticCompositionLocalOf<EditorNotebookHoverState?> { null }

/**
 * A non-contact S Pen linger opens the ordinary picker. It does not switch notebooks.
 * A tap is still handled by the original button; exit/touch cancels pending hover.
 */
@Composable
internal fun Modifier.editorNotebookPickerHover(enabled: Boolean, onOpen: () -> Unit): Modifier {
    val host = LocalEditorNotebookHover.current ?: return this
    val open by rememberUpdatedState(onOpen)
    if (!enabled) return this
    return pointerInput(host) {
        coroutineScope {
            var pending: Job? = null
            var hovering = false
            try {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val stylus = event.changes.any { it.type == PointerType.Stylus && !it.pressed }
                        when {
                            event.type == PointerEventType.Exit || event.changes.any { it.pressed } -> {
                                pending?.cancel()
                                pending = null
                                hovering = false
                            }
                            stylus && !hovering &&
                                (event.type == PointerEventType.Enter || event.type == PointerEventType.Move) -> {
                                hovering = true
                                pending = launch {
                                    delay(PREVIEW_DELAY_MS)
                                    open()
                                }
                            }
                        }
                    }
                }
            } finally { pending?.cancel() }
        }
    }
}

/** Row hover just requests a read-only bitmap. The ordinary click action remains unmodified. */
@Composable
internal fun Modifier.editorNotebookHoverPreview(notebook: NotebookMeta, enabled: Boolean = true): Modifier {
    val host = LocalEditorNotebookHover.current ?: return this
    val owner = remember(notebook.id) { Any() }
    val latest by rememberUpdatedState(notebook)
    DisposableEffect(host, owner, enabled) { onDispose { host.leave(owner) } }
    if (!enabled) return this
    return pointerInput(host, owner) {
        try {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    val stylus = event.changes.any { it.type == PointerType.Stylus && !it.pressed }
                    when {
                        event.type == PointerEventType.Exit || event.changes.any { it.pressed } -> host.leave(owner)
                        stylus && (event.type == PointerEventType.Enter || event.type == PointerEventType.Move) ->
                            host.enter(owner, latest)
                    }
                }
            }
        } finally { host.leave(owner) }
    }
}

/**
 * An opaque, non-interactive layer over the entire active editor (including the pen toolbar).
 * Keep the underlying editor composed so its viewport/tool selection and the picker popup survive.
 * The menu remains above this layer to allow the pen to move between choices or tap to open.
 */
@Composable
internal fun EditorNotebookHoverOverlay(state: EditorNotebookHoverState) {
    val request = state.current ?: return
    val app = LocalContext.current.applicationContext as OpeninkApp
    key(request) {
        val result by produceState<EditorNotebookHoverLoad>(EditorNotebookHoverLoad.Waiting, request) {
            delay(PREVIEW_DELAY_MS)
            value = EditorNotebookHoverLoad.Loading
            val raster = renderEditorNotebookPreview(app, request.notebook)
            value = if (raster == null) EditorNotebookHoverLoad.Unavailable else EditorNotebookHoverLoad.Ready(raster)
        }
        val loaded = result
        if (loaded is EditorNotebookHoverLoad.Ready) {
            val raster = loaded.raster
            val bitmap = raster.image
            val c = Oi.colors
            Column(
                Modifier.fillMaxSize().zIndex(10f).background(c.desk).padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    request.notebook.title.ifBlank { "Untitled" },
                    style = OiType.LabelStrong, color = c.text,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                )
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Image(
                        bitmap,
                        contentDescription = if (request.notebook.kind == NotebookKind.CANVAS)
                            "Canvas overview preview" else "Notebook page preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Text(
                    "Hover preview · ${raster.detail} · read only",
                    style = OiType.Meta, color = c.textMuted,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        } else if (loaded != EditorNotebookHoverLoad.Waiting) {
            // Loading or a failed/blank raster must never hide the existing working document.
            val c = Oi.colors
            Box(Modifier.fillMaxSize().zIndex(10f), contentAlignment = Alignment.BottomCenter) {
                Text(
                    if (loaded == EditorNotebookHoverLoad.Loading) "Loading notebook preview…"
                    else "Preview unavailable · tap the notebook to open",
                    color = c.text, style = OiType.Label,
                    modifier = Modifier.padding(12.dp).background(c.card, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}

private sealed interface EditorNotebookHoverLoad {
    data object Waiting : EditorNotebookHoverLoad
    data object Loading : EditorNotebookHoverLoad
    data object Unavailable : EditorNotebookHoverLoad
    data class Ready(val raster: EditorNotebookRaster) : EditorNotebookHoverLoad
}
