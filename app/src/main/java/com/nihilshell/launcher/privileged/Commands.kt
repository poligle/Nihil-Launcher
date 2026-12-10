package com.nihilshell.launcher.privileged

/** Every command NIHIL runs as the shell, as the argv the server hands to Runtime.exec: no shell parses it. */
object Commands {
    const val SECURE = "android.permission.WRITE_SECURE_SETTINGS"

    private val PACKAGE = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")
    private val COMPONENT = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+/[A-Za-z0-9_.$]+$")

    fun grantSecure(pkg: String) = arrayOf("pm", "grant", checked(pkg), SECURE)

    fun allowListener(component: String) =
        arrayOf("cmd", "notification", "allow_listener", component.also { require(COMPONENT.matches(it)) { "not a component: $it" } })

    fun valid(pkg: String) = PACKAGE.matches(pkg)

    private fun checked(pkg: String) = pkg.also { require(valid(it)) { "not a package: $it" } }
}
