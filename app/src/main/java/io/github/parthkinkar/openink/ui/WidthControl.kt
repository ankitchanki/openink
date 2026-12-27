package io.github.parthkinkar.openink.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import io.github.parthkinkar.openink.canvas.WidthKind
import io.github.parthkinkar.openink.canvas.WidthPresets
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The three width circles of a tool. Tapping one picks it; tapping the picked one again opens a
 * slider with − / + that changes that circle's number.
 */
@Composable
internal fun WidthDots(kind: WidthKind, presets: WidthPresets, vertical: Boolean, onChange: (WidthPresets) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    val gapPx = with(LocalDensity.current) { (-4).dp.roundToPx() }
    presets.values.forEachIndexed { i, width ->
        val selected = i == presets.shown
        Box {
            WidthDot(
                kind, width, selected, vertical,
                onClick = { if (selected) editing = true else onChange(presets.pick(i)) },
                onScrub = { newWidth ->
                    editing = false
                    // An intentional hold-and-slide edits and selects that particular circle.
                    // The other two saved presets are not changed.
                    onChange(presets.pick(i).withCurrent(newWidth))
                },
            )
            if (selected && editing) {
                Popup(
                    popupPositionProvider = remember(vertical, gapPx) { BesideBar(vertical, gapPx) },
                    onDismissRequest = { editing = false },
                    properties = PopupProperties(focusable = true),
                ) {
                    WidthSlider(kind, width, vertical) { onChange(presets.withCurrent(it)) }
                }
            }
        }
    }
}

/** A circle whose size follows its width (9 dp = the tool's middle preset). */
@Composable
private fun WidthDot(
    kind: WidthKind, width: Float, selected: Boolean, vertical: Boolean,
    onClick: () -> Unit, onScrub: (Float) -> Unit,
) {
    val c = Oi.colors
    var proposed by remember { mutableStateOf<Float?>(null) }
    var scrubStart by remember { mutableStateOf(width) }
    fun valueFrom(start: Float, offset: Int) = SecondaryScrub.width(start, offset, kind.min, kind.max, kind.step)
    fun adjust(offset: Int): Boolean {
        val next = valueFrom(width, offset)
        return if (!SecondaryScrub.widthChanged(width, next)) false else { onScrub(next); true }
    }
    val shown = proposed ?: width
    val active = selected || proposed != null
    val dotTarget = (9f * (shown / kind.defaults[1]).pow(0.8f)).coerceIn(3f, 20f).dp
    val dot by animateDpAsState(dotTarget, tween(100), label = "width scrub")
    Box(
        Modifier
            .hoverName("Width ${formatWidth(width)} pt · hold and swipe up/down or left/right")
            .size(32.dp)
            .clip(CircleShape)
            .then(if (active) Modifier.background(c.primarySoft).border(1.dp, c.primary, CircleShape) else Modifier)
            .secondaryScrubGesture(
                label = "Width ${formatWidth(width)} pt" + if (selected) ", selected. Hold and swipe up/down or left/right to adjust" else ". Hold and swipe up/down or left/right to adjust",
                tapLabel = if (selected) "Open width slider" else "Select width",
                stepDistance = 8.dp,
                twoAxis = true,
                onTap = onClick,
                onBegin = { scrubStart = width; proposed = width },
                onSteps = { offset -> proposed = valueFrom(scrubStart, offset) },
                onFinish = { released ->
                    val value = proposed
                    proposed = null
                    if (value != null && SecondaryScrub.commit(released, SecondaryScrub.widthChanged(scrubStart, value))) onScrub(value)
                },
                actions = listOf(
                    CustomAccessibilityAction("Thinner") { adjust(-1) },
                    CustomAccessibilityAction("Thicker") { adjust(1) },
                ),
            )
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(dot).background(if (active) c.onPrimarySoft else c.textMuted, CircleShape))
    }
    proposed?.let { WidthScrubPreview(kind, it, vertical) }
}

/** Keep the exact numeric and stroke preview transient until the original pointer lifts. */
@Composable
private fun WidthScrubPreview(kind: WidthKind, actual: Float, vertical: Boolean) {
    val c = Oi.colors
    SecondaryScrubPreview(vertical) {
        Text("${formatWidth(actual)} pt", style = OiType.LabelStrong, color = c.text)
        val thickness by animateDpAsState(
            (9f * (actual / kind.defaults[1]).pow(0.8f)).coerceIn(2f, 24f).dp,
            tween(100), label = "live nib thickness",
        )
        Box(Modifier.size(width = 190.dp, height = 30.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(width = 150.dp, height = thickness).background(c.text, CircleShape))
        }
        Text("← / ↓ Thinner · lift to apply · Thicker ↑ / →", style = OiType.Meta, color = c.textMuted)
    }
}

