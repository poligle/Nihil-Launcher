package com.nihilshell.launcher.home

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import com.nihilshell.launcher.R
import com.nihilshell.launcher.core.DotRender
import com.nihilshell.launcher.ui.KeyButton
import com.nihilshell.launcher.ui.LineIcon
import com.nihilshell.launcher.ui.MATCH
import com.nihilshell.launcher.ui.Nihil
import com.nihilshell.launcher.ui.RoundKey
import com.nihilshell.launcher.ui.WRAP
import com.nihilshell.launcher.ui.dp
import com.nihilshell.launcher.ui.rounded
import java.io.File
import java.util.concurrent.Executors

/**
 * A photo in dots, as the desktop's: the copy NIHIL keeps of the one chosen, drawn in 4 dp dots the size of
 * its box, 12 dp in from its frame so no dot sits on the line. Drawn again on a thread of its own when its size
 * or its photo changes. With none yet, a key to choose one.
 */
class PhotoWidget(context: Context, name: String, private val host: Host) : Widget(context, name) {
    private val main = Handler(Looper.getMainLooper())
    private val store = HomeStore.get(context)
    private val inset = context.dp(INSET)
    private var version = -1L
    private var drawn: Triple<Long, Int, Int>? = null
    private var generation = 0

    private val dots = ImageView(context).apply {
        scaleType = ImageView.ScaleType.FIT_XY
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private val choose = KeyButton(context, context.getString(R.string.photo_choose)).apply {
        visibility = View.GONE
        setOnClickListener { host.pickPhoto(name) }
    }

    // One column wide, the words don't fit in a ring 12 in from the frame: a round key instead.
    private val chooseRound = RoundKey(context, LineIcon.Shape.IMAGE, 40).apply {
        visibility = View.GONE
        contentDescription = context.getString(R.string.photo_choose)
        setOnClickListener { host.pickPhoto(name) }
    }

    override val view: FrameLayout = object : FrameLayout(context) {
        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            draw()
        }
    }.apply {
        background = rounded(Nihil.VOID, context.dp(Nihil.Radius.DRAWER), context.dp(1), Nihil.LINE)
        contentDescription = label()
        addView(dots, FrameLayout.LayoutParams(MATCH, MATCH).apply { setMargins(inset, inset, inset, inset) })
        addView(choose, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER))
        addView(chooseRound, FrameLayout.LayoutParams(context.dp(Nihil.TOUCH), context.dp(Nihil.TOUCH), Gravity.CENTER))
    }

    override fun outline(out: Rect) = out.set(0, 0, view.width, view.height)

    override fun bind(opts: Map<String, Any>) {
        val v = (opts["v"] as? Long) ?: 0L
        if (v == version) return
        version = v
        draw()
    }

    // In the arranging, a tap on it: another photo.
    override fun options(): Boolean {
        host.pickPhoto(name)
        return true
    }

    override fun arranging(on: Boolean) {
        choose.isEnabled = !on
        chooseRound.isEnabled = !on
    }

    private fun showChoose(on: Boolean) {
        val words = choose.paint.measureText(choose.text.toString()) + choose.paddingLeft + choose.paddingRight + 2 * inset
        val wide = view.width == 0 || words <= view.width
        choose.visibility = if (on && wide) View.VISIBLE else View.GONE
        chooseRound.visibility = if (on && !wide) View.VISIBLE else View.GONE
    }

    /** The picture as it is now: the one put in while arranging, or else the one kept. */
    private fun picture(): File? = listOf(File(store.dir, "$name.staged"), File(store.dir, name)).firstOrNull { it.isFile }

    private fun draw() {
        val w = view.width - 2 * inset
        val h = view.height - 2 * inset
        val file = picture()
        showChoose(file == null)
        if (file == null) {
            drawn = null
            dots.setImageDrawable(null)
            return
        }
        if (w <= 0 || h <= 0) return
        val key = Triple(version, w, h)
        if (key == drawn) return
        drawn = key
        val job = ++generation
        val pitch = context.dp(PITCH)
        worker.execute {
            val bitmap = runCatching {
                DotRender.render(DotRender.grid(DotRender.decodeCover(ImageDecoder.createSource(file), w, h), pitch), w, h)
            }.getOrNull()
            main.post {
                if (job != generation) return@post
                if (bitmap == null) {
                    drawn = null
                    showChoose(true)
                } else {
                    dots.setImageBitmap(bitmap)
                }
            }
        }
    }

    companion object {
        private val worker = Executors.newSingleThreadExecutor { Thread(it, "photo widget").apply { isDaemon = true } }
        private const val INSET = 12
        private const val PITCH = 4
        private const val LONGEST = 2048

        /** The photo at [uri] copied to [to], 2048 px at most on its long side, whole or not at all. */
        fun copy(resolver: android.content.ContentResolver, uri: android.net.Uri, to: File) {
            val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val long = maxOf(info.size.width, info.size.height)
                if (long > LONGEST) {
                    val scale = LONGEST.toFloat() / long
                    decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
                }
            }
            to.parentFile?.mkdirs()
            val part = File(to.parentFile, "${to.name}.part")
            try {
                part.outputStream().use { out -> check(bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)) }
                check(part.renameTo(to))
            } finally {
                part.delete()
                bitmap.recycle()
            }
        }
    }
}
