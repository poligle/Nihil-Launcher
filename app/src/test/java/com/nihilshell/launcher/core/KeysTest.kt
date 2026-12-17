package com.nihilshell.launcher.core

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeysTest {
    @Test
    fun escapeAloneIsBack() {
        assertTrue(Keys.escape(KeyEvent.KEYCODE_ESCAPE, shortcut = false))
        assertFalse(Keys.escape(KeyEvent.KEYCODE_ESCAPE, shortcut = true))
        assertFalse(Keys.escape(KeyEvent.KEYCODE_BACK, shortcut = false))
    }

    @Test
    fun drawerKeysOpenIt() {
        assertEquals(Keys.Does.DRAWER, Keys.onHome(KeyEvent.KEYCODE_SEARCH, 0, shortcut = false, drawerOpen = false))
        assertEquals(Keys.Does.DRAWER, Keys.onHome(KeyEvent.KEYCODE_ALL_APPS, 0, shortcut = true, drawerOpen = false))
    }

    @Test
    fun aLetterIsTypedIntoTheSearch() {
        assertEquals(Keys.Does.TYPE, Keys.onHome(KeyEvent.KEYCODE_A, 'a'.code, shortcut = false, drawerOpen = false))
        assertEquals(Keys.Does.TYPE, Keys.onHome(KeyEvent.KEYCODE_N, 'ñ'.code, shortcut = false, drawerOpen = true))
        assertEquals(Keys.Does.TYPE, Keys.onHome(KeyEvent.KEYCODE_EQUALS, '='.code, shortcut = false, drawerOpen = false))
        assertEquals(Keys.Does.NOTHING, Keys.onHome(KeyEvent.KEYCODE_A, 'a'.code, shortcut = true, drawerOpen = false))
    }

    @Test
    fun whatPrintsNothingDoesNothing() {
        assertEquals(Keys.Does.NOTHING, Keys.onHome(KeyEvent.KEYCODE_SPACE, ' '.code, shortcut = false, drawerOpen = false))
        assertEquals(Keys.Does.NOTHING, Keys.onHome(KeyEvent.KEYCODE_TAB, '\t'.code, shortcut = false, drawerOpen = false))
        assertEquals(Keys.Does.NOTHING, Keys.onHome(KeyEvent.KEYCODE_ESCAPE, 0, shortcut = false, drawerOpen = false))
        assertEquals(Keys.Does.NOTHING, Keys.onHome(KeyEvent.KEYCODE_DPAD_DOWN, 0, shortcut = false, drawerOpen = false))
        assertFalse(Keys.printable(0xE000))
        assertFalse(Keys.printable(0x1B))
    }

    @Test
    fun pagesByPageUpAndDownOrCtrlAndTheArrows() {
        assertEquals(Keys.Does.PREVIOUS, Keys.onHome(KeyEvent.KEYCODE_PAGE_UP, 0, shortcut = false, drawerOpen = false))
        assertEquals(Keys.Does.NEXT, Keys.onHome(KeyEvent.KEYCODE_PAGE_DOWN, 0, shortcut = false, drawerOpen = false))
        assertEquals(Keys.Does.PREVIOUS, Keys.onHome(KeyEvent.KEYCODE_DPAD_LEFT, 0, shortcut = true, drawerOpen = false))
        assertEquals(Keys.Does.NEXT, Keys.onHome(KeyEvent.KEYCODE_DPAD_RIGHT, 0, shortcut = true, drawerOpen = false))
        // The arrows alone go through what can be used; in the drawer, the keys are the drawer's.
        assertEquals(Keys.Does.NOTHING, Keys.onHome(KeyEvent.KEYCODE_DPAD_RIGHT, 0, shortcut = false, drawerOpen = false))
        assertEquals(Keys.Does.NOTHING, Keys.onHome(KeyEvent.KEYCODE_PAGE_DOWN, 0, shortcut = false, drawerOpen = true))
        assertEquals(Keys.Does.NOTHING, Keys.onHome(KeyEvent.KEYCODE_DPAD_LEFT, 0, shortcut = true, drawerOpen = true))
    }

    @Test
    fun arrangingTheKeysGoThroughMoveAndSize() {
        fun k(code: Int, shift: Boolean = false, ctrl: Boolean = false, chosen: Boolean = true) = Keys.onArranging(code, shift, ctrl, chosen)
        assertEquals(Keys.Edit.NEXT, k(KeyEvent.KEYCODE_TAB))
        assertEquals(Keys.Edit.PREVIOUS, k(KeyEvent.KEYCODE_TAB, shift = true))
        // Nothing chosen: the arrows go through what's there, as Tab does.
        assertEquals(Keys.Edit.NEXT, k(KeyEvent.KEYCODE_DPAD_DOWN, chosen = false))
        assertEquals(Keys.Edit.PREVIOUS, k(KeyEvent.KEYCODE_DPAD_LEFT, chosen = false))
        // Chosen: they move it; with Shift they size it, with Ctrl they take it to the next page.
        assertEquals(Keys.Edit.LEFT, k(KeyEvent.KEYCODE_DPAD_LEFT))
        assertEquals(Keys.Edit.RIGHT, k(KeyEvent.KEYCODE_DPAD_RIGHT))
        assertEquals(Keys.Edit.UP, k(KeyEvent.KEYCODE_DPAD_UP))
        assertEquals(Keys.Edit.DOWN, k(KeyEvent.KEYCODE_DPAD_DOWN))
        assertEquals(Keys.Edit.WIDER, k(KeyEvent.KEYCODE_DPAD_RIGHT, shift = true))
        assertEquals(Keys.Edit.NARROWER, k(KeyEvent.KEYCODE_DPAD_LEFT, shift = true))
        assertEquals(Keys.Edit.TALLER, k(KeyEvent.KEYCODE_DPAD_DOWN, shift = true))
        assertEquals(Keys.Edit.SHORTER, k(KeyEvent.KEYCODE_DPAD_UP, shift = true))
        assertEquals(Keys.Edit.PAGE_NEXT, k(KeyEvent.KEYCODE_DPAD_RIGHT, ctrl = true))
        assertEquals(Keys.Edit.PAGE_PREVIOUS, k(KeyEvent.KEYCODE_DPAD_LEFT, ctrl = true, chosen = false))
        assertEquals(Keys.Edit.PAGE_NEXT, k(KeyEvent.KEYCODE_PAGE_DOWN))
        // Delete takes the chosen one away; Enter keeps, Esc puts back.
        assertEquals(Keys.Edit.REMOVE, k(KeyEvent.KEYCODE_FORWARD_DEL))
        assertEquals(Keys.Edit.REMOVE, k(KeyEvent.KEYCODE_DEL))
        assertEquals(Keys.Edit.NOTHING, k(KeyEvent.KEYCODE_DEL, chosen = false))
        assertEquals(Keys.Edit.APPLY, k(KeyEvent.KEYCODE_ENTER))
        assertEquals(Keys.Edit.DISCARD, k(KeyEvent.KEYCODE_ESCAPE))
        assertEquals(Keys.Edit.NOTHING, k(KeyEvent.KEYCODE_A))
    }

    @Test
    fun arrangingTheRingGoesOnToTheKeysAndPressesThem() {
        fun key(code: Int, shift: Boolean = false, ctrl: Boolean = false) = Keys.onArranging(code, shift, ctrl, chosen = true, onKey = true)
        // On +, the cross or ✓: Enter and Space press it, Tab and the arrows go on, as with nothing chosen.
        assertEquals(Keys.Edit.PRESS, key(KeyEvent.KEYCODE_ENTER))
        assertEquals(Keys.Edit.PRESS, key(KeyEvent.KEYCODE_NUMPAD_ENTER))
        assertEquals(Keys.Edit.PRESS, key(KeyEvent.KEYCODE_SPACE))
        assertEquals(Keys.Edit.PRESS, key(KeyEvent.KEYCODE_DPAD_CENTER))
        assertEquals(Keys.Edit.NEXT, key(KeyEvent.KEYCODE_TAB))
        assertEquals(Keys.Edit.PREVIOUS, key(KeyEvent.KEYCODE_TAB, shift = true))
        assertEquals(Keys.Edit.NEXT, key(KeyEvent.KEYCODE_DPAD_RIGHT))
        assertEquals(Keys.Edit.PREVIOUS, key(KeyEvent.KEYCODE_DPAD_UP))
        assertEquals(Keys.Edit.PREVIOUS, key(KeyEvent.KEYCODE_DPAD_LEFT, shift = true))
        assertEquals(Keys.Edit.NOTHING, key(KeyEvent.KEYCODE_DEL))
        assertEquals(Keys.Edit.DISCARD, key(KeyEvent.KEYCODE_ESCAPE))
        assertEquals(Keys.Edit.PAGE_NEXT, key(KeyEvent.KEYCODE_PAGE_DOWN))
        // Off the keys, Space does nothing and Enter keeps it all, as before.
        assertEquals(Keys.Edit.NOTHING, Keys.onArranging(KeyEvent.KEYCODE_SPACE, false, false, chosen = true))
        assertEquals(Keys.Edit.APPLY, Keys.onArranging(KeyEvent.KEYCODE_ENTER, false, false, chosen = false))
    }

    @Test
    fun menuOnlyOnTheHomeScreen() {
        assertEquals(Keys.Does.MENU, Keys.onHome(KeyEvent.KEYCODE_MENU, 0, shortcut = false, drawerOpen = false))
        assertEquals(Keys.Does.NOTHING, Keys.onHome(KeyEvent.KEYCODE_MENU, 0, shortcut = false, drawerOpen = true))
    }
}