/** Numeric width pills and presets support the same hold-to-scrub gesture as the three dots. */
@Composable
internal fun ScrubbableWidthValue(
    kind: WidthKind,
    width: Float,
    modifier: Modifier,
    style: TextStyle,
    color: Color,
    vertical: Boolean = false,
    onTap: () -> Unit = {},
    tapLabel: String = "Width value",
    onWidth: (Float) -> Unit,
) {
    var proposed by remember { mutableStateOf<Float?>(null) }
    var scrubStart by remember { mutableStateOf(width) }
    fun valueFrom(start: Float, offset: Int) =
        SecondaryScrub.width(start, offset, kind.min, kind.max, kind.step)
    fun adjust(offset: Int): Boolean {
        val next = valueFrom(width, offset)
        if (!SecondaryScrub.widthChanged(width, next)) return false
        onWidth(next)
        return true
    }
    Box(
        modifier.hoverName("Width ${formatWidth(width)} pt · hold and swipe")
            .secondaryScrubGesture(
                label = "Width ${formatWidth(width)} pt. Hold and swipe up/down or left/right to adjust",
                tapLabel = tapLabel,
                stepDistance = 8.dp,
                onTap = onTap,
                onBegin = { scrubStart = width; proposed = width },
                onSteps = { proposed = valueFrom(scrubStart, it) },
                onFinish = { released ->
                    val value = proposed
                    proposed = null
                    if (value != null && SecondaryScrub.commit(released, SecondaryScrub.widthChanged(scrubStart, value))) onWidth(value)
                },
                twoAxis = true,
                actions = listOf(
                    CustomAccessibilityAction("Thinner") { adjust(-1) },
                    CustomAccessibilityAction("Thicker") { adjust(1) },
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text("${formatWidth(proposed ?: width)} pt", style = style, color = color)
        proposed?.let { WidthScrubPreview(kind, it, vertical) }
    }
}

/** The bar that opens from the picked width circle: − slider + and the number. */
@Composable
private fun WidthSlider(kind: WidthKind, width: Float, vertical: Boolean, onWidth: (Float) -> Unit) {
    val c = Oi.colors
    val range = kind.max - kind.min
    // The slider is quadratic: fine widths, where small differences matter, get most of its length.
    val position = sqrt(((width - kind.min) / range).coerceIn(0f, 1f))
    fun snap(v: Float) = ((v / kind.step).roundToInt() * kind.step).coerceIn(kind.min, kind.max)
    // − and + go to the next step above or below, also from a value between steps (1.35 → 1.3 / 1.4).
    fun down() = ((ceil(width / kind.step - 0.01f) - 1) * kind.step).coerceIn(kind.min, kind.max)
    fun up() = ((floor(width / kind.step + 0.01f) + 1) * kind.step).coerceIn(kind.min, kind.max)

    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.padding(16.dp).height(44.dp)
            .shadow(10.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape).background(c.card).border(1.dp, c.outline, shape)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SmallRoundButton(Sym.Remove, "Thinner", width > kind.min, size = 32.dp) { onWidth(down()) }
        OiSlider(position, { onWidth(snap(kind.min + range * it * it)) }, Modifier.width(170.dp))
        SmallRoundButton(Sym.Add, "Thicker", width < kind.max, size = 32.dp) { onWidth(up()) }
        ScrubbableWidthValue(
            kind, width,
            Modifier.height(32.dp).clip(RoundedCornerShape(16.dp)).background(c.field).padding(horizontal = 12.dp),
            style = CardLabelStyle.copy(fontSize = 12.5.sp), color = c.text, vertical = vertical, onWidth = onWidth,
        )
    }
}

/** "1.35", "2.4", "11": up to two decimals, without trailing zeros. */
private fun formatWidth(width: Float) = String.format(Locale.US, "%.2f", width).trimEnd('0').trimEnd('.')

/** Next to the tool-settings bar, on whichever side of it has room (it can sit on any screen edge). */
internal class BesideBar(private val vertical: Boolean, private val gap: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val maxX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
        val maxY = (windowSize.height - popupContentSize.height).coerceAtLeast(0)
        return if (vertical) {
            val x = if (anchorBounds.center.x < windowSize.width / 2) anchorBounds.right + gap else anchorBounds.left - gap - popupContentSize.width
            IntOffset(x.coerceIn(0, maxX), (anchorBounds.center.y - popupContentSize.height / 2).coerceIn(0, maxY))
        } else {
            val y = if (anchorBounds.center.y < windowSize.height / 2) anchorBounds.bottom + gap else anchorBounds.top - gap - popupContentSize.height
            IntOffset((anchorBounds.center.x - popupContentSize.width / 2).coerceIn(0, maxX), y.coerceIn(0, maxY))
        }
    }
}
