package com.nihilshell.launcher.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Outline
import android.graphics.drawable.LayerDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import com.nihilshell.launcher.R
import com.nihilshell.launcher.core.DotRender
import com.nihilshell.launcher.core.Pictures
import com.nihilshell.launcher.deck.DeckClient
import com.nihilshell.launcher.deck.DeckStore
import com.nihilshell.launcher.core.Focus
import com.nihilshell.launcher.ui.Flow
import com.nihilshell.launcher.ui.KeyButton
import com.nihilshell.launcher.ui.LedGauge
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
import org.json.JSONObject
import java.util.concurrent.Executors

/**
 * The computer the deck is paired with, as the deck says it: its name, what plays there with the cover in dots,
 * the volume, and the deck's keys for caffeine, night light, lock and Focus, lit in ink when on. Asked every
 * 10 s while in sight, by the network only; a computer that doesn't answer is off, not wrong, and its keys go
 * faint. Not paired, a key to pair it.
 */
class DeckWidget(context: Context, name: String, private val host: Host) : Widget(context, name) {
    private val main = Handler(Looper.getMainLooper())
    private val store = DeckStore.get(context)
    private val fonts = Nihil.fonts(context)
    private var shown = false
    private var asking = false
    private var answered = false
    private var coverToken: String? = null

