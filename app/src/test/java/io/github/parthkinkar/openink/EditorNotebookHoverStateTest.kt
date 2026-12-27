package io.github.parthkinkar.openink

import io.github.parthkinkar.openink.model.NotebookMeta
import io.github.parthkinkar.openink.model.PageTemplate
import io.github.parthkinkar.openink.ui.EditorNotebookHoverState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class EditorNotebookHoverStateTest {
    private fun note(id: String) = NotebookMeta(id, "Notebook $id", null, 0, 0, PageTemplate.BLANK)

    @Test fun movementOnSameRowDoesNotRestartDwell() {
        val state = EditorNotebookHoverState()
        val owner = Any()
        state.enter(owner, note("a"))
        val request = state.current
        state.enter(owner, note("a"))
        assertSame(request, state.current)
    }

    @Test fun staleRowExitCannotRemoveNewPreview() {
        val state = EditorNotebookHoverState()
        val a = Any()
        val b = Any()
        state.enter(a, note("a"))
        state.enter(b, note("b"))
        state.leave(a)
        assertEquals("b", state.current?.notebook?.id)
        state.leave(b)
        assertNull(state.current)
    }

    @Test fun closingPickerClearsHover() {
        val state = EditorNotebookHoverState()
        state.enter(Any(), note("a"))
        state.clear()
        assertNull(state.current)
    }
}
