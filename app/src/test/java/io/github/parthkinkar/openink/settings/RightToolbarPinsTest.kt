package io.github.parthkinkar.openink.settings

import io.github.parthkinkar.openink.settings.RightToolbarAction as Action
import org.junit.Assert.*
import org.junit.Test

class RightToolbarPinsTest {
    private val all = Action.entries.toSet()

    @Test fun defaultsFollowLayoutUntilCustomized() {
        assertEquals(listOf(Action.FOCUS, Action.RECORD, Action.NIGHT, Action.VIEW_ONLY), RightToolbarPins.chosen(null, compact = false, viewOnly = false))
        assertEquals(emptyList<Action>(), RightToolbarPins.chosen(null, compact = true, viewOnly = false))
        assertTrue(Action.VIEW_ONLY in RightToolbarPins.chosen(null, compact = true, viewOnly = true))
        assertEquals(emptyList<Action>(), RightToolbarPins.chosen(emptyList(), compact = false, viewOnly = false))
    }

    @Test fun preferenceRoundTripIsStableIncludingExplicitEmptyAndUnknownValues() {
        val pins = listOf(Action.EXPORT, Action.TEMPLATE, Action.FOCUS)
        assertEquals(pins, RightToolbarPins.decode(RightToolbarPins.encode(pins)))
        assertNull(RightToolbarPins.decode(null))
        assertEquals(emptyList<Action>(), RightToolbarPins.decode(""))
        assertEquals(listOf(Action.EXPORT, Action.NIGHT), RightToolbarPins.decode("EXPORT,future_action,EXPORT,NIGHT"))
    }

    @Test fun newlyPinnedShortcutsDoNotDisplaceExistingPinsAndCanBeReordered() {
        val original = listOf(Action.EXPORT, Action.TEMPLATE, Action.NIGHT)
        val added = RightToolbarPins.toggle(original, Action.SPLIT)
        assertEquals(listOf(Action.EXPORT, Action.TEMPLATE, Action.NIGHT, Action.SPLIT), added)
        assertEquals(original, RightToolbarPins.toggle(added, Action.SPLIT))
        assertEquals(listOf(Action.TEMPLATE, Action.EXPORT, Action.NIGHT, Action.SPLIT), RightToolbarPins.move(added, Action.TEMPLATE, -1))
        assertEquals(added, RightToolbarPins.move(added, Action.EXPORT, -1))
    }

    @Test fun unavailableAndOverflowActionsReturnWhenThereIsSpace() {
        val pins = listOf(Action.HIDE_NOTES, Action.EXPORT, Action.TEMPLATE, Action.FOCUS)
        assertEquals(
            listOf(Action.EXPORT, Action.TEMPLATE),
            RightToolbarPins.visible(pins, all - Action.HIDE_NOTES, emptySet(), maxSlots = 2),
        )
        assertEquals(pins, RightToolbarPins.visible(pins, all, emptySet(), maxSlots = 4))
    }

    @Test fun activeControlsAndViewOnlyExitRemainVisibleWithoutTheirPins() {
        val pins = listOf(Action.EXPORT, Action.TEMPLATE)
        val required = setOf(Action.FOCUS, Action.RECORD, Action.VIEW_ONLY)
        assertEquals(
            listOf(Action.EXPORT, Action.FOCUS, Action.RECORD, Action.VIEW_ONLY),
            RightToolbarPins.visible(pins, all, required, maxSlots = 4),
        )
        assertEquals(
            listOf(Action.FOCUS, Action.RECORD, Action.VIEW_ONLY),
            RightToolbarPins.visible(pins, all, required, maxSlots = 1),
        )
    }

    @Test fun firstPortraitPinDoesNotEraseWideDefaults() {
        val defaults = listOf(Action.FOCUS, Action.RECORD, Action.NIGHT, Action.VIEW_ONLY)
        val editable = RightToolbarPins.forCustomization(null)
        assertEquals(defaults, editable)
        assertEquals(defaults + Action.EXPORT, RightToolbarPins.toggle(editable, Action.EXPORT))
        assertEquals(emptyList<Action>(), RightToolbarPins.forCustomization(emptyList()))
    }

    @Test fun expandableStripContainsAllAvailablePinsBeyondInitialRowInOrder() {
        val pins = RightToolbarPins.forCustomization(null) + listOf(Action.EXPORT, Action.TEMPLATE, Action.HIDE_NOTES)
        val available = all - Action.HIDE_NOTES
        val inline = RightToolbarPins.visible(pins, available, emptySet(), maxSlots = 4)
        assertEquals(RightToolbarPins.forCustomization(null), inline)
        assertEquals(listOf(Action.EXPORT, Action.TEMPLATE), RightToolbarPins.overflow(pins, available, inline.toSet()))
        assertEquals(available.intersect(pins.toSet()), (inline + RightToolbarPins.overflow(pins, available, inline.toSet())).toSet())
    }

    @Test fun extraPortraitNavigationControlsReserveSpaceWithoutEvictingSavedPins() {
        assertEquals(0, RightToolbarPins.slots(420, compact = true, viewOnly = false, extraLeftControls = 2))
        assertEquals(3, RightToolbarPins.slots(840, compact = true, viewOnly = false, extraLeftControls = 2))
        assertEquals(4, RightToolbarPins.slots(1280, compact = false, viewOnly = false, extraLeftControls = 2))
    }

    @Test fun compactWidthReservesRoomForDrawingTools() {
        assertEquals(0, RightToolbarPins.slots(320, compact = true, viewOnly = false))
        assertEquals(1, RightToolbarPins.slots(360, compact = true, viewOnly = false))
        assertEquals(3, RightToolbarPins.slots(840, compact = true, viewOnly = false))
        assertEquals(4, RightToolbarPins.slots(1280, compact = false, viewOnly = false))
    }
}
