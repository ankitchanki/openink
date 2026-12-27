package io.github.parthkinkar.openink.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AllInclusive
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.parthkinkar.openink.canvas.EraserMode
import io.github.parthkinkar.openink.canvas.EraserSize
import io.github.parthkinkar.openink.canvas.InkSurfaceView
import io.github.parthkinkar.openink.canvas.InfiniteCanvasView
import io.github.parthkinkar.openink.canvas.LaserMode
import io.github.parthkinkar.openink.canvas.LaserSettings
import io.github.parthkinkar.openink.canvas.FavouritePen
import io.github.parthkinkar.openink.canvas.PenType
import io.github.parthkinkar.openink.canvas.LineStyle
import io.github.parthkinkar.openink.canvas.NightMode
import io.github.parthkinkar.openink.canvas.PagedCanvasView
import io.github.parthkinkar.openink.canvas.RulerKind
import io.github.parthkinkar.openink.canvas.RulerState
import io.github.parthkinkar.openink.canvas.SelectMode
import io.github.parthkinkar.openink.canvas.Tool
import io.github.parthkinkar.openink.canvas.WidthKind
import io.github.parthkinkar.openink.canvas.WidthPresets
import io.github.parthkinkar.openink.model.ShapeKind
import io.github.parthkinkar.openink.model.RecallTapeStyle
import io.github.parthkinkar.openink.model.TapeEdge
import io.github.parthkinkar.openink.settings.ToolId
import io.github.parthkinkar.openink.settings.RightToolbarAction as RightAction
import io.github.parthkinkar.openink.settings.RightToolbarPins
import io.github.parthkinkar.openink.storage.ClipEntry

/*
 * The notebook's floating bars in the 2.0 look (design file, page "Editor"): the tool dock, the
 * tool settings bar under it (one per tool, "Toolbox · Secondary Bars"), and the left and right
 * clusters. The ⚙ cards they open are in ToolCards.kt and ToolSettingsCard.kt.
 */

/** The canvas tool a toolbar button selects; null for action buttons (e.g. insert image). */
internal fun ToolId.canvasTool(): Tool? = when (this) {
    ToolId.PEN -> Tool.PEN
    ToolId.TAPE -> Tool.TAPE
    ToolId.HIGHLIGHTER -> Tool.HIGHLIGHTER
    ToolId.ERASER -> Tool.ERASER
    ToolId.LASSO -> Tool.LASSO
    ToolId.SHAPE -> Tool.SHAPE
    ToolId.TEXT -> Tool.TEXT
    ToolId.LASER -> Tool.LASER
    ToolId.STICKY -> Tool.STICKY
    ToolId.TABLE -> Tool.TABLE
    ToolId.SPACE -> Tool.SPACE
    ToolId.IMAGE, ToolId.RULER, ToolId.CLIPBOARD -> null
}

// ---- Bar frame ----------------------------------------------------------------------------------

/**
 * A row (horizontal bar) or column (bar on the left/right edge). [dock] is the tool dock and the
 * clusters (40-dp buttons, 52 dp high); otherwise a 44-dp settings bar. [end] stays in view at the
 * end while the rest scrolls.
 */
@Composable
internal fun BarLine(vertical: Boolean, dock: Boolean = false, end: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    val across = if (dock) 6.dp else 5.dp
    val along = 8.dp
    val gap = Arrangement.spacedBy(if (dock) 2.dp else 4.dp, Alignment.CenterHorizontally)
    val endGap = if (dock) 2.dp else 4.dp
    // Scrolls if there are ever more tools than fit on the screen.
    if (vertical) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                    .padding(start = across, end = across, top = along, bottom = if (end == null) along else endGap),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (dock) 2.dp else 4.dp, Alignment.CenterVertically),
            ) { content() }
            if (end != null) Box(Modifier.padding(bottom = along)) { end() }
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState())
                    .padding(start = along, end = if (end == null) along else endGap, top = across, bottom = across),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = gap,
            ) { content() }
            if (end != null) Box(Modifier.padding(end = along)) { end() }
        }
    }
}

@Composable
internal fun BarDivider(vertical: Boolean, dock: Boolean = false) {
    val long = if (dock) 20.dp else 18.dp
    val c = Oi.colors
    if (vertical) {
        Box(Modifier.padding(vertical = 1.dp).size(width = long, height = 1.dp).background(c.outline))
    } else {
        Box(Modifier.padding(horizontal = 1.dp).size(width = 1.dp, height = long).background(c.outline))
    }
}

/** The floating 2.0 surface: `card`, 1-dp `outline` border, pill corners, soft shadow. */
@Composable
internal fun FloatingBar(dock: Boolean = false, content: @Composable () -> Unit) {
    val c = Oi.colors
    val shape = RoundedCornerShape(if (dock) 26.dp else 22.dp)
    Box(
        Modifier
            .shadow(if (dock) 14.dp else 10.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(c.card)
            .border(1.dp, c.outline, shape),
    ) {
        CompositionLocalProvider(LocalContentColor provides c.text) { content() }
    }
}

// ---- Clusters -----------------------------------------------------------------------------------

/** A cluster button: a Material Symbol; while [on], filled on `primarySoft` with a `primary` ring. */
@Composable
internal fun ClusterButton(sym: String, label: String, on: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val c = Oi.colors
    BarButton(onClick = onClick, enabled = enabled, name = label.substringBefore(": tap"), modifier = if (on) Modifier.background(c.primarySoft, CircleShape).border(1.dp, c.primary, CircleShape) else Modifier) {
        SymIcon(sym, size = 20.dp, tint = when { on -> c.onPrimarySoft; enabled -> c.textMuted; else -> c.textFaint }, filled = on, contentDescription = label)
    }
}

/**
 * Controls apart from the tools, at the top-left corner: back, touch mode, page manager (page
 * notebooks only), search, summarize, settings and the note picker. In view-only mode only the
 * navigation ones show. [compact] (portrait, design "Portrait (Clusters Collapsed)"): only back and
 * a panel button; the rest is in the panel it opens ([LeftClusterPanel]).
 */
@Composable
internal fun SideCluster(
    onBack: () -> Unit,
    viewOnly: Boolean,
    stylusOnly: Boolean, onStylusOnly: (Boolean) -> Unit,
    onPages: (() -> Unit)?,
    onSettings: () -> Unit,
    onSearch: () -> Unit,
    onSummarize: () -> Unit,
    notebookId: String,
    onOpenNotebook: (String) -> Unit,
    compact: Boolean = false,
    directCompactNavigation: Boolean = false,
    onHoverPages: (() -> Unit)? = null,
    onHoverSearch: (() -> Unit)? = null,
    /** "3 / 12 pages" under Pages in the portrait panel. */
    pagesLabel: String? = null,
) {
    var picking by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf(false) }
    val updateWaiting = rememberUpdateWaiting()

    @Composable
    fun PagesButton() {
        if (onPages != null) Box(Modifier.openNavigationOnStylusHover(NavigationHoverTarget.PAGES, onHoverPages)) {
            ClusterButton(Sym.GridView, "Pages", onClick = onPages)
        }
    }

    @Composable
    fun SearchButton() {
        Box(Modifier.openNavigationOnStylusHover(NavigationHoverTarget.SEARCH, onHoverSearch)) {
            ClusterButton(Sym.Search, "Search this notebook", onClick = onSearch)
        }
    }

    Box {
        FloatingBar(dock = true) {
            BarLine(vertical = false, dock = true) {
                ClusterButton(Sym.ArrowBack, "Back to library", onClick = onBack)
                BarDivider(vertical = false, dock = true)
                if (compact) {
                    if (directCompactNavigation) { PagesButton(); SearchButton() }
                    PanelTrigger(
                        Sym.Widgets, "Notebook tools", open = panel,
                        dot = (stylusOnly && !viewOnly) || (updateWaiting && !viewOnly),
                    ) { panel = !panel }
                } else {
                    if (!viewOnly) {
                        ClusterButton(
                            if (stylusOnly) Sym.DoNotTouch else Sym.TouchApp,
                            if (stylusOnly) "Stylus only: fingers scroll" else "Fingers draw",
                            on = stylusOnly,
                        ) { onStylusOnly(!stylusOnly) }
                    }
                    PagesButton()
                    SearchButton()
                    ClusterButton(Sym.AutoAwesome, "Summarize", onClick = onSummarize)
                    if (!viewOnly) {
                        BarButton(onClick = onSettings, name = "Settings") { SettingsGearIcon() }
                    }
                    Box(Modifier.editorNotebookPickerHover(enabled = !picking) { picking = true }) {
                        ClusterButton(Sym.MenuBook, "Switch notebook") { picking = true }
                        NotePickerMenu(notebookId, expanded = picking, onDismiss = { picking = false }, onPick = onOpenNotebook)
                    }
                }
            }
        }
        if (compact && panel) {
            ClusterPanel(alignEnd = false, width = 296.dp, onDismiss = { panel = false }) {
                LeftClusterPanel(
                    viewOnly, stylusOnly, onStylusOnly, updateWaiting, pagesLabel,
                    onPages = onPages?.let { f -> { panel = false; f() } },
                    onSearch = { panel = false; onSearch() },
                    onHoverPages = onHoverPages?.let { open -> { panel = false; open() } },
                    onHoverSearch = onHoverSearch?.let { open -> { panel = false; open() } },
                    onSummarize = { panel = false; onSummarize() },
                    onSettings = { panel = false; onSettings() },
                    notebookId = notebookId,
                    onOpenNotebook = { panel = false; onOpenNotebook(it) },
                )
            }
        }
    }
}

