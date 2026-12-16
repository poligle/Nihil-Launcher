package com.nihilshell.launcher

import android.app.Activity
import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Outline
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import com.nihilshell.launcher.core.Bars
import com.nihilshell.launcher.core.DotMatrix
import com.nihilshell.launcher.core.DotRender
import com.nihilshell.launcher.core.Prefs
import com.nihilshell.launcher.ui.Glass
import com.nihilshell.launcher.ui.MATCH
import com.nihilshell.launcher.ui.Nihil
import com.nihilshell.launcher.ui.Status
import com.nihilshell.launcher.ui.KeyButton
import com.nihilshell.launcher.ui.LineIcon
import com.nihilshell.launcher.ui.AppMenu
import com.nihilshell.launcher.ui.Choice
import com.nihilshell.launcher.ui.WRAP
import com.nihilshell.launcher.ui.dp
import com.nihilshell.launcher.ui.escape
import com.nihilshell.launcher.ui.isTablet
import com.nihilshell.launcher.ui.llp
import com.nihilshell.launcher.ui.lp
import com.nihilshell.launcher.ui.mono
import com.nihilshell.launcher.ui.rounded
import com.nihilshell.launcher.ui.text
import java.util.concurrent.Executors
import kotlin.math.abs

class WallpaperActivity : Activity() {
    private lateinit var prefs: Prefs
    private lateinit var preview: ImageView
    private lateinit var empty: LinearLayout
    private lateinit var status: Status
    private lateinit var controls: LinearLayout
    private lateinit var dots: Choice
    private lateinit var again: KeyButton
    private lateinit var applyKey: KeyButton
    private var menu: AppMenu? = null

    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var screenW = 0
    private var screenH = 0
    private var cover: Bitmap? = null
    private var result: Bitmap? = null
    private var picked: Uri? = null
    private var generation = 0

