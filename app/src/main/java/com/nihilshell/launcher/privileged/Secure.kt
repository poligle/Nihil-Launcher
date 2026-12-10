package com.nihilshell.launcher.privileged

import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import com.nihilshell.launcher.core.Prefs
import com.nihilshell.launcher.system.LockService

/** WRITE_SECURE_SETTINGS, granted once by adb or Shizuku: it lasts until NIHIL is uninstalled. */
object Secure {
    private const val LOW_POWER = "low_power"

    fun granted(context: Context) = context.checkSelfPermission(Commands.SECURE) == PackageManager.PERMISSION_GRANTED

    /** NIHIL's own accessibility service, added to those on or taken out, the others left as they are. */
    fun lockService(context: Context, on: Boolean): Boolean = runCatching {
        val cr = context.contentResolver
        val service = ComponentName(context, LockService::class.java).flattenToString()
        val current = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        if (on) {
            Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, SecureList.with(current, service)) &&
                Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        } else {
            !SecureList.has(current, service) ||
                Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, SecureList.without(current, service))
        }
    }.getOrDefault(false)

    fun grey(context: Context): Boolean? = runCatching {
        val cr = context.contentResolver
        Switches.grey(Settings.Secure.getInt(cr, Switches.DALTONIZER_ENABLED, 0), Settings.Secure.getInt(cr, Switches.DALTONIZER, -1))
    }.getOrNull()

    /** Writes what [kind] needs; false when Android didn't take it. */
    fun set(context: Context, kind: Switches.Kind, on: Boolean): Boolean = runCatching {
        val cr = context.contentResolver
        when (kind) {
            Switches.Kind.LOCATION ->
                @Suppress("DEPRECATION")
                Settings.Secure.putInt(cr, Settings.Secure.LOCATION_MODE, if (on) Settings.Secure.LOCATION_MODE_HIGH_ACCURACY else Settings.Secure.LOCATION_MODE_OFF)
            Switches.Kind.SAVER -> Settings.Global.putInt(cr, LOW_POWER, if (on) 1 else 0)
            Switches.Kind.GREY -> setGrey(cr, Prefs.get(context), on)
            else -> false
        }
    }.getOrDefault(false)

    private fun setGrey(cr: ContentResolver, prefs: Prefs, on: Boolean): Boolean {
        val enabled = Settings.Secure.getInt(cr, Switches.DALTONIZER_ENABLED, 0)
        val mode = Settings.Secure.getString(cr, Switches.DALTONIZER)?.toIntOrNull()
        if (on) {
            if (Switches.grey(enabled, mode ?: -1)) return true
            prefs.colourBefore = Switches.before(enabled, mode)
            return Settings.Secure.putInt(cr, Switches.DALTONIZER, Switches.MONOCHROMACY) &&
                Settings.Secure.putInt(cr, Switches.DALTONIZER_ENABLED, 1)
        }
        val back = Switches.after(prefs.colourBefore)
        prefs.colourBefore = null
        val modeBack = when {
            back.leaveMode -> true
            back.mode == null -> Settings.Secure.putString(cr, Switches.DALTONIZER, null)
            else -> Settings.Secure.putInt(cr, Switches.DALTONIZER, back.mode)
        }
        return Settings.Secure.putInt(cr, Switches.DALTONIZER_ENABLED, back.enabled) && modeBack
    }
}