/**
 * The top-right counterpart of [SideCluster]. The default dock follows the original responsive
 * layout; users can pin safe shortcuts and reorder them in More options. Unavailable or overflowing
 * pins stay saved. Active timers, recording, and the exit-view-only control remain reachable.
 */
@Composable
internal fun RightCluster(
    viewOnly: Boolean, onViewOnly: (Boolean) -> Unit,
    night: Boolean, onNight: (Boolean) -> Unit,
    onExport: () -> Unit,
    /** The panel's last part: [PageActions] of the page on screen, or of the canvas. */
    pageActions: @Composable (close: () -> Unit, inline: Set<RightAction>) -> Unit,
    compact: Boolean = false,
    /** Space for the visible secondary toolbar on portrait screens. */
    menuClearance: Dp = 0.dp,
    extraLeftControls: Int = 0,
    savedPins: List<RightAction>? = null,
    onSetPins: (List<RightAction>?) -> Unit = {},
    onCustomizeTools: () -> Unit = {},
    onPageTemplate: () -> Unit,
    onSaveCurrentTemplate: (() -> Unit)? = null,
    /** The to-do panel: whether it's open, and its button. */
    tasksOpen: Boolean = false,
    onTasks: (() -> Unit)? = null,
    /** The Related notes panel: whether it's open, and its button. */
    relatedOpen: Boolean = false,
    onRelated: (() -> Unit)? = null,
    /** The list of highlights, notes and bookmarks: whether it's open, and its button. */
    marksOpen: Boolean = false,
    onMarks: (() -> Unit)? = null,
    /** Audio recordings: the microphone button (a red timer while recording) and whether its card is open. */
    record: RecordButtonUi? = null,
    /** Focus timer chip/button and portrait panel row. */
    focus: FocusTimerUi? = null,
    focusOpen: Boolean = false,
    onFocus: (() -> Unit)? = null,
    /** Side by side: another notebook (or side notes) next to this one. */
    splitOpen: Boolean = false,
    onSplit: () -> Unit = {},
    /** Hide my notes (PDFs only; null = no button). */
    notesHidden: Boolean = false,
    onNotesHidden: ((Boolean) -> Unit)? = null,
) {
    var panel by remember { mutableStateOf(false) }
    var customizing by remember { mutableStateOf(false) }
    var expandedPins by remember { mutableStateOf(false) }
    LaunchedEffect(viewOnly) { panel = false; customizing = false; expandedPins = false }
    LaunchedEffect(panel) { if (!panel) customizing = false }

    val pins = RightToolbarPins.forCustomization(savedPins)
    val inlinePins = RightToolbarPins.chosen(savedPins, compact, viewOnly)
    val available = buildSet {
        if (onFocus != null) add(RightAction.FOCUS)
        if (record != null) add(RightAction.RECORD)
        add(RightAction.NIGHT)
        add(RightAction.VIEW_ONLY)
        add(RightAction.SPLIT)
        if (onNotesHidden != null) add(RightAction.HIDE_NOTES)
        if (onMarks != null) add(RightAction.MARKS)
        if (onTasks != null) add(RightAction.TASKS)
        if (onRelated != null) add(RightAction.RELATED)
        if (!viewOnly) {
            add(RightAction.EXPORT)
            add(RightAction.TEMPLATE)
            if (onSaveCurrentTemplate != null) add(RightAction.SAVE_TEMPLATE)
        }
    }
    val required = buildSet {
        if (record?.live != null) add(RightAction.RECORD)
        if (focus != null && focus.status != FocusStatus.IDLE) add(RightAction.FOCUS)
        if (viewOnly) add(RightAction.VIEW_ONLY)
    }
    val width = LocalConfiguration.current.screenWidthDp
    val inline = RightToolbarPins.visible(inlinePins, available, required, RightToolbarPins.slots(width, compact, viewOnly, extraLeftControls))
    val inlineSet = inline.toSet()
    val overflow = RightToolbarPins.overflow(pins, available, inlineSet)
    LaunchedEffect(overflow) { if (overflow.isEmpty()) expandedPins = false }
    val dot = splitOpen || notesHidden || tasksOpen || relatedOpen || marksOpen || (RightAction.NIGHT !in inlineSet && night)
    @Composable
    fun ActionButton(action: RightAction) {
        // Close the expandable strip, without toggling the selected action itself.
        when (action) {
            RightAction.FOCUS -> if (onFocus != null) EditorFocusTrigger(focus ?: FocusTimerUi(), open = focusOpen) { expandedPins = false; onFocus() }
            RightAction.RECORD -> if (record != null) RecordTrigger(RecordButtonUi(record.live, record.open) { expandedPins = false; record.onClick() })
            RightAction.NIGHT -> ClusterButton(Sym.DarkMode, if (night) "Night mode is on: tap to turn it off" else "Night mode", on = night) { expandedPins = false; onNight(!night) }
            RightAction.VIEW_ONLY -> ClusterButton(Sym.Visibility, if (viewOnly) "View only is on: tap to edit" else "View only", on = viewOnly) { expandedPins = false; onViewOnly(!viewOnly) }
            RightAction.SPLIT -> ClusterButton(Sym.SplitscreenRight, "Side by side", on = splitOpen) { expandedPins = false; onSplit() }
            RightAction.HIDE_NOTES -> ClusterButton(Sym.Layers, "Hide my notes", on = notesHidden) { expandedPins = false; onNotesHidden?.invoke(!notesHidden) }
            RightAction.MARKS -> ClusterButton(Sym.InkHighlighter, "Highlights & notes", on = marksOpen) { expandedPins = false; onMarks?.invoke() }
            RightAction.TASKS -> ClusterButton(Sym.Checklist, "Tasks", on = tasksOpen) { expandedPins = false; onTasks?.invoke() }
            RightAction.RELATED -> ClusterButton(Sym.Hub, "Related notes", on = relatedOpen) { expandedPins = false; onRelated?.invoke() }
            RightAction.EXPORT -> ClusterButton(Sym.IosShare, "Export") { expandedPins = false; onExport() }
            RightAction.TEMPLATE -> ClusterButton(Sym.Palette, "Page / canvas template") { expandedPins = false; onPageTemplate() }
            RightAction.SAVE_TEMPLATE -> ClusterButton(Sym.NoteAdd, "Save page as template") { expandedPins = false; onSaveCurrentTemplate?.invoke() }
        }
    }

    Box {
        FloatingBar(dock = true) {
            BarLine(vertical = false, dock = true) {
                inline.forEach { action -> key(action) { ActionButton(action) } }
                if (overflow.isNotEmpty()) {
                    if (inline.isNotEmpty()) BarDivider(vertical = false, dock = true)
                    BarSymChoice(
                        if (expandedPins) Sym.ExpandLess else Sym.ExpandMore,
                        if (expandedPins) "Collapse pinned shortcuts" else "Expand pinned shortcuts (${overflow.size})",
                        selected = expandedPins,
                    ) { panel = false; expandedPins = !expandedPins }
                } else if (inline.isNotEmpty()) BarDivider(vertical = false, dock = true)
                PanelTrigger(Sym.MoreHoriz, "More options", open = panel, dot = dot) { expandedPins = false; panel = !panel }
            }
        }
        if (expandedPins && overflow.isNotEmpty()) {
            val c = Oi.colors
            val stripWidth = minOf((overflow.size * 44 + 44).coerceIn(192, 360), (width - 56).coerceAtLeast(140)).dp
            ClusterPanel(alignEnd = true, width = stripWidth, onDismiss = { expandedPins = false }, extraGap = menuClearance) {
                Text("Pinned shortcuts", style = PanelTitle, color = c.text)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    overflow.forEach { action -> key(action) { ActionButton(action) } }
                }
                Text("Swipe the icons to see all pinned shortcuts.", style = PanelSub, color = c.textMuted)
                PanelRow(Sym.Tune, "Pin / unpin", "Choose shortcuts and order", chevron = true) {
                    expandedPins = false; customizing = true; panel = true
                }
            }
        }
        if (panel) {
            ClusterPanel(alignEnd = true, width = 264.dp, onDismiss = { panel = false }, extraGap = menuClearance, scrollKey = customizing) {
                if (customizing) {
                    RightToolbarCustomizer(
                        pins = pins, inline = inlineSet, required = required, available = available,
                        onSetPins = onSetPins, onBack = { customizing = false },
                        onCustomizeTools = { panel = false; onCustomizeTools() },
                    )
                } else {
                    PanelRow(Sym.Tune, "Customize toolbar", "Pin / unpin shortcuts or hide tools", chevron = true) { customizing = true }
                    CardDivider()
                    if (onFocus != null && RightAction.FOCUS !in inlineSet) {
                        val fSub = if (focus != null && focus.status != FocusStatus.IDLE) {
                            if (focus.status == FocusStatus.FOCUS_DONE || focus.status == FocusStatus.BREAK_OVER) focusChipLabel(focus)
                            else "${formatFocusClock(focus.remainingSeconds)} left · ${focus.phase.label}"
                        } else {
                            "Start ${focus?.focusMinutes ?: 25}-min session"
                        }
                        PanelRow(Sym.Timer, "Focus timer", fSub, chevron = true) { panel = false; onFocus() }
                    }
                    if (record != null && RightAction.RECORD !in inlineSet) {
                        PanelRow(Sym.Mic, "Audio recording", if (record.live != null) "Recording now" else "Linked to your writing", chevron = true) { panel = false; record.onClick() }
                    }
                    if (RightAction.NIGHT !in inlineSet) PanelSwitchRow(Sym.DarkMode, "Night mode", "Dark paper & ink", night, onNight)
                    if (RightAction.VIEW_ONLY !in inlineSet) PanelSwitchRow(Sym.Visibility, "View only", "Lock edits & tools", viewOnly, onViewOnly)
                    if (RightAction.SPLIT !in inlineSet) PanelSwitchRow(Sym.SplitscreenRight, "Side by side", "Notes or a notebook", splitOpen) { panel = false; onSplit() }
                    if (onNotesHidden != null && RightAction.HIDE_NOTES !in inlineSet) PanelSwitchRow(Sym.Layers, "Hide my notes", "Show only the PDF", notesHidden) { panel = false; onNotesHidden(it) }
                    if (onMarks != null && RightAction.MARKS !in inlineSet) PanelRow(Sym.InkHighlighter, "Highlights & notes", "With bookmarks, in one list", chevron = true, dot = marksOpen) { panel = false; onMarks() }
                    if (onTasks != null && RightAction.TASKS !in inlineSet) PanelRow(Sym.Checklist, "Tasks", "To-dos of this notebook", chevron = true, dot = tasksOpen) { panel = false; onTasks() }
                    if (onRelated != null && RightAction.RELATED !in inlineSet) PanelRow(Sym.Hub, "Related notes", "Links & shared terms", chevron = true, dot = relatedOpen) { panel = false; onRelated() }
                    // The page actions change the notebook, so view-only has none.
                    if (!viewOnly) {
                        if (RightAction.EXPORT !in inlineSet) PanelRow(Sym.IosShare, "Export", "PDF or pictures", chevron = true) { panel = false; onExport() }
                        CardDivider()
                        pageActions({ panel = false }, inlineSet)
                    }
                }
            }
        }
    }
}

