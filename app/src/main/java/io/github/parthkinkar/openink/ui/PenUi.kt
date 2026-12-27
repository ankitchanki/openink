package io.github.parthkinkar.openink.ui

import android.graphics.Matrix
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.ink.brush.Brush
import androidx.ink.brush.InputToolType
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import io.github.parthkinkar.openink.canvas.Brushes
import io.github.parthkinkar.openink.canvas.FavouritePen
import io.github.parthkinkar.openink.canvas.InkOrder
import io.github.parthkinkar.openink.canvas.LaserLayer
import io.github.parthkinkar.openink.canvas.LaserMode
import io.github.parthkinkar.openink.canvas.LaserSettings
import io.github.parthkinkar.openink.canvas.LineStyle
import io.github.parthkinkar.openink.canvas.NibAngle
import io.github.parthkinkar.openink.canvas.PenPressure
import io.github.parthkinkar.openink.canvas.PenTestPad
import io.github.parthkinkar.openink.canvas.PenType
import io.github.parthkinkar.openink.canvas.StraightLines
import io.github.parthkinkar.openink.canvas.Tool
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.delay

/*
 * The pen tool's pens: their icons, samples drawn with the real ink, the picker in the pen's bar
 * and the user's favourite pens (saved with colour and width).
 */

/** A pen's icon, like [PenIcon] but with the tip of its kind, filled with the ink colour. */
@Composable
internal fun PenTypeIcon(type: PenType, outline: Color, ink: Color, size: Dp = 23.dp) {
    if (type == PenType.BALLPOINT) { PenIcon(outline, ink, size = size); return }
    Canvas(Modifier.size(size)) {
        val k = this.size.minDimension / 24f
        drawContext.transform.scale(k, k, Offset.Zero)
        rotate(-45f, pivot = Offset(12f, 12f)) {
            val line = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val tip = Path().apply {
                when (type) {
                    // A pointed nib with shoulders.
                    PenType.FOUNTAIN -> { moveTo(1.8f, 12f); cubicTo(4.5f, 11.2f, 6f, 9.6f, 9f, 9f); lineTo(9f, 15f); cubicTo(6f, 14.4f, 4.5f, 12.8f, 1.8f, 12f) }
                    // A flat edge, wider than the pen.
                    PenType.CALLIGRAPHY -> { moveTo(2.8f, 8f); lineTo(9f, 10f); lineTo(9f, 14f); lineTo(2.8f, 16f) }
                    // Bristles that bulge and end in a point.
                    else -> { moveTo(1.5f, 13f); cubicTo(3f, 9.5f, 5.5f, 8f, 9f, 9.6f); lineTo(9f, 14.4f); cubicTo(6f, 16f, 4f, 14.6f, 1.5f, 13f) }
                }
                close()
            }
            drawPath(tip, ink)
            drawPath(tip, outline, style = line)
            if (type == PenType.FOUNTAIN) drawLine(outline, Offset(3.5f, 12f), Offset(6.4f, 12f), strokeWidth = 1.1f, cap = StrokeCap.Round)
            drawRoundRect(outline, Offset(9f, 9.8f), Size(12f, 4.4f), CornerRadius(1.6f), style = line)
            drawLine(outline, Offset(12.5f, 9.8f), Offset(12.5f, 14.2f), strokeWidth = 1.5f)
        }
    }
}

private val sampleRenderer by lazy { Brushes.createOffscreenRenderer() }

