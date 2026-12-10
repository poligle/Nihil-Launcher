package com.nihilshell.launcher.core

import android.view.KeyEvent

/** What a key does when no view takes it. */
object Keys {
    enum class Does { NOTHING, DRAWER, TYPE, MENU }

    /** Esc on its own: Back, whatever the keyboard's map says. With Ctrl or Meta it is the system's. */
    fun escape(keyCode: Int, shortcut: Boolean): Boolean = keyCode == KeyEvent.KEYCODE_ESCAPE && !shortcut

    /** On the home screen: the drawer from its keys, or from the first letter typed into its search. */
    fun onHome(keyCode: Int, char: Int, shortcut: Boolean, drawerOpen: Boolean): Does = when {
        keyCode == KeyEvent.KEYCODE_SEARCH || keyCode == KeyEvent.KEYCODE_ALL_APPS -> Does.DRAWER
        keyCode == KeyEvent.KEYCODE_MENU -> if (drawerOpen) Does.NOTHING else Does.MENU
        !shortcut && printable(char) -> Does.TYPE
        else -> Does.NOTHING
    }

    fun printable(char: Int): Boolean =
        char > 0 && !Character.isWhitespace(char) && !Character.isISOControl(char) && Character.getType(char) != Character.PRIVATE_USE.toInt()
}
