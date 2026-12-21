package com.nihilshell.launcher.privileged

/** Every command NIHIL runs as the shell, as the argv the server hands to Runtime.exec: no shell parses it. */
object Commands {
    const val SECURE = "android.permission.WRITE_SECURE_SETTINGS"

    private val PACKAGE = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")
    // Never stopped or paused from NIHIL: itself, Shizuku and what starts it again, and what the phone needs to stay a phone.
    private val NEVER = setOf(
        "com.nihilshell.launcher", "com.android.shell", "android", "com.android.systemui",
        "com.android.settings", "com.android.phone", "com.android.packageinstaller", "com.google.android.packageinstaller",
        "com.topjohnwu.magisk", "me.weishu.kernelsu", "me.bmax.apatch",
    ) + Managers.KNOWN
    private val COMPONENT = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+/[A-Za-z0-9_.$]+$")

    fun wifi(on: Boolean) = arrayOf("cmd", "wifi", "set-wifi-enabled", if (on) "enabled" else "disabled")
    fun bluetooth(on: Boolean) = arrayOf("svc", "bluetooth", if (on) "enable" else "disable")
    fun data(on: Boolean) = arrayOf("svc", "data", if (on) "enable" else "disable")
    fun airplane(on: Boolean) = arrayOf("cmd", "connectivity", "airplane-mode", if (on) "enable" else "disable")
    fun dark(on: Boolean) = arrayOf("cmd", "uimode", "night", if (on) "yes" else "no")
    fun location(on: Boolean) = arrayOf("cmd", "location", "set-location-enabled", on.toString())
    fun saver(on: Boolean) = arrayOf("cmd", "power", "set-mode", if (on) "1" else "0")
    fun dnd(on: Boolean) = arrayOf("cmd", "notification", "set_dnd", if (on) "priority" else "off")

    /**
     * Android's own flags for the status bar, which keep until they are cleared or the phone restarts: its icons,
     * the clock and the notification icons off, or all of them back. Never the expansion, home or recents flags.
     */
    fun statusBar(hidden: Boolean) =
        if (hidden) arrayOf("cmd", "statusbar", "send-disable-flag", "system-icons", "clock", "notification-icons")
        else arrayOf("cmd", "statusbar", "send-disable-flag", "none")

    fun grantSecure(pkg: String) = arrayOf("pm", "grant", checked(pkg), SECURE)

    /** Usage access, for the screen time widget: an app op, not a permission pm can grant. */
    fun allowUsage(pkg: String) = arrayOf("appops", "set", checked(pkg), "GET_USAGE_STATS", "allow")

    fun allowListener(component: String) =
        arrayOf("cmd", "notification", "allow_listener", component.also { require(COMPONENT.matches(it)) { "not a component: $it" } })

    fun forceStop(pkg: String, managers: Collection<String> = emptyList()) =
        arrayOf("am", "force-stop", "--user", "current", acted(pkg, managers))

    fun pause(pkg: String, on: Boolean, managers: Collection<String> = emptyList()) =
        arrayOf("pm", if (on) "suspend" else "unsuspend", "--user", "current", acted(pkg, managers))

    fun valid(pkg: String) = PACKAGE.matches(pkg)

    /** [managers] are the Shizuku managers installed, the owner of its permission among them: never touched either. */
    fun actable(pkg: String, managers: Collection<String> = emptyList()) = valid(pkg) && pkg !in NEVER && pkg !in managers

    enum class Offer { PAUSE, RESUME, NONE }

    /** Pause only for an app that isn't the system's, Resume only for one NIHIL paused itself. */
    fun offer(system: Boolean, suspended: Boolean, ours: Boolean): Offer = when {
        suspended -> if (ours) Offer.RESUME else Offer.NONE
        system -> Offer.NONE
        else -> Offer.PAUSE
    }

    private fun checked(pkg: String) = pkg.also { require(valid(it)) { "not a package: $it" } }

    private fun acted(pkg: String, managers: Collection<String>) = pkg.also { require(actable(it, managers)) { "not to be touched: $it" } }

    /** What `pm suspend` and `unsuspend` say: "Package p new suspended state: true". */
    fun suspended(output: String, pkg: String): Boolean? =
        Regex("^Package \\Q$pkg\\E new suspended state: (true|false)\\b", RegexOption.MULTILINE)
            .find(output)?.groupValues?.get(1)?.toBooleanStrictOrNull()
}
