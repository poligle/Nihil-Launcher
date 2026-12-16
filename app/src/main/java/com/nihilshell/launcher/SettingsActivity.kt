package com.nihilshell.launcher

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.nihilshell.launcher.core.Apps
import com.nihilshell.launcher.core.Bars
import com.nihilshell.launcher.core.IconStyle
import com.nihilshell.launcher.core.Prefs
import com.nihilshell.launcher.deck.DeckStore
import com.nihilshell.launcher.privileged.Privileged
import com.nihilshell.launcher.privileged.Shizuku
import com.nihilshell.launcher.system.Access
import com.nihilshell.launcher.system.Glyph
import com.nihilshell.launcher.system.LockState
import com.nihilshell.launcher.ui.Toggle
import com.nihilshell.launcher.ui.Glass
import com.nihilshell.launcher.ui.LineIcon
import com.nihilshell.launcher.ui.MATCH
import com.nihilshell.launcher.ui.Nihil
import com.nihilshell.launcher.ui.Status
import com.nihilshell.launcher.ui.KeyButton
import com.nihilshell.launcher.ui.Choice
import com.nihilshell.launcher.ui.WRAP
import com.nihilshell.launcher.ui.Wordmark
import com.nihilshell.launcher.ui.dp
import com.nihilshell.launcher.ui.escape
import com.nihilshell.launcher.ui.llp
import com.nihilshell.launcher.ui.mono
import com.nihilshell.launcher.ui.ripple
import com.nihilshell.launcher.ui.rounded
import com.nihilshell.launcher.ui.rule
import com.nihilshell.launcher.ui.text

class SettingsActivity : Activity() {
    private lateinit var prefs: Prefs
    private lateinit var column: LinearLayout
    private lateinit var scroll: ScrollView
    private val fonts by lazy { Nihil.fonts(this) }

    private lateinit var homeStatus: TextView
    private lateinit var homeLed: View
    private lateinit var glyphSwitch: Toggle
    private lateinit var glyphSub: Status
    private lateinit var glyphTry: View
    private lateinit var lockSwitch: Toggle
    private lateinit var lockSub: Status
    private lateinit var shizukuStatus: TextView
    private lateinit var shizukuLed: View
    private lateinit var secureStatus: TextView
    private lateinit var secureLed: View
    private lateinit var grantKey: KeyButton
    private lateinit var hiddenList: LinearLayout
    private lateinit var statusHolder: LinearLayout
    private lateinit var gestureRow: LinearLayout
    private var statusEverywhere = false

    private val appsChanged: () -> Unit = { fillHidden() }
    private val shizukuChanged: (Shizuku.State) -> Unit = { refreshAccess() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs.get(this)
        Apps.init(this)
        @Suppress("DEPRECATION")
        window.setDecorFitsSystemWindows(false)
        window.isNavigationBarContrastEnforced = false
        Bars.apply(window, this)

        column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            setBackgroundColor(Nihil.VOID)
            addView(column, llp(MATCH, WRAP))
        }
        setContentView(scroll)
        scroll.setOnApplyWindowInsetsListener { _, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            column.setPadding(bars.left + dp(Nihil.Space.DRAWER_PADDING), bars.top + dp(28), bars.right + dp(Nihil.Space.DRAWER_PADDING), Bars.bottom(this, insets, bars.bottom) + dp(40))
            insets
        }

