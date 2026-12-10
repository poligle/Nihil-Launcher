package com.nihilshell.launcher.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Typeface
import android.util.TypedValue

// The desktop's tokens (nihil-shell/theme/nihil.nix), one pixel of the shell to one dp (text in sp).
object Nihil {
    const val VOID = 0xFF000000.toInt()
    const val SURFACE = 0xFF0E0E0E.toInt()
    const val RAISED = 0xFF1A1A1A.toInt()
    const val LINE = 0xFF2A2A2A.toInt()
    const val OFF = 0xFF333333.toInt()
    const val FAINT = 0xFF5E5E5E.toInt()
    const val MUTED = 0xFF858585.toInt()
    const val DIM = 0xFFA3A3A3.toInt()
    const val CODE = 0xFFE6E6E6.toInt()
    const val INK = 0xFFF2F2F2.toInt()
    const val SIGNAL = 0xFFD71921.toInt()
    const val SCRIM = 0x99000000.toInt()

    object Text {
        const val LABEL = 11f
        const val CAPTION = 12f
        const val SMALL = 13f
        const val BODY = 14f
        const val LARGE = 16f
        const val HEADING = 22f
        const val DISPLAY = 28f
    }

    object Dots {
        const val SMALL = 20f
        const val TITLE = 34f
        const val LARGE = 56f
    }

    object Radius {
        const val SMALL = 6f
        const val CONTROL = 8f
        const val ROW = 10f
        const val CARD = 14f
        const val DRAWER = 22f
    }

    object Space {
        const val ROW_PADDING = 16
        const val FIELD_PADDING = 12
        const val GRID_GAP = 6
        const val DRAWER_PADDING = 24
    }

    const val TOUCH = 48

    const val FAST = 140L
    const val NORMAL = 240L
    const val DRAWER = 320L
    const val SLOW = 480L
    const val PULSE = 600L
    const val DISARM = 3000L

    const val TABLET_DP = 600

    fun reveal(progress: Float): Float = ((progress - 0.55f) / 0.45f).coerceIn(0f, 1f)

    @Volatile
    private var loaded: Fonts? = null

    fun fonts(context: Context): Fonts =
        loaded ?: synchronized(this) { loaded ?: Fonts(context.applicationContext).also { loaded = it } }

    class Fonts(context: Context) {
        val dot: Typeface = load(context, "Doto-Bold.ttf")
        val sans: Typeface = load(context, "SpaceGrotesk-Regular.ttf")
        val sansMedium: Typeface = load(context, "SpaceGrotesk-Medium.ttf")
        val mono: Typeface = load(context, "SpaceMono-Regular.ttf")

        private fun load(context: Context, name: String): Typeface =
            runCatching { Typeface.createFromAsset(context.assets, "fonts/$name") }.getOrDefault(Typeface.DEFAULT)
    }
}

fun Context.dp(value: Float): Float =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)

fun Context.dp(value: Int): Int = (dp(value.toFloat()) + 0.5f).toInt()

val Context.isTablet: Boolean get() = resources.configuration.smallestScreenWidthDp >= Nihil.TABLET_DP

/** An app's name under its icon: on two lines when the text is very large. */
val Context.nameLines: Int get() = if (resources.configuration.fontScale > 1.3f) 2 else 1

/** A keyboard of keys is attached and open: the one on the screen isn't wanted. */
val Context.hasKeys: Boolean
    get() = resources.configuration.run { keyboard != Configuration.KEYBOARD_NOKEYS && hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_NO }
