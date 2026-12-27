package io.github.parthkinkar.openink.settings

/** Non-destructive actions the editor can promote from More options to its right dock. */
enum class RightToolbarAction(val label: String) {
    FOCUS("Focus timer"), RECORD("Audio recording"), NIGHT("Night mode"), VIEW_ONLY("View only"),
    SPLIT("Side by side"), HIDE_NOTES("Hide my notes"), MARKS("Highlights & notes"),
    TASKS("Tasks"), RELATED("Related notes"), EXPORT("Export"),
    TEMPLATE("Page / canvas template"), SAVE_TEMPLATE("Save page as template"),
}

/** The null preference follows the original responsive defaults; an empty list is an explicit choice. */
object RightToolbarPins {
    private val wideDefaults = listOf(
        RightToolbarAction.FOCUS, RightToolbarAction.RECORD, RightToolbarAction.NIGHT, RightToolbarAction.VIEW_ONLY,
    )

    fun decode(saved: String?): List<RightToolbarAction>? = saved?.split(',')
        ?.mapNotNull { name -> RightToolbarAction.entries.firstOrNull { it.name == name } }?.distinct()

    fun encode(pins: List<RightToolbarAction>): String = pins.distinct().joinToString(",") { it.name }

    fun chosen(saved: List<RightToolbarAction>?, compact: Boolean, viewOnly: Boolean): List<RightToolbarAction> =
        saved ?: if (!compact || viewOnly) wideDefaults else emptyList()

    /** In portrait the default inline row may be empty, but its editable pins are still the
     * same four defaults. A first pin in portrait must never erase the wide-layout defaults. */
    fun forCustomization(saved: List<RightToolbarAction>?): List<RightToolbarAction> = saved ?: wideDefaults

    /** Add after existing pins: a new shortcut never evicts one just because the row is full. */
    fun toggle(pins: List<RightToolbarAction>, action: RightToolbarAction): List<RightToolbarAction> =
        if (action in pins) pins - action else pins + action

    /** All available pins not fitting the initial dock, in their saved order, feed the expand strip. */
    fun overflow(pins: List<RightToolbarAction>, available: Set<RightToolbarAction>, inline: Set<RightToolbarAction>): List<RightToolbarAction> =
        pins.distinct().filter { it in available && it !in inline }

    fun move(pins: List<RightToolbarAction>, action: RightToolbarAction, delta: Int): List<RightToolbarAction> {
        val from = pins.indexOf(action)
        if (from < 0) return pins
        val to = (from + delta).coerceIn(0, pins.lastIndex)
        return pins.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** Reserve room for the left dock and drawing tools. A wider reading layout has more space. */
    fun slots(widthDp: Int, compact: Boolean, viewOnly: Boolean, extraLeftControls: Int = 0): Int {
        val reserved = extraLeftControls.coerceAtLeast(0) * 42
        return when {
            !compact -> 4
            viewOnly -> ((widthDp - 180 - reserved) / 48).coerceIn(1, 4)
            else -> ((widthDp - 300 - reserved) / 48).coerceIn(0, 3)
        }
    }

    /**
     * Contextually unavailable actions keep their saved pin but are not shown. Extra actions overflow
     * to More options. Running timer/recording and the exit-view-only control stay reachable.
     */
    fun visible(
        pins: List<RightToolbarAction>, available: Set<RightToolbarAction>,
        required: Set<RightToolbarAction>, maxSlots: Int,
    ): List<RightToolbarAction> {
        val mustShow = required.intersect(available)
        val selected = pins.distinct().filter { it in available && it !in mustShow }
            .take((maxSlots - mustShow.size).coerceAtLeast(0)).toSet() + mustShow
        return (pins + RightToolbarAction.entries).distinct().filter { it in selected }
    }
}