private fun RightAction.symbol(): String = when (this) {
    RightAction.FOCUS -> Sym.Timer
    RightAction.RECORD -> Sym.Mic
    RightAction.NIGHT -> Sym.DarkMode
    RightAction.VIEW_ONLY -> Sym.Visibility
    RightAction.SPLIT -> Sym.SplitscreenRight
    RightAction.HIDE_NOTES -> Sym.Layers
    RightAction.MARKS -> Sym.InkHighlighter
    RightAction.TASKS -> Sym.Checklist
    RightAction.RELATED -> Sym.Hub
    RightAction.EXPORT -> Sym.IosShare
    RightAction.TEMPLATE -> Sym.Palette
    RightAction.SAVE_TEMPLATE -> Sym.NoteAdd
}

/** More options' own customize view, always able to recover hidden shortcuts. */
@Composable
private fun RightToolbarCustomizer(
    pins: List<RightAction>, inline: Set<RightAction>, required: Set<RightAction>, available: Set<RightAction>,
    onSetPins: (List<RightAction>?) -> Unit, onBack: () -> Unit, onCustomizeTools: () -> Unit,
) {
    val c = Oi.colors
    PanelRow(Sym.ArrowBack, "More options", "Back to actions", chevron = false, onClick = onBack)
    Text(
        "Pin shortcuts without replacing existing ones. Tap ↑ to move a shortcut up. Use the toolbar arrow to expand all extra pins.",
        style = PanelSub, color = c.textMuted, modifier = Modifier.padding(horizontal = 6.dp),
    )
    PanelRow(Sym.Tune, "Main toolbar", "Hide and reorder drawing tools", chevron = true, onClick = onCustomizeTools)
    CardDivider()
    (pins + RightAction.entries).distinct().forEach { action ->
        key(action) {
            val pinned = action in pins
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.field).padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                SymIcon(action.symbol(), size = 17.dp, tint = c.textMuted)
                Column(Modifier.weight(1f)) {
                    Text(action.label, style = TileTitle, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        when {
                            action in required -> "Shown while active"
                            action !in available -> if (pinned) "Pinned when available" else "When available"
                            action in inline -> "On toolbar"
                            pinned -> "Pinned · expand"
                            else -> "In More options"
                        }, style = PanelSub, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (pinned) OiIconButton(
                    Sym.ArrowUpward, "Move ${action.label} up", { onSetPins(RightToolbarPins.move(pins, action, -1)) },
                    size = 32.dp, iconSize = 17.dp, background = c.card, enabled = pins.indexOf(action) > 0,
                )
                Box(
                    Modifier.height(36.dp).clip(RoundedCornerShape(18.dp))
                        .background(if (pinned) c.primarySoft else c.card)
                        .clickable { onSetPins(RightToolbarPins.toggle(pins, action)) }
                        .padding(horizontal = 8.dp)
                        .semantics { contentDescription = if (pinned) "Unpin ${action.label}" else "Pin ${action.label}" },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (pinned) "Unpin" else "Pin", style = OiType.Button.copy(fontSize = 12.sp), color = if (pinned) c.onPrimarySoft else c.text)
                }
            }
        }
    }
    PanelRow(Sym.RestartAlt, "Reset shortcuts", "Restore default layout", chevron = false) { onSetPins(null) }
}

/** A cluster's panel button: `primarySoft` with a `primary` ring while its panel is open; a dot when something in it is on. */
@Composable
private fun PanelTrigger(sym: String, label: String, open: Boolean, dot: Boolean, onClick: () -> Unit) {
    val c = Oi.colors
    BarButton(
        onClick = onClick,
        name = label,
        modifier = if (open) Modifier.background(c.primarySoft, CircleShape).border(1.dp, c.primary, CircleShape) else Modifier,
    ) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            SymIcon(sym, size = 20.dp, tint = if (open) c.onPrimarySoft else c.textMuted, contentDescription = label)
            if (dot && !open) {
                Box(Modifier.align(Alignment.TopStart).offset(x = 27.dp, y = 6.dp).size(7.dp).background(c.primary, CircleShape).border(1.5.dp, c.card, CircleShape))
            }
        }
    }
}

/** A cluster's panel: a 2.0 card just below the cluster, lined up with its outer edge. */
@Composable
internal fun ClusterPanel(
    alignEnd: Boolean, width: Dp, onDismiss: () -> Unit, extraGap: Dp = 0.dp,
    scrollKey: Any = Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    val room = 24.dp
    val gap = 8.dp + extraGap
    val provider = remember(alignEnd, density, gap) {
        BelowCluster(alignEnd, gap = with(density) { gap.roundToPx() }, pad = with(density) { room.roundToPx() })
    }
    // Always reserve the dock, optional settings bar, and shadow room. A long pin list must
    // be scrollable on portrait and landscape instead of extending below the window.
    val maxHeight = (LocalConfiguration.current.screenHeightDp.dp - 6.dp - 52.dp - gap - room * 2 - 12.dp)
        .coerceAtLeast(72.dp)
    val scroll = rememberScrollState()
    LaunchedEffect(scrollKey) { scroll.scrollTo(0) }
    val c = Oi.colors
    val shape = RoundedCornerShape(24.dp)
    Popup(popupPositionProvider = provider, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        Column(
            Modifier.padding(room).width(width).heightIn(max = maxHeight)
                .shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(shape).background(c.card).border(1.dp, c.outline, shape)
                .verticalScroll(scroll)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

internal class BelowCluster(val alignEnd: Boolean, val gap: Int, val pad: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val w = popupContentSize.width - 2 * pad
        val x = if (alignEnd) anchorBounds.right - w else anchorBounds.left
        return IntOffset(x.coerceIn(0, maxOf(0, windowSize.width - w)) - pad, anchorBounds.bottom + gap - pad)
    }
}

private val PanelTitle = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
private val TileTitle = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp)
private val PanelSub = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Normal, fontSize = 11.sp)

