package com.nihilshell.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class FocusTest {
    @Test
    fun onTurnsOnlyWhatIsOff() {
        // Do not disturb off, greyscale allowed and off: both on.
        assertEquals(FocusPlan.Steps(dnd = true, grey = true), FocusPlan.on(dnd = false, greyAllowed = true, grey = false))
        // Do not disturb already on (a schedule, say): left alone, so going off won't end it.
        assertEquals(FocusPlan.Steps(dnd = null, grey = true), FocusPlan.on(dnd = true, greyAllowed = true, grey = false))
        // Without write secure settings, no greyscale.
        assertEquals(FocusPlan.Steps(dnd = true, grey = null), FocusPlan.on(dnd = false, greyAllowed = false, grey = false))
        // Greyscale already on: left alone.
        assertEquals(FocusPlan.Steps(dnd = true, grey = null), FocusPlan.on(dnd = false, greyAllowed = true, grey = true))
    }

    @Test
    fun offUndoesOnlyWhatFocusDid() {
        assertEquals(FocusPlan.Steps(dnd = false, grey = false), FocusPlan.off(dndByFocus = true, greyByFocus = true))
        assertEquals(FocusPlan.Steps(dnd = null, grey = false), FocusPlan.off(dndByFocus = false, greyByFocus = true))
        assertEquals(FocusPlan.Steps(dnd = false, grey = null), FocusPlan.off(dndByFocus = true, greyByFocus = false))
        assertEquals(FocusPlan.Steps(dnd = null, grey = null), FocusPlan.off(dndByFocus = false, greyByFocus = false))
    }

    @Test
    fun onAgainKeepsWhatFocusHadTurned() {
        // Focus put greyscale and Do not disturb on; Do not disturb went off from the shade, so
        // Focus reads off. On again: greyscale is still on, and still Focus's to undo.
        val first = FocusPlan.owned(true, FocusPlan.on(dnd = false, greyAllowed = true, grey = false), FocusPlan.Owned(false, false))
        assertEquals(FocusPlan.Owned(dnd = true, grey = true), first)
        val again = FocusPlan.on(dnd = false, greyAllowed = true, grey = true)
        assertEquals(FocusPlan.Owned(dnd = true, grey = true), FocusPlan.owned(true, again, first))
        assertEquals(FocusPlan.Steps(dnd = false, grey = false), FocusPlan.off(dndByFocus = true, greyByFocus = true))
        // A greyscale that was the person's stays theirs.
        assertEquals(FocusPlan.Owned(dnd = true, grey = false), FocusPlan.owned(true, again, FocusPlan.Owned(false, false)))
        // Off, nothing is Focus's any more.
        assertEquals(FocusPlan.Owned(false, false), FocusPlan.owned(false, FocusPlan.off(true, true), first))
    }
}
