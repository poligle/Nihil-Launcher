package com.nihilshell.launcher.core

import android.view.KeyEvent

/** What a key does when no view takes it. */
object Keys {
    enum class Does { NOTHING, DRAWER, TYPE, MENU, PREVIOUS, NEXT }

    /** Esc on its own: Back, whatever the keyboard's map says. With Ctrl or Meta it is the system's. */
    fun escape(keyCode: Int, shortcut: Boolean): Boolean = keyCode == KeyEvent.KEYCODE_ESCAPE && !shortcut

    /**
     * On the home screen: the drawer from its keys, or from the first letter typed into its search; the
     * pages by Page Up and Page Down, or Ctrl and the arrows.
     */
    fun onHome(keyCode: Int, char: Int, shortcut: Boolean, drawerOpen: Boolean): Does = when {
        keyCode == KeyEvent.KEYCODE_SEARCH || keyCode == KeyEvent.KEYCODE_ALL_APPS -> Does.DRAWER
        keyCode == KeyEvent.KEYCODE_MENU -> if (drawerOpen) Does.NOTHING else Does.MENU
        drawerOpen -> if (!shortcut && printable(char)) Does.TYPE else Does.NOTHING
        keyCode == KeyEvent.KEYCODE_PAGE_UP || (shortcut && keyCode == KeyEvent.KEYCODE_DPAD_LEFT) -> Does.PREVIOUS
        keyCode == KeyEvent.KEYCODE_PAGE_DOWN || (shortcut && keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) -> Does.NEXT
        !shortcut && printable(char) -> Does.TYPE
        else -> Does.NOTHING
    }

    fun printable(char: Int): Boolean =
        char > 0 && !Character.isWhitespace(char) && !Character.isISOControl(char) && Character.getType(char) != Character.PRIVATE_USE.toInt()
}