/** Left panel: Stylus only (not in view-only), Pages / Search / Summarize / Notes tiles, Settings. */
@Composable
private fun LeftClusterPanel(
    viewOnly: Boolean, stylusOnly: Boolean, onStylusOnly: (Boolean) -> Unit, updateWaiting: Boolean, pagesLabel: String?,
    onPages: (() -> Unit)?, onSearch: () -> Unit, onSummarize: () -> Unit, onSettings: () -> Unit,
    onHoverPages: (() -> Unit)? = null, onHoverSearch: (() -> Unit)? = null,
    notebookId: String, onOpenNotebook: (String) -> Unit,
) {
    val c = Oi.colors
    if (!viewOnly) {
        val shape = RoundedCornerShape(16.dp)
        Row(
            Modifier.fillMaxWidth().height(58.dp).clip(shape)
                .background(if (stylusOnly) c.primarySoft else c.field)
                .then(if (stylusOnly) Modifier.border(1.dp, c.primary, shape) else Modifier)
                .clickable { onStylusOnly(!stylusOnly) }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.card), contentAlignment = Alignment.Center) {
                SymIcon(if (stylusOnly) Sym.DoNotTouch else Sym.TouchApp, size = 20.dp, tint = if (stylusOnly) c.onPrimarySoft else c.textMuted)
            }
            Column(Modifier.weight(1f)) {
                Text("Stylus only", style = PanelTitle, color = if (stylusOnly) c.onPrimarySoft else c.text)
                Text(if (stylusOnly) "Fingers scroll only" else "Fingers draw too", style = PanelSub.copy(fontSize = 11.5.sp), color = if (stylusOnly) c.onPrimarySoft else c.textMuted)
            }
            OiSwitch(stylusOnly, onStylusOnly)
        }
    }
    var picking by remember { mutableStateOf(false) }
    val tiles = buildList<@Composable (Modifier) -> Unit> {
        if (onPages != null) add { m -> PanelTile(m.openNavigationOnStylusHover(NavigationHoverTarget.PAGES, onHoverPages), Sym.GridView, "Pages", pagesLabel ?: "Page manager", onPages) }
        add { m -> PanelTile(m.openNavigationOnStylusHover(NavigationHoverTarget.SEARCH, onHoverSearch), Sym.Search, "Search", "Find in note", onSearch) }
        add { m -> PanelTile(m, Sym.AutoAwesome, "Summarize", "AI summary", onSummarize) }
        if (onPages != null) add { m ->
            Box(m.editorNotebookPickerHover(enabled = !picking) { picking = true }) {
                PanelTile(Modifier.fillMaxWidth(), Sym.MenuBook, "Notes", "Switch note") { picking = true }
                NotePickerMenu(notebookId, expanded = picking, onDismiss = { picking = false }, onPick = onOpenNotebook)
            }
        }
    }
    tiles.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { it(Modifier.weight(1f)) }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    if (onPages == null) {
        // Canvas (no Pages): Search + Summarize side by side, Notes as a full row under them.
        Box(Modifier.editorNotebookPickerHover(enabled = !picking) { picking = true }) {
            PanelRow(Sym.MenuBook, "Notes", "Switch note", chevron = true) { picking = true }
            NotePickerMenu(notebookId, expanded = picking, onDismiss = { picking = false }, onPick = onOpenNotebook)
        }
    }
    if (!viewOnly) {
        CardDivider()
        PanelRow(Sym.Settings, "Settings", "Screen, toolbar & pen", chevron = true, dot = updateWaiting, onClick = onSettings)
    }
}

