package com.nihilshell.launcher.privileged

/** Every command NIHIL runs as the shell, as the argv the server hands to Runtime.exec: no shell parses it. */
object Commands {
    const val SECURE = "android.permission.WRITE_SECURE_SETTINGS"

    private val PACKAGE = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")
    private val COMPONENT = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+/[A-Za-z0-9_.$]+$")

    fun wifi(on: Boolean) = arrayOf("cmd", "wifi", "set-wifi-enabled", if (on) "enabled" else "disabled")
    fun bluetooth(on: Boolean) = arrayOf("svc", "bluetooth", if (on) "enable" else "disable")
    fun data(on: Boolean) = arrayOf("svc", "data", if (on) "enable" else "disable")
    fun airplane(on: Boolean) = arrayOf("cmd", "connectivity", "airplane-mode", if (on) "enable" else "disable")
    fun dark(on: Boolean) = arrayOf("cmd", "uimode", "night", if (on) "yes" else "no")
    fun location(on: Boolean) = arrayOf("cmd", "location", "set-location-enabled", on.toString())
    fun saver(on: Boolean) = arrayOf("cmd", "power", "set-mode", if (on) "1" else "0")
    fun dnd(on: Boolean) = arrayOf("cmd", "notification", "set_dnd", if (on) "priority" else "off")

    fun grantSecure(pkg: String) = arrayOf("pm", "grant", checked(pkg), SECURE)

    fun allowListener(component: String) =
        arrayOf("cmd", "notification", "allow_listener", component.also { require(COMPONENT.matches(it)) { "not a component: $it" } })

    fun valid(pkg: String) = PACKAGE.matches(pkg)

    private fun checked(pkg: String) = pkg.also { require(valid(it)) { "not a package: $it" } }
}
