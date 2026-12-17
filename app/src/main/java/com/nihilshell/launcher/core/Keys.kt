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

    /** What a key does while the home is arranged, as Enter and Esc do on the desktop. */
    enum class Edit { NOTHING, NEXT, PREVIOUS, LEFT, RIGHT, UP, DOWN, WIDER, NARROWER, TALLER, SHORTER, PAGE_PREVIOUS, PAGE_NEXT, REMOVE, APPLY, DISCARD, PRESS }

    /**
     * Arranging: Tab goes through what's on the page and then the keys under it, and so do the arrows until
     * one thing is chosen; then the arrows move it, with Shift they size it, with Ctrl they take it to the
     * page beside. Delete takes it away, Enter keeps all of it and Esc puts back what was. [onKey], the ring
     * is on one of the keys: Enter or Space press it, and the arrows go on to the next.
     */
    fun onArranging(keyCode: Int, shift: Boolean, ctrl: Boolean, chosen: Boolean, onKey: Boolean = false): Edit = when {
        onKey && keyCode in PRESSES -> Edit.PRESS
        else -> arranging(keyCode, shift, ctrl, chosen && !onKey)
    }

    private val PRESSES = setOf(KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_DPAD_CENTER)

    private fun arranging(keyCode: Int, shift: Boolean, ctrl: Boolean, chosen: Boolean): Edit = when (keyCode) {
        KeyEvent.KEYCODE_TAB -> if (shift) Edit.PREVIOUS else Edit.NEXT
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> Edit.APPLY
        KeyEvent.KEYCODE_ESCAPE -> Edit.DISCARD
        KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_FORWARD_DEL -> if (chosen) Edit.REMOVE else Edit.NOTHING
        KeyEvent.KEYCODE_PAGE_UP -> Edit.PAGE_PREVIOUS
        KeyEvent.KEYCODE_PAGE_DOWN -> Edit.PAGE_NEXT
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
            val forward = keyCode == KeyEvent.KEYCODE_DPAD_RIGHT || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
            val across = keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
            when {
                ctrl && across -> if (forward) Edit.PAGE_NEXT else Edit.PAGE_PREVIOUS
                !chosen -> if (forward) Edit.NEXT else Edit.PREVIOUS
                shift && across -> if (forward) Edit.WIDER else Edit.NARROWER
                shift -> if (forward) Edit.TALLER else Edit.SHORTER
                else -> when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> Edit.LEFT
                    KeyEvent.KEYCODE_DPAD_RIGHT -> Edit.RIGHT
                    KeyEvent.KEYCODE_DPAD_UP -> Edit.UP
                    else -> Edit.DOWN
                }
            }
        }
        else -> Edit.NOTHING
    }

    fun printable(char: Int): Boolean =
        char > 0 && !Character.isWhitespace(char) && !Character.isISOControl(char) && Character.getType(char) != Character.PRIVATE_USE.toInt()
}
