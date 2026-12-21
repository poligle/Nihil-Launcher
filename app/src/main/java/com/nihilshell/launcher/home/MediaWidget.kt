package com.nihilshell.launcher.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.LayerDrawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import com.nihilshell.launcher.R
import com.nihilshell.launcher.core.DotRender
import com.nihilshell.launcher.system.Access
import com.nihilshell.launcher.ui.KeyButton
import com.nihilshell.launcher.ui.LineIcon
import com.nihilshell.launcher.ui.MATCH
import com.nihilshell.launcher.ui.Nihil
import com.nihilshell.launcher.ui.RoundKey
import com.nihilshell.launcher.ui.UnlitDots
import com.nihilshell.launcher.ui.WRAP
import com.nihilshell.launcher.ui.dp
import com.nihilshell.launcher.ui.llp
import com.nihilshell.launcher.ui.mono
import com.nihilshell.launcher.ui.rounded
import com.nihilshell.launcher.ui.text
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/**
 * What plays on the phone, as the desktop's music widget: the cover in dots, the app, the title and the
 * artist, how far it has gone in dots, and previous, play and next. Read from Android's media sessions,
 * which Android opens to NIHIL with the notification access the light has; without it, a key to allow it.
 * Its keys are drawn 40 across in their 48, 16 apart, and the card keeps 22 dp under them: nothing touches
 * its frame at any width it can take.
 */
class MediaWidget(context: Context, name: String, @Suppress("unused") private val host: Host) : Widget(context, name) {
    private val fonts = Nihil.fonts(context)
    private val main = Handler(Looper.getMainLooper())
    private val sessions = context.getSystemService(MediaSessionManager::class.java)
    private var controller: MediaController? = null
    private var shown = false
    private var coverOf: Any? = null