/** Written loops ([loops] > 0) or one swinging line, in a box of [w] × [h] points, as a pen would send them. */
private fun sampleStroke(pen: FavouritePen, colorArgb: Int, w: Float, h: Float, loops: Int): Stroke? = runCatching {
    val n = if (loops > 0) 40 * loops + 40 else 48
    val batch = MutableStrokeInputBatch()
    val turns = 2 * PI.toFloat() * (loops + 0.5f)
    for (i in 0..n) {
        val t = i / n.toFloat()
        val x: Float
        val y: Float
        val down: Float // 1 where the pen moves down the page: people press harder there
        if (loops > 0) {
            val a = t * turns
            x = w * 0.12f + w * 0.76f * t - h * 0.2f * sin(a)
            y = h / 2 - h * 0.34f * cos(a + PI.toFloat())
            down = -sin(a)
        } else {
            val a = t * 2 * PI.toFloat()
            x = w * 0.08f + w * 0.84f * t
            y = h / 2 - h * 0.26f * sin(a)
            down = -cos(a)
        }
        val lift = min(1f, min(t, 1 - t) * 14f)
        val p = (0.34f + 0.36f * max(0f, down)) * (0.35f + 0.65f * lift)
        batch.add(StrokeInput.create(x = x, y = y, elapsedTimeMillis = i * 12L, toolType = InputToolType.STYLUS, pressure = p))
    }
    Stroke(Brushes.create(Tool.PEN, colorArgb, pen.width, pen.spec), batch)
}.getOrNull()

/** A sample of [pen] drawn with its real ink, filling the space; wide pens are shown smaller to fit. */
@Composable
internal fun InkSample(pen: FavouritePen, color: Color, modifier: Modifier, loops: Int = 0, dpPerPoint: Float = 2.6f, maxInk: Dp = 22.dp) {
    val cache = remember { arrayOfNulls<Any>(2) }
    Canvas(modifier) {
        val scale = min(dpPerPoint.dp.toPx(), maxInk.toPx() / pen.width)
        val key = listOf(pen, color, loops, scale, size)
        if (cache[0] != key) {
            cache[0] = key
            cache[1] = sampleStroke(pen, color.toArgb(), size.width / scale, size.height / scale, loops)
        }
        val stroke = cache[1] as? Stroke ?: return@Canvas
        drawIntoCanvas { c ->
            val native = c.nativeCanvas
            val save = native.save()
            native.scale(scale, scale)
            sampleRenderer.draw(native, stroke, Matrix().apply { setScale(scale, scale) })
            native.restoreToCount(save)
        }
    }
}

/** "Fountain, 1.6 pt" */
private fun FavouritePen.name() = "${type.label}, ${formatPt(width)} pt"

