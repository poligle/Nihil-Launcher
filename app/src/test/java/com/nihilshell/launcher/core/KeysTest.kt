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
    fun menuOnlyOnTheHomeScreen() {
        assertEquals(Keys.Does.MENU, Keys.onHome(KeyEvent.KEYCODE_MENU, 0, shortcut = false, drawerOpen = false))
        assertEquals(Keys.Does.NOTHING, Keys.onHome(KeyEvent.KEYCODE_MENU, 0, shortcut = false, drawerOpen = true))
    }
}