/** A square-ish quick tile: icon, title, one line under it. */
@Composable
private fun PanelTile(modifier: Modifier, sym: String, title: String, sub: String, onClick: () -> Unit) {
    val c = Oi.colors
    Column(
        modifier.height(82.dp).clip(RoundedCornerShape(14.dp)).background(c.field).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SymIcon(sym, size = 20.dp, tint = c.textMuted)
        Column {
            Text(title, style = TileTitle, color = c.text, maxLines = 1)
            Text(sub, style = PanelSub, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A full-width row: icon, title and line, then a dot and/or chevron. */
@Composable
private fun PanelRow(sym: String, title: String, sub: String, chevron: Boolean, dot: Boolean = false, onClick: () -> Unit) {
    val c = Oi.colors
    Row(
        Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(14.dp)).background(c.field).clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SymIcon(sym, size = 20.dp, tint = c.textMuted)
        Column(Modifier.weight(1f)) {
            Text(title, style = TileTitle, color = c.text, maxLines = 1)
            Text(sub, style = PanelSub, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (dot) Box(Modifier.size(7.dp).background(c.primary, CircleShape))
        if (chevron) SymIcon(Sym.ChevronRight, size = 18.dp, tint = c.textFaint)
    }
}

/** A row with a switch (night mode, view only). */
@Composable
private fun PanelSwitchRow(sym: String, title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val c = Oi.colors
    Row(
        Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(14.dp)).background(c.field).clickable { onChange(!on) }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SymIcon(sym, size = 20.dp, tint = if (on) c.primary else c.textMuted)
        Column(Modifier.weight(1f)) {
            Text(title, style = PanelTitle, color = c.text)
            Text(sub, style = PanelSub.copy(fontSize = 11.5.sp), color = c.textMuted)
        }
        OiSwitch(on, onChange)
    }
}

// ---- Toolbar state ------------------------------------------------------------------------------

/** State and actions the toolbar needs. Grouped so the call site stays readable. */
internal class ToolbarState(
    val tool: Tool, val onTool: (Tool) -> Unit,
    /** Optional safe tool selection after a stylus dwell. */
    val onHoverTool: ((Tool) -> Unit)? = null,
    /** The pen's button (or eraser end) is erasing right now: the eraser lights up, the tool stays picked. */
    val penErasing: Boolean,
    val color: Color, val onColor: (Color) -> Unit,
    /** Preset pen colours; they follow the paper colour (light inks on dark paper). */
    val palette: List<Color>,
    /** Which of the user's ink palettes [palette] is (light or dark paper), for its pencil (edit) button. */
    val paletteId: PaletteId,
    val widths: Map<WidthKind, WidthPresets>, val onWidths: (WidthKind, WidthPresets) -> Unit,
    /** Which pen the pen tool draws with, each with its own colour and widths, and the calligraphy pen's nib. */
    val penType: PenType, val onPenType: (PenType) -> Unit,
    val penColor: (PenType) -> Color,
    val nibAngle: Int, val onNibAngle: (Int) -> Unit,
    /** Saved pens: the list and changing it, switching to one, and its colour on this paper. */
    val favouritePens: List<FavouritePen>, val onFavouritePens: (List<FavouritePen>) -> Unit,
    val onFavouritePen: (FavouritePen) -> Unit, val favouriteColor: (FavouritePen) -> Color,
    /** The pen as it is now, the way it would be saved. */
    val penInUse: FavouritePen,
    /** The ballpoint's line pattern (solid, dashed, long dash, dotted). */
    val lineStyle: LineStyle, val onLineStyle: (LineStyle) -> Unit,
    /** The page on screen is shown in night mode: colour swatches show what ink will look like. */
    val night: Boolean,
    val eraserMode: EraserMode, val onEraserMode: (EraserMode) -> Unit,
    val eraserSize: EraserSize, val onEraserSize: (EraserSize) -> Unit,
    /** App settings shown on the pen and eraser cards (also in the notebook's Settings panel). */
    val scribbleToErase: Boolean, val onScribbleToErase: (Boolean) -> Unit,
    /** How much the pen in use follows pressure (see [io.github.parthkinkar.openink.canvas.PenPressure]). */
    val onPenPressure: (Int) -> Unit,
    /** For the pen card's test sheet: the page's zoom now, and whether fingers draw. */
    val pixelsPerPoint: () -> Float, val fingersDraw: Boolean,
    val straightHighlighter: Boolean, val onStraightHighlighter: (Boolean) -> Unit,
    val holdToStraighten: Boolean, val onHoldToStraighten: (Boolean) -> Unit,
    /** 0 (off) to 10. */
    val penSmoothing: Int, val onPenSmoothing: (Int) -> Unit,
    val eraserBackToPen: Boolean, val onEraserBackToPen: (Boolean) -> Unit,
    val eraserGrows: Boolean, val onEraserGrows: (Boolean) -> Unit,
    /** "Clear current page" / "Clear canvas" on the eraser card (asks first). */
    val clearLabel: String, val onClear: () -> Unit,
    val selectMode: SelectMode, val onSelectMode: (SelectMode) -> Unit,
    val shapeKind: ShapeKind, val onShapeKind: (ShapeKind) -> Unit,
    val textStyle: TextStyleChoice, val onTextStyle: (TextStyleChoice) -> Unit,
    /** Checkbox lines for the text box being typed in (null when none is open). */
    val onTextChecklist: (() -> Unit)? = null, val textChecklist: Boolean = false,
    /** Link the active text box to another note or page. */
    val onTextLink: (() -> Unit)? = null,
    /** Text has its own colour, so typing in red doesn't turn the pen red. */
    val textColor: Color, val onTextColor: (Color) -> Unit,
    /** The laser pointer's mode, size and colour (its own colour, not the pen's). */
    val laser: LaserSettings, val onLaser: (LaserSettings) -> Unit,
    /** How new sticky notes look (and the note being typed in). */
    val sticky: StickyStyle, val onSticky: (StickyStyle) -> Unit,
    val tape: RecallTapeStyle, val onTape: (RecallTapeStyle) -> Unit,
    /** The ruler (an add-on to any tool), its live angle, and whether the options bar shows its settings. */
    val ruler: RulerState, val onRuler: (RulerState) -> Unit,
    val rulerAngle: Float,
    val rulerBar: Boolean, val onRulerBar: (Boolean) -> Unit,
    /** How new tables look; Insert puts one in the middle of the screen. */
    val tableStyle: TableStyle, val onTableStyle: (TableStyle) -> Unit, val onInsertTable: () -> Unit,
    /** The clipboard card: what was copied in Openink, newest first. */
    val clipEntries: List<ClipEntry>,
    val clipThumb: (ClipEntry) -> java.io.File,
    val onClipPaste: (ClipEntry) -> Unit, val onClipDelete: (ClipEntry) -> Unit, val onClipClear: () -> Unit,
    val optionsOpen: Boolean, val onToggleOptions: () -> Unit,
    val canPaste: Boolean, val onPaste: () -> Unit,
    val canUndo: Boolean, val canRedo: Boolean,
    val onUndo: () -> Unit, val onRedo: () -> Unit,
    /** The Image card: Android's photo picker, or the picture on Android's clipboard. */
    val onInsertImage: () -> Unit,
    val canPasteImage: () -> Boolean, val onPasteImage: () -> Unit,
)

// ---- Tool dock ----------------------------------------------------------------------------------

@Composable
internal fun Toolbar(
    state: ToolbarState,
    tools: List<ToolId>,
    vertical: Boolean,
    /** Arrow icons ([Sym]) for the settings bar: shown while it's closed / open (they point where it opens). */
    arrowClosed: String,
    arrowOpen: String,
    hiddenTools: List<ToolId> = emptyList(),
    onToolHidden: (ToolId, Boolean) -> Unit = { _, _ -> },
    dragState: ToolbarDragState,
    hoverEnabled: Boolean = false, onHoverEnabled: (Boolean) -> Unit = {},
    focusEnabled: Boolean = false, onFocusEnabled: (Boolean) -> Unit = {},
) = with(state) {
    val c = Oi.colors
    var restoreOpen by remember { mutableStateOf(false) }
    var assistOpen by remember { mutableStateOf(false) }
    LaunchedEffect(hiddenTools) { if (hiddenTools.isEmpty()) restoreOpen = false }
    // These two controls stay at the dock's edge, even when the drawing tools must scroll.
    val end: @Composable () -> Unit = {
        val controls: @Composable () -> Unit = {
            if (hiddenTools.isNotEmpty()) Box {
                BarButton(onClick = { restoreOpen = !restoreOpen }, name = "Restore hidden tools (${hiddenTools.size})") {
                    SymIcon(if (vertical) Sym.ExpandMore else Sym.ChevronRight, size = 22.dp, tint = c.primary, contentDescription = "Restore hidden tools")
                }
                if (restoreOpen) ToolSettingsPopup("Restore hidden tools", Sym.MoreHoriz, vertical, onDismiss = { restoreOpen = false }) {
                    Text("Tap a tool to put it back in the toolbar.", style = PanelSub, color = c.textMuted)
                    hiddenTools.forEach { id ->
                        key(id) {
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.field)
                                    .clickable { onToolHidden(id, false) }.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ToolGlyph(id, c.textMuted)
                                Text(id.label, style = TileTitle, color = c.text, modifier = Modifier.weight(1f))
                                SymIcon(Sym.Add, size = 20.dp, tint = c.primary, contentDescription = "Restore ${id.label}")
                            }
                        }
                    }
                }
            }
            // The current tool's settings live in a second bar, opened with this arrow.
            BarButton(onClick = onToggleOptions, name = if (optionsOpen) "Hide tool settings" else "Show tool settings") {
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(if (optionsOpen) c.primarySoft else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    SymIcon(
                        if (optionsOpen) arrowOpen else arrowClosed, size = 20.dp,
                        tint = if (optionsOpen) c.onPrimarySoft else c.textMuted,
                        contentDescription = if (optionsOpen) "Hide tool settings" else "Show tool settings",
                    )
                }
            }
        }
        if (vertical) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) { controls() }
        else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) { controls() }
    }
    FloatingBar(dock = true) {
        BarLine(vertical, dock = true, end = end) {
            BarButton(onClick = onUndo, enabled = canUndo, name = "Undo") {
                SymIcon(Sym.Undo, size = 20.dp, tint = if (canUndo) c.textMuted else c.textFaint, contentDescription = "Undo")
            }
            BarButton(onClick = onRedo, enabled = canRedo, name = "Redo") {
                SymIcon(Sym.Redo, size = 20.dp, tint = if (canRedo) c.textMuted else c.textFaint, contentDescription = "Redo")
            }
            BarDivider(vertical, dock = true)
            Box {
                BarSymChoice(Sym.AutoFixHigh, "Writing assist: pen hover and focus", selected = assistOpen || hoverEnabled || focusEnabled) { assistOpen = !assistOpen }
                if (assistOpen) ToolSettingsPopup("Writing assist", Sym.AutoFixHigh, vertical, onDismiss = { assistOpen = false }) {
                    PanelSwitchRow(Sym.Draw, "Tool hover", "S Pen dwell: tools, Pages & Search", hoverEnabled, onHoverEnabled)
                    PanelSwitchRow(Sym.Visibility, "Writing focus", "Hide full bars; use the quick pen dock", focusEnabled) {
                        assistOpen = false
                        onFocusEnabled(it)
                    }
                }
            }
            BarDivider(vertical, dock = true)

            // Tools in the user's order (Settings → Toolbar), hidden ones left out.
            for (id in tools) key(id) {
                val mode = id.canvasTool()
                val hide: (() -> Unit)? = if (tools.size > 1) ({ onToolHidden(id, true) }) else null
                when (id) {
                    ToolId.CLIPBOARD -> {
                        var open by remember { mutableStateOf(false) }
                        Box {
                            ToolButton(id.label, selected = open, onClick = { open = !open }, id = id, visibleCount = tools.size, dragState = dragState, onHide = hide) { outline -> ToolGlyph(id, outline) }
                            if (open) {
                                ToolSettingsPopup("Clipboard", Sym.ContentPaste, vertical, onDismiss = { open = false }) {
                                    ClipboardCardContent(
                                        clipEntries, clipThumb,
                                        onPaste = { open = false; onClipPaste(it) },
                                        onDelete = onClipDelete, onClear = onClipClear,
                                    )
                                }
                            }
                        }
                    }
                    ToolId.IMAGE -> {
                        var open by remember { mutableStateOf(false) }
                        Box {
                            ToolButton(id.label, selected = open, onClick = { open = !open }, id = id, visibleCount = tools.size, dragState = dragState, onHide = hide) { outline -> ToolGlyph(id, outline) }
                            if (open) {
                                ToolSettingsPopup("Insert image", Sym.AddPhotoAlternate, vertical, onDismiss = { open = false }) {
                                    ImageCardContent(
                                        canPaste = remember { canPasteImage() },
                                        onChoose = { open = false; onInsertImage() },
                                        onPaste = { open = false; onPasteImage() },
                                    )
                                }
                            }
                        }
                    }
                    // An add-on, not a tool: it's shown or put away, whatever the tool.
                    ToolId.RULER -> ToolButton(id.label, selected = ruler.on, onClick = {
                        onRuler(ruler.copy(on = !ruler.on))
                        if (!ruler.on) onRulerBar(true)
                    }, id = id, visibleCount = tools.size, dragState = dragState, onHide = hide) { outline -> ToolGlyph(id, outline) }
                    else -> {
                        val eraser = ToolId.ERASER in tools
                        val current = mode != null && tool == mode
                        // With the eraser hidden from the toolbar, the current tool's button shows it.
                        val selected = if (penErasing && eraser) id == ToolId.ERASER else current
                        ToolButton(id.label, selected, onClick = { if (mode != null) onTool(mode) }, id = id, visibleCount = tools.size, dragState = dragState, onHide = hide,
                            hoverModifier = Modifier.selectToolOnStylusHover(id, onHoverTool)) { outline ->
                            ToolGlyph(if (penErasing && !eraser && current) ToolId.ERASER else id, outline)
                        }
                    }
                }
            }
            BarDivider(vertical, dock = true)
        }
    }
}

/** A small patterned tape strip, not an eye/visibility icon. */
@Composable
private fun RecallTapeGlyph(outline: Color, fill: Color) {
    Canvas(Modifier.size(23.dp)) {
        val w = size.width
        val h = size.height
        val tape = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * .08f, h * .25f); lineTo(w * .22f, h * .33f)
            lineTo(w * .36f, h * .25f); lineTo(w * .50f, h * .33f)
            lineTo(w * .64f, h * .25f); lineTo(w * .78f, h * .33f)
            lineTo(w * .92f, h * .25f); lineTo(w * .92f, h * .75f)
            lineTo(w * .78f, h * .67f); lineTo(w * .64f, h * .75f)
            lineTo(w * .50f, h * .67f); lineTo(w * .36f, h * .75f)
            lineTo(w * .22f, h * .67f); lineTo(w * .08f, h * .75f); close()
        }
        drawPath(tape, fill)
        drawPath(tape, outline, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.3.dp.toPx()))
        for (x in listOf(.26f, .50f, .74f)) {
            val cx = w * x
            val cy = h * .50f
            val d = w * .065f
            drawLine(outline, androidx.compose.ui.geometry.Offset(cx - d, cy), androidx.compose.ui.geometry.Offset(cx + d, cy), 1.dp.toPx())
            drawLine(outline, androidx.compose.ui.geometry.Offset(cx, cy - d), androidx.compose.ui.geometry.Offset(cx, cy + d), 1.dp.toPx())
        }
    }
}