/** The pen in use: its icon and name; tap for all pens and the favourites. */
@Composable
internal fun PenPill(state: ToolbarState, vertical: Boolean) = with(state) {
    var menu by remember { mutableStateOf(false) }
    var scrub by remember { mutableStateOf<PenType?>(null) }
    var scrubStart by remember { mutableStateOf(penType) }
    val c = Oi.colors
    val inUse = penInUse
    fun stepPen(offset: Int): PenType =
        PenType.entries[SecondaryScrub.index(penType.ordinal, offset, PenType.entries.size)]
    Box {
        // Keep the original chip width during a hold (the preview is a floating layer), so
        // the centered secondary toolbar does not jump between differently sized pen names.
        Row(
            Modifier.hoverName("Pen: ${penType.label} · hold and slide").height(32.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (scrub != null) c.primarySoft else c.field)
                .secondaryScrubGesture(
                    label = "Pen: ${penType.label}. Hold and slide to choose",
                    tapLabel = "Open pen menu", stepDistance = 28.dp,
                    onTap = { menu = true },
                    onBegin = { scrubStart = penType; scrub = penType },
                    onSteps = { offset ->
                        scrub = PenType.entries[SecondaryScrub.index(scrubStart.ordinal, offset, PenType.entries.size)]
                    },
                    onFinish = { released ->
                        val choice = scrub
                        scrub = null
                        if (choice != null && SecondaryScrub.commit(released, choice != scrubStart)) onPenType(choice)
                    },
                    actions = listOf(
                        CustomAccessibilityAction("Previous pen") {
                            val next = stepPen(-1)
                            if (next == penType) false else { onPenType(next); true }
                        },
                        CustomAccessibilityAction("Next pen") {
                            val next = stepPen(1)
                            if (next == penType) false else { onPenType(next); true }
                        },
                    ),
                )
                .padding(start = if (vertical) 7.dp else 10.dp, end = if (vertical) 7.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val tint = if (scrub != null) c.onPrimarySoft else c.text
            PenTypeIcon(penType, tint, color.inkAt(night), size = 19.dp)
            if (!vertical) {
                Text(penType.label, style = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 12.5.sp), color = tint)
                SymIcon(Sym.ExpandMore, size = 16.dp, tint = c.textMuted)
            }
        }
        scrub?.let { proposed ->
            SecondaryScrubPreview(vertical) {
                // Fixed feedback dimensions, with the chosen pen and its live ink sample fading
                // smoothly between steps. None of the document settings change until lift.
                Crossfade(proposed, animationSpec = tween(120), label = "pen scrub") { type ->
                    val ink = penColor(type).inkAt(night).visibleOn(c.card, c.textMuted)
                    val pen = FavouritePen(type, 0, widths.getValue(type.kind).current, nibAngle = nibAngle)
                    Row(
                        Modifier.size(width = 230.dp, height = 48.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PenTypeIcon(type, c.text, ink, size = 25.dp)
                        Column(Modifier.weight(1f)) {
                            Text(type.label, style = OiType.LabelStrong, color = c.text)
                            Text("${type.ordinal + 1} / ${PenType.entries.size}", style = OiType.Meta, color = c.textMuted)
                        }
                        InkSample(pen, ink, Modifier.size(width = 72.dp, height = 32.dp), maxInk = 10.dp)
                    }
                }
                Text("← Slide to choose · lift to apply →", style = OiType.Meta, color = c.textMuted)
            }
        }
        OiMenu(expanded = menu, onDismiss = { menu = false }, width = 316.dp) {
            PenType.entries.forEach { type ->
                val on = type == penType
                val fg = if (on) c.onPrimarySoft else c.text
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (on) c.primarySoft else Color.Transparent)
                        .clickable { onPenType(type); menu = false }
                        .semantics { selected = on }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PenTypeIcon(type, fg, penColor(type).inkAt(night))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(type.label, style = OiType.Label.copy(fontSize = 14.5.sp), color = fg)
                        Text(type.hint, style = OiType.Meta.copy(fontSize = 11.5.sp, lineHeight = 14.sp), color = if (on) c.onPrimarySoft else c.textMuted)
                    }
                    Spacer(Modifier.width(8.dp))
                    InkSample(FavouritePen(type, 0, type.kind.defaults[1], nibAngle = nibAngle), fg, Modifier.size(56.dp, 30.dp), maxInk = 9.dp)
                }
            }
            Box(Modifier.padding(vertical = 6.dp)) { CardDivider() }
            OiMenuLabel("Favourites")
            favouritePens.forEach { pen ->
                val on = pen == inUse
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (on) c.primarySoft else Color.Transparent)
                        .clickable { onFavouritePen(pen); menu = false }
                        .padding(start = 12.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FavouriteSample(pen, state, if (on) c.primarySoft else c.card, Modifier.size(44.dp, 26.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(pen.name(), style = OiType.Label.copy(fontSize = 14.sp), color = if (on) c.onPrimarySoft else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    OiIconButton(Sym.Close, "Remove ${pen.name()} from favourites", { onFavouritePens(favouritePens - pen) }, size = 34.dp, iconSize = 17.dp)
                }
            }
            when {
                inUse in favouritePens -> OiMenuItem("This pen is a favourite", Sym.Star, onClick = {}, enabled = false)
                favouritePens.size >= FavouritePen.MAX -> OiMenuItem("Remove one to save another", Sym.Star, onClick = {}, enabled = false)
                else -> OiMenuItem("Save this pen", Sym.Add, description = "Its colour and width too", onClick = { onFavouritePens(FavouritePen.add(favouritePens, inUse)) })
            }
        }
    }
}

