package com.nihilshell.launcher.privileged

/** Which way each switch goes, from what this phone has. */
object Switches {
    enum class Kind { WIFI, BLUETOOTH, DATA, AIRPLANE, DARK, LOCATION, SAVER, GREY, DND }

    enum class Way { SHELL, SECURE, LISTENER, PANEL, NONE }

    data class Have(val shell: Boolean, val secure: Boolean, val listener: Boolean)

    fun way(kind: Kind, have: Have): Way = when (kind) {
        Kind.WIFI, Kind.BLUETOOTH, Kind.DATA, Kind.AIRPLANE, Kind.DARK -> if (have.shell) Way.SHELL else Way.PANEL
        Kind.LOCATION, Kind.SAVER -> when {
            have.secure -> Way.SECURE
            have.shell -> Way.SHELL
            else -> Way.PANEL
        }
        // Through the shell, Shizuku grants write secure settings first.
        Kind.GREY -> when {
            have.secure -> Way.SECURE
            have.shell -> Way.SHELL
            else -> Way.NONE
        }
        Kind.DND -> when {
            have.shell -> Way.SHELL
            have.listener -> Way.LISTENER
            else -> Way.PANEL
        }
    }

    fun inPlace(way: Way) = way == Way.SHELL || way == Way.SECURE || way == Way.LISTENER

    enum class Agreement { MASCULINE, FEMININE, PLURAL }

    /** The Spanish state agrees with the name: «Wi-Fi activado», «Ubicación activada», «Datos móviles activados». */
    fun agreement(kind: Kind) = when (kind) {
        Kind.LOCATION, Kind.GREY -> Agreement.FEMININE
        Kind.DATA -> Agreement.PLURAL
        else -> Agreement.MASCULINE
    }

    fun command(kind: Kind, on: Boolean): Array<String>? = when (kind) {
        Kind.WIFI -> Commands.wifi(on)
        Kind.BLUETOOTH -> Commands.bluetooth(on)
        Kind.DATA -> Commands.data(on)
        Kind.AIRPLANE -> Commands.airplane(on)
        Kind.DARK -> Commands.dark(on)
        Kind.LOCATION -> Commands.location(on)
        Kind.SAVER -> Commands.saver(on)
        Kind.DND -> Commands.dnd(on)
        Kind.GREY -> null
    }

    /** Greyscale is the colour correction's monochromacy; what the person had comes back after. */
    const val DALTONIZER_ENABLED = "accessibility_display_daltonizer_enabled"
    const val DALTONIZER = "accessibility_display_daltonizer"
    const val MONOCHROMACY = 0

    fun grey(enabled: Int, mode: Int) = enabled == 1 && mode == MONOCHROMACY

    /** What to keep before greyscale goes on: "enabled,mode", the mode empty when it was never set. */
    fun before(enabled: Int, mode: Int?) = "$enabled,${mode ?: ""}"

    /** The colour correction to put back; a null mode goes back to the system's default. */
    data class Colour(val enabled: Int, val mode: Int?, val leaveMode: Boolean = false)

    fun after(kept: String?): Colour {
        val parts = kept?.split(',') ?: return Colour(0, null, leaveMode = true)
        val enabled = parts[0].toIntOrNull() ?: return Colour(0, null, leaveMode = true)
        return Colour(enabled, parts.getOrNull(1)?.toIntOrNull())
    }
}