    private val title = context.text("", Nihil.Text.LARGE, Nihil.INK, fonts.sansMedium).apply {
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val state = context.mono()
    private val cover = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        val r = context.dp(Nihil.Radius.CARD).toFloat()
        background = LayerDrawable(arrayOf(rounded(Nihil.SURFACE, r), UnlitDots(context, context.dp(PITCH))))
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, r)
        }
        clipToOutline = true
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private val player = context.mono(context.getString(R.string.deck_music)).apply { maxLines = 1 }
    private val track = context.text(context.getString(R.string.deck_nothing_playing), Nihil.Text.BODY, Nihil.INK).apply {
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val volumeTitle = context.mono(context.getString(R.string.deck_volume_title))
    private val volume = context.text("--", Nihil.Text.HEADING, Nihil.INK, fonts.dot)
    private val meter = LedGauge(context, warns = false, dot = 6f, space = 5f)
    private val caffeine: RoundKey = key(LineIcon.Shape.COFFEE, R.string.deck_caffeine) { toggle("caffeine") }
    private val night: RoundKey = key(LineIcon.Shape.MOON, R.string.deck_night) { toggle("night") }
    private val lock: RoundKey = key(LineIcon.Shape.LOCK, R.string.deck_lock) { send("/v1/lock") { } }
    private val focus: RoundKey? = if (Focus.available(context)) key(LineIcon.Shape.FOCUS, R.string.act_focus) { focus() } else null
    private val keys = Flow(context, context.dp(APART)).apply {
        for (k in listOfNotNull(caffeine, night, lock, focus)) addView(k, android.view.ViewGroup.LayoutParams(context.dp(Nihil.TOUCH), context.dp(Nihil.TOUCH)))
    }
    private val pair = KeyButton(context, context.getString(R.string.deck_pair)).apply {
        setOnClickListener { host.openDeck() }
    }
    private val paired = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    private val card = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(Nihil.VOID, context.dp(Nihil.Radius.DRAWER), context.dp(1), Nihil.LINE)
        setPadding(context.dp(20), context.dp(18), context.dp(20), context.dp(18))
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        addView(title, llp(MATCH, WRAP))
        addView(state, llp(MATCH, WRAP).apply { topMargin = context.dp(2) })
        val playing = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(cover, llp(context.dp(COVER), context.dp(COVER)).apply { marginEnd = context.dp(14) })
            val words = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            words.addView(player, llp(MATCH, WRAP))
            words.addView(track, llp(MATCH, WRAP).apply { topMargin = context.dp(2) })
            addView(words, llp(0, WRAP, 1f))
        }
        paired.addView(playing, llp(MATCH, WRAP).apply { topMargin = context.dp(14) })
        val sound = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(volumeTitle, llp(0, WRAP, 1f))
            addView(meter, llp(WRAP, WRAP).apply { marginEnd = context.dp(12) })
            addView(volume, llp(WRAP, WRAP))
        }
        paired.addView(sound, llp(MATCH, WRAP).apply { topMargin = context.dp(14) })
        paired.addView(keys, llp(MATCH, WRAP).apply { topMargin = context.dp(14) })
        addView(paired, llp(MATCH, WRAP))
        addView(pair, llp(WRAP, WRAP).apply { topMargin = context.dp(14) })
    }

    override val view: FrameLayout = FrameLayout(context).apply {
        addView(card, FrameLayout.LayoutParams(MATCH, WRAP))
    }

    init {
        meter.count = 10
        showComputer()
    }

    override val node: View get() = card

    override fun outline(out: android.graphics.Rect) = out.set(card.left, card.top, card.right, card.bottom)

    override fun solidAt(x: Float, y: Float): Boolean = x >= card.left && x < card.right && y >= card.top && y < card.bottom

    override fun arranging(on: Boolean) {
        for (k in listOfNotNull(caffeine, night, lock, focus, pair)) k.isEnabled = !on
    }

    private fun key(shape: LineIcon.Shape, label: Int, does: () -> Unit) = RoundKey(context, shape, DRAWN).apply {
        contentDescription = context.getString(label)
        setOnClickListener { does() }
    }

    private val poll = object : Runnable {
        override fun run() {
            ask()
            if (shown) main.postDelayed(this, EVERY)
        }
    }

    override fun onShown() {
        shown = true
        showComputer()
        main.removeCallbacks(poll)
        poll.run()
    }

    override fun onHidden() {
        shown = false
        main.removeCallbacks(poll)
    }

    private fun showComputer() {
        val computer = store.computer
        title.text = computer?.name ?: context.getString(R.string.widget_deck)
        paired.visibility = if (computer == null) View.GONE else View.VISIBLE
        pair.visibility = if (computer == null) View.VISIBLE else View.GONE
        if (computer == null) state.text = ""
        lit()
    }

    private fun ask() {
        val computer = store.computer ?: return showComputer()
        if (asking) return
        asking = true
        pool.execute {
            val client = DeckClient(computer, store.token())
            val reply = client.call("GET", DeckStore.STATE, null, context.applicationContext, air = false)
            val forgotten = reply?.status == 401 && store.unpaired(client.token)
            main.post {
                asking = false
                if (forgotten) return@post showComputer()
                val json = reply?.json
                answered = reply?.status == 200 && json != null
                state.text = if (answered) "" else context.getString(R.string.deck_widget_away)
                state.visibility = if (answered) View.GONE else View.VISIBLE
                if (answered) show(json!!)
                lit()
            }
        }
    }

    private fun show(state: JSONObject) {
        val media = state.optJSONObject("media")
        val name = media?.optString("player")?.trim().orEmpty()
        player.text = if (name.isEmpty()) context.getString(R.string.deck_music) else name.replaceFirstChar { it.titlecase(context.resources.configuration.locales[0]) }
        track.text = media?.optString("title")?.ifEmpty { media.optString("player") } ?: context.getString(R.string.deck_nothing_playing)
        showCover(media?.optString("cover").orEmpty())
        val level = state.optJSONObject("volume")
        val muted = level?.optBoolean("muted") == true
        volume.text = if (level == null) "--" else level.optInt("level").toString()
        volume.setTextColor(if (muted) Nihil.MUTED else Nihil.INK)
        volumeTitle.text = context.getString(if (muted) R.string.deck_muted else R.string.deck_volume_title)
        meter.set(if (level == null || muted) 0 else level.optInt("level"), false)
        caffeine.tag = state.optBoolean("caffeine")
        night.tag = state.optBoolean("night")
        card.contentDescription = listOf(title.text, player.text, track.text, volumeTitle.text, volume.text).joinToString()
    }

    // Lit in ink when on; faint while the computer doesn't answer.
    private fun lit() {
        for (k in listOfNotNull(caffeine, night, lock, focus)) {
            val on = when (k) {
                focus -> Focus.on(context)
                else -> k.tag == true
            }
            if (on && answered) k.set(Nihil.INK, Nihil.INK, Nihil.VOID) else k.set(Nihil.VOID, Nihil.LINE, if (answered) Nihil.DIM else Nihil.FAINT)
        }
    }

    private fun showCover(token: String) {
        if (token == coverToken) return
        coverToken = token
        if (token.isEmpty()) return cover.setImageDrawable(null)
        val computer = store.computer ?: return
        val size = context.dp(COVER)
        val pitch = context.dp(PITCH)
        pool.execute {
            val bytes = DeckClient(computer, store.token()).call("GET", "/v1/cover?c=" + Uri.encode(token), null, null, air = false)?.takeIf { it.status == 200 }?.bytes
            val dotted: Bitmap? = bytes?.let { b ->
                runCatching {
                    val picture = Pictures.decode(b, size) ?: return@runCatching null
                    val scaled = Bitmap.createScaledBitmap(picture, size, size, true)
                    DotRender.render(DotRender.grid(scaled, pitch), size, size)
                }.getOrNull()
            }
            main.post { if (coverToken == token) cover.setImageBitmap(dotted) }
        }
    }

    private fun toggle(kind: String) {
        send("/v1/$kind", JSONObject().put("action", "toggle")) { reply ->
            val now = reply.json?.optBoolean("on") == true
            (if (kind == "caffeine") caffeine else night).tag = now
            lit()
        }
    }

    private fun send(path: String, body: JSONObject = JSONObject(), done: (DeckClient.Reply) -> Unit) {
        val computer = store.computer ?: return
        pool.execute {
            val client = DeckClient(computer, store.token())
            val reply = client.call("POST", path, body, context.applicationContext, air = false)
            main.post {
                when {
                    reply == null -> host.say(context.getString(R.string.deck_unreachable_status, computer.name), wrong = true)
                    reply.status == 200 -> done(reply)
                    else -> host.say(context.getString(R.string.deck_refused, computer.name), wrong = true)
                }
            }
        }
    }

    private fun focus() {
        val on = !Focus.on(context)
        Focus.turn(
            context, on,
            phoneDone = { ok ->
                lit()
                if (!ok) host.say(context.getString(R.string.switch_failed, context.getString(R.string.act_focus)), wrong = true)
            },
            computerDone = { name, outcome ->
                Focus.said(context, on, name, outcome)?.let { (text, wrong) -> host.say(text, wrong) }
            },
        )
    }

    private companion object {
        val pool = Executors.newSingleThreadExecutor { Thread(it, "deck widget").apply { isDaemon = true } }
        const val EVERY = 10_000L
        const val COVER = 48
        const val PITCH = 4
        const val DRAWN = 40
        const val APART = 4
    }
}
