package com.nihilshell.launcher.privileged

import android.content.Context
import com.nihilshell.launcher.core.Prefs
import com.nihilshell.launcher.system.Access

/** What the rest of NIHIL asks of the privileged side: only this package talks to Shizuku or writes the system's settings. */
object Privileged {
    val shell: Boolean get() = Shizuku.state == Shizuku.State.ALLOWED

    fun secure(context: Context) = Secure.granted(context)

    private fun wanted(context: Context): List<Array<String>> {
        val wanted = ArrayList<Array<String>>()
        if (!Secure.granted(context)) wanted += Commands.grantSecure(context.packageName)
        if (Prefs.get(context).glyph && !Access.hasNotificationAccess(context)) {
            wanted += Commands.allowListener(Access.glyphComponent(context).flattenToString())
        }
        return wanted
    }

    /** Shizuku can grant what NIHIL is still missing. */
    fun canGrant(context: Context) = shell && wanted(context).isNotEmpty()

    fun grant(context: Context, done: (Boolean) -> Unit) {
        val wanted = wanted(context)
        if (!shell || wanted.isEmpty()) return done(false)
        Shizuku.runAll(wanted, done)
    }
}