    private val pitches by lazy { intArrayOf(dp(5), dp(7), dp(10)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs.get(this)
        @Suppress("DEPRECATION")
        window.setDecorFitsSystemWindows(false)
        window.isNavigationBarContrastEnforced = false
        Bars.apply(window, this)

        val bounds = windowManager.maximumWindowMetrics.bounds
        val (width, height) = DotMatrix.wallpaperSize(bounds.width(), bounds.height(), isTablet)
        screenW = width
        screenH = height

        // Turned, the photo is on one side and what is chosen for it on the other.
        val wide = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val column = LinearLayout(this).apply {
            orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            setBackgroundColor(Nihil.VOID)
        }
        val side = if (wide) LinearLayout(this).apply { orientation = LinearLayout.VERTICAL } else column
        setContentView(column)
        column.setOnApplyWindowInsetsListener { _, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            column.setPadding(bars.left + dp(Nihil.Space.DRAWER_PADDING), bars.top + dp(16), bars.right + dp(Nihil.Space.DRAWER_PADDING), Bars.bottom(this, insets, bars.bottom) + dp(16))
            insets
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(text(getString(R.string.studio_title), Nihil.Text.HEADING, Nihil.INK, Nihil.fonts(this).sans).apply { isAccessibilityHeading = true }, llp(0, WRAP, 1f))
        again = KeyButton(this, getString(R.string.studio_pick)).apply { setOnClickListener { pick() } }
        header.addView(again)
        side.addView(header, llp(MATCH, WRAP))

        val stage = AspectFrame(this, screenW.toFloat() / screenH)
        preview = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            background = rounded(Nihil.VOID, dp(Nihil.Radius.DRAWER), dp(1), Nihil.LINE)
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) =
                    outline.setRoundRect(0, 0, view.width, view.height, dp(Nihil.Radius.DRAWER))
            }
            clipToOutline = true
        }
        stage.addView(preview, lp(MATCH, MATCH))
        empty = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), 0, dp(28), 0)
            addView(KeyButton(this@WallpaperActivity, getString(R.string.studio_pick), accent = true).apply {
                setOnClickListener { pick() }
            }, llp(WRAP, WRAP))
        }
        stage.addView(empty, lp(MATCH, MATCH))
        if (wide) {
            column.addView(stage, llp(0, MATCH, 1f))
            val room = minOf(dp(320), dp(resources.configuration.screenWidthDp) * 45 / 100)
            column.addView(side, llp(room, MATCH).apply { marginStart = dp(24) })
        } else {
            column.addView(stage, llp(MATCH, 0, 1f).apply {
                topMargin = dp(16)
                bottomMargin = dp(16)
            })
        }

        controls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val chosen = pitches.indices.minByOrNull { abs(pitches[it] - prefs.dotPitch) } ?: 1
        dots = Choice(
            this,
            listOf(getString(R.string.dots_fine), getString(R.string.dots_normal), getString(R.string.dots_coarse)),
            chosen,
        ) { index ->
            prefs.dotPitch = pitches[index]
            render()
        }
        controls.addView(labelled(R.string.studio_dots, dots))

        val apply = KeyButton(this, getString(R.string.studio_apply_button), accent = true)
        applyKey = apply
        apply.setOnClickListener {
            menu = AppMenu(this)
            menu?.show(anchor = apply, title = getString(R.string.studio_apply), items = listOf(
                AppMenu.Item(LineIcon.Shape.HOME, getString(R.string.apply_home)) { apply(WallpaperManager.FLAG_SYSTEM) },
                AppMenu.Item(LineIcon.Shape.LOCK, getString(R.string.apply_lock)) { apply(WallpaperManager.FLAG_LOCK) },
                AppMenu.Item(LineIcon.Shape.IMAGE, getString(R.string.apply_both)) {
                    apply(WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
                },
            ))
        }
        controls.addView(apply, llp(WRAP, WRAP).apply { topMargin = dp(16) })
        status = Status(this, color = Nihil.DIM).apply {
            gravity = Gravity.CENTER
            minHeight = dp(18)
        }
        side.addView(controls, llp(MATCH, WRAP).apply { if (wide) topMargin = dp(16) })
        side.addView(status, llp(WRAP, WRAP).apply {
            topMargin = dp(14)
            gravity = Gravity.CENTER_HORIZONTAL
        })
        showControls(false)
        // Turned, split or resized: the photo chosen comes back, and its render with it.
        savedInstanceState?.getString(PICKED)?.let { load(Uri.parse(it)) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        picked?.let { outState.putString(PICKED, it.toString()) }
    }

    override fun onDestroy() {
        menu?.dismiss()
        worker.shutdownNow()
        super.onDestroy()
    }

    private fun labelled(label: Int, control: View): View = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(mono(getString(label)).apply { minWidth = dp(92) }, llp(WRAP, WRAP).apply { marginEnd = dp(12) })
        addView(control, llp(WRAP, WRAP))
    }

    // Nothing to set before there is a photo; while one renders, nothing to apply.
    private fun showControls(on: Boolean) {
        controls.visibility = if (on) View.VISIBLE else View.GONE
        again.visibility = if (on || cover != null) View.VISIBLE else View.GONE
        empty.visibility = if (on || cover != null) View.GONE else View.VISIBLE
    }

    @Suppress("DEPRECATION")
    private fun pick() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Intent(MediaStore.ACTION_PICK_IMAGES)
        } else {
            Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*")
        }
        runCatching { startActivityForResult(intent, PICK) }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode == PICK && resultCode == RESULT_OK && uri != null) load(uri)
    }

    private fun load(uri: Uri) {
        val job = ++generation
        picked = uri
        status.busy(getString(R.string.studio_rendering))
        val resolver = contentResolver
        worker.execute {
            val decoded = runCatching { DotRender.decodeCover(resolver, uri, screenW, screenH) }.getOrNull()
            main.post {
                if (job != generation) return@post
                if (decoded == null) {
                    picked = null
                    status.wrong(getString(R.string.studio_failed))
                    return@post
                }
                cover = decoded
                render()
            }
        }
    }

    private fun render() {
        val photo = cover ?: return
        val job = ++generation
        val pitch = pitches[dots.selected]
        status.busy(getString(R.string.studio_rendering))
        applyKey.isEnabled = false
        worker.execute {
            val bitmap = runCatching { DotRender.render(DotRender.grid(photo, pitch), screenW, screenH) }.getOrNull()
            main.post {
                if (job != generation) return@post
                if (bitmap == null) {
                    status.wrong(getString(R.string.studio_failed))
                    return@post
                }
                result = bitmap
                preview.setImageBitmap(bitmap)
                status.note("")
                applyKey.isEnabled = true
                showControls(true)
            }
        }
    }

    private fun apply(which: Int) {
        val bitmap = result ?: return
        status.busy(getString(R.string.studio_rendering))
        val context: Context = applicationContext
        worker.execute {
            val ok = runCatching {
                val id = WallpaperManager.getInstance(context).setBitmap(bitmap, null, true, which)
                if (which and WallpaperManager.FLAG_SYSTEM != 0) Glass.remember(context, bitmap, id)
            }.isSuccess
            main.post { if (ok) status.note(getString(R.string.studio_done)) else status.wrong(getString(R.string.studio_failed)) }
        }
    }

    private class AspectFrame(context: Context, private val ratio: Float) : FrameLayout(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val maxW = MeasureSpec.getSize(widthMeasureSpec)
            val maxH = MeasureSpec.getSize(heightMeasureSpec)
            var w = maxW
            var h = (w / ratio).toInt()
            if (maxH in 1 until h) {
                h = maxH
                w = (h * ratio).toInt()
            }
            super.onMeasure(
                MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY),
            )
            setMeasuredDimension(maxW, h)
        }

        override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
            val inner = (measuredHeight * ratio).toInt().coerceAtMost(measuredWidth)
            val dx = (measuredWidth - inner) / 2
            for (i in 0 until childCount) getChildAt(i).layout(dx, 0, dx + inner, measuredHeight)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = escape(event) { finish() } || super.onKeyDown(keyCode, event)

    private companion object {
        const val PICK = 1
        const val PICKED = "picked"
    }
}