    private val card = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(Nihil.VOID, context.dp(Nihil.Radius.DRAWER), context.dp(1), Nihil.LINE)
        setPadding(context.dp(SIDE), context.dp(TOP), context.dp(SIDE), context.dp(BOTTOM))
    }
    private val cover = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        val r = context.dp(Nihil.Radius.CARD)
        background = LayerDrawable(arrayOf(rounded(Nihil.SURFACE, r.toFloat()), UnlitDots(context, context.dp(PITCH))))
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, r.toFloat())
        }
        clipToOutline = true
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private val app = context.mono(context.getString(R.string.widget_media))
    private val title = context.text(context.getString(R.string.deck_nothing_playing), Nihil.Text.LARGE, Nihil.INK, fonts.sansMedium).apply {
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val artist = context.text("", Nihil.Text.BODY, Nihil.DIM).apply {
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val progress = Progress(context)
    private val time = context.mono().apply {
        maxLines = 1
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private val previous = key(LineIcon.Shape.PREVIOUS, R.string.deck_previous) { controller?.transportControls?.skipToPrevious() }
    private val play = key(LineIcon.Shape.PLAY, R.string.deck_toggle) { toggle() }.apply { set(Nihil.INK, Nihil.INK, Nihil.VOID) }
    private val next = key(LineIcon.Shape.NEXT, R.string.deck_next) { controller?.transportControls?.skipToNext() }
    private val keys = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(previous, llp(context.dp(Nihil.TOUCH), context.dp(Nihil.TOUCH)))
        addView(play, llp(context.dp(Nihil.TOUCH), context.dp(Nihil.TOUCH)).apply { marginStart = context.dp(APART) })
        addView(next, llp(context.dp(Nihil.TOUCH), context.dp(Nihil.TOUCH)).apply { marginStart = context.dp(APART) })
    }
    private val allow = KeyButton(context, context.getString(R.string.media_allow)).apply {
        visibility = View.GONE
        setOnClickListener { Access.startFirst(context, Access.notificationAccessIntents(context)) }
    }
    private val foot = object : LinearLayout(context) {
        // The time beside the keys while there is room for both; without it, the keys alone, at the end.
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            if (MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED) {
                val words = time.text?.toString().orEmpty()
                val wanted = context.dp(3 * Nihil.TOUCH + 2 * APART + GAP) + kotlin.math.ceil(time.paint.measureText(words)).toInt()
                val shown = if (words.isEmpty() || wanted > MeasureSpec.getSize(widthMeasureSpec)) View.GONE else View.VISIBLE
                if (time.visibility != shown) time.visibility = shown
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }
    }.apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
        addView(time, llp(0, WRAP, 1f).apply { marginEnd = context.dp(GAP) })
        addView(keys, llp(WRAP, WRAP))
    }

    override val view: FrameLayout = FrameLayout(context)

    init {
        val top = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(cover, llp(context.dp(COVER), context.dp(COVER)).apply { marginEnd = context.dp(16) })
        val words = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        words.addView(app, llp(MATCH, WRAP))
        words.addView(title, llp(MATCH, WRAP).apply { topMargin = context.dp(6) })
        words.addView(artist, llp(MATCH, WRAP).apply { topMargin = context.dp(2) })
        top.addView(words, llp(0, WRAP, 1f))
        card.addView(top, llp(MATCH, WRAP))
        card.addView(progress, llp(MATCH, context.dp(Progress.TALL)).apply { topMargin = context.dp(16) })
        card.addView(foot, llp(MATCH, WRAP).apply { topMargin = context.dp(12) })
        card.addView(allow, llp(WRAP, WRAP).apply { topMargin = context.dp(12) })
        view.addView(card, FrameLayout.LayoutParams(MATCH, WRAP))
        show(null)
    }

    private fun key(shape: LineIcon.Shape, label: Int, does: () -> Unit) = RoundKey(context, shape, DRAWN).apply {
        contentDescription = context.getString(label)
        setOnClickListener { does() }
    }

    override val node: View get() = card

    override fun outline(out: Rect) = out.set(card.left, card.top, card.right, card.bottom)

    override fun solidAt(x: Float, y: Float): Boolean = x >= card.left && x < card.right && y >= card.top && y < card.bottom

    override fun arranging(on: Boolean) {
        for (v in listOf(previous, play, next, allow)) v.isEnabled = !on
    }

    // ---- Android's sessions, only while in sight --------------------------------------------------------

    private val changed = MediaSessionManager.OnActiveSessionsChangedListener { list -> choose(list.orEmpty()) }

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = show(controller)
        override fun onMetadataChanged(metadata: MediaMetadata?) = show(controller)
        override fun onSessionDestroyed() = choose(active())
    }

    private val tick = object : Runnable {
        override fun run() {
            paintProgress(controller)
            if (shown && playing(controller)) main.postDelayed(this, SECOND)
        }
    }

    override fun onShown() {
        shown = true
        if (!Access.hasNotificationAccess(context)) {
            choose(emptyList())
            return
        }
        runCatching { sessions?.addOnActiveSessionsChangedListener(changed, Access.glyphComponent(context), main) }
        choose(active())
    }

    override fun onHidden() {
        shown = false
        main.removeCallbacks(tick)
        runCatching { sessions?.removeOnActiveSessionsChangedListener(changed) }
        controller?.unregisterCallback(callback)
        controller = null
    }

    private fun active(): List<MediaController> =
        runCatching { sessions?.getActiveSessions(Access.glyphComponent(context)) }.getOrNull().orEmpty()

    // The one playing, or else the one Android puts first: the last that played.
    private fun choose(list: List<MediaController>) {
        val pick = list.firstOrNull { playing(it) } ?: list.firstOrNull()
        if (pick?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(callback)
            controller = pick
            pick?.registerCallback(callback, main)
        }
        show(pick)
    }

    private fun playing(c: MediaController?): Boolean = c?.playbackState?.state == PlaybackState.STATE_PLAYING

    private fun toggle() {
        val c = controller ?: return
        if (playing(c)) c.transportControls.pause() else c.transportControls.play()
    }

    // ---- Drawn ---------------------------------------------------------------------------------------------

    private fun show(c: MediaController?) {
        val access = Access.hasNotificationAccess(context)
        allow.visibility = if (access) View.GONE else View.VISIBLE
        foot.visibility = if (access) View.VISIBLE else View.GONE
        progress.visibility = if (access) View.VISIBLE else View.GONE
        val meta = c?.metadata
        val heard = meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
        app.text = c?.let { appName(it.packageName) } ?: context.getString(R.string.widget_media)
        title.text = heard?.takeIf { it.isNotBlank() } ?: context.getString(R.string.deck_nothing_playing)
        artist.text = meta?.let {
            it.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: it.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: it.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
        }.orEmpty()
        artist.visibility = if (artist.text.isNullOrEmpty()) View.GONE else View.VISIBLE
        val on = playing(c)
        play.shape = if (on) LineIcon.Shape.PAUSE else LineIcon.Shape.PLAY
        for (k in listOf(previous, play, next)) {
            k.isEnabled = c != null
            k.alpha = if (c != null) 1f else 0.4f
        }
        card.contentDescription = listOfNotNull(app.text, title.text, artist.text.takeIf { it.isNotEmpty() }).joinToString()
        paintCover(meta)
        paintProgress(c)
        main.removeCallbacks(tick)
        if (shown && on) main.postDelayed(tick, SECOND)
    }

    @Suppress("DEPRECATION")
    private fun appName(pkg: String): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    private fun paintProgress(c: MediaController?) {
        val state = c?.playbackState
        val length = c?.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        if (state == null || length <= 0L) {
            progress.set(0f)
            time.text = ""
            return
        }
        var at = state.position
        if (state.state == PlaybackState.STATE_PLAYING && state.lastPositionUpdateTime > 0) {
            at += ((SystemClock.elapsedRealtime() - state.lastPositionUpdateTime) * state.playbackSpeed).toLong()
        }
        at = at.coerceIn(0L, length)
        progress.set(at.toFloat() / length)
        time.text = context.getString(R.string.media_time, clock(at), clock(length))
    }

    private fun clock(ms: Long): String {
        val s = ms / 1000
        return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
    }

    private fun paintCover(meta: MediaMetadata?) {
        val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val identity: Any? = art?.let { it.generationId to System.identityHashCode(it) }
        if (identity == coverOf) return
        coverOf = identity
        if (art == null) return cover.setImageDrawable(null)
        val size = context.dp(COVER)
        val pitch = context.dp(PITCH)
        worker.execute {
            val dotted = runCatching {
                // A player's art may be a hardware bitmap, which can't be read: copied first, then its middle square.
                val source = if (art.config == Bitmap.Config.HARDWARE) art.copy(Bitmap.Config.ARGB_8888, false) else art
                val side = minOf(source.width, source.height)
                val square = Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
                DotRender.render(DotRender.grid(Bitmap.createScaledBitmap(square, size, size, true), pitch), size, size)
            }.getOrNull()
            main.post { if (coverOf == identity) cover.setImageBitmap(dotted) }
        }
    }

    /** How far it has gone: a row of dots, lit up to there. */
    private class Progress(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val pitch = context.dp(8f)
        private val lit = context.dp(2.5f)
        private val off = context.dp(1.5f)
        private var part = 0f

        init {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        fun set(value: Float) {
            val v = value.coerceIn(0f, 1f)
            if (v == part) return
            part = v
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val count = ((width - 2 * lit) / pitch).toInt() + 1
            if (count <= 0) return
            val on = (count * part).roundToInt()
            val cy = height / 2f
            for (i in 0 until count) {
                val x = lit + i * pitch
                paint.color = if (i < on) Nihil.INK else Nihil.OFF
                canvas.drawCircle(if (layoutDirection == LAYOUT_DIRECTION_RTL) width - x else x, cy, if (i < on) lit else off, paint)
            }
        }

        companion object {
            const val TALL = 6
        }
    }

    private companion object {
        val worker = Executors.newSingleThreadExecutor()
        const val SIDE = 20
        const val TOP = 18
        const val BOTTOM = 18
        const val COVER = 64
        const val PITCH = 4
        const val DRAWN = 40
        const val APART = 8
        const val GAP = 12
        const val SECOND = 1000L
    }
}
