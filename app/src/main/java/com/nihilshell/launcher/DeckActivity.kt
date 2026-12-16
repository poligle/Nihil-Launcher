package com.nihilshell.launcher

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import com.nihilshell.launcher.ui.LedGauge
import com.nihilshell.launcher.ui.ReorderGrid
import com.nihilshell.launcher.ui.Sheet
import com.nihilshell.launcher.ui.AppMenu
import com.nihilshell.launcher.ui.Fitted
import com.nihilshell.launcher.ui.UnlitDots
import com.nihilshell.launcher.ui.Arming
import com.nihilshell.launcher.ui.Status
import com.nihilshell.launcher.ui.againTo
import android.view.WindowInsetsController
import android.view.WindowManager
import android.view.accessibility.AccessibilityManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.nihilshell.launcher.core.Bars
import com.nihilshell.launcher.core.DeckFit
import com.nihilshell.launcher.core.DotRender
import com.nihilshell.launcher.core.Rest
import com.nihilshell.launcher.core.Order
import com.nihilshell.launcher.core.Pictures
import com.nihilshell.launcher.core.Focus
import com.nihilshell.launcher.core.IconStyle
import com.nihilshell.launcher.core.Prefs
import com.nihilshell.launcher.deck.BleLink
import com.nihilshell.launcher.deck.Computer
import com.nihilshell.launcher.deck.DeckCache
import com.nihilshell.launcher.deck.DeckClient
import com.nihilshell.launcher.deck.DeckStore
import com.nihilshell.launcher.deck.TrackpadLink
import com.nihilshell.launcher.deck.Vector
import com.nihilshell.launcher.deck.Web
import com.nihilshell.launcher.ui.Emoji
import com.nihilshell.launcher.ui.KeyButton
import com.nihilshell.launcher.ui.LineIcon
import com.nihilshell.launcher.ui.MATCH
import com.nihilshell.launcher.ui.Nihil
import com.nihilshell.launcher.ui.Notice
import com.nihilshell.launcher.ui.PageDots
import com.nihilshell.launcher.ui.SwipeBar
import com.nihilshell.launcher.ui.Trackpad
import com.nihilshell.launcher.ui.Wordmark
import com.nihilshell.launcher.ui.Workspaces
import com.nihilshell.launcher.ui.WRAP
import com.nihilshell.launcher.ui.BUTTON
import com.nihilshell.launcher.ui.dp
import com.nihilshell.launcher.ui.EASE
import com.nihilshell.launcher.ui.escape
import com.nihilshell.launcher.ui.llp
import com.nihilshell.launcher.ui.lp
import com.nihilshell.launcher.ui.mono
import com.nihilshell.launcher.ui.moving
import com.nihilshell.launcher.ui.nameLines
import com.nihilshell.launcher.ui.pad
import com.nihilshell.launcher.ui.renew
import com.nihilshell.launcher.ui.ripple
import com.nihilshell.launcher.ui.role
import com.nihilshell.launcher.ui.rounded
import com.nihilshell.launcher.ui.rule
import com.nihilshell.launcher.ui.text
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.Executors

class DeckActivity : Activity() {
    private lateinit var store: DeckStore
    private lateinit var content: FrameLayout
    private lateinit var notice: Notice
    private val pool = Executors.newFixedThreadPool(3)
    private val main = Handler(Looper.getMainLooper())
    private val pictures = HashMap<String, Bitmap>()
    private val fonts by lazy { Nihil.fonts(this) }

