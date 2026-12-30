package com.nihilshell.launcher.core

import android.content.Context
import android.provider.Settings
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController
import kotlin.math.max

/**
 * The status bar and the gesture bar in NIHIL's own windows, and the status bar everywhere when
 * Shizuku can send Android's own flag. Hidden bars come back with a swipe from their edge, and
 * what NIHIL draws still keeps clear of the camera and of where the gestures start.
 */
object Bars {
    const val SHOWN = 0
    const val HIDDEN = 1
    const val EVERYWHERE = 2

    /** `Settings.Secure.navigation_mode`: 0 three buttons, 1 two, 2 gestures. */
    private const val GESTURES = 2

    /** What to send Android about the status bar once Shizuku can be asked. */
    enum class Send { NOTHING, HIDE, SHOW }

    fun hides(level: Int) = level >= HIDDEN

    fun gestural(mode: Int) = mode == GESTURES

    /**
     * Hide is sent each time, because Android forgets it at a restart; show is sent once, only
     * when NIHIL had hidden it, so it never clears what another app asked for.
     */
    fun send(level: Int, sent: Boolean, shell: Boolean): Send = when {
        !shell -> Send.NOTHING
        level == EVERYWHERE -> Send.HIDE
        sent -> Send.SHOW
        else -> Send.NOTHING
    }

    /** Whether this phone is on gestures: with buttons there is no bar to take away. */
    fun gestures(context: Context): Boolean =
        gestural(Settings.Secure.getInt(context.contentResolver, "navigation_mode", -1))

    private fun pill(context: Context) = Prefs.get(context).gestureBarHidden && gestures(context)

    /** From a window's `onCreate` and `onResume`: the bars as the preferences say. */
    fun apply(window: Window, context: Context) {
        // Through the decor view, which makes itself when asked for: before setContentView the window has
        // none yet, and window.insetsController throws instead of saying null.
        val controller = window.decorView.windowInsetsController ?: return
        val prefs = Prefs.get(context)
        controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (hides(prefs.statusBar)) controller.hide(WindowInsets.Type.statusBars()) else controller.show(WindowInsets.Type.statusBars())
        if (pill(context)) controller.hide(WindowInsets.Type.navigationBars()) else controller.show(WindowInsets.Type.navigationBars())
    }

    /** The bottom edge for [base], kept above the home gesture's area while its bar is hidden. */
    fun bottom(context: Context, insets: WindowInsets, base: Int): Int =
        if (pill(context)) max(base, insets.getInsets(WindowInsets.Type.systemGestures()).bottom) else base
}