/** A tool's toolbar icon; [outline] is its line colour. */
@Composable
internal fun ToolbarState.ToolGlyph(id: ToolId, outline: Color) {
    when (id) {
        ToolId.PEN -> PenTypeIcon(penType, outline, color.inkAt(night))
        ToolId.TAPE -> RecallTapeGlyph(outline, Color(tape.opaqueArgb))
        ToolId.HIGHLIGHTER -> HighlighterIcon(outline, color.inkAt(night))
        ToolId.ERASER -> EraserIcon(outline, accent = Color(0xFFF08CA0))
        ToolId.LASSO -> LassoIcon(outline)
        ToolId.SHAPE -> SymIcon(Sym.Category, size = 21.dp, tint = outline)
        ToolId.TEXT -> SymIcon(Sym.TextFields, size = 21.dp, tint = outline)
        ToolId.LASER -> LaserIcon(outline, Color(laser.colorArgb))
        ToolId.STICKY -> StickyIcon(outline, Color(sticky.fillArgb))
        ToolId.RULER -> RulerKindIcon(ruler.kind, outline)
        ToolId.CLIPBOARD -> SymIcon(Sym.ContentPaste, size = 20.dp, tint = outline)
        ToolId.TABLE -> SymIcon(Sym.TableChart, size = 20.dp, tint = outline)
        ToolId.SPACE -> SymIcon(Sym.Expand, size = 21.dp, tint = outline)
        ToolId.IMAGE -> SymIcon(Sym.AddPhotoAlternate, size = 21.dp, tint = outline)
    }
}

/** A tool in the dock: 40 dp, `primarySoft` with a `primary` ring when selected. */
@Composable
private fun ToolButton(
    label: String, selected: Boolean, onClick: () -> Unit, id: ToolId, visibleCount: Int,
    dragState: ToolbarDragState, onHide: (() -> Unit)? = null, hoverModifier: Modifier = Modifier,
    icon: @Composable (Color) -> Unit,
) {
    val c = Oi.colors
    val glow by animateFloatAsState(if (selected) 1f else 0f, tween(140), label = "tool")
    val visual = hoverModifier.then(
        if (glow > 0f) Modifier.background(c.primarySoft.copy(alpha = glow), CircleShape)
            .border(1.dp, c.primary.copy(alpha = glow), CircleShape) else Modifier,
    )
    if (onHide == null) BarButton(
        onClick = onClick, name = label, modifier = visual.semantics { contentDescription = label },
    ) { icon(if (selected) c.onPrimarySoft else c.text) }
    else DragHideToolButton(
        label = label, id = id, count = visibleCount, drag = dragState,
        modifier = visual, onClick = onClick, onHide = onHide,
    ) { icon(if (selected) c.onPrimarySoft else c.text) }
}

// ---- Settings bar -------------------------------------------------------------------------------

/**
 * The bar next to the toolbar. With the ruler out, it shows either the ruler's settings, with a
 * round button showing the current tool (tap: that tool's settings), or the tool's settings with
 * a round ruler button (tap: back to the ruler's).
 */
@Composable
internal fun ToolOptionsBar(state: ToolbarState, vertical: Boolean) = with(state) {
    if (!ruler.on) { CurrentToolOptions(state, vertical); return@with }
    val content: @Composable () -> Unit = {
        if (rulerBar) {
            val current = ToolId.entries.firstOrNull { it.canvasTool() == tool }
            RoundBarButton("Show ${current?.label ?: "tool"} settings", onClick = { onRulerBar(false) }) {
                if (current != null) ToolGlyph(current, Oi.colors.text)
            }
            if (vertical) Spacer(Modifier.height(6.dp)) else Spacer(Modifier.width(6.dp))
            RulerOptions(state, vertical)
        } else {
            RoundBarButton("Show ruler settings", onClick = { onRulerBar(true) }) {
                RulerKindIcon(ruler.kind, Oi.colors.text)
            }
            if (vertical) Spacer(Modifier.height(6.dp)) else Spacer(Modifier.width(6.dp))
            CurrentToolOptions(state, vertical)
        }
    }
    if (vertical) Column(horizontalAlignment = Alignment.CenterHorizontally) { content() }
    else Row(verticalAlignment = Alignment.CenterVertically) { content() }
}