    private var status: Status? = null
    private var track: TextView? = null
    private var artist: TextView? = null
    private var play: ImageView? = null
    private var player: TextView? = null
    private var transport: List<ImageView> = emptyList()
    private var musicBlock: LinearLayout? = null
    private var musicWords: LinearLayout? = null
    private var musicGap: View? = null
    private var music: DeckFit.Music? = null
    private var volume: TextView? = null
    private var volumeTitle: TextView? = null
    private var volumeLevel: View? = null
    private var volumeColumn: LinearLayout? = null
    private var volumeSize: Pair<Int, Int>? = null
    private var turnKeys: List<ImageView> = emptyList()
    private var appsGrid: LinearLayout? = null
    private var websGrid: LinearLayout? = null
    private var workspaces: Workspaces? = null
    private var playing = false
    private var caffeineKey: ImageView? = null
    private var nightKey: ImageView? = null
    private var focusKey: ImageView? = null
    private var cover: ImageView? = null
    private var coverShown = ""
    private var coverSize = 0
    private var coverPicture: Bitmap? = null
    private var coverPainted = 0
    private val popup by lazy { AppMenu(this) }
    private var appsColumns = 4
    private var websColumns = 2
    private var appsCell = 104
    private var websCell = 104
    private var trackpad: Trackpad? = null
    private var trackpadStatus: Status? = null
    private val link by lazy { TrackpadLink(store) { showTrackpad(it) } }
    private var onScreen = false
    private var deckHeader: View? = null
    private var deckDots: View? = null
    private var rail = false
    private var meter: LedGauge? = null
    private var fullKey: ImageView? = null
    private var full = false
    private var asking = false
    private lateinit var veil: View
    private var resting = false
    private var waking = false
    private var wakingKey = KeyEvent.KEYCODE_UNKNOWN
    private var rests = 0
    private val restSoon = Runnable { rest() }
    private val restAgain = object : Runnable {
        override fun run() {
            if (!resting) return
            move()
            main.postDelayed(this, Rest.AGAIN)
        }
    }
    private var said: String? = null
    private var unanswered = 0
    private var notifying = false
    private var showing: Computer? = null
    private val poll = object : Runnable {
        override fun run() {
            refreshState()
            main.postDelayed(this, POLL)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = DeckStore.get(this)
        @Suppress("DEPRECATION")
        window.setDecorFitsSystemWindows(false)
        window.isNavigationBarContrastEnforced = false
        Bars.apply(window, this)
        content = FrameLayout(this).apply { setBackgroundColor(Nihil.VOID) }
        notice = Notice(this)
        veil = View(this).apply {
            setBackgroundColor(Nihil.VOID)
            alpha = 0f
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val root = FrameLayout(this)
        root.addView(content, lp(MATCH, MATCH))
        root.addView(veil, lp(MATCH, MATCH))
        root.addView(notice, lp(WRAP, WRAP, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        setContentView(root)
        root.setOnApplyWindowInsetsListener { _, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            val edges = DeckFit.edges(rail, full)
            content.setPadding(bars.left + dp(edges.left), bars.top + dp(edges.top), bars.right + dp(edges.right), Bars.bottom(this, insets, bars.bottom) + dp(edges.bottom))
            (notice.layoutParams as FrameLayout.LayoutParams).bottomMargin = bars.bottom + dp(20)
            clearGestures(insets)
            insets
        }
        if (savedInstanceState == null && intent?.getBooleanExtra(EXTRA_PAIRED, false) == true) showPaired()
        build()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_PAIRED, false)) {
            build()
            showPaired()
        }
    }

    private fun showPaired() {
        store.computer?.let { main.postDelayed({ notice.show(getString(R.string.deck_paired, it.name)) }, 300) }
        // Vector receives from now on: notifications are asked for first, and nearby devices after.
        notifying = Vector.askToNotify(this)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == Vector.REQUEST_NOTIFY) notifying = false
    }

    /** Which computer the screen shows: another, or none, when it was paired or forgotten elsewhere. */
    private fun identity(computer: Computer?): String? = computer?.let { it.pin + " " + it.device }

    override fun onResume() {
        super.onResume()
        if (store.keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onScreen = true
        if (identity(store.computer) != identity(showing)) build()
        refresh()
        trackpadOn()
        askForBluetooth()
        bars(!full)
        main.removeCallbacks(poll)
        main.postDelayed(poll, POLL)
        idle()
    }

    override fun onPause() {
        onScreen = false
        link.stop()
        main.removeCallbacks(poll)
        main.removeCallbacks(restSoon)
        wake()
        waking = false
        wakingKey = KeyEvent.KEYCODE_UNKNOWN
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // A sheet or a menu over the deck: it doesn't rest under it.
        if (hasFocus) idle() else main.removeCallbacks(restSoon)
    }

    /**
     * With the screen kept on, a minute untouched and the deck rests: a veil dims it to a fifth, and what
     * it shows moves to the next of [Rest]'s places. Not on screen, under a sheet, or with TalkBack's
     * touch, it doesn't.
     */
    private fun restful(): Boolean =
        store.keepScreenOn && onScreen && hasWindowFocus() &&
            getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled != true

    /** A minute from now, unless touched before. */
    private fun idle() {
        main.removeCallbacks(restSoon)
        if (!resting && restful()) main.postDelayed(restSoon, Rest.AFTER)
    }

    private fun rest() {
        if (resting || !restful()) return
        resting = true
        watchBack()
        veil.animate().cancel()
        if (moving) {
            veil.animate().alpha(Rest.VEIL).setDuration(Nihil.SLOW).setInterpolator(EASE).withEndAction { if (resting) move() }.start()
        } else {
            veil.alpha = Rest.VEIL
            move()
        }
        main.postDelayed(restAgain, Rest.AGAIN)
    }

    /** What it shows, to the next place, under the veil. */
    private fun move() {
        val (x, y) = Rest.place(++rests)
        content.translationX = dp(x).toFloat()
        content.translationY = dp(y).toFloat()
    }

    /** Back from rest: the veil lifts, and what it shows stays where it moved. */
    private fun wake() {
        main.removeCallbacks(restAgain)
        if (!resting) return
        resting = false
        watchBack()
        veil.animate().cancel()
        if (moving && onScreen) veil.animate().alpha(0f).setDuration(Nihil.FAST).setInterpolator(EASE).start() else veil.alpha = 0f
    }

    /** At rest, the first touch only wakes it: that touch, to its end, reaches nothing, the trackpad neither. */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val action = ev.actionMasked
        val ends = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
        if (action == MotionEvent.ACTION_DOWN) {
            main.removeCallbacks(restSoon)
            if (resting) {
                wake()
                waking = true
            }
        }
        if (waking) {
            if (ends) {
                waking = false
                idle()
            }
            return true
        }
        val handled = super.dispatchTouchEvent(ev)
        if (ends) idle()
        return handled
    }

    /** And the first key, as the first touch. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (resting && event.action == KeyEvent.ACTION_DOWN) {
            wake()
            wakingKey = event.keyCode
        }
        if (wakingKey != KeyEvent.KEYCODE_UNKNOWN && event.keyCode == wakingKey) {
            if (event.action == KeyEvent.ACTION_UP) {
                wakingKey = KeyEvent.KEYCODE_UNKNOWN
                idle()
            }
            return true
        }
        idle()
        return super.dispatchKeyEvent(event)
    }

    override fun onDestroy() {
        main.removeCallbacks(restSoon)
        main.removeCallbacks(restAgain)
        main.removeCallbacks(poll)
        link.stop()
        pool.shutdownNow()
        super.onDestroy()
    }

    private fun build() {
        content.removeAllViews()
        status = null
        said = null
        unanswered = 0
        workspaces = null
        trackpad = null
        trackpadStatus = null
        link.stop()
        if (full) setFull(false)
        deckHeader = null
        deckDots = null
        rail = false
        meter = null
        music = null
        volumeSize = null
        coverSize = 0
        coverShown = ""
        coverPicture = null
        fullKey = null
        val computer = store.computer
        showing = computer
        if (computer == null) {
            val column = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
            }
            column.addView(Wordmark(this, dp(36)), llp(WRAP, WRAP))
            column.addView(text(getString(R.string.deck_pair_title), Nihil.Text.HEADING, Nihil.INK).apply { isAccessibilityHeading = true }, llp(WRAP, WRAP).apply { topMargin = dp(22) })
            column.addView(KeyButton(this, getString(R.string.deck_pair), accent = true).apply {
                setOnClickListener { startActivity(Intent(this@DeckActivity, DeckScanActivity::class.java)) }
            }, llp(WRAP, WRAP).apply { topMargin = dp(22) })
            content.addView(column, lp(WRAP, WRAP, Gravity.CENTER))
            return
        }

        val config = resources.configuration
        rail = DeckFit.rail(config.screenWidthDp.toFloat(), config.screenHeightDp.toFloat())

        val screen = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val header = SwipeBar(this) { workspaces }.apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        deckHeader = header
        // The page's title is the computer's name; under it, how the deck reaches it.
        val names = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        names.addView(text(computer.name, Nihil.Text.HEADING, Nihil.INK).apply {
            isAccessibilityHeading = true
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        status = Status(this).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            busy(getString(R.string.deck_looking, computer.name))
        }
        names.addView(status, llp(WRAP, WRAP).apply { topMargin = dp(2) })
        header.addView(names, llp(0, WRAP, 1f))
        caffeineKey = key(R.drawable.mdi_coffee, R.string.deck_caffeine, toggles = true) {
            toggle("caffeine", caffeineKey, R.string.deck_caffeine_on, R.string.deck_caffeine_off)
        }
        header.addView(caffeineKey, llp(dp(Nihil.TOUCH), dp(Nihil.TOUCH)).apply { marginEnd = dp(KEY_APART) })
        nightKey = key(R.drawable.mdi_night, R.string.deck_night, toggles = true) {
            toggle("night", nightKey, R.string.deck_night_on, R.string.deck_night_off)
        }
        header.addView(nightKey, llp(dp(Nihil.TOUCH), dp(Nihil.TOUCH)).apply { marginEnd = dp(KEY_APART) })
        focusKey = if (Focus.available(this)) key(R.drawable.mdi_bullseye, R.string.act_focus) { focus() } else null
        focusKey?.let { header.addView(it, llp(dp(Nihil.TOUCH), dp(Nihil.TOUCH)).apply { marginEnd = dp(KEY_APART) }) }
        header.addView(key(R.drawable.mdi_lock, R.string.deck_lock) { lock() }, llp(dp(Nihil.TOUCH), dp(Nihil.TOUCH)).apply {
            marginEnd = dp(Nihil.Space.ROW_PADDING)
        })
        header.addView(forgetKey(computer))

        val pages = Workspaces(this)
        pages.addView(musicPage())
        pages.addView(appsPage())
        pages.addView(trackpadPage())
        workspaces = pages
        val titles = listOf(getString(R.string.deck_music), getString(R.string.deck_apps_webs), getString(R.string.deck_trackpad))
        val dots = PageDots(this, titles, vertical = rail) { pages.show(it) }
        deckDots = dots
        pages.onPage = {
            dots.select(it)
            trackpadOn()
        }
        val below = dp(DeckFit.UNDER_HEADER)
        if (rail) {
            // Landscape: the dots on a rail at the start, beside the pages, as the desktop's workspaces.
            screen.addView(header, llp(MATCH, WRAP).apply { marginStart = dp(DeckFit.RAIL) })
            val body = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            body.addView(dots, llp(dp(DeckFit.RAIL), MATCH))
            body.addView(pages, llp(0, MATCH, 1f))
            screen.addView(body, llp(MATCH, 0, 1f).apply { topMargin = below })
        } else {
            screen.addView(header, llp(MATCH, WRAP))
            screen.addView(pages, llp(MATCH, 0, 1f).apply { topMargin = below })
            screen.addView(dots, llp(MATCH, dp(Nihil.TOUCH)))
        }
        content.addView(screen, lp(MATCH, MATCH))
        showWebs()
        content.requestApplyInsets()
    }

    private fun trackpadPage(): View {
        val card = FrameLayout(this).apply {
            background = rounded(Nihil.VOID, dp(Nihil.Radius.DRAWER), dp(1), Nihil.LINE)
            clipToOutline = true
            isMotionEventSplittingEnabled = false
        }
        val pad = Trackpad(this).apply { contentDescription = getString(R.string.deck_trackpad) }
        pad.onFrame = { time, count, ids, xs, ys -> link.frame(time, count, ids, xs, ys) }
        pad.onSize = { trackpadOn() }
        card.addView(pad, lp(MATCH, MATCH))
        trackpadStatus = Status(this).apply { maxWidth = dp(360) }
        card.addView(trackpadStatus, lp(WRAP, WRAP, Gravity.TOP or Gravity.START).apply {
            leftMargin = dp(DeckFit.SIDE)
            topMargin = dp(DeckFit.END)
        })
        fullKey = ImageView(this).apply {
            setImageDrawable(LineIcon(LineIcon.Shape.EXPAND, Nihil.MUTED))
            pad(dp(15))
            background = InsetDrawable(ripple(dp(18f)), dp(6))
            contentDescription = getString(R.string.deck_full_screen)
            role(BUTTON)
            setOnClickListener { setFull(!full) }
        }
        card.addView(fullKey, lp(dp(Nihil.TOUCH), dp(Nihil.TOUCH), Gravity.TOP or Gravity.END).apply {
            rightMargin = dp(4)
            topMargin = dp(4)
        })
        trackpad = pad
        return card
    }

    /**
     * The trackpad keeps out of where Android's own gestures start (back at the sides, home at the
     * bottom): a finger there is the system's, and what is under it isn't sent as a position.
     */
    private fun clearGestures(insets: WindowInsets) {
        val pad = trackpad ?: return
        val gestures = insets.getInsets(WindowInsets.Type.systemGestures())
        val start = content.paddingLeft + if (rail && !full) dp(DeckFit.RAIL) else 0
        val below = content.paddingBottom + if (full || rail) 0 else dp(Nihil.TOUCH)
        val params = pad.layoutParams as? FrameLayout.LayoutParams ?: return
        params.leftMargin = (gestures.left - start).coerceAtLeast(0)
        params.rightMargin = (gestures.right - content.paddingRight).coerceAtLeast(0)
        params.bottomMargin = (gestures.bottom - below).coerceAtLeast(0)
        pad.layoutParams = params
    }

    private fun setFull(on: Boolean) {
        if (full == on) return
        full = on
        deckHeader?.visibility = if (on) View.GONE else View.VISIBLE
        deckDots?.visibility = if (on) View.GONE else View.VISIBLE
        fullKey?.setImageDrawable(LineIcon(if (on) LineIcon.Shape.COLLAPSE else LineIcon.Shape.EXPAND, Nihil.MUTED))
        fullKey?.contentDescription = getString(if (on) R.string.deck_full_screen_leave else R.string.deck_full_screen)
        bars(!on)
        watchBack()
        content.requestApplyInsets()
    }

    private fun bars(shown: Boolean) {
        val controller = window.insetsController ?: return
        if (shown) {
            Bars.apply(window, this)
        } else {
            controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsets.Type.systemBars())
        }
    }

