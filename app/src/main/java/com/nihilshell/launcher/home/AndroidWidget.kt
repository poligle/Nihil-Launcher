package com.nihilshell.launcher.home

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.os.Bundle
import android.util.SizeF
import android.util.SparseIntArray
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import com.nihilshell.launcher.R
import com.nihilshell.launcher.core.IconStyle
import com.nihilshell.launcher.core.Prefs
import com.nihilshell.launcher.ui.KeyButton
import com.nihilshell.launcher.ui.MATCH
import com.nihilshell.launcher.ui.Nihil
import com.nihilshell.launcher.ui.WRAP
import com.nihilshell.launcher.ui.dp

/**
 * Another app's widget, as Android hands it over: drawn by that app, at the size of its box, in NIHIL's greys
 * where it follows Android's colours and grey all over where the icons are. A long press on it arranges the
 * home, as on NIHIL's own. One whose id no longer holds (after moving phones) says so and can be added again.
 */
class AndroidWidget(context: Context, name: String, private val host: Host) : Widget(context, name) {
    private var id = -1
    private var hosted: AppWidgetHostView? = null
    private val missing = KeyButton(context, context.getString(R.string.android_again)).apply {
        visibility = View.GONE
        setOnClickListener { host.addWidget() }
    }

    override val view: FrameLayout = object : FrameLayout(context) {
        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            sized(w, h)
        }
    }.apply {
        addView(missing, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER))
    }

    override fun bind(opts: Map<String, Any>) {
        val wanted = (opts["id"] as? Long)?.toInt() ?: -1
        if (wanted == id && hosted != null) return
        id = wanted
        hosted?.let { view.removeView(it) }
        hosted = null
        val info = if (id >= 0) AppWidgetManager.getInstance(context).getAppWidgetInfo(id) else null
        if (info == null) {
            missing.visibility = View.VISIBLE
            view.background = com.nihilshell.launcher.ui.rounded(Nihil.VOID, context.dp(Nihil.Radius.DRAWER), context.dp(1), Nihil.LINE)
            return
        }
        missing.visibility = View.GONE
        view.background = null
        val made = runCatching { AndroidWidgets.host(context).createView(context, id, info) }.getOrNull() ?: return
        made.setPadding(0, 0, 0, 0)
        runCatching { made.setColorResources(AndroidWidgets.greys()) }
        if (Prefs.get(context).iconStyle != IconStyle.COLOR) {
            made.setLayerType(View.LAYER_TYPE_HARDWARE, Paint().apply { colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) }) })
        }
        made.contentDescription = info.loadLabel(context.packageManager)
        view.addView(made, 0, FrameLayout.LayoutParams(MATCH, MATCH))
        hosted = made
        sized(view.width, view.height)
    }

    private fun sized(w: Int, h: Int) {
        val made = hosted ?: return
        if (w <= 0 || h <= 0) return
        val density = context.resources.displayMetrics.density
        val size = SizeF(w / density, h / density)
        runCatching { made.updateAppWidgetSize(Bundle(), listOf(size)) }
    }

    override fun arranging(on: Boolean) {
        missing.isEnabled = !on
        // While arranging, the other app's widget takes no touch: NIHIL moves it.
        hosted?.descendantFocusability = if (on) FrameLayout.FOCUS_BLOCK_DESCENDANTS else FrameLayout.FOCUS_AFTER_DESCENDANTS
    }

    // In the arranging, a tap: its own settings, where the app offers them again.
    override fun options(): Boolean {
        val info = if (id >= 0) AppWidgetManager.getInstance(context).getAppWidgetInfo(id) else null
        if (info?.configure == null || (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE) == 0) return false
        host.configureWidget(id)
        return true
    }
}

/** What the home's Android widgets share: one host, NIHIL's greys for their colours, and the catalog's tiles. */
object AndroidWidgets {
    const val HOST_ID = 0x4E48

    @Volatile
    private var host: AppWidgetHost? = null

    fun host(context: Context): AppWidgetHost =
        host ?: synchronized(this) { host ?: AppWidgetHost(context.applicationContext, HOST_ID).also { host = it } }

    /**
     * Android's own colours for widgets that follow them (Material You), as NIHIL's greys: every tone of
     * every palette as the grey of its lightness.
     */
    fun greys(): SparseIntArray {
        val out = SparseIntArray()
        val tones = intArrayOf(0, 10, 50, 100, 200, 300, 400, 500, 600, 700, 800, 900, 1000)
        val palettes = listOf("accent1", "accent2", "accent3", "neutral1", "neutral2")
        for (palette in palettes) for (tone in tones) {
            val id = runCatching { android.R.color::class.java.getField("system_${palette}_$tone").getInt(null) }.getOrNull() ?: continue
            val v = (255 * (1 - tone / 1000f)).toInt().coerceIn(0, 255)
            out.put(id, android.graphics.Color.rgb(v, v, v))
        }
        return out
    }

    /** Every widget every app offers in the phone's own profile, by app, as the catalog's tiles. */
    fun tiles(context: Context, pick: (AppWidgetProviderInfo) -> Unit): List<Pair<String, List<Catalog.Tile>>> {
        val pm = context.packageManager
        val grey = Prefs.get(context).iconStyle != IconStyle.COLOR
        val providers = runCatching { AppWidgetManager.getInstance(context).getInstalledProvidersForProfile(null) }.getOrDefault(emptyList())
        val density = context.resources.displayMetrics.densityDpi
        return providers.groupBy { it.provider.packageName }.mapNotNull { (pkg, infos) ->
            val app = runCatching {
                @Suppress("DEPRECATION")
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault(pkg)
            val tiles = infos.map { info ->
                val label = info.loadLabel(pm)
                val picture = ImageView(context).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    setImageDrawable(runCatching { info.loadPreviewImage(context, density) ?: info.loadIcon(context, density) }.getOrNull())
                    if (grey) colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
                }
                Catalog.Tile(label, picture, on = false) { pick(info) }
            }
            app to tiles
        }.sortedBy { it.first.lowercase() }
    }
}