@Composable
private fun FavouriteSample(pen: FavouritePen, state: ToolbarState, background: Color, modifier: Modifier) {
    val ink = state.favouriteColor(pen).inkAt(state.night).visibleOn(background, Oi.colors.textMuted)
    InkSample(pen, ink, modifier, dpPerPoint = 2.2f, maxInk = 5.5.dp)
}

/** The saved pens in the pen's bar, one tap each. */
@Composable
internal fun FavouritePens(state: ToolbarState) = with(state) {
    val c = Oi.colors
    val inUse = penInUse
    favouritePens.forEach { pen ->
        val on = pen == inUse
        Box(
            Modifier.hoverName(pen.name()).size(32.dp).clip(CircleShape).background(if (on) c.primarySoft else c.field)
                .then(if (on) Modifier.border(1.dp, c.primary, CircleShape) else Modifier)
                .clickable { onFavouritePen(pen) }
                .semantics { contentDescription = "Favourite: ${pen.name()}"; selected = on },
            contentAlignment = Alignment.Center,
        ) { FavouriteSample(pen, state, if (on) c.primarySoft else c.field, Modifier.size(24.dp, 20.dp)) }
    }
}

/** Calligraphy card: how the flat nib is held. The preview above turns with it. */
@Composable
internal fun NibAngleBlock(angle: Int, onAngle: (Int) -> Unit) {
    LabelValueRow("Nib angle", "$angle°")
    val steps = NibAngle.MAX / NibAngle.STEP
    fun set(step: Int) = onAngle(step.coerceIn(0, steps) * NibAngle.STEP)
    val at = angle / NibAngle.STEP
    StepSlider(
        angle / NibAngle.MAX.toFloat(), { set(Math.round(it * steps)) }, { set(at - 1) }, { set(at + 1) },
        minusEnabled = at > 0, plusEnabled = at < steps, steps = steps - 1, minusLabel = "Flatter", plusLabel = "Steeper",
    )
    CardHint("Lines along the nib are thin, lines across it thick. Right-handed writers often use about 45°, left-handed ones about 135°.")
}

/** Every pen's card: how much its width follows the pressure. [type] so each pen's slider starts from its own level. */
@Composable
internal fun PressureBlock(type: PenType, level: Int, onLevel: (Int) -> Unit) {
    // Its own value while sliding, so the thumb follows the finger.
    var at by remember(type, level) { mutableStateOf(level) }
    fun set(v: Int) { val new = v.coerceIn(0, PenPressure.MAX); if (new != at) { at = new; onLevel(new) } }
    LabelValueRow("Pressure", if (at == 0) "Off" else "$at")
    StepSlider(
        at / PenPressure.MAX.toFloat(), { set(Math.round(it * PenPressure.MAX)) }, { set(at - 1) }, { set(at + 1) },
        minusEnabled = at > 0, plusEnabled = at < PenPressure.MAX, steps = PenPressure.MAX - 1,
        minusLabel = "Less pressure effect", plusLabel = "More pressure effect",
    )
    CardHint(if (type == PenType.CALLIGRAPHY) "How much pressing harder thickens the line. A real flat nib hardly reacts." else "How much pressing harder thickens the line.")
}

/** The paper of the sheets for trying a tool, light or [dark] like the page, with its faint text colour. */
private fun sheetPaper(dark: Boolean) = if (dark) Color(0xFF16171B) else Color.White
private fun sheetFaint(dark: Boolean) = if (dark) Color(0xFF9A9CA6) else Color(0xFF6B6E78)

/** The frame of a sheet for trying a tool, pinned to the top of the tool's settings card. */
@Composable
private fun TestSheet(dark: Boolean, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(Modifier.fillMaxWidth().height(168.dp).clip(shape).background(sheetPaper(dark)).border(1.dp, Oi.colors.outline, shape).then(modifier), content = content)
}

@Composable
private fun BoxScope.SheetHint(text: String, dark: Boolean) =
    Text(text, style = OiType.Meta, color = sheetFaint(dark), modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp))

