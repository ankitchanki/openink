package io.github.parthkinkar.openink.settings

/** User-selectable quick-writing actions. Restore, close and customize are never part of this list. */
enum class FocusPaletteShortcut(val label: String) {
    COLOUR("Ink colour"), SIZE("Thickness"), UNDO("Undo"), REDO("Redo"),
    ERASER("Eraser"), HIGHLIGHTER("Highlighter"), PEN("Pen"), PEN_STYLES("Pen styles & favourites");

    companion object {
        val defaults = listOf(COLOUR, SIZE, UNDO, REDO, ERASER, HIGHLIGHTER)

        fun decode(saved: String?): List<FocusPaletteShortcut> =
            saved?.split(',')?.mapNotNull { value -> entries.firstOrNull { it.name == value } }?.distinct() ?: defaults

        fun encode(actions: List<FocusPaletteShortcut>) = actions.distinct().joinToString(",") { it.name }

        fun toggle(actions: List<FocusPaletteShortcut>, action: FocusPaletteShortcut): List<FocusPaletteShortcut> =
            if (action in actions) actions - action else (actions + action).distinct()

        fun move(actions: List<FocusPaletteShortcut>, action: FocusPaletteShortcut, step: Int): List<FocusPaletteShortcut> {
            val index = actions.indexOf(action)
            val target = index + step
            if (index < 0 || target !in actions.indices) return actions
            return actions.toMutableList().apply { add(target, removeAt(index)) }
        }
    }
}