        build()
        savedInstanceState?.getInt(SCROLLED)?.let { y -> scroll.post { scroll.scrollTo(0, y) } }
        Apps.listen(appsChanged)
        Shizuku.listen(shizukuChanged)
    }

    override fun onResume() {
        super.onResume()
        Bars.apply(window, this)
        refreshAccess()
        fillHidden()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(SCROLLED, scroll.scrollY)
    }

    override fun onDestroy() {
        Apps.unlisten(appsChanged)
        Shizuku.unlisten(shizukuChanged)
        super.onDestroy()
    }

    private fun build() {
        column.addView(Wordmark(this, dp(30)), llp(WRAP, WRAP))
        column.addView(mono(getString(R.string.prefs_title)), llp(WRAP, WRAP).apply { topMargin = dp(6) })

        homeLed = View(this)
        homeStatus = body("")
        column.addView(
            row(getString(R.string.set_default), homeStatus, homeLed.also { it.layoutParams = llp(dp(10), dp(10)) }) {
                @Suppress("DEPRECATION")
                runCatching { startActivityForResult(Access.defaultHomeIntent(this), REQUEST_HOME) }
            },
            llp(MATCH, WRAP).apply { topMargin = dp(22) },
        )

        section(R.string.section_look)
        val icons = Choice(
            this,
            listOf(getString(R.string.icons_mono), getString(R.string.icons_grey), getString(R.string.icons_color)),
            prefs.iconStyle.ordinal,
        ) { prefs.iconStyle = IconStyle.entries[it] }
        column.addView(row(getString(R.string.set_icons), null, null, rule = false, onClick = null))
        column.addView(icons, llp(WRAP, WRAP).apply { bottomMargin = dp(8) })
        column.addView(rule(), llp(MATCH, dp(1)))
        column.addView(switchRow(getString(R.string.set_fav_icons), null, prefs.favoriteIcons) { prefs.favoriteIcons = it })
        column.addView(switchRow(getString(R.string.set_dim), null, prefs.dimWallpaper) { prefs.dimWallpaper = it })
        column.addView(
            switchRow(getString(R.string.set_glass), null, prefs.glass) {
                prefs.glass = it
                Glass.start(this) {}
                recreate()
            },
        )
        column.addView(
            row(getString(R.string.set_wallpaper), null, chevron()) {
                startActivity(Intent(this, WallpaperActivity::class.java))
            },
        )
        column.addView(
            row(getString(R.string.deck_title), null, chevron()) {
                startActivity(Intent(this, DeckActivity::class.java))
            },
        )
        val deck = DeckStore.get(this)
        column.addView(switchRow(getString(R.string.set_deck_screen), null, deck.keepScreenOn) { deck.keepScreenOn = it })

        column.addView(row(getString(R.string.set_statusbar), null, null, rule = false, onClick = null))
        statusHolder = LinearLayout(this)
        column.addView(statusHolder, llp(WRAP, WRAP).apply { bottomMargin = dp(8) })
        column.addView(rule(), llp(MATCH, dp(1)))
        gestureRow = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        gestureRow.addView(row(getString(R.string.set_pill), null, null, rule = false, onClick = null))
        gestureRow.addView(
            Choice(this, listOf(getString(R.string.bars_shown), getString(R.string.bars_hidden)), if (prefs.gestureBarHidden) 1 else 0) {
                prefs.gestureBarHidden = it == 1
                Bars.apply(window, this)
                scroll.requestApplyInsets()
            },
            llp(WRAP, WRAP).apply { bottomMargin = dp(8) },
        )
        gestureRow.addView(rule(), llp(MATCH, dp(1)))
        column.addView(gestureRow, llp(MATCH, WRAP))

        section(R.string.section_behaviour)
        column.addView(switchRow(getString(R.string.set_keyboard), null, prefs.keyboardOnOpen) { prefs.keyboardOnOpen = it })
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            column.addView(row(getString(R.string.set_language), null, chevron()) {
                Access.startFirst(
                    this,
                    listOf(
                        Intent(android.provider.Settings.ACTION_APP_LOCALE_SETTINGS, Uri.parse("package:$packageName")),
                        Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")),
                    ),
                )
            })
        }

        glyphSub = status()
        glyphSwitch = Toggle(this)
        column.addView(row(getString(R.string.set_glyph), glyphSub, glyphSwitch) {
            if (prefs.glyph && !Access.hasNotificationAccess(this)) {
                Access.startFirst(this, Access.notificationAccessIntents(this))
            } else {
                glyphSwitch.performClick()
            }
        })
        glyphSwitch.set(prefs.glyph)
        glyphTry = KeyButton(this, getString(R.string.glyph_try)).apply {
            setOnClickListener {
                finish()
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ Glyph.pulse(Glyph.Pulse.NOTIFY) }, 700)
            }
        }
        column.addView(glyphTry, llp(WRAP, WRAP).apply {
            topMargin = dp(16)
            bottomMargin = dp(12)
        })
        glyphSwitch.onChange = { on ->
            prefs.glyph = on
            if (on && !Access.hasNotificationAccess(this)) Access.startFirst(this, Access.notificationAccessIntents(this))
            refreshAccess()
        }

        lockSub = status()
        lockSwitch = Toggle(this)
        column.addView(row(getString(R.string.set_lock), lockSub, lockSwitch) {
            if (prefs.doubleTapLock && !Access.hasLockService(this)) {
                turnLockService(true)
            } else {
                lockSwitch.performClick()
            }
        })
        lockSwitch.set(prefs.doubleTapLock)
        lockSwitch.onChange = { on ->
            prefs.doubleTapLock = on
            if (on && !Access.hasLockService(this)) turnLockService(true) else if (!on) turnLockService(false)
            refreshAccess()
        }

        shizukuLed = View(this)
        shizukuStatus = body("")
        column.addView(row(getString(R.string.set_shizuku), shizukuStatus, shizukuLed.also { it.layoutParams = llp(dp(10), dp(10)) }) {
            when (Shizuku.state) {
                Shizuku.State.ASK -> Shizuku.ask()
                Shizuku.State.STOPPED -> Shizuku.manager(this)?.let { Access.startFirst(this, listOf(it)) }
                Shizuku.State.ALLOWED -> Unit
            }
        })

        secureLed = View(this)
        secureStatus = body("")
        grantKey = KeyButton(this, getString(R.string.secure_grant)).apply { setOnClickListener { grant() } }
        val secureEnd = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(grantKey, llp(WRAP, WRAP).apply { marginEnd = dp(16) })
            addView(secureLed, llp(dp(10), dp(10)))
        }
        column.addView(row(getString(R.string.set_secure), secureStatus, secureEnd, onClick = null))

        section(R.string.section_apps)
        hiddenList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        column.addView(hiddenList, llp(MATCH, WRAP))

        section(R.string.section_about)
        val version = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull().orEmpty()
        column.addView(body(getString(R.string.about_text, version)), llp(MATCH, WRAP))
        column.addView(body(getString(R.string.about_fonts)), llp(MATCH, WRAP).apply { topMargin = dp(10) })
        column.addView(body(getString(R.string.about_robot)), llp(MATCH, WRAP).apply { topMargin = dp(10) })
        column.addView(body(getString(R.string.about_icons)), llp(MATCH, WRAP).apply { topMargin = dp(10) })
        val site = KeyButton(this, getString(R.string.about_site)).apply {
            setOnClickListener {
                Access.startFirst(this@SettingsActivity, listOf(Intent(Intent.ACTION_VIEW, Uri.parse("https://nihilshell.com/android"))))
            }
        }
        column.addView(site, llp(WRAP, WRAP).apply { topMargin = dp(16) })
    }

    /** Hidden everywhere is offered while Shizuku can send it, and kept in view while it is chosen. */
    private fun fillStatusBar() {
        val offered = Privileged.shell || prefs.statusBar == Bars.EVERYWHERE
        if (statusHolder.childCount > 0 && offered == statusEverywhere) return
        statusEverywhere = offered
        statusHolder.removeAllViews()
        val labels = listOfNotNull(
            getString(R.string.bars_shown),
            getString(R.string.bars_hidden),
            getString(R.string.bars_everywhere).takeIf { offered },
        )
        statusHolder.addView(Choice(this, labels, prefs.statusBar.coerceAtMost(labels.size - 1)) { chooseStatusBar(it) })
    }

    private fun chooseStatusBar(level: Int) {
        val before = prefs.statusBar
        prefs.statusBar = level
        Bars.apply(window, this)
        scroll.requestApplyInsets()
        when {
            level == Bars.EVERYWHERE -> Privileged.statusBar(this, true) { ok -> if (!ok) statusFailed() }
            before == Bars.EVERYWHERE -> Privileged.statusBar(this, false) { ok -> if (!ok) statusFailed() }
        }
    }

    private fun statusFailed() {
        if (isDestroyed) return
        android.widget.Toast.makeText(this, getString(R.string.switch_failed, getString(R.string.set_statusbar)), android.widget.Toast.LENGTH_SHORT).show()
    }

    private fun refreshAccess() {
        fillStatusBar()
        gestureRow.visibility = if (Bars.gestures(this)) View.VISIBLE else View.GONE
        val isHome = Access.isDefaultHome(this)
        homeStatus.text = getString(if (isHome) R.string.set_default_on else R.string.set_default_off)
        homeLed.background = rounded(if (isHome) Nihil.INK else Nihil.OFF, dp(5f))

        val notifications = Access.hasNotificationAccess(this)
        when {
            prefs.glyph && !notifications -> glyphSub.wrong(getString(R.string.glyph_needs_access) + "\n" + getString(R.string.restricted_hint))
            prefs.glyph && !Glyph.connected -> glyphSub.wrong(getString(R.string.glyph_not_connected))
            prefs.glyph -> glyphSub.note(getString(R.string.glyph_listening))
            else -> glyphSub.note("")
        }
        glyphSub.visibility = if (glyphSub.text.isEmpty()) View.GONE else View.VISIBLE
        // The pulse is drawn by NIHIL's home: with the light off, or another home, there is nothing to try.
        glyphTry.visibility = if (prefs.glyph && isHome) View.VISIBLE else View.GONE
        when (Access.lockState(this, prefs.doubleTapLock)) {
            LockState.BLOCKED -> lockSub.wrong(getString(R.string.lock_blocked))
            LockState.NEEDS_SERVICE -> lockSub.wrong(getString(R.string.lock_needs_service) + "\n" + getString(R.string.restricted_hint))
            LockState.QUIET -> lockSub.note("")
        }
        lockSub.visibility = if (lockSub.text.isEmpty()) View.GONE else View.VISIBLE

        val shizuku = Shizuku.state
        shizukuStatus.text = getString(
            when (shizuku) {
                Shizuku.State.ALLOWED -> R.string.shizuku_allowed
                Shizuku.State.ASK -> R.string.shizuku_ask
                Shizuku.State.STOPPED -> if (Shizuku.outdated(this)) R.string.shizuku_outdated else R.string.shizuku_stopped
            },
        )
        shizukuLed.background = rounded(if (shizuku == Shizuku.State.ALLOWED) Nihil.INK else Nihil.OFF, dp(5f))
        val secure = Privileged.secure(this)
        secureStatus.text = getString(if (secure) R.string.secure_on else R.string.secure_off)
        secureLed.background = rounded(if (secure) Nihil.INK else Nihil.OFF, dp(5f))
        grantKey.visibility = if (Privileged.canGrant(this)) View.VISIBLE else View.GONE
    }

    /** With write secure settings NIHIL turns its service on itself; without, Android's Accessibility. */
    private fun turnLockService(on: Boolean) {
        if (Privileged.lockService(this, on)) {
            column.postDelayed({ if (!isDestroyed) refreshAccess() }, SETTLE)
        } else if (on) {
            Access.startFirst(this, listOf(Access.lockServiceIntent()))
        }
    }

    private fun grant() {
        grantKey.isEnabled = false
        Privileged.grant(this) {
            if (isDestroyed) return@grant
            grantKey.isEnabled = true
            refreshAccess()
        }
    }

    private fun fillHidden() {
        if (!this::hiddenList.isInitialized) return
        hiddenList.removeAllViews()
        val hidden = prefs.hidden.mapNotNull { Apps.find(it) }.sortedBy { it.label.lowercase() }
        if (hidden.isEmpty()) {
            hiddenList.addView(mono(getString(R.string.set_hidden_none)), llp(WRAP, WRAP).apply {
                topMargin = dp(8)
                bottomMargin = dp(8)
            })
            return
        }
        for (entry in hidden) {
            val show = KeyButton(this, getString(R.string.set_unhide)).apply {
                setOnClickListener {
                    prefs.unhide(entry.key)
                    fillHidden()
                }
            }
            hiddenList.addView(row(entry.label, null, show, onClick = null))
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_HOME) refreshAccess()
    }

    private fun section(title: Int) {
        column.addView(text(getString(title), Nihil.Text.HEADING, Nihil.INK, fonts.sans).apply { isAccessibilityHeading = true }, llp(MATCH, WRAP).apply {
            topMargin = dp(40)
            bottomMargin = dp(8)
        })
    }

    private fun body(value: String): TextView = text(value, Nihil.Text.CAPTION, Nihil.MUTED, fonts.sans).apply {
        setLineSpacing(dp(3f), 1f)
    }

    private fun status(): Status = Status(this, Nihil.Text.CAPTION, Nihil.MUTED, fonts.sans).apply {
        setLineSpacing(dp(3f), 1f)
    }

    private fun chevron(): View = android.widget.ImageView(this).apply {
        setImageDrawable(LineIcon(LineIcon.Shape.CHEVRON, Nihil.DIM))
        layoutParams = llp(dp(20), dp(20))
    }

    private fun switchRow(title: String, sub: String?, value: Boolean, onChange: (Boolean) -> Unit): View {
        val toggle = Toggle(this)
        toggle.set(value)
        toggle.onChange = onChange
        return row(title, sub?.let { body(it) }, toggle) { toggle.performClick() }
    }

    private fun row(title: String, sub: TextView?, trailing: View?, rule: Boolean = true, onClick: (() -> Unit)?): LinearLayout {
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(text(title, Nihil.Text.BODY, Nihil.INK, fonts.sans).apply {
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
            })
            if (sub != null) addView(sub, llp(MATCH, WRAP).apply { topMargin = dp(5) })
        }
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(56)
            setPadding(0, dp(14), 0, dp(14))
            addView(texts, llp(0, WRAP, 1f))
            if (trailing != null) {
                val params = trailing.layoutParams as? LinearLayout.LayoutParams ?: llp(WRAP, WRAP)
                params.marginStart = dp(16)
                addView(trailing, params)
            }
            if (onClick != null) {
                background = ripple(dp(Nihil.Radius.ROW))
                setOnClickListener { onClick() }
            }
        }
        if (trailing is Toggle) trailing.speaksThrough(line)
        if (!rule) return line
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(line, llp(MATCH, WRAP))
            addView(rule(), llp(MATCH, dp(1)))
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = escape(event) { finish() } || super.onKeyDown(keyCode, event)

    private companion object {
        const val REQUEST_HOME = 7
        const val SETTLE = 700L
        const val SCROLLED = "scrolled"
    }
}