/** A [TestSheet] to write on with [brush]; [under] and [over] are drawn below and above the ink and know if it's still blank. */
@Composable
private fun InkTestSheet(
    brush: Brush, dark: Boolean, dpPerPoint: Float, fingersDraw: Boolean, hold: Boolean,
    smoothing: Int = 0, scribble: Boolean = false, straight: Boolean = false,
    under: @Composable BoxScope.(blank: Boolean) -> Unit, over: @Composable BoxScope.(blank: Boolean) -> Unit = {},
) {
    var blank by remember { mutableStateOf(true) }
    var pad by remember { mutableStateOf<PenTestPad?>(null) }
    val density = LocalDensity.current.density
    TestSheet(dark) {
        under(blank)
        AndroidView(
            factory = { context -> PenTestPad(context, brush).also { it.onBlank = { b -> blank = b }; pad = it } },
            update = {
                it.brush = brush
                it.dark = dark
                it.scale = dpPerPoint * density
                it.fingersDraw = fingersDraw
                it.smoothing = smoothing
                it.holdToStraighten = hold
                it.scribbleToErase = scribble
                it.alwaysStraight = straight
            },
            modifier = Modifier.matchParentSize().semantics { contentDescription = "Test sheet" },
        )
        over(blank)
        if (!blank) {
            Text(
                "Clear", style = OiType.Label.copy(fontSize = 13.sp), color = sheetFaint(dark),
                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(CircleShape).background(sheetPaper(dark).copy(alpha = 0.85f))
                    .clickable { pad?.clear() }.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

/**
 * A blank sheet on the pen's card to try the pen on, with the settings as they are now and at the
 * page's zoom. Until something is written it shows a sample. Nothing on it is saved.
 */
@Composable
internal fun PenTestSheet(
    pen: FavouritePen, ink: Color, dark: Boolean, pixelsPerPoint: Float, fingersDraw: Boolean,
    smoothing: Int, hold: Boolean, scribble: Boolean,
) {
    // Zoomed far out or in, the sheet would only show hairlines or one letter.
    val dpPerPoint = (pixelsPerPoint / LocalDensity.current.density).coerceIn(1.2f, 5f)
    val brush = remember(pen, ink) { Brushes.create(Tool.PEN, ink.toArgb(), pen.width, pen.spec) }
    InkTestSheet(brush, dark, dpPerPoint, fingersDraw, hold, smoothing, scribble, under = { blank ->
        if (blank) {
            InkSample(pen, ink.copy(alpha = 0.35f), Modifier.fillMaxWidth().height(112.dp).align(Alignment.TopCenter), loops = 4, dpPerPoint = dpPerPoint)
            SheetHint("Write here to try your pen", dark)
        }
    })
}

/** The highlighter's sheet: printed words to highlight, at the page's zoom; the first ones are, until the user does it. */
@Composable
internal fun HighlighterTestSheet(ink: Color, width: Float, dark: Boolean, pixelsPerPoint: Float, fingersDraw: Boolean, straight: Boolean, hold: Boolean) {
    val density = LocalDensity.current
    // So that both lines of 12-point print fit the sheet.
    val dpPerPoint = (pixelsPerPoint / density.density).coerceIn(1.2f, 2.3f)
    val brush = remember(ink, width) { Brushes.create(Tool.HIGHLIGHTER, ink.toArgb(), width) }
    val lineHeight = 22.dp * dpPerPoint
    val left = 18.dp
    val top = 12.dp
    var wordsEnd by remember { mutableStateOf(0f) }
    var wordsMiddle by remember { mutableStateOf(0f) }
    InkTestSheet(brush, dark, dpPerPoint, fingersDraw, hold && !straight, straight = straight, under = { blank ->
        if (blank) Canvas(Modifier.matchParentSize()) {
            val k = dpPerPoint * density.density
            val y = (top.toPx() + wordsMiddle) / k
            val stroke = StraightLines.stroke(brush, left.toPx() / k, y, (left.toPx() + wordsEnd) / k, y, 0f, InputToolType.MOUSE) ?: return@Canvas
            drawIntoCanvas { c ->
                val native = c.nativeCanvas
                InkOrder.highlights(native, dark) {
                    native.scale(k, k)
                    sampleRenderer.draw(native, stroke, Matrix().apply { setScale(k, k) })
                }
            }
        }
    }, over = { blank ->
        // Print lies above the highlighter, as on the page.
        Text(
            "Key theorem & proof\nand a worked example",
            style = with(density) { TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = (12.dp * dpPerPoint).toSp(), lineHeight = lineHeight.toSp()) },
            color = if (dark) Color(0xFFE6E7EB) else Color(0xFF1B1C20), maxLines = 2, softWrap = false,
            onTextLayout = {
                wordsEnd = it.getHorizontalPosition(KEY_WORDS, true)
                wordsMiddle = it.getLineBaseline(0) - 0.33f * (12.dp * dpPerPoint).value * density.density
            },
            modifier = Modifier.padding(start = left, top = top),
        )
        if (blank) SheetHint("Highlight here to try it", dark)
    })
}

/** Length of "Key theorem". */
private const val KEY_WORDS = 11

/**
 * The laser pointer's sheet: the page's own laser under the pen. While it isn't used, [LaserDemo]
 * shows the settings at work. A laser's size doesn't depend on the zoom.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class) // the pen's positions between two frames
@Composable
internal fun LaserTestSheet(laser: LaserSettings, dark: Boolean, fingersDraw: Boolean) {
    var used by remember { mutableStateOf(0) }
    var pointing by remember { mutableStateOf(false) }
    var demo by remember { mutableStateOf(true) }
    val layer = remember { mutableStateOf<LaserLayer?>(null) }
    LaunchedEffect(used, pointing, laser) {
        if (pointing || demo) return@LaunchedEffect
        // Its last marks fade first.
        delay(1200L + if (laser.mode == LaserMode.DELAY) (laser.fadeDelaySeconds * 1000).toLong() else 0L)
        demo = true
    }
    fun use() { used++; demo = false }
    val fingers by rememberUpdatedState(fingersDraw)
    TestSheet(dark, Modifier.semantics { contentDescription = "Test sheet" }.pointerInput(Unit) {
        awaitPointerEventScope {
            var active: PointerId? = null
            while (true) {
                val event = awaitPointerEvent()
                val view = layer.value ?: continue
                val change = event.changes.firstOrNull { it.id == active } ?: event.changes.first()
                val (x, y) = change.position
                when {
                    active != null && change.id != active -> {}
                    active == null && change.changedToDown() -> if (change.type != PointerType.Touch || fingers) {
                        active = change.id
                        pointing = true
                        use()
                        view.down(x, y, change.uptimeMillis)
                    }
                    active != null -> {
                        change.historical.forEach { view.move(it.position.x, it.position.y, it.uptimeMillis) }
                        view.move(x, y, change.uptimeMillis)
                        if (!change.pressed) { view.up(change.uptimeMillis); active = null; pointing = false; used++ }
                    }
                    event.type == PointerEventType.Exit -> { view.hoverEnd(); pointing = false; used++ }
                    !change.pressed && change.type != PointerType.Touch && (event.type == PointerEventType.Enter || event.type == PointerEventType.Move) -> {
                        pointing = true
                        if (demo) use()
                        view.hover(x, y)
                    }
                }
            }
        }
    }) {
        LaserDemo(laser, demo, if (dark) Color(0xFF2D2F37) else Color(0xFFDCDFE7), Modifier.matchParentSize())
        AndroidView(factory = { LaserLayer(it, Matrix()).also { v -> layer.value = v } }, update = { it.settings = laser }, modifier = Modifier.matchParentSize())
        if (demo) SheetHint("Point here to try it", dark)
    }
}