/** The ruler's "satellite": a round 44-dp bubble beside its bar. */
@Composable
private fun RoundBarButton(label: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    val c = Oi.colors
    Box(
        Modifier.hoverName(label).size(44.dp).shadow(10.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(CircleShape).background(c.card).border(1.dp, c.outline, CircleShape)
            .clickable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { icon() }
}

/** The ruler's settings bar: kind, live angle (tap for exact angles), ⚙ card. */
@Composable
private fun RulerOptions(state: ToolbarState, vertical: Boolean) = with(state) {
    var card by remember { mutableStateOf(false) }
    FloatingBar {
        BarLine(vertical) {
            RulerKind.entries.forEach { k ->
                BarChoice(k.label, selected = ruler.kind == k, onClick = { onRuler(ruler.copy(kind = k)) }) { tint -> RulerKindIcon(k, tint) }
            }
            RulerAngleButton(rulerAngle, vertical) { onRuler(ruler.copy(angle = it)) }
            BarDivider(vertical)
            Box {
                ToolSettingsButton(open = card) { card = !card }
                if (card) ToolSettingsPopup("Ruler", Sym.Straighten, vertical, onDismiss = { card = false }) { RulerSettingsContent(ruler, onRuler) }
            }
        }
    }
}

/** Settings of the current tool (colours, sizes, modes), in their own bar next to the toolbar. */
@Composable
private fun CurrentToolOptions(state: ToolbarState, vertical: Boolean) = with(state) {
    // The colour wheel edits the pen colour, or the text colour for the text tool.
    var pickingColor by remember { mutableStateOf(false) }
    // The tool's settings card (⚙ at the end of the bar); closed when the tool changes.
    var card by remember(tool) { mutableStateOf(false) }
    val current = when (tool) {
        Tool.TEXT -> textColor
        Tool.TAPE -> Color(tape.opaqueArgb)
        else -> color
    }
    val pick: (Color) -> Unit = when (tool) {
        Tool.TEXT -> onTextColor
        Tool.TAPE -> { c -> onTape(tape.copy(argb = c.toArgb() or 0xFF000000.toInt())) }
        else -> onColor
    }

    // The pencil after the colours edits the ink palette (shared by pen, highlighter, shapes and text).
    val inkEdit = remember(paletteId, tool) { PaletteEdit(paletteId) }

    @Composable
    fun colours(limit: Int = Int.MAX_VALUE) {
        // While editing, every colour shows (the text bar normally shows the first 3).
        PaletteItems(inkEdit, current, pick, size = 30.dp, dot = 18.dp, night = night, limit = limit) {
            ColorWheelButton(current.inkAt(night), custom = current !in palette) { pickingColor = true }
        }
    }

    /** The ⚙ button and its card. */
    @Composable
    fun tune(title: String, sym: String, pinned: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
        Box {
            ToolSettingsButton(open = card) { card = !card }
            if (card) ToolSettingsPopup(title, sym, vertical, onDismiss = { card = false }, pinned = pinned) { content() }
        }
    }

    // For the cards' test sheets: the page on screen looks dark.
    val darkPaper = night || paletteId == PaletteId.INK_DARK
    FloatingBar {
        val penSettings: (@Composable () -> Unit)? = if (tool != Tool.PEN) null else {
            {
                val kind = penType.kind
                tune(penType.label, Sym.InkPen, pinned = {
                    PenTestSheet(penInUse, color.inkAt(night), darkPaper, remember { pixelsPerPoint() }, fingersDraw, penSmoothing, holdToStraighten, scribbleToErase)
                }) {
                    PenCardContent(
                        penInUse, onNibAngle, onPenPressure,
                        color, night, palette, paletteId, onColor, widths.getValue(kind), { onWidths(kind, it) },
                        lineStyle, onLineStyle, scribbleToErase, onScribbleToErase,
                        holdToStraighten, onHoldToStraighten, penSmoothing, onPenSmoothing,
                    )
                }
            }
        }
        BarLine(vertical, end = penSettings) {
            when (tool) {
                Tool.PEN -> {
                    val kind = penType.kind
                    PenPill(state, vertical)
                    if (penType == PenType.BALLPOINT) LineStylePill(lineStyle, vertical, onLineStyle)
                    BarDivider(vertical)
                    colours()
                    BarDivider(vertical)
                    // Keyed, so an open width slider can't carry over to the other tool or pen.
                    key(kind) { WidthDots(kind, widths.getValue(kind), vertical) { onWidths(kind, it) } }
                    BarDivider(vertical)
                    if (favouritePens.isNotEmpty()) {
                        FavouritePens(state)
                        BarDivider(vertical)
                    }
                }
                Tool.TAPE -> {
                    BarPill(if (vertical) null else "−", if (vertical) Sym.Remove else null, "Decrease tape thickness", enabled = tape.thickness > 8f, onClick = {
                        onTape(tape.copy(thicknessPt = (tape.thickness - 2f).coerceAtLeast(8f)))
                    })
                    Text("${tape.thickness.toInt()} pt", style = OiType.Meta, color = Oi.colors.text)
                    BarPill(if (vertical) null else "+", if (vertical) Sym.Add else null, "Increase tape thickness", enabled = tape.thickness < 48f, onClick = {
                        onTape(tape.copy(thicknessPt = (tape.thickness + 2f).coerceAtMost(48f)))
                    })
                    BarDivider(vertical)
                    val swatches = listOf(0xFFF2C94C, 0xFFF08CA0, 0xFF92C9F4, 0xFF8ED1A6, 0xFF1B1B1F).map { it.toInt() }
                    swatches.forEach { argb -> ColorDot(Color(argb), tape.opaqueArgb == argb) { onTape(tape.copy(argb = argb)) } }
                    ColorWheelButton(current, custom = tape.opaqueArgb !in swatches) { pickingColor = true }
                    BarDivider(vertical)
                    tune("Recall tape", Sym.VisibilityOff) {
                        Text("Straight patterned tape · ${tape.thickness.toInt()} pt", color = Oi.colors.text, style = OiType.LabelStrong)
                        StepSlider(
                            fraction = (tape.thickness - 8f) / 40f,
                            onChange = { onTape(tape.copy(thicknessPt = 8f + it * 40f)) },
                            onMinus = { onTape(tape.copy(thicknessPt = (tape.thickness - 2f).coerceAtLeast(8f))) },
                            onPlus = { onTape(tape.copy(thicknessPt = (tape.thickness + 2f).coerceAtMost(48f))) },
                            minusEnabled = tape.thickness > 8f, plusEnabled = tape.thickness < 48f,
                            minusLabel = "Thinner tape", plusLabel = "Thicker tape",
                        )
                        Text("Swipe across one line to cover the answer with a straight strip. Hover or tap to reveal it through translucent tape. Tap with Eraser, or hold the S Pen button and touch the tape, to remove only the entire strip. The answer stays safe.", color = Oi.colors.text, style = OiType.Body)
                        Text("Visual study cover, not secure redaction. Exported pages show tape closed.", color = Oi.colors.textMuted, style = OiType.Meta)
                    }
                }
                Tool.HIGHLIGHTER -> {
                    colours()
                    BarDivider(vertical)
                    key(WidthKind.HIGHLIGHTER) { WidthDots(WidthKind.HIGHLIGHTER, widths.getValue(WidthKind.HIGHLIGHTER), vertical) { onWidths(WidthKind.HIGHLIGHTER, it) } }
                    BarDivider(vertical)
                    tune("Highlighter", Sym.Draw, pinned = {
                        HighlighterTestSheet(color.inkAt(night), widths.getValue(WidthKind.HIGHLIGHTER).current, darkPaper, remember { pixelsPerPoint() }, fingersDraw, straightHighlighter, holdToStraighten)
                    }) {
                        HighlighterCardContent(
                            color, night, palette, paletteId, onColor, widths.getValue(WidthKind.HIGHLIGHTER), { onWidths(WidthKind.HIGHLIGHTER, it) },
                            straightHighlighter, onStraightHighlighter, holdToStraighten, onHoldToStraighten,
                        )
                    }
                }
                Tool.ERASER -> {
                    BarSegmented(
                        listOf(if (vertical) "Part" else "Partial", if (vertical) "Whole" else "Whole stroke"),
                        if (eraserMode == EraserMode.PARTIAL) 0 else 1, vertical,
                    ) { onEraserMode(if (it == 0) EraserMode.PARTIAL else EraserMode.STROKE) }
                    BarDivider(vertical)
                    EraserSize.entries.forEach { s -> EraserSizeButton(s, selected = s == eraserSize) { onEraserSize(s) } }
                    BarDivider(vertical)
                    tune("Eraser", Sym.InkEraser) {
                        EraserCardContent(eraserMode, onEraserMode, eraserSize, onEraserSize, eraserGrows, onEraserGrows, eraserBackToPen, onEraserBackToPen, clearLabel, onClear)
                    }
                }
                Tool.LASSO -> {
                    BarSegmented(
                        listOf(if (vertical) "Free" else "Freehand", if (vertical) "Rect" else "Rectangle"),
                        if (selectMode == SelectMode.FREEHAND) 0 else 1, vertical,
                    ) { onSelectMode(if (it == 0) SelectMode.FREEHAND else SelectMode.RECTANGLE) }
                    BarDivider(vertical)
                    BarPill(if (vertical) null else "Paste", Sym.ContentPaste, "Paste", enabled = canPaste, onClick = onPaste)
                    BarDivider(vertical)
                    // The lasso card can show the clipboard history in its place.
                    var history by remember { mutableStateOf(false) }
                    Box {
                        ToolSettingsButton(open = card) { card = !card; history = false }
                        if (card) {
                            if (history) {
                                ToolSettingsPopup("Clipboard", Sym.ContentPaste, vertical, onDismiss = { card = false }) {
                                    ClipboardCardContent(clipEntries, clipThumb, onPaste = { card = false; onClipPaste(it) }, onDelete = onClipDelete, onClear = onClipClear)
                                }
                            } else {
                                ToolSettingsPopup("Lasso select", Sym.LassoSelect, vertical, onDismiss = { card = false }) {
                                    LassoCardContent(selectMode, onSelectMode, canPaste, onPaste = { card = false; onPaste() }, onOpenClipboard = { history = true })
                                }
                            }
                        }
                    }
                }
                Tool.SHAPE -> {
                    ShapeOrder.forEach { k ->
                        BarChoice(k.shortLabel, selected = k == shapeKind, onClick = { onShapeKind(k) }) { tint -> ShapeKindIcon(k, tint) }
                    }
                    BarDivider(vertical)
                    colours()
                    BarDivider(vertical)
                    WidthDots(WidthKind.SHAPE, widths.getValue(WidthKind.SHAPE), vertical) { onWidths(WidthKind.SHAPE, it) }
                    BarDivider(vertical)
                    tune("Shapes", Sym.Category) {
                        ShapesCardContent(shapeKind, onShapeKind, color, night, palette, paletteId, onColor, widths.getValue(WidthKind.SHAPE)) { onWidths(WidthKind.SHAPE, it) }
                    }
                }
                Tool.TEXT -> {
                    TextOptions(textStyle, onTextStyle, colours = { colours(limit = 3) }, vertical = vertical, onChecklist = onTextChecklist, checklist = textChecklist, onLinkToNote = onTextLink)
                    BarDivider(vertical)
                    tune("Text box", Sym.TextFields) { TextCardContent(textStyle, onTextStyle, textColor, night, palette, paletteId, onTextColor) }
                }
                Tool.LASER -> {
                    // Laser colours are bright and never follow night mode: it's light, not ink.
                    ColorDot(Color(laser.colorArgb), selected = false) { card = true }
                    BarDivider(vertical)
                    LaserMode.entries.forEach { m ->
                        BarChoice("Laser: ${m.label}", selected = laser.mode == m, onClick = { onLaser(laser.copy(mode = m)) }) { tint ->
                            LaserModeIcon(m, tint)
                        }
                    }
                    BarDivider(vertical)
                    tune("Laser pointer", Sym.Flare, pinned = { LaserTestSheet(laser, darkPaper, fingersDraw) }) { LaserSettingsContent(laser, onLaser) }
                }
                Tool.TABLE -> {
                    TableToolOptions(tableStyle, onTableStyle, vertical, onOpenCard = { card = true }, onInsert = onInsertTable)
                    BarDivider(vertical)
                    tune("Table", Sym.TableChart) { TableSettingsContent(tableStyle, onTableStyle) }
                }
                Tool.SPACE -> {
                    // Nothing to set: only how it works.
                    if (vertical) SymIcon(Sym.SwapVert, size = 20.dp, tint = Oi.colors.textMuted, contentDescription = "Drag down to add space, up to close a gap")
                    else Text("Drag down to add space, up to close a gap", style = BarText, color = Oi.colors.textMuted, modifier = Modifier.padding(horizontal = 10.dp))
                }
                Tool.STICKY -> {
                    StickyOptions(sticky, onSticky, vertical, onOpenCard = { card = true })
                    BarDivider(vertical)
                    tune("Sticky note", Sym.StickyNote2) { StickySettingsContent(sticky, onSticky) }
                }
            }
        }
    }
    if (pickingColor) {
        val tapeColor = tool == Tool.TAPE
        ColorPickerDialog(
            initial = if (tapeColor) current else current.inkAt(night),
            onPick = { pick(if (tapeColor) it else it.pickedAt(night)) },
            onDismiss = { pickingColor = false },
        )
    }
}

// ---- Settings bar pieces ------------------------------------------------------------------------

private val BarText = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 12.5.sp)
private val BarTextStrong = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)