    private var backCallback: Any? = null

    /** Back wakes the deck at rest, and leaves full screen; only then, from Android 13, is it the deck's. */
    private fun watchBack() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val on = full || resting
        if (on && backCallback == null) {
            val callback = android.window.OnBackInvokedCallback { back() }
            onBackInvokedDispatcher.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
            backCallback = callback
        } else if (!on) {
            (backCallback as? android.window.OnBackInvokedCallback)?.let { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it) }
            backCallback = null
        }
    }

    private fun back() {
        if (resting) {
            wake()
            idle()
        } else if (full) {
            setFull(false)
        }
    }

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onBackPressed() {
        if (resting || full) back() else super.onBackPressed()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean =
        escape(event) { if (full) setFull(false) else finish() } || super.onKeyDown(keyCode, event)

    /** What plays and how loud: polled while on screen, and after a key that changes it. */
    private fun refreshState(now: Boolean = false) {
        if (!onScreen || (asking && !now) || showing == null) return
        asking = true
        pool.execute {
            val computer = store.computer
            val client = computer?.let { DeckClient(it, store.token()) }
            val state = client?.call("GET", DeckStore.STATE)
            val forgotten = state?.status == 401 && store.unpaired(client.token)
            main.post {
                asking = false
                if (isDestroyed || computer == null) return@post
                if (forgotten) lost(computer.name)
                when {
                    state == null -> if (++unanswered >= UNANSWERED) say(getString(R.string.deck_unreachable_status, computer.name), wrong = true)
                    state.stranger -> say(getString(R.string.deck_stranger, computer.name), wrong = true)
                    state.status == 200 -> {
                        unanswered = 0
                        say(connected(computer, state.air), wrong = false)
                        state.json?.let { showState(it, computer) }
                    }
                }
            }
        }
    }

    private fun connected(computer: Computer, air: Boolean): String =
        getString(R.string.deck_connected, if (air) getString(R.string.deck_bluetooth) else computer.last.orEmpty())

    /** The header's state, said again only when it changes: what the last call heard, the poll's too. */
    private fun say(text: String, wrong: Boolean) {
        if (text == said) return
        said = text
        if (wrong) status?.wrong(text) else status?.note(text)
    }

    private fun trackpadOn() {
        val pad = trackpad
        if (onScreen && pad != null && pad.width > 0 && workspaces?.page == TRACKPAD && store.computer != null) {
            link.start(TrackpadLink.Size(pad.widthUnits, pad.heightUnits, Trackpad.RESOLUTION))
        } else {
            link.stop()
        }
    }

    private fun showTrackpad(state: TrackpadLink.State) {
        val name = store.computer?.name.orEmpty()
        val status = trackpadStatus ?: return
        when (state) {
            TrackpadLink.State.CONNECTING -> status.busy(getString(R.string.deck_trackpad_connecting))
            TrackpadLink.State.READY -> status.note("")
            TrackpadLink.State.OLDER -> status.wrong(getString(R.string.deck_older, name))
            TrackpadLink.State.ACCESS -> status.wrong(getString(R.string.deck_trackpad_access, name))
            TrackpadLink.State.REFUSED -> status.wrong(getString(R.string.deck_trackpad_refused, name))
            TrackpadLink.State.UNREACHABLE -> status.wrong(getString(R.string.deck_unreachable_status, name))
            TrackpadLink.State.STRANGER -> status.wrong(getString(R.string.deck_stranger, name))
            TrackpadLink.State.FORGOTTEN -> {
                showing?.let { if (store.computer == null) return lost(it.name) }
                status.wrong(getString(R.string.deck_forgotten, name))
            }
        }
    }

    /**
     * What plays and how loud. The music as the desktop's dashboard: the cover in dots at the start, and
     * beside it the player, the song and its keys; on a tall card, the cover above them. The volume
     * beside it, its figure in dots over its LEDs and its keys, lined up with the music's.
     */
    private fun musicPage(): View {
        volumeColumn = null
        val page = LinearLayout(this).apply {
            orientation = if (rail) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            isBaselineAligned = false
        }
        cover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            // With nothing playing, its dots unlit.
            background = LayerDrawable(arrayOf(rounded(Nihil.SURFACE, dp(Nihil.Radius.CARD)), UnlitDots(this@DeckActivity, dp(DeckFit.PITCH))))
            clipToOutline = true
            contentDescription = getString(R.string.deck_cover)
        }
        player = mono(getString(R.string.deck_music))
        track = text(getString(R.string.deck_nothing_playing), Nihil.Text.LARGE, Nihil.INK, fonts.sansMedium).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        artist = text("", Nihil.Text.BODY, Nihil.DIM).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val previous = circle(LineIcon.Shape.PREVIOUS, R.string.deck_previous) { media("previous") }
        val toggle = circle(LineIcon.Shape.PLAY, R.string.deck_toggle, big = true) { media("toggle") }
        play = toggle
        val next = circle(LineIcon.Shape.NEXT, R.string.deck_next) { media("next") }
        transport = listOf(previous, toggle, next)
        val keys = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        transport.forEach { keys.addView(it) }
        val words = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        words.addView(player, llp(MATCH, WRAP))
        words.addView(track, llp(MATCH, WRAP).apply { topMargin = dp(8) })
        words.addView(artist, llp(MATCH, WRAP).apply { topMargin = dp(4) })
        val gap = View(this)
        words.addView(gap, llp(MATCH, dp(8)))
        words.addView(keys, llp(WRAP, WRAP))
        val block = LinearLayout(this).apply { isBaselineAligned = false }
        block.addView(cover, llp(dp(DeckFit.LEAST_COVER), dp(DeckFit.LEAST_COVER)))
        block.addView(words, llp(0, WRAP, 1f))
        musicBlock = block
        musicWords = words
        musicGap = gap
        page.addView(card(block) { w, h -> fitMusic(w, h) }, if (rail) llp(0, MATCH, 3f) else llp(MATCH, 0, 1f))

        volumeTitle = mono(getString(R.string.deck_volume_title)).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
        // The figure and its unit on one baseline.
        val level = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            isScreenReaderFocusable = true
            contentDescription = getString(R.string.deck_volume_title)
        }
        volumeLevel = level
        volume = text("--", Nihil.Dots.LARGE, Nihil.INK, fonts.dot)
        level.addView(volume)
        level.addView(mono("%"), llp(WRAP, WRAP).apply { marginStart = dp(6) })
        meter = LedGauge(this, warns = false, dot = DeckFit.LED.toFloat(), space = DeckFit.LED_GAP.toFloat())
        turnKeys = listOf(
            circle(LineIcon.Shape.MINUS, R.string.deck_volume_down) { turn("down") },
            circle(LineIcon.Shape.PLUS, R.string.deck_volume_up) { turn("up") },
        )
        val turn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        turnKeys.forEach { turn.addView(it) }
        if (!rail) {
            // Upright, a strip under the music: its title and figure at the start, its LEDs and keys at the end.
            val said = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            said.addView(volumeTitle, llp(WRAP, WRAP))
            said.addView(level, llp(WRAP, WRAP))
            val strip = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isBaselineAligned = false
            }
            strip.addView(said, llp(0, WRAP, 1f))
            strip.addView(meter, llp(WRAP, WRAP))
            strip.addView(turn, llp(WRAP, WRAP).apply { marginStart = dp(24) })
            page.addView(card(strip) { w, _ -> fitStrip(w) }, llp(MATCH, WRAP).apply { topMargin = dp(DeckFit.GAP) })
            return page
        }
        val loudness = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        loudness.addView(volumeTitle, llp(WRAP, WRAP))
        loudness.addView(View(this), llp(0, 0, 1f))
        loudness.addView(level, llp(WRAP, WRAP))
        loudness.addView(meter, llp(WRAP, WRAP).apply { topMargin = dp(12) })
        loudness.addView(View(this), llp(0, dp(8), 1f))
        loudness.addView(turn, llp(WRAP, WRAP))
        volumeColumn = loudness
        page.addView(card(loudness) { w, h -> fitVolume(w, h) }, llp(0, MATCH, 1.4f).apply { marginStart = dp(DeckFit.GAP) })
        return page
    }

    /** How big text of [size] sp is here, in dp, as Android scales it with the text's size. */
    private fun sp(size: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size, resources.displayMetrics) / resources.displayMetrics.density

    /** The music's card laid out for its room: the cover beside the words, or above them on a tall card. */
    private fun fitMusic(w: Int, h: Int) {
        val block = musicBlock ?: return
        val words = musicWords ?: return
        val density = resources.displayMetrics.density
        val fit = DeckFit.music((w - dp(2 * DeckFit.SIDE)) / density, (h - dp(2 * DeckFit.END)) / density, ::sp)
        music = fit
        val stacked = fit.stacked
        val along = if (stacked) Gravity.CENTER_HORIZONTAL else Gravity.START
        block.orientation = if (stacked) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        block.gravity = if (stacked) Gravity.CENTER_HORIZONTAL else Gravity.CENTER_VERTICAL
        (cover?.layoutParams as? LinearLayout.LayoutParams)?.apply {
            width = dp(fit.cover)
            height = dp(fit.cover)
            marginEnd = if (stacked) 0 else dp(DeckFit.GAP)
            bottomMargin = if (stacked) dp(DeckFit.GAP) else 0
        }
        (words.layoutParams as LinearLayout.LayoutParams).apply {
            width = if (stacked) MATCH else 0
            weight = if (stacked) 0f else 1f
        }
        words.gravity = along
        words.minimumHeight = if (stacked) 0 else dp(fit.block).toInt()
        listOf(player, track, artist).forEach { it?.gravity = along }
        track?.maxLines = fit.titleLines
        (musicGap?.layoutParams as? LinearLayout.LayoutParams)?.apply {
            height = dp(if (stacked) DeckFit.GAP else 8)
            weight = if (stacked) 0f else 1f
        }
        transport.forEachIndexed { i, key ->
            fitKey(key, if (i == 1) fit.keys.play else fit.keys.skip, big = i == 1, gap = if (i == 0) 0 else fit.keys.gap)
        }
        if (coverSize != fit.cover) {
            coverSize = fit.cover
            paintCover()
        }
        volumeSize?.let { (vw, vh) -> fitVolume(vw, vh) }
    }

    /** The volume's card, lined up with the music's beside it: its title with the player, its keys with the music's. */
    private fun fitVolume(w: Int, h: Int) {
        volumeSize = w to h
        val column = volumeColumn ?: return
        val fit = music
        val density = resources.displayMetrics.density
        val loud = DeckFit.volume((w - dp(2 * DeckFit.SIDE)) / density, fit?.block ?: 0f, fit?.stacked == true, ::sp)
        volume?.setTextSize(TypedValue.COMPLEX_UNIT_SP, loud.figure)
        meter?.count = loud.leds
        column.minimumHeight = if (fit == null) 0 else dp(fit.block).toInt()
        column.gravity = if (fit?.stacked == true) Gravity.CENTER_HORIZONTAL else Gravity.START
        turnKeys.forEachIndexed { i, key -> fitKey(key, loud.keys.skip, big = false, gap = if (i == 0) 0 else loud.keys.gap) }
    }

    /** The volume upright, a strip under the music: its figure and how many LEDs, for its width. */
    private fun fitStrip(w: Int) {
        val loud = DeckFit.strip((w - dp(2 * DeckFit.SIDE)) / resources.displayMetrics.density, ::sp)
        volume?.setTextSize(TypedValue.COMPLEX_UNIT_SP, loud.figure)
        meter?.count = loud.leds
        turnKeys.forEachIndexed { i, key -> fitKey(key, loud.keys.skip, big = false, gap = if (i == 0) 0 else loud.keys.gap) }
    }

    /** The computer's apps and the sites, side by side; upright, the sites under the apps, as tall as their rows. */
    private fun appsPage(): View {
        val page = LinearLayout(this).apply {
            orientation = if (rail) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            isBaselineAligned = false
        }
        val apps = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        appsGrid = apps
        page.addView(panel(R.string.deck_apps, apps, { w, h -> fitApps(w, h) }), if (rail) llp(0, MATCH, 3f) else llp(MATCH, 0, 1f))
        val webs = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        websGrid = webs
        val sites = panel(R.string.deck_webs, webs, { w, h -> fitWebs(w, h) }, most = if (rail) 0f else 0.4f)
        page.addView(sites, if (rail) llp(0, MATCH, 2f).apply { marginStart = dp(DeckFit.GAP) } else llp(MATCH, WRAP).apply { topMargin = dp(DeckFit.GAP) })
        return page
    }

    private fun panel(title: Int, grid: LinearLayout, fit: (Int, Int) -> Unit, most: Float = 0f): View = Fitted(this, fit, most).apply {
        background = rounded(Nihil.VOID, dp(Nihil.Radius.DRAWER), dp(1), Nihil.LINE)
        // The title at 20 from the edge, as the other cards'; the cells keep 4 of their own.
        setPadding(dp(PANEL), dp(DeckFit.END), dp(PANEL), dp(4))
        addView(LinearLayout(this@DeckActivity).apply {
            orientation = LinearLayout.VERTICAL
            addView(mono(getString(title)), llp(WRAP, WRAP).apply { marginStart = dp(DeckFit.SIDE - PANEL) })
            addView(ScrollView(this@DeckActivity).apply {
                isVerticalScrollBarEnabled = false
                addView(grid, llp(MATCH, WRAP))
            }, llp(MATCH, 0, 1f))
        }, lp(MATCH, MATCH))
    }

    /** How many apps a row holds and how tall it is, for the room the panel has. */
    private fun fitApps(w: Int, h: Int) {
        appsColumns = DeckFit.columns(across(w), resources.configuration.fontScale, least = 3, most = 10)
        appsCell = DeckFit.cell(rows(h))
        (appsGrid?.getChildAt(0) as? ReorderGrid)?.let {
            it.columns = appsColumns
            it.minCell = dp(appsCell)
        }
    }

    private fun fitWebs(w: Int, h: Int) {
        websColumns = DeckFit.columns(across(w), resources.configuration.fontScale, least = 2, most = 6)
        websCell = DeckFit.cell(rows(h))
        (websGrid?.getChildAt(0) as? ReorderGrid)?.let {
            it.columns = websColumns
            it.minCell = dp(websCell)
        }
    }

    /** A panel's width inside, in dp. */
    private fun across(w: Int): Float = (w - dp(2 * PANEL)) / resources.displayMetrics.density

    /** The height its rows have, under its title, in dp; -1 where the panel takes what it is given. */
    private fun rows(h: Int): Float = if (h < 0) -1f else (h - dp(DeckFit.END + 4)) / resources.displayMetrics.density - sp(Nihil.Text.LABEL) * DeckFit.MONO

    /** A card: void, its line, and what is in it centred, or from the top and scrolling where large text makes it taller. */
    private fun card(content: View, fit: (Int, Int) -> Unit): View = Fitted(this, fit).apply {
        background = rounded(Nihil.VOID, dp(Nihil.Radius.DRAWER), dp(1), Nihil.LINE)
        setPadding(dp(DeckFit.SIDE), dp(DeckFit.END), dp(DeckFit.SIDE), dp(DeckFit.END))
        val holder = FrameLayout(this@DeckActivity)
        holder.addView(content, lp(MATCH, WRAP, Gravity.CENTER))
        addView(ScrollView(this@DeckActivity).apply {
            isVerticalScrollBarEnabled = false
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(holder, lp(MATCH, WRAP))
        }, lp(MATCH, MATCH))
    }

    private fun refresh() {
        if (showing == null) return
        pool.execute {
            val computer = store.computer ?: return@execute
            val client = DeckClient(computer, store.token())
            val apps = client.call("GET", "/v1/apps", null, this)
            val state = if (apps != null && apps.status == 200) client.call("GET", DeckStore.STATE, null, this) else null
            store.save(computer)
            val forgotten = apps?.status == 401 && store.unpaired(client.token)
            main.post {
                if (isDestroyed) return@post
                if (apps == null) {
                    unanswered = UNANSWERED
                    say(getString(R.string.deck_unreachable_status, computer.name), wrong = true)
                    return@post
                }
                if (apps.status == 401) {
                    if (forgotten) lost(computer.name)
                    return@post
                }
                if (apps.stranger) {
                    say(getString(R.string.deck_stranger, computer.name), wrong = true)
                    return@post
                }
                unanswered = 0
                say(connected(computer, apps.air), wrong = false)
                apps.json?.optJSONArray("apps")?.let { list ->
                    val named = (0 until list.length()).mapNotNull { i ->
                        list.optJSONObject(i)?.let { o -> o.optString("id").takeIf(String::isNotEmpty)?.let { it to o.optString("name") } }
                    }
                    showApps(named, computer)
                }
                state?.json?.let { showState(it, computer) }
            }
        }
    }

    private fun showState(state: JSONObject, computer: Computer) {
        learn(state, computer)
        val media = state.optJSONObject("media")
        // The player's name over the song, as the dashboard says it.
        val name = media?.optString("player")?.trim().orEmpty()
        player?.renew(if (name.isEmpty()) getString(R.string.deck_music) else name.replaceFirstChar { it.titlecase(resources.configuration.locales[0]) })
        if (media == null) {
            track?.renew(getString(R.string.deck_nothing_playing))
            artist?.renew("")
            playing = false
        } else {
            track?.renew(media.optString("title").ifEmpty { media.optString("player") })
            artist?.renew(media.optString("artist"))
            playing = media.optBoolean("playing")
        }
        showCover(media?.optString("cover").orEmpty())
        // Polled every 2.5 s: what is the same stays as it is drawn.
        val key = if (playing) LineIcon.Shape.PAUSE else LineIcon.Shape.PLAY
        if ((play?.drawable as? LineIcon)?.shape != key) play?.setImageDrawable(LineIcon(key, Nihil.VOID))
        showVolume(state.optJSONObject("volume"))
        lit(caffeineKey, state.optBoolean("caffeine"))
        lit(nightKey, state.optBoolean("night"))
        lit(focusKey, Focus.on(this))
    }

    /** What the computer says of its Bluetooth, kept: the deck reaches it so with no network in common. */
    private fun learn(state: JSONObject, computer: Computer) {
        if (store.learn(state, computer)) askForBluetooth()
    }

    /** Once, when the computer is on Bluetooth: Android's question for nearby devices. */
    private fun askForBluetooth() {
        val computer = store.computer ?: return
        if (!onScreen || notifying || computer.psm == null || store.askedBluetooth || BleLink.allowed(this)) return
        store.askedBluetooth = true
        requestPermissions(BleLink.PERMISSIONS, REQUEST_BLUETOOTH)
    }

    private fun showCover(token: String) {
        if (cover == null || token == coverShown) return
        coverShown = token
        coverPicture = null
        if (token.isEmpty()) return paintCover()
        val computer = store.computer ?: return
        val size = dp(maxOf(coverSize, DeckFit.LEAST_COVER))
        pool.execute {
            val bytes = DeckClient(computer, store.token()).call("GET", "/v1/cover?c=" + Uri.encode(token))?.takeIf { it.status == 200 }?.bytes
            val picture = bytes?.let { runCatching { Pictures.decode(it, size) }.getOrNull() }
            main.post {
                if (isDestroyed || coverShown != token) return@post
                coverPicture = picture
                paintCover()
            }
        }
    }

    /** The cover in dots, as on the desktop's dashboard, as big as its card has room for. */
    private fun paintCover() {
        val view = cover ?: return
        val picture = coverPicture
        val painted = ++coverPainted
        if (picture == null) return view.setImageDrawable(null)
        val size = dp(maxOf(coverSize, DeckFit.LEAST_COVER))
        pool.execute {
            val dotted = runCatching {
                val square = Bitmap.createScaledBitmap(picture, size, size, true)
                DotRender.render(DotRender.grid(square, dp(DeckFit.PITCH)), size, size)
            }.getOrNull()
            main.post {
                if (!isDestroyed && painted == coverPainted) view.setImageBitmap(dotted)
            }
        }
    }

    /** The volume, drawn and said: what TalkBack reads there, and hears after a key that turns it. */
    private fun showVolume(level: JSONObject?): String {
        val muted = level?.optBoolean("muted") == true
        volume?.text = if (level == null) "--" else level.optInt("level").toString()
        volume?.setTextColor(if (muted) Nihil.MUTED else Nihil.INK)
        volumeTitle?.renew(getString(if (muted) R.string.deck_muted else R.string.deck_volume_title))
        meter?.set(if (level == null || muted) 0 else level.optInt("level"), false)
        val spoken = when {
            level == null -> getString(R.string.deck_volume_title)
            muted -> getString(R.string.deck_volume_title) + ", " + getString(R.string.deck_muted)
            else -> getString(R.string.deck_volume_level, level.optInt("level"))
        }
        volumeLevel?.contentDescription = spoken
        return spoken
    }

    private fun showApps(apps: List<Pair<String, String>>, computer: Computer) {
        val holder = appsGrid ?: return
        val order = store.appsOrder
        val sorted = apps.sortedWith(compareBy({ order.indexOf(it.first).let { i -> if (i < 0) Int.MAX_VALUE else i } }, { it.second.lowercase() }))
        val grid = ReorderGrid(this, appsColumns, dp(appsCell))
        val reorder = { from: Int, to: Int ->
            val moved = Order.move(sorted, from, to)
            store.appsOrder = moved.map { it.first }
            showApps(moved, computer)
        }
        grid.onReorder = reorder
        sorted.forEachIndexed { index, (id, name) ->
            val cell = tile(name, "app:$id", "/v1/apps/${Uri.encode(id)}/icon", name, computer) { open(JSONObject().put("app", id)) }
            grid.movable(cell)
            cell.setOnLongClickListener {
                popup.show(anchor = it, title = name, items = moves(index, sorted.size) { to -> reorder(index, to) })
                grid.arm(it) { popup.dismiss() }
                true
            }
            grid.addView(cell)
        }
        holder.removeAllViews()
        holder.addView(grid, llp(MATCH, WRAP))
    }

    private fun showWebs() {
        val holder = websGrid ?: return
        val computer = store.computer ?: return
        val webs = store.webs
        val grid = ReorderGrid(this, websColumns, dp(websCell))
        grid.fixedTail = 1
        val reorder = { from: Int, to: Int ->
            store.webs = Order.move(webs, from, to)
            showWebs()
        }
        grid.onReorder = reorder
        webs.forEachIndexed { index, web ->
            val cell = tile(web.title, "web:${web.url}", "/v1/favicon?url=" + URLEncoder.encode(web.url, "UTF-8"), web.title, computer) {
                open(JSONObject().put("url", web.url))
            }
            grid.movable(cell)
            cell.setOnLongClickListener {
                popup.show(anchor = it, title = web.title, items = moves(index, webs.size) { to -> reorder(index, to) } + listOf(
                    AppMenu.Item(LineIcon.Shape.TRASH, getString(R.string.deck_remove), confirm = true) {
                        store.webs = store.webs.filter { it.url != web.url }
                        showWebs()
                    },
                ))
                grid.arm(it) { popup.dismiss() }
                true
            }
            grid.addView(cell)
        }
        grid.addView(addTile())
        holder.removeAllViews()
        holder.addView(grid, llp(MATCH, WRAP))
    }

    /** Up and down for whoever can't drag: one place earlier or later in the grid. */
    private fun moves(index: Int, count: Int, to: (Int) -> Unit): List<AppMenu.Item> = listOfNotNull(
        Order.step(index, -1, count)?.let { AppMenu.Item(LineIcon.Shape.UP, getString(R.string.menu_move_up)) { to(it) } },
        Order.step(index, 1, count)?.let { AppMenu.Item(LineIcon.Shape.DOWN, getString(R.string.menu_move_down)) { to(it) } },
    )

    private fun tile(
        label: String,
        key: String,
        path: String,
        letterOf: String,
        computer: Computer,
        onTap: () -> Unit,
    ): View {
        val cell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(4), dp(14), dp(4), 0)
            background = ripple(dp(Nihil.Radius.CARD))
            contentDescription = label
            setOnClickListener { onTap() }
        }
        val size = dp(ICON)
        val holder = FrameLayout(this)
        val letter = text(Emoji.initial(letterOf), Nihil.Text.HEADING, Nihil.DIM).apply {
            gravity = Gravity.CENTER
            background = rounded(Nihil.SURFACE, dp(Nihil.Radius.CARD), dp(1), Nihil.LINE)
        }
        val icon = ImageView(this).apply { visibility = View.GONE }
        if (Prefs.get(this).iconStyle != IconStyle.COLOR) {
            icon.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
        }
        holder.addView(letter, lp(MATCH, MATCH))
        holder.addView(icon, lp(MATCH, MATCH))
        cell.addView(holder, llp(size, size))
        cell.addView(mono(label).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            maxLines = nameLines
            ellipsize = TextUtils.TruncateAt.END
        }, llp(MATCH, WRAP).apply { topMargin = dp(10) })
        picture(key, path, computer) { bitmap ->
            icon.setImageBitmap(bitmap)
            icon.visibility = View.VISIBLE
            letter.visibility = View.GONE
        }
        return cell
    }

    private fun addTile(): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(4), dp(14), dp(4), 0)
        background = ripple(dp(Nihil.Radius.CARD))
        contentDescription = getString(R.string.deck_add_web)
        setOnClickListener { addWeb() }
        addView(ImageView(this@DeckActivity).apply {
            setImageDrawable(LineIcon(LineIcon.Shape.PLUS, Nihil.DIM))
            pad(dp(11))
            background = rounded(0, dp(Nihil.Radius.CARD), dp(1), Nihil.LINE)
        }, llp(dp(46), dp(46)))
        addView(mono(getString(R.string.deck_add_web)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            maxLines = nameLines
            ellipsize = TextUtils.TruncateAt.END
        }, llp(MATCH, WRAP).apply { topMargin = dp(10) })
    }

    private fun picture(key: String, path: String, computer: Computer, ready: (Bitmap) -> Unit) {
        pictures[key]?.let { return ready(it) }
        val file = DeckCache.file(this, key)
        pool.execute {
            val bytes = file.takeIf { !DeckCache.stale(this, key) }?.readBytes()
                ?: DeckClient(computer, store.token()).call("GET", path)?.takeIf { it.status == 200 }?.bytes?.also { fetched ->
                    DeckCache.keep(this, key, fetched)
                }
            val bitmap = bytes?.let { Pictures.decode(it, dp(ICON)) } ?: return@execute
            main.post {
                if (isDestroyed) return@post
                pictures[key] = bitmap
                ready(bitmap)
            }
        }
    }

    private fun open(body: JSONObject) = send("/v1/open", body) { computer, _ -> getString(R.string.deck_opened, computer.name) }

    private fun media(action: String) = send("/v1/media", JSONObject().put("action", action)) { _, _ ->
        refreshState(now = true)
        null
    }

    @Suppress("DEPRECATION")
    private fun turn(action: String) = send("/v1/volume", JSONObject().put("action", action)) { _, reply ->
        volumeLevel?.announceForAccessibility(showVolume(reply.json))
        null
    }

    private fun lock() = send("/v1/lock", JSONObject()) { computer, _ -> getString(R.string.deck_locked, computer.name) }

    /** Do not disturb here and on the computer, as one key. */
    private fun focus() {
        val on = !Focus.on(this)
        Focus.turn(
            this, on,
            phoneDone = phone@{ ok ->
                if (isDestroyed) return@phone
                lit(focusKey, if (ok) on else !on)
                if (!ok) notice.show(getString(R.string.switch_failed, getString(R.string.act_focus)), wrong = true)
            },
            computerDone = computer@{ name, outcome ->
                if (isDestroyed) return@computer
                if (outcome == Focus.Computer.FORGOTTEN && name != null) return@computer lost(name)
                Focus.said(this, on, name, outcome)?.let { (text, wrong) -> notice.show(text, wrong) }
            },
        )
    }

    private fun toggle(kind: String, view: ImageView?, on: Int, off: Int) =
        send("/v1/$kind", JSONObject().put("action", "toggle"), missing = true) { computer, reply ->
            val now = reply.json?.optBoolean("on") == true
            lit(view, now)
            getString(if (now) on else off, computer.name)
        }

    private fun send(path: String, body: JSONObject, missing: Boolean = false, done: (Computer, DeckClient.Reply) -> String?) {
        pool.execute {
            val computer = store.computer ?: return@execute
            val client = DeckClient(computer, store.token())
            val reply = client.call("POST", path, body, this)
            store.save(computer)
            val forgotten = reply?.status == 401 && store.unpaired(client.token)
            main.post {
                if (isDestroyed) return@post
                when {
                    reply == null -> notice.show(getString(R.string.deck_unreachable_status, computer.name), wrong = true)
                    reply.status == 401 -> if (forgotten) lost(computer.name)
                    reply.status == 200 -> done(computer, reply)?.let { notice.show(it) }
                    missing && reply.status == 404 -> notice.show(getString(R.string.deck_older, computer.name), wrong = true)
                    else -> notice.show(message(reply, computer, ""), wrong = true)
                }
            }
        }
    }

    private fun message(reply: DeckClient.Reply?, computer: Computer, ok: String): String = when {
        reply == null -> getString(R.string.deck_unreachable_status, computer.name)
        reply.status == 401 -> getString(R.string.deck_forgotten, computer.name)
        reply.status == 200 -> ok
        reply.status == 503 -> getString(R.string.deck_busy, computer.name)
        reply.stranger -> getString(R.string.deck_stranger, computer.name)
        else -> getString(R.string.deck_refused, computer.name)
    }

    /** The computer no longer knows this phone: the pairing screen, saying so. */
    private fun lost(name: String) {
        pictures.clear()
        build()
        notice.show(getString(R.string.deck_forgotten, name), wrong = true)
    }

    /** Forgetting the computer takes a second tap: ringed in red, "Again to forget this computer". */
    private fun forgetKey(computer: Computer): ImageView {
        val key = circle(LineIcon.Shape.CLOSE, R.string.deck_forget) {}
        val r = dp(20f)
        val arming = Arming(key) { armed ->
            key.setImageDrawable(LineIcon(LineIcon.Shape.CLOSE, if (armed) Nihil.INK else Nihil.DIM))
            key.background = InsetDrawable(ripple(r, rounded(Nihil.SURFACE, r, dp(1), if (armed) Nihil.SIGNAL else Nihil.LINE)), dp(4))
            key.contentDescription = if (armed) againTo(getString(R.string.deck_forget)) else getString(R.string.deck_forget)
            if (armed) notice.show(againTo(getString(R.string.deck_forget)), hold = Nihil.DISARM)
        }
        key.setOnClickListener { arming.tap { forget(computer) } }
        return key
    }

    private fun forget(computer: Computer) {
        val client = DeckClient(computer, store.token())
        // Not in the pool: leaving the deck drops what waits there, and the computer has to hear it.
        Thread({ client.call("POST", "/v1/unpair", JSONObject()) }, "deck-unpair").start()
        store.unpaired(client.token)
        pictures.clear()
        build()
    }

    private fun addWeb() {
        val sheet = Sheet(this, getString(R.string.deck_add_web))
        val field = sheet.field("", getString(R.string.deck_add_web_hint), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        sheet.show(getString(R.string.save)) {
            val typed = field.text.toString().trim()
            val url = if (typed.contains("://")) typed else "https://$typed"
            val uri = Uri.parse(url)
            if ((uri.scheme == "http" || uri.scheme == "https") && !uri.host.isNullOrEmpty()) {
                val title = uri.host!!.removePrefix("www.")
                store.webs = store.webs.filter { it.url != url } + Web(url, title)
                showWebs()
                true
            } else {
                sheet.wrong(getString(R.string.web_invalid))
                false
            }
        }
    }

    /** A round key drawn [size] across, 48 to the touch when smaller. */
    private fun circle(shape: LineIcon.Shape, description: Int, big: Boolean = false, size: Int = 40, onTap: () -> Unit): ImageView =
        ImageView(this).apply {
            setImageDrawable(LineIcon(shape, if (big) Nihil.VOID else Nihil.DIM))
            contentDescription = getString(description)
            role(BUTTON)
            setOnClickListener { onTap() }
            layoutParams = llp(0, 0)
            fitKey(this, size, big)
        }

    /** A round key drawn [size] across now, in ink when [big], [gap] after the one before it. */
    private fun fitKey(key: ImageView, size: Int, big: Boolean, gap: Int = 0) {
        val r = dp(size / 2f)
        val edge = maxOf(size, Nihil.TOUCH)
        val inset = dp((edge - size) / 2)
        key.pad(dp(size * 0.27f).toInt() + inset)
        key.background = InsetDrawable(ripple(r, if (big) rounded(Nihil.INK, r) else rounded(Nihil.SURFACE, r, dp(1), Nihil.LINE)), inset)
        (key.layoutParams as? LinearLayout.LayoutParams)?.apply {
            width = dp(edge)
            height = dp(edge)
            marginStart = dp(gap)
        }
    }

    /** A key of the header; one that [toggles] is a toggle to TalkBack, on or off as the computer says. */
    private fun key(icon: Int, description: Int, toggles: Boolean = false, onTap: () -> Unit): ImageView = ImageView(this).apply {
        tag = icon
        pad(dp(14))
        contentDescription = getString(description)
        setOnClickListener { onTap() }
        if (toggles) role(android.widget.ToggleButton::class.java.name) { isActivated } else role(BUTTON)
        paint(this, false)
    }

    private fun lit(view: ImageView?, on: Boolean) {
        view ?: return
        view.stateDescription = getString(if (on) R.string.state_on else R.string.state_off)
        // Drawn again only when it turns: a key held keeps its ripple through a poll.
        if (view.isActivated == on) return
        view.isActivated = on
        paint(view, on)
    }

    /** Drawn 40 across, as before, in 48 to the touch. */
    private fun paint(view: ImageView, on: Boolean) {
        val r = dp(20f)
        view.setImageDrawable(getDrawable(view.tag as Int)?.mutate()?.apply { setTint(if (on) Nihil.VOID else Nihil.DIM) })
        view.background = InsetDrawable(ripple(r, if (on) rounded(Nihil.INK, r) else rounded(Nihil.SURFACE, r, dp(1), Nihil.LINE)), dp(4))
    }

    companion object {
        const val EXTRA_PAIRED = "paired"
        private const val TRACKPAD = 2
        private const val POLL = 2500L
        private const val UNANSWERED = 2      // polls in a row without an answer before the header says so
        private const val ICON = 46
        private const val PANEL = 16      // a panel's sides, where its cells keep 4 of their own
        private const val REQUEST_BLUETOOTH = 13
        private const val KEY_APART = 4   // the header's keys drawn 40 in 48: 12 between their rings
    }
}
