package com.nihilshell.launcher.privileged

import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.telephony.TelephonyManager
import com.nihilshell.launcher.core.Bars
import com.nihilshell.launcher.core.Prefs
import com.nihilshell.launcher.privileged.Switches.Kind
import com.nihilshell.launcher.privileged.Switches.Way
import com.nihilshell.launcher.system.Access
import com.nihilshell.launcher.system.GlyphListener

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
        if (usageWanted(context)) wanted += Commands.allowUsage(context.packageName)
        return wanted
    }

    // The screen time widget is on the home and Android hasn't given its access.
    @Suppress("DEPRECATION")
    private fun usageWanted(context: Context): Boolean {
        val on = runCatching { com.nihilshell.launcher.home.HomeStore.get(context).state.on.contains("usage") }.getOrDefault(false)
        if (!on) return false
        val ops = context.getSystemService(android.app.AppOpsManager::class.java) ?: return false
        return ops.unsafeCheckOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), context.packageName) != android.app.AppOpsManager.MODE_ALLOWED
    }

    /** Shizuku can grant what NIHIL is still missing. */
    fun canGrant(context: Context) = shell && wanted(context).isNotEmpty()

    fun grant(context: Context, done: (Boolean) -> Unit) {
        val wanted = wanted(context)
        if (!shell || wanted.isEmpty()) return done(false)
        Shizuku.runAll(wanted, done)
    }

    /** From the Accessibility switch alone: NIHIL turns its own service on or off, when it may write secure settings. */
    fun lockService(context: Context, on: Boolean): Boolean = Secure.granted(context) && Secure.lockService(context, on)

    /** Force stop, and pause where [Commands.offer] says, for an app of the main profile that isn't on the list NIHIL never touches. */
    fun canAct(context: Context, packageName: String, personal: Boolean) =
        shell && personal && Commands.actable(packageName, Shizuku.managers(context))

    fun forceStop(context: Context, packageName: String, done: (Boolean) -> Unit) =
        Shizuku.run(Commands.forceStop(packageName, Shizuku.managers(context))) { done(it?.ok == true) }

    /** [done] gets the state Android says the app is in after the command, null when it says none. */
    fun pause(context: Context, packageName: String, on: Boolean, done: (Boolean?) -> Unit) =
        Shizuku.run(Commands.pause(packageName, on, Shizuku.managers(context))) { done(if (it?.ok == true) Commands.suspended(it.out, packageName) else null) }

    /** Hides or shows the status bar in every window; [done] says whether Android took it. */
    fun statusBar(context: Context, hidden: Boolean, done: (Boolean) -> Unit = {}) {
        if (!shell) return done(false)
        val prefs = Prefs.get(context)
        Shizuku.run(Commands.statusBar(hidden)) {
            val ok = it?.ok == true
            if (ok) prefs.statusBarSent = hidden
            done(ok)
        }
    }

    private fun sync(context: Context) {
        val prefs = Prefs.get(context)
        when (Bars.send(prefs.statusBar, prefs.statusBarSent, shell)) {
            Bars.Send.HIDE -> statusBar(context, true)
            Bars.Send.SHOW -> statusBar(context, false)
            Bars.Send.NOTHING -> Unit
        }
    }

    /** From the process's start: as soon as Shizuku hands over its binder, the status bar is as it was left. */
    fun watch(context: Context) {
        val app = context.applicationContext
        Shizuku.listen { if (it == Shizuku.State.ALLOWED) sync(app) }
    }

    fun way(context: Context, kind: Kind): Way =
        Switches.way(kind, Switches.Have(shell, Secure.granted(context), GlyphListener.bound))

    /** Whether [kind] is on, from Android's public APIs: no command runs to know it. */
    fun on(context: Context, kind: Kind): Boolean? = runCatching {
        when (kind) {
            Kind.WIFI -> context.getSystemService(WifiManager::class.java)?.isWifiEnabled
            Kind.BLUETOOTH -> context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled
            Kind.DATA -> if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) {
                null
            } else {
                context.getSystemService(TelephonyManager::class.java)?.isDataEnabled
            }
            Kind.AIRPLANE -> Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
            Kind.DARK -> context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            Kind.LOCATION -> context.getSystemService(LocationManager::class.java)?.isLocationEnabled
            Kind.SAVER -> context.getSystemService(PowerManager::class.java)?.isPowerSaveMode
            Kind.GREY -> Secure.grey(context)
            Kind.DND -> context.getSystemService(NotificationManager::class.java)?.currentInterruptionFilter?.let {
                it != NotificationManager.INTERRUPTION_FILTER_ALL && it != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
            }
        }
    }.getOrNull()

    /** Switches [kind] in place; false when this phone has no way to, and [done] won't come. */
    fun toggle(context: Context, kind: Kind, done: (Boolean) -> Unit): Boolean {
        val now = on(context, kind) ?: return false
        return set(context, kind, !now, done)
    }

    /** Puts [kind] on or off in place, nothing when it already is; false as for [toggle]. */
    fun set(context: Context, kind: Kind, want: Boolean, done: (Boolean) -> Unit): Boolean {
        val way = way(context, kind)
        if (!Switches.inPlace(way)) return false
        val now = on(context, kind) ?: return false
        if (now == want) {
            done(true)
            return true
        }
        val app = context.applicationContext
        when (way) {
            Way.SECURE -> done(Secure.set(app, kind, want))
            Way.LISTENER -> listened(app, kind, want, done)
            else -> {
                val command = Switches.command(kind, want)
                if (command != null) {
                    Shizuku.run(command) { done(it?.ok == true) }
                } else {
                    Shizuku.runAll(listOf(Commands.grantSecure(app.packageName))) { ok -> done(ok && Secure.set(app, kind, want)) }
                }
            }
        }
        return true
    }

    // From Android 15 a listener's off ends only its own Do not disturb: what Android says after it is the answer.
    private fun listened(app: Context, kind: Kind, want: Boolean, done: (Boolean) -> Unit) {
        if (!GlyphListener.quiet(want)) return done(false)
        if (want || Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return done(true)
        Handler(Looper.getMainLooper()).postDelayed({ done(on(app, kind) == false) }, 300)
    }
}