/** A 32-dp round choice in a settings bar (shape kinds, B / I / U, laser modes, ruler kinds). */
@Composable
internal fun BarChoice(label: String, selected: Boolean, onClick: () -> Unit, icon: @Composable (Color) -> Unit) {
    val c = Oi.colors
    Box(
        Modifier.hoverName(label).size(32.dp).clip(CircleShape)
            .then(if (selected) Modifier.background(c.primarySoft).border(1.dp, c.primary, CircleShape) else Modifier)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { icon(if (selected) c.onPrimarySoft else c.text) }
}

/** [BarChoice] with a Material Symbol. */
@Composable
internal fun BarSymChoice(sym: String, label: String, selected: Boolean, onClick: () -> Unit) {
    BarChoice(label, selected, onClick) { tint -> SymIcon(sym, size = 18.dp, tint = tint) }
}

/** A `field` pill with an icon and/or text ("Paste", "Insert", "1 pt"). */
@Composable
internal fun BarPill(
    text: String?, sym: String?, label: String, enabled: Boolean = true, onClick: () -> Unit,
    leading: (@Composable () -> Unit)? = null, trailingSym: String? = null,
) {
    val c = Oi.colors
    Row(
        Modifier.hoverName(label).height(32.dp).clip(RoundedCornerShape(16.dp)).background(c.field)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(start = if (text == null) 7.dp else 10.dp, end = if (text == null) 7.dp else 12.dp)
            .semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val tint = if (enabled) c.text else c.textFaint
        leading?.invoke()
        if (sym != null) SymIcon(sym, size = 16.dp, tint = tint)
        if (text != null) Text(text, style = BarText, color = tint)
        if (trailingSym != null) SymIcon(trailingSym, size = 16.dp, tint = c.textMuted)
    }
}

/** Two or three text choices in one `field` pill (Partial | Whole stroke). Stacked in a vertical bar. */
@Composable
private fun BarSegmented(labels: List<String>, selected: Int, vertical: Boolean, onPick: (Int) -> Unit) {
    val c = Oi.colors
    val item: @Composable (Int, String) -> Unit = { i, l ->
        val on = i == selected
        Box(
            Modifier.height(26.dp).clip(RoundedCornerShape(13.dp)).background(if (on) c.primarySoft else Color.Transparent)
                .clickable { onPick(i) }.padding(horizontal = if (vertical) 6.dp else 12.dp),
            contentAlignment = Alignment.Center,
        ) { Text(l, style = if (on) BarTextStrong else BarText, color = if (on) c.onPrimarySoft else c.textMuted, fontSize = if (vertical) 11.sp else 12.5.sp) }
    }
    if (vertical) {
        Column(Modifier.clip(RoundedCornerShape(16.dp)).background(c.field).padding(3.dp), verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            labels.forEachIndexed { i, l -> item(i, l) }
        }
    } else {
        Row(Modifier.height(32.dp).clip(RoundedCornerShape(16.dp)).background(c.field).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            labels.forEachIndexed { i, l -> item(i, l) }
        }
    }
}

/** The pen's line style: "— Solid" pill (just the sample in a vertical bar); tap for the four styles. */
@Composable
private fun LineStylePill(style: LineStyle, vertical: Boolean, onStyle: (LineStyle) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val c = Oi.colors
    Box {
        BarPill(
            if (vertical) null else style.label, null, "Line style: ${style.label}", onClick = { menu = true },
            leading = { LineStyleSample(style, c.text, width = if (vertical) 20.dp else 24.dp) },
        )
        OiMenu(expanded = menu, onDismiss = { menu = false }, width = 200.dp) {
            LineStyle.entries.forEach { s ->
                val on = s == style
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (on) c.primarySoft else Color.Transparent)
                        .clickable { onStyle(s); menu = false }.padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LineStyleSample(s, if (on) c.onPrimarySoft else c.text, width = 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(s.label, style = OiType.Label.copy(fontSize = 14.5.sp), color = if (on) c.onPrimarySoft else c.text)
                }
            }
        }
    }
}

@Composable
private fun EraserSizeButton(size: EraserSize, selected: Boolean, onClick: () -> Unit) {
    val d = when (size) {
        EraserSize.SMALL -> 7.dp
        EraserSize.MEDIUM -> 14.dp
        EraserSize.LARGE -> 20.dp
    }
    BarChoice("${size.name.lowercase()} eraser", selected, onClick) { tint ->
        Box(Modifier.size(d).border(1.5.dp, tint, CircleShape))
    }
}

/** Opens the current tool's settings card; `primarySoft` while it's open. */
@Composable
private fun ToolSettingsButton(open: Boolean, onClick: () -> Unit) {
    val c = Oi.colors
    Box(
        Modifier.hoverName("Tool settings").size(32.dp).clip(CircleShape).background(if (open) c.primarySoft else c.field)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { SymIcon(Sym.Tune, size = 18.dp, tint = if (open) c.onPrimarySoft else c.textMuted, contentDescription = "Tool settings") }
}

/**
 * A colour swatch. [size] is the touch area (30 in bars, 28 on cards), [dot] the colour inside
 * it (default 60% of it). Picked: `primarySoft` with a `primary` ring and a white-edged dot.
 */
@Composable
internal fun ColorDot(color: Color, selected: Boolean, size: Dp = 30.dp, dot: Dp? = null, onClick: () -> Unit) {
    val c = Oi.colors
    val d = dot ?: (size * 0.6f)
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .then(if (selected) Modifier.background(c.primarySoft).border(1.5.dp, c.primary, CircleShape) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(Modifier.size(size * 0.68f).background(color, CircleShape).border(1.5.dp, Color.White, CircleShape))
        } else {
            // Thin ring so black ink stays visible on a dark bar.
            Box(
                Modifier.size(d).background(color, CircleShape)
                    .then(if (color.luminance() < 0.1f || color.luminance() > 0.9f) Modifier.border(1.dp, c.textFaint, CircleShape) else Modifier),
            )
        }
    }
}

/** How ink, shapes and text of this colour show on the page; the colour to store for one picked there. */
internal fun Color.inkAt(night: Boolean): Color = if (night && this != Color.Unspecified) Color(NightMode.ink(toArgb())) else this
internal fun Color.pickedAt(night: Boolean): Color = if (night) Color(NightMode.pickedInk(toArgb())) else this

/** How a surface of this colour (a text box's background, a note) shows on the page. */
internal fun Color.fillAt(night: Boolean): Color = if (night) Color(NightMode.fill(toArgb())) else this

/** Text on a fill of colour [fillArgb], as the document shows it. */
internal fun Color.onFillAt(night: Boolean, fillArgb: Int): Color = if (night) Color(NightMode.onFill(toArgb(), fillArgb)) else this

/** Asked before a page (or the canvas) is cleared or a page deleted. */
internal enum class PageConfirm { CLEAR, DELETE }

/**
 * The end of the ⋯ panel: template, folding of sticky notes, and small Clear and Delete buttons under
 * the number of the page they act on. [onConfirm] asks first ([PageConfirmDialog]).
 */
@Composable
internal fun PageActions(surface: InkSurfaceView, viewportTick: Int, close: () -> Unit, onTemplate: () -> Unit, onSaveTemplate: (pageId: String) -> Unit, onConfirm: (PageConfirm) -> Unit, inline: Set<RightAction> = emptySet()) {
    val c = Oi.colors
    val paged = surface as? PagedCanvasView
    val pages = paged?.pageCount() ?: 0
    Text(
        if (paged != null) "PAGE ${viewportTick.let { paged.currentPageIndex() + 1 }} OF $pages" else "CANVAS",
        style = OiType.Caps, color = c.textFaint, modifier = Modifier.padding(start = 4.dp),
    )
    if (RightAction.TEMPLATE !in inline) PanelRow(Sym.Palette, if (paged != null) "Page template" else "Canvas template", if (paged != null) "Size, paper colour, lines" else "Paper colour, lines", chevron = true) { close(); onTemplate() }
    if (paged != null && RightAction.SAVE_TEMPLATE !in inline) PanelRow(Sym.NoteAdd, "Save page as template", "Reuse it for other pages", chevron = false) { close(); paged.currentPageId()?.let(onSaveTemplate) }
    val (open, folded) = remember { surface.stickyCounts() }
    if (open > 0) PanelRow(Sym.StickyNote2, "Fold all sticky notes", "Into small markers", chevron = false) { close(); surface.foldAllStickies(true) }
    if (folded > 0) PanelRow(Sym.StickyNote2, "Open all sticky notes", if (folded == 1) "1 is folded" else "$folded are folded", chevron = false) { close(); surface.foldAllStickies(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SmallAction(Sym.InkEraser, if (paged != null) "Clear page" else "Clear canvas", c.text, (surface as? InfiniteCanvasView)?.isEmpty() != true) { close(); onConfirm(PageConfirm.CLEAR) }
        if (paged != null) SmallAction(Sym.Delete, "Delete page", c.danger, pages > 1) { close(); onConfirm(PageConfirm.DELETE) }
    }
}

@Composable
private fun RowScope.SmallAction(sym: String, label: String, color: Color, enabled: Boolean, onClick: () -> Unit) {
    val c = Oi.colors
    val tint = if (enabled) color else c.textFaint
    Row(
        Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp)).background(c.field).clickable(enabled = enabled, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        SymIcon(sym, size = 17.dp, tint = tint)
        Text(label, style = TileTitle.copy(fontSize = 12.5.sp), color = tint, maxLines = 1)
    }
}

@Composable
internal fun PageConfirmDialog(surface: InkSurfaceView, what: PageConfirm, onDismiss: () -> Unit) {
    when (surface) {
        is InfiniteCanvasView -> ConfirmDialog(
            title = "Clear the whole canvas?",
            message = "All ink and objects on this canvas will be removed. You can undo this.",
            confirmLabel = "Clear",
            onConfirm = { surface.clearAll(); onDismiss() },
            onDismiss = onDismiss,
        )
        is PagedCanvasView -> {
            val number = surface.currentPageIndex() + 1
            if (what == PageConfirm.CLEAR) ConfirmDialog(
                title = "Clear this page?",
                message = "All ink and objects on page $number will be removed. You can undo this.",
                confirmLabel = "Clear",
                onConfirm = { surface.clearCurrentPage(); onDismiss() },
                onDismiss = onDismiss,
            ) else ConfirmDialog(
                title = "Delete this page?",
                message = "Page $number and everything on it will be deleted. You can undo this.",
                confirmLabel = "Delete",
                onConfirm = { surface.deleteCurrentPage(); onDismiss() },
                onDismiss = onDismiss,
            )
        }
    }
}

