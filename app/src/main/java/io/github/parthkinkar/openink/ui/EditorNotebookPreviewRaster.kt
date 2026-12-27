package io.github.parthkinkar.openink.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.ink.strokes.Stroke
import io.github.parthkinkar.openink.OpeninkApp
import io.github.parthkinkar.openink.canvas.AssetCache
import io.github.parthkinkar.openink.canvas.Brushes
import io.github.parthkinkar.openink.canvas.PagePainter
import io.github.parthkinkar.openink.canvas.PdfPageSource
import io.github.parthkinkar.openink.model.Element
import io.github.parthkinkar.openink.model.NotebookKind
import io.github.parthkinkar.openink.model.NotebookMeta
import io.github.parthkinkar.openink.model.Page
import io.github.parthkinkar.openink.storage.DiskDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.io.File

internal data class EditorNotebookRaster(val image: ImageBitmap, val detail: String)

/**
 * Large previews must represent actual page content before hiding the current editor.
 * Try the real top page at a bounded resolution, then a valid cached cover, then at most two
 * more top pages and the last saved page. Keep only one page's saved ink in memory at a time.
 */
internal suspend fun renderEditorNotebookPreview(app: OpeninkApp, notebook: NotebookMeta): EditorNotebookRaster? {
    val store = app.notebookStore
    val cover = store.thumbnailFile(notebook.id)
    suspend fun cached() = previewAttempt {
        withContext(notebookPreviewThread) {
            decodePreviewCover(cover)?.let { bitmap ->
                EditorNotebookRaster(bitmap.asImageBitmap(),
                    if (notebook.kind == NotebookKind.CANVAS) "Canvas overview" else "Saved cover preview")
            }
        }
    }
    if (notebook.kind == NotebookKind.CANVAS) return cached()
    val plan = previewAttempt {
        withContext(DiskDispatcher) {
            val pages = store.readInfo(notebook.id).pages
            val recentPage = app.viewStates.get(notebook.id)?.regionKey
            val indices = editorPreviewPageIndices(pages.map { it.id }, recentPage)
            indices.map { index -> (index + 1) to pages[index] }
        }
    }.orEmpty()

    for ((index, candidate) in plan.withIndex()) {
        val (number, page) = candidate
        val result = previewAttempt {
            renderPreviewOffDisk<EditorNotebookRaster>(DiskDispatcher, notebookPreviewThread) {
                val assets = store.assetsDir(notebook.id)
                val strokes = store.readStrokes(notebook.id, page.id)
                val elements = store.readPageElements(notebook.id, page.id)
                val render = {
                    renderVerifiedPage(page, strokes, elements, assets)?.let { (bitmap, withInk) ->
                        EditorNotebookRaster(bitmap.asImageBitmap(),
                            if (withInk) "Page $number" else "PDF page $number · background only")
                    }
                }
                render
            }
        }
        if (result != null) return result
        // A valid saved cover can still show the actual top page if its fresh raster failed.
        if (index == 0) cached()?.let { return it }
    }
    return if (plan.isEmpty()) cached() else null
}

/** Do not swallow a cancelled hover: another row may now own the preview. */
private suspend fun <T> previewAttempt(action: suspend () -> T?): T? = try {
    action()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) { null }

/** Try at the large size first, then the already established smaller library raster bounds. */
private fun renderVerifiedPage(
    page: Page, strokes: List<Stroke>, elements: List<Element>, assets: File,
): Pair<Bitmap, Boolean>? {
    val widths = listOf(
        editorHoverPreviewWidth(page.style.width, page.style.height),
        hoverPreviewWidth(page.style.width, page.style.height),
    ).filter { it > 0 }.distinct()
    for (width in widths) {
        val image = try {
            renderVerifiedPageAtWidth(page, strokes, elements, assets, width)
        } catch (_: Exception) { null }
        if (image != null) return image
    }
    return null
}

/**
 * PagePainter's ordinary thumbnail path returns paper alone when the PDF source fails.
 * Here pre-render the document from the notebook's own assets and require it to succeed,
 * passing the same raster through PdfMemo so the compositor does not render the PDF twice.
 * If annotation compositing itself fails, use the actual PDF page on its paper instead.
 */
private fun renderVerifiedPageAtWidth(
    page: Page, strokes: List<Stroke>, elements: List<Element>, assets: File, width: Int,
): Pair<Bitmap, Boolean>? {
    val style = page.style
    val scale = width / style.width
    val background = page.pdf
    val memo = PagePainter.PdfMemo()
    val pdf = if (background == null) null else {
        memo.get(background, scale) {
            PdfPageSource(assets).use { it.render(background, scale, maxPixels = 3_200_000) }
        } ?: return null
    }
    try {
        val painted = try {
            PagePainter.renderThumbnail(style, strokes, elements, AssetCache(assets).blocking,
                Brushes.createOffscreenRenderer(), width, background?.let { assets to it }, memo)
        } catch (_: Exception) { null }
        painted?.let {
            if (hasPreviewContent(it)) return it to true
            it.recycle()
        }
        // In particular, don't mistake a paper-only bitmap for a successfully rendered PDF.
        if (pdf != null) {
            val height = (style.height * scale).toInt().coerceAtLeast(1)
            val actual = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            Canvas(actual).apply {
                drawColor(style.paperArgb)
                drawBitmap(pdf, null, RectF(0f, 0f, width.toFloat(), height.toFloat()),
                    Paint(Paint.FILTER_BITMAP_FLAG))
            }
            if (hasPreviewContent(actual)) return actual to false
            actual.recycle()
        }
        return null
    } finally {
        pdf?.recycle()
    }
}

/** Cached thumbnails are only a fallback if a fresh drawable page could not be produced. */
private fun decodePreviewCover(file: File): Bitmap? {
    if (!file.isFile) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 2000) sample *= 2
    val image = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }) ?: return null
    if (hasPreviewContent(image)) return image
    image.recycle()
    return null
}

/** Check all rows, so a single mark at an edge is not missed by a coarse sampling grid. */
private fun hasPreviewContent(image: Bitmap): Boolean {
    if (image.width < 1 || image.height < 1) return false
    val first = image.getPixel(0, 0)
    val row = IntArray(image.width)
    for (y in 0 until image.height) {
        image.getPixels(row, 0, image.width, 0, y, image.width, 1)
        if (row.any { hoverPixelsDiffer(it, first) }) return true
    }
    return false
}
