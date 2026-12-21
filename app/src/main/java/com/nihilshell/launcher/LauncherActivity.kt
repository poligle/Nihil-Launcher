package com.nihilshell.launcher

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.app.ActivityOptions
import android.app.AlarmManager
import android.app.SearchManager
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.graphics.ImageDecoder
import android.service.notification.NotificationListenerService
import android.text.format.DateFormat
import android.view.Gravity
import android.view.KeyEvent
import android.view.RoundedCorner
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsAnimation
import android.view.inputmethod.InputMethodManager
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import com.nihilshell.launcher.core.Bars
import com.nihilshell.launcher.core.Action
import com.nihilshell.launcher.core.ActionHost
import com.nihilshell.launcher.core.Actions
import com.nihilshell.launcher.core.AppEntry
import com.nihilshell.launcher.core.Entry
import com.nihilshell.launcher.core.Home
import com.nihilshell.launcher.core.HomeGrid
import com.nihilshell.launcher.core.Keys
import com.nihilshell.launcher.core.Markdown
import com.nihilshell.launcher.core.DotMatrix
import com.nihilshell.launcher.core.DotRender
import com.nihilshell.launcher.core.Apps
import com.nihilshell.launcher.core.Prefs
import com.nihilshell.launcher.core.Torch
import com.nihilshell.launcher.core.WebEntry
import com.nihilshell.launcher.core.Webs
import com.nihilshell.launcher.deck.Vector
import com.nihilshell.launcher.home.AppsWidget
import com.nihilshell.launcher.home.Arrange
import com.nihilshell.launcher.home.CalendarWidget
import com.nihilshell.launcher.home.AndroidWidgets
import com.nihilshell.launcher.home.Catalog
import com.nihilshell.launcher.home.HomeStore
import com.nihilshell.launcher.home.Kinds
import com.nihilshell.launcher.home.PhotoWidget
import com.nihilshell.launcher.system.Access
import com.nihilshell.launcher.privileged.Commands
import com.nihilshell.launcher.privileged.Privileged
import com.nihilshell.launcher.system.Glyph
import com.nihilshell.launcher.system.LockService
import com.nihilshell.launcher.ui.AppMenu
import com.nihilshell.launcher.ui.DrawerView
import com.nihilshell.launcher.ui.EASE
import com.nihilshell.launcher.ui.FrameView
import com.nihilshell.launcher.ui.Glass
import com.nihilshell.launcher.ui.HomeView
import com.nihilshell.launcher.ui.LineIcon
import com.nihilshell.launcher.ui.MATCH
import com.nihilshell.launcher.ui.Nihil
import com.nihilshell.launcher.ui.Notice
import com.nihilshell.launcher.ui.RootLayout
import com.nihilshell.launcher.ui.Sheet
import com.nihilshell.launcher.ui.WebDialog
import com.nihilshell.launcher.ui.WRAP
import com.nihilshell.launcher.ui.dp
import com.nihilshell.launcher.ui.escape
import com.nihilshell.launcher.ui.hasKeys
import com.nihilshell.launcher.ui.isTablet
import com.nihilshell.launcher.ui.lp
import java.net.URLEncoder
import java.text.Collator
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

class LauncherActivity :
    Activity(),
    HomeView.Host,
    DrawerView.Host,
    RootLayout.Listener,
    ActionHost,
    Arrange.Host,
    Glyph.Listener {
    private lateinit var prefs: Prefs
    private lateinit var store: HomeStore
    private lateinit var root: RootLayout
    private lateinit var home: HomeView
    private lateinit var arrange: Arrange
    private lateinit var frame: FrameView
    private lateinit var drawer: DrawerView
    private lateinit var noticeView: Notice
    private lateinit var popup: AppMenu
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private val photos = java.util.concurrent.Executors.newSingleThreadExecutor { Thread(it, "photo").apply { isDaemon = true } }
    private var actions: List<Action> = emptyList()

    private var drawerProgress = 0f
    private var settle: ValueAnimator? = null
    private var bandTop = 0
    private var bandBottom = 0
    private var imeBottom = 0
    private var receiving = false
    private var charging: Boolean? = null
    private var resumed = false
    private var backCallback: OnBackInvokedCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs.get(this)
        store = HomeStore.get(this)
        Apps.init(this)
        Torch.init(this)
        Glass.start(this) { if (::root.isInitialized) redraw(root) }

        @Suppress("DEPRECATION")
        window.setDecorFitsSystemWindows(false)
        window.isNavigationBarContrastEnforced = false
        @Suppress("DEPRECATION")
        window.isStatusBarContrastEnforced = false
        Bars.apply(window, this)

        popup = AppMenu(this)
        home = HomeView(this, this)
        arrange = Arrange(this, home, this)
        frame = FrameView(this)
        drawer = DrawerView(this, this)
        noticeView = Notice(this)
        root = RootLayout(this, this).apply {
            addView(home, lp(MATCH, MATCH))
            addView(frame, lp(MATCH, MATCH))
            addView(arrange, lp(MATCH, MATCH))
            addView(drawer, lp(MATCH, MATCH))
            addView(noticeView, lp(WRAP, WRAP, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        }
        setContentView(root)

        drawer.accessibilityPaneTitle = getString(R.string.drawer_open)
        home.reach(
            openDrawer = { openDrawer("") },
            actions = listOf(
                R.string.home_arrange to { arrange.begin() },
                R.string.home_add_widget to { addWidget() },
                R.string.drawer_open to { openDrawer("") },
                R.string.search_hint to { openDrawer("", keyboard = true) },
                R.string.deck_title to { openDeck() },
                R.string.tasks_title to { openTasks() },
                R.string.act_wallpaper to { openStudio() },
                R.string.web_add to { addWeb() },
                R.string.act_nihil to { openSettings() },
            ),
        )
        root.scrollableAt = { x, y, dy -> home.scrollableAt(x, y, dy) }
        root.backgroundAt = { x, y -> home.backgroundAt(x, y) }
        root.widgetAt = { x, y -> home.liftAt(x, y) }
        root.setOnApplyWindowInsetsListener { _, insets ->
            applyInsets(insets)
            insets
        }
        root.setWindowInsetsAnimationCallback(object : WindowInsetsAnimation.Callback(DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
            override fun onProgress(insets: WindowInsets, running: MutableList<WindowInsetsAnimation>): WindowInsets {
                if (running.any { it.typeMask and WindowInsets.Type.ime() != 0 }) applyInsets(insets)
                return insets
            }
        })

        actions = Actions.all(this, this)
        Apps.listen(appsChanged)
        Webs.listen(websChanged)
        prefs.listen(prefsChanged)
        store.listen(homeChanged)
        Torch.listen(torchChanged)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            backCallback = OnBackInvokedCallback { back() }
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, backCallback!!)
        }

        home.setDim(prefs.dimWallpaper)
        setProgress(0f)
        refreshApps()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        runCatching {
            WallpaperManager.getInstance(this).setWallpaperOffsets(window.decorView.windowToken, 0.5f, 0.5f)
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching { AndroidWidgets.host(this).startListening() }
        home.started(true)
        Vector.start(this)
        register()
        home.updateClock(animate = false)
        updateAlarm()
        Glyph.listen(this)
        if (Access.hasNotificationAccess(this) && !Glyph.connected) {
            runCatching { NotificationListenerService.requestRebind(Access.glyphComponent(this)) }
        }
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        Bars.apply(window, this)
        updateHomeShowing()
        home.updateClock(animate = false)
        updateAlarm()
        Webs.fetchIcons(this, prefs.webs)
        if (!prefs.wallpaperSeeded && Access.isDefaultHome(this)) offerWallpaper()
        Glass.start(this) { if (::root.isInitialized) redraw(root) }
    }

    private fun redraw(view: View) {
        view.invalidate()
        view.background?.invalidateSelf()
        if (view is ViewGroup) for (i in 0 until view.childCount) redraw(view.getChildAt(i))
    }

    override fun onPause() {
        resumed = false
        updateHomeShowing()
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        updateHomeShowing()
    }

    private fun updateHomeShowing() {
        Glyph.homeShowing = resumed && drawerProgress == 0f
    }

    override fun onStop() {
        arrange.stop()
        runCatching { AndroidWidgets.host(this).stopListening() }
        super.onStop()
        home.started(false)
        unregister()
        Glyph.unlisten(this)
        popup.dismiss()
        settle?.cancel()
        setProgress(0f)
        drawer.closed()
        hideKeyboard()
    }

    override fun onDestroy() {
        Apps.unlisten(appsChanged)
        Webs.unlisten(websChanged)
        prefs.unlisten(prefsChanged)
        store.unlisten(homeChanged)
        Torch.unlisten(torchChanged)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            backCallback?.let { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it) }
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            popup.dismiss()
            if (drawerProgress > 0f) animateDrawer(open = false)
            // Home, on the home screen already: what's being arranged is kept, or else the first page.
            if (arrange.active) arrange.apply() else if (resumed) home.show(0)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        back()
    }

    private fun back() {
        when {
            popup.showing -> popup.dismiss()
            arrange.active -> arrange.discard()
            drawerProgress > 0f -> animateDrawer(open = false)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (arrange.active && !popup.showing) return arrange.key(event) || super.onKeyDown(keyCode, event)
        if (escape(event) { back() }) return true
        val shortcut = event.isCtrlPressed || event.isMetaPressed
        when (Keys.onHome(keyCode, event.unicodeChar, shortcut, drawerProgress > 0f)) {
            Keys.Does.DRAWER -> openDrawer("")
            Keys.Does.TYPE -> openDrawer(String(Character.toChars(event.unicodeChar)))
            Keys.Does.MENU -> homeMenu(root.width / 2f, root.height / 2f)
            Keys.Does.PREVIOUS -> home.show(home.page - 1)
            Keys.Does.NEXT -> home.show(home.page + 1)
            Keys.Does.NOTHING -> return super.onKeyDown(keyCode, event)
        }
        return true
    }

    override fun onSearchRequested(): Boolean {
        openDrawer("")
        return true
    }

    private var keyboardOnce = false

    /** The drawer without a swipe: from a key, typing into its search, or from TalkBack's actions. */
    private fun openDrawer(typed: String, keyboard: Boolean = false) {
        if (arrange.active) return
        popup.dismiss()
        if (typed.isNotEmpty()) drawer.type(typed)
        if (drawerProgress >= 1f) {
            drawer.opened(keyboard, hasKeys)
        } else {
            keyboardOnce = keyboard
            animateDrawer(open = true)
        }
    }

    private fun applyInsets(insets: WindowInsets) {
        val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
        val side = dp(6)
        val left = max(bars.left, side)
        val right = max(bars.right, side)
        bandTop = max(bars.top, dp(24))
        bandBottom = max(Bars.bottom(this, insets, bars.bottom), dp(10))
        imeBottom = insets.getInsets(WindowInsets.Type.ime()).bottom

        val corner = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius ?: 0
        val radius = if (corner > 0) (corner - side).toFloat().coerceIn(dp(18f), dp(34f)) else dp(26f)

        frame.setFrame(left, bandTop, right, bandBottom, radius)
        home.setCard(left, bandTop, right, bandBottom)
        // The keys of arranging stand over the bottom the system keeps for its gestures.
        val gestures = insets.getInsets(WindowInsets.Type.systemGestures() or WindowInsets.Type.navigationBars()).bottom
        arrange.insets(left, right, bandBottom, gestures)
        val bottom = max(bandBottom, imeBottom)
        drawer.setInsets(bars.left, bandTop, bars.right, bottom)
        noticeBottom = bottom + dp(28)
        placeNotice()
        setProgress(drawerProgress)
    }

    private var noticeBottom = 0

    // Over the row of keys while arranging, else where it always was.
    private fun placeNotice() {
        (noticeView.layoutParams as android.widget.FrameLayout.LayoutParams).bottomMargin =
            if (arrange.active) arrange.row + dp(Nihil.TOUCH) / 2 + dp(16) else noticeBottom
        noticeView.requestLayout()
    }

    private fun setProgress(value: Float) {
        drawerProgress = value.coerceIn(0f, 1f)
        frame.progress = drawerProgress
        drawer.translationY = frame.cardBottom - bandTop
        drawer.alpha = Nihil.reveal(drawerProgress)
        drawer.visibility = if (drawerProgress > 0f) View.VISIBLE else View.INVISIBLE
        home.alpha = 1f - (drawerProgress / 0.35f).coerceIn(0f, 1f)
        home.translationY = -drawerProgress * dp(36f)
        home.importantForAccessibility =
            if (drawerProgress > 0.5f) View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS else View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        updateHomeShowing()
    }

    private fun animateDrawer(open: Boolean, velocity: Float = 0f) {
        settle?.cancel()
        val target = if (open) 1f else 0f
        val distance = abs(target - drawerProgress)
        if (distance < 0.001f) {
            setProgress(target)
            settled(open)
            return
        }
        val speed = (abs(velocity) / (frame.travel * 3f)).coerceIn(0f, 1f)
        settle = ValueAnimator.ofFloat(drawerProgress, target).apply {
            duration = (Nihil.DRAWER * distance * (1f - 0.45f * speed)).toLong().coerceAtLeast(120L)
            interpolator = EASE
            addUpdateListener { setProgress(it.animatedValue as Float) }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (settle === animation) settle = null
                    if (!cancelled) settled(open)
                }
            })
            start()
        }
        if (!open) hideKeyboard()
    }

    private fun settled(open: Boolean) {
        if (open) {
            drawer.opened(prefs.keyboardOnOpen || keyboardOnce, hasKeys)
        } else {
            drawer.closed()
            hideKeyboard()
        }
        keyboardOnce = false
    }

    override val progress: Float get() = drawerProgress

    override val travel: Float get() = frame.travel

    override fun canCloseFrom(y: Float): Boolean = drawer.canCloseFrom(y - drawer.translationY)

    override fun onGrab() {
        settle?.cancel()
        settle = null
        popup.dismiss()
        hideKeyboard()
    }

    override fun onDrag(progress: Float) = setProgress(progress)

    override fun onRelease(velocityY: Float) {
        val open = when {
            velocityY < -root.flingVelocity -> true
            velocityY > root.flingVelocity -> false
            else -> drawerProgress > 0.5f
        }
        animateDrawer(open, velocityY)
    }

    override fun onSwipeDown() {
        openShade()
    }

    override fun onDoubleTap() {
        if (prefs.doubleTapLock) lockScreen()
    }

    override fun onLongPress(x: Float, y: Float) {
        root.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
        homeMenu(x, y)
    }

    private fun homeMenu(x: Float, y: Float) {
        popup.show(
            anchor = root,
            title = getString(R.string.app_name),
            point = x.toInt() to y.toInt(),
            items = listOf(
                AppMenu.Item(LineIcon.Shape.PENCIL, getString(R.string.home_arrange)) { arrange.begin() },
                AppMenu.Item(LineIcon.Shape.PLUS, getString(R.string.home_add_widget)) { addWidget() },
                AppMenu.Item(LineIcon.Shape.IMAGE, getString(R.string.act_wallpaper)) { openStudio() },
                AppMenu.Item(LineIcon.Shape.WEB, getString(R.string.web_add)) { addWeb() },
                AppMenu.Item(LineIcon.Shape.SETTINGS, getString(R.string.act_nihil)) { openSettings() },
            ),
        )
    }

    private val appsChanged: () -> Unit = { refreshApps() }

    private val websChanged: () -> Unit = { refreshApps() }

    private val homeChanged: () -> Unit = { refreshApps() }

    private val torchChanged: (Boolean) -> Unit = { drawer.setContent(entries(), prefs.hidden, actions, prefs.iconStyle) }

    private val prefsChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            Prefs.ICONS -> {
                Apps.clearIcons()
                Webs.clearIcons()
                refreshApps()
                onUnread(Glyph.unread)
            }
            Prefs.FAVORITE_ICONS, Prefs.HIDDEN -> refreshApps()
            Prefs.WEBS -> {
                refreshApps()
                Webs.fetchIcons(this, prefs.webs)
            }
            Prefs.DIM -> {
                home.setDim(prefs.dimWallpaper)
                Glass.start(this) { if (::root.isInitialized) redraw(root) }
            }
            Prefs.GLASS -> recreate()
            Prefs.GLYPH -> onUnread(Glyph.unread)
        }
    }

    private fun refreshApps() {
        // A list never given its apps takes the defaults once, as soon as the apps are read.
        val unchosen = Home.instances(store.state.on, "apps").filter { !Home.chosen(store.state, it) }
        if (unchosen.isNotEmpty() && Apps.loaded) {
            val defaults = defaultFavorites()
            store.update { s -> unchosen.fold(s) { acc, list -> Home.setKeys(acc, list, defaults) } }
            return
        }
        val webs = prefs.webs
        home.setHome(arrange.now ?: store.state, { key -> Apps.find(key) ?: webs.firstOrNull { it.key == key } }, prefs.favoriteIcons, prefs.iconStyle, arrange.extra)
        drawer.setContent(entries(webs), prefs.hidden, actions, prefs.iconStyle)
    }

    private var sortedApps: List<AppEntry>? = null
    private var sortedWebs: List<String> = emptyList()
    private var sorted: List<Entry> = emptyList()

    /** The apps and the webs in one order: sorted again only when either changes, not on every refresh. */
    private fun entries(webs: List<WebEntry> = prefs.webs): List<Entry> {
        if (webs.isEmpty()) return Apps.all
        val apps = Apps.all
        val names = webs.map { it.key + "\n" + it.label }
        if (apps === sortedApps && names == sortedWebs) return sorted
        val collator = Collator.getInstance()
        sorted = (apps + webs).sortedWith { a, b -> collator.compare(a.label, b.label) }
        sortedApps = apps
        sortedWebs = names
        return sorted
    }

    private fun defaultFavorites(): List<String> {
        val intents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://")),
        )
        return intents.mapNotNull { intent ->
            val info = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) ?: return@mapNotNull null
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == "android") null else Apps.byPackage(pkg)?.key
        }.distinct()
    }

    private fun launchApp(entry: AppEntry, from: View) {
        val bounds = Rect().also { from.getGlobalVisibleRect(it) }
        val options = ActivityOptions.makeClipRevealAnimation(from, 0, 0, from.width, from.height).toBundle()
        runCatching { Apps.launch(entry, bounds, options) }
            .onFailure { notice(getString(R.string.launch_failed, entry.label), wrong = true) }
    }

    /** Add to home, remove, move up and down: in [inList] when held on a list, else in the list of the page in sight that has it. */
    private fun homeItems(key: String, inList: String? = null): ArrayList<AppMenu.Item> {
        val page = home.page
        val list = inList?.takeIf { key in Home.keys(store.state, it) } ?: Home.listWith(store.state, key, page)
        val keys = list?.let { Home.keys(store.state, it) }.orEmpty()
        val index = keys.indexOf(key)
        val items = ArrayList<AppMenu.Item>()
        if (list != null && index >= 0) {
            items += AppMenu.Item(LineIcon.Shape.MINUS, getString(R.string.menu_remove_home)) {
                store.update { Home.setKeys(it, list, Home.keys(it, list) - key) }
            }
            if (index > 0) items += AppMenu.Item(LineIcon.Shape.UP, getString(R.string.menu_move_up)) { store.update { Home.moveKey(it, list, key, -1) } }
            if (index < keys.size - 1) {
                items += AppMenu.Item(LineIcon.Shape.DOWN, getString(R.string.menu_move_down)) { store.update { Home.moveKey(it, list, key, 1) } }
            }
        } else {
            items += AppMenu.Item(LineIcon.Shape.PLUS, getString(R.string.menu_add_home)) {
                store.update { s -> Home.listOn(s, page).let { (t, to) -> Home.addKey(t, to, key) } }
            }
        }
        return items
    }

    private fun showWebMenu(web: WebEntry, from: View, list: String? = null) {
        val items = homeItems(web.key, list)
        items += AppMenu.Item(LineIcon.Shape.PENCIL, getString(R.string.web_edit)) {
            WebDialog.show(this, web) { edited ->
                prefs.saveWeb(edited, replacing = web.url)
                if (edited.key != web.key) store.update { Home.rename(it, web.key, edited.key) }
            }
        }
        items += AppMenu.Item(LineIcon.Shape.TRASH, getString(R.string.deck_remove), confirm = true) {
            prefs.removeWeb(web.url)
            store.update { Home.forget(it, web.key) }
        }
        popup.show(anchor = from, title = web.label, items = items)
    }

    private fun addWeb() = WebDialog.show(this, null) { web ->
        prefs.saveWeb(web)
        notice(getString(R.string.web_added, web.label))
    }

    private fun openWeb(web: WebEntry, from: View) {
        val options = ActivityOptions.makeClipRevealAnimation(from, 0, 0, from.width, from.height).toBundle()
        if (!Webs.open(this, web, options)) notice(getString(R.string.open_failed), wrong = true)
    }

    private fun showAppMenu(entry: AppEntry, from: View, list: String? = null) {
        val items = homeItems(entry.key, list)
        if (entry.key in prefs.hidden) {
            items += AppMenu.Item(LineIcon.Shape.CHECK, getString(R.string.menu_unhide)) { prefs.unhide(entry.key) }
        } else {
            items += AppMenu.Item(LineIcon.Shape.HIDE, getString(R.string.menu_hide)) {
                prefs.hide(entry.key)
                store.update { Home.forget(it, entry.key) }
            }
        }
        val privileged = Privileged.canAct(this, entry.packageName, entry.isPersonal)
        val offer = if (privileged) Commands.offer(entry.system, entry.suspended, entry.packageName in prefs.paused) else Commands.Offer.NONE
        if (offer != Commands.Offer.NONE) {
            val pause = offer == Commands.Offer.PAUSE
            items += AppMenu.Item(
                if (pause) LineIcon.Shape.PAUSE else LineIcon.Shape.PLAY,
                getString(if (pause) R.string.menu_pause else R.string.menu_resume),
            ) {
                Privileged.pause(this, entry.packageName, pause) { now ->
                    if (now != null) prefs.paused(entry.packageName, pause && now)
                    if (now != pause) notice(getString(R.string.switch_failed, entry.label), wrong = true)
                }
            }
        }
        items += AppMenu.Item(LineIcon.Shape.INFO, getString(R.string.menu_info)) {
            runCatching { Apps.showInfo(entry, Rect().also { from.getGlobalVisibleRect(it) }) }
        }
        if (entry.canUninstall) {
            items += AppMenu.Item(LineIcon.Shape.TRASH, getString(R.string.menu_uninstall), confirm = true) {
                start(Apps.uninstallIntent(entry))
            }
        }
        if (privileged) {
            items += AppMenu.Item(LineIcon.Shape.STOP, getString(R.string.menu_force_stop), confirm = true) {
                Privileged.forceStop(this, entry.packageName) { ok ->
                    notice(getString(if (ok) R.string.app_stopped else R.string.switch_failed, entry.label), wrong = !ok)
                }
            }
        }
        popup.show(
            anchor = from,
            title = entry.label,
            items = items,
            shortcuts = Apps.shortcuts(entry),
            style = prefs.iconStyle,
            onShortcut = { shortcut: ShortcutInfo, view: View ->
                val bounds = Rect().also { view.getGlobalVisibleRect(it) }
                runCatching { Apps.startShortcut(shortcut, bounds, null) }
                    .onFailure { notice(getString(R.string.launch_failed, shortcut.shortLabel), wrong = true) }
            },
        )
    }

    override fun launch(entry: Entry, from: View) = when (entry) {
        is AppEntry -> launchApp(entry, from)
        is WebEntry -> openWeb(entry, from)
    }

    override fun menu(entry: Entry, from: View) = when (entry) {
        is AppEntry -> showAppMenu(entry, from)
        is WebEntry -> showWebMenu(entry, from)
    }

    override fun menu(entry: Entry, from: View, list: String) = when (entry) {
        is AppEntry -> showAppMenu(entry, from, list)
        is WebEntry -> showWebMenu(entry, from, list)
    }

    override fun openShade() {
        if (!Access.expandNotifications(this)) notice(getString(R.string.shade_failed), wrong = true)
    }

    override fun run(action: Action) {
        val closes = Actions.closes(action, this)
        val ok = Actions.run(action, this)
        if (ok && closes) animateDrawer(open = false)
    }

    override fun copy(text: String) {
        getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("NIHIL", text))
        notice("${getString(R.string.calc_copied)}: $text")
    }

    override fun webSearch(query: String) {
        val web = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query)
        val fallback = Intent(Intent.ACTION_VIEW, Uri.parse("https://duckduckgo.com/?q=" + URLEncoder.encode(query, "UTF-8")))
        start(web, fallback)
    }

    override fun hideKeyboard() {
        window.insetsController?.hide(WindowInsets.Type.ime())
    }

    override fun showKeyboard(view: View) {
        if (hasKeys) return
        view.post {
            window.insetsController?.show(WindowInsets.Type.ime())
            getSystemService(InputMethodManager::class.java)?.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    override val context: Context get() = this

    override fun start(vararg intents: Intent): Boolean {
        val ok = Access.startFirst(this, intents.toList())
        if (!ok) notice(getString(R.string.open_failed), wrong = true)
        return ok
    }

    override fun lockScreen() {
        if (LockService.lock()) return
        notice(getString(R.string.lock_needs_service), wrong = true)
        Access.startFirst(this, listOf(Access.lockServiceIntent()))
    }

    override fun openStudio() {
        startActivity(Intent(this, WallpaperActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun order(list: String, keys: List<String>) {
        store.update { Home.setKeys(it, list, keys + Home.keys(it, list).filter { key -> key !in keys }) }
    }

    override fun settle(names: Collection<String>, placed: Home.State) {
        if (arrange.active) arrange.settle(names, placed) else store.update { Home.settle(it, names, placed) }
    }

    override fun lift(list: String, key: String, row: View, rawX: Float, rawY: Float): Boolean {
        val widget = home.widget(list) as? AppsWidget ?: return false
        popup.dismiss()
        if (!arrange.liftApp(widget, key, row, rawX, rawY)) return false
        root.handOver(arrange)
        return true
    }

    override fun onHold(name: String, rawX: Float, rawY: Float) {
        popup.dismiss()
        arrange.lift(name, rawX, rawY)
        if (arrange.active) root.handOver(arrange)
    }

    // Move to…, while arranging: each list with its page, and a new one on the page in sight.
    override fun moveTo(list: String, key: String, row: View) {
        val now = arrange.now ?: return
        val items = Home.instances(now.on, "apps").filter { it != list }.map { to ->
            val label = getString(R.string.home_on_page, Kinds.label(this, to), (now.page[to] ?: 0) + 1)
            AppMenu.Item(LineIcon.Shape.HOME, label) { arrange.moveApp(list, key, to) }
        } + AppMenu.Item(LineIcon.Shape.PLUS, getString(R.string.home_new_list)) { arrange.moveApp(list, key, null) }
        popup.show(anchor = row, title = getString(R.string.home_move_to), items = items)
    }

    // Add a widget, from the home's menu or TalkBack: arranging, with the catalog open over its +.
    override fun addWidget() {
        arrange.begin()
        root.post { arrange.catalog() }
    }

    override val kept: Home.State get() = store.state

    override fun keep(state: Home.State) = store.set(state)

    override fun files(remove: List<String>, move: List<String>) = store.files(remove, move)

    override fun release(ids: List<Int>) {
        val host = AndroidWidgets.host(this)
        for (id in ids) runCatching { host.deleteAppWidgetId(id) }
    }

    override fun refresh() = refreshApps()

    override fun hold(on: Boolean) {
        root.holding = on
        if (on) {
            popup.dismiss()
            if (drawerProgress > 0f) animateDrawer(open = false)
        }
        placeNotice()
    }

    override fun catalog() {
        val now = arrange.now ?: return
        popup.dismiss()
        val shelf = Catalog.Shelf(this).section(null, Catalog.nihil(this, now) { kind -> arrange.add(kind) })
        for ((app, tiles) in AndroidWidgets.tiles(this) { info -> addAndroid(info) }) shelf.section(app, tiles)
        shelf.show()
    }

    override fun option(name: String, key: String, value: Any?) {
        if (arrange.active) arrange.option(name, key, value) else store.update { Home.option(it, name, key, value) }
    }

    // Another beside it, as big, where its page has room; a note's +.
    override fun another(name: String): Boolean {
        if (arrange.active) return false
        val s = store.state
        val index = s.page[name] ?: return false
        val page = home.pageAt(index) ?: return false
        val desk = page.desk ?: return false
        val box = page.layout?.laid?.get(name)?.box ?: return false
        val others = page.layout?.laid.orEmpty().filterKeys { it != name }.values.map { it.box }
        val to = HomeGrid.beside(box, box.w, box.h, others, desk)
        if (to == null) {
            notice(getString(R.string.home_no_room), Nihil.DISARM)
            return false
        }
        val (next, made) = Home.added(s, Home.kindOf(name), index, page.cls, to, desk.height, Home.Size(to.w, to.h))
        store.set(next)
        home.widget(made)?.added()
        return true
    }

    // ---- Android's widgets: bound, set up by their app if they ask, and put where the page has room ----

    private var widgetPending = -1

    private fun addAndroid(info: android.appwidget.AppWidgetProviderInfo) {
        val host = AndroidWidgets.host(this)
        val id = host.allocateAppWidgetId()
        widgetPending = id
        val manager = android.appwidget.AppWidgetManager.getInstance(this)
        if (runCatching { manager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null) }.getOrDefault(false)) {
            setUp(id)
            return
        }
        val ask = Intent(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
        @Suppress("DEPRECATION")
        runCatching { startActivityForResult(ask, REQUEST_BIND) }.onFailure { letGo(id) }
    }

    // Its app's settings first where it asks for them, unless they can wait.
    private fun setUp(id: Int) {
        val info = android.appwidget.AppWidgetManager.getInstance(this).getAppWidgetInfo(id) ?: return letGo(id)
        val optional = (info.widgetFeatures and android.appwidget.AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0
        if (info.configure != null && !optional) {
            widgetPending = id
            runCatching { AndroidWidgets.host(this).startAppWidgetConfigureActivityForResult(this, id, 0, REQUEST_CONFIGURE, null) }
                .onFailure { letGo(id) }
            return
        }
        place(id, info)
    }

    override fun configureWidget(id: Int) {
        widgetPending = -1
        runCatching { AndroidWidgets.host(this).startAppWidgetConfigureActivityForResult(this, id, 0, REQUEST_RECONFIGURE, null) }
    }

    private fun letGo(id: Int) {
        widgetPending = -1
        runCatching { AndroidWidgets.host(this).deleteAppWidgetId(id) }
        notice(getString(R.string.android_failed), Nihil.DISARM)
    }

    // While arranging, as NIHIL's own are added; otherwise where the page in sight has room, or on a new one.
    private fun place(id: Int, info: android.appwidget.AppWidgetProviderInfo) {
        widgetPending = -1
        val opts = mapOf<String, Any>("id" to id.toLong(), "provider" to info.provider.flattenToString())
        if (arrange.active) {
            arrange.add("android", opts)
            arrange.bound(id)
            return
        }
        val s = store.state
        val index = home.page
        val page = home.pageAt(index)
        val desk = page?.desk
        if (page == null || desk == null) return letGo(id)
        val density = resources.displayMetrics.density
        val w = HomeGrid.span(info.minWidth / density, desk)
        val h = maxOf((info.minHeight / density).toInt(), 48)
        val others = page.layout?.laid.orEmpty().values.map { it.box }
        val at = HomeGrid.column(w, h, others, desk)
        val (next, _) = if (at != null) {
            Home.added(s, "android", index, page.cls, at, desk.height, Home.Size(at.w, at.h), opts)
        } else {
            val box = HomeGrid.column(w, h.coerceAtMost(desk.height), emptyList(), desk) ?: return letGo(id)
            Home.added(s, "android", Home.pages(s), page.cls, box, desk.height, Home.Size(box.w, box.h), opts)
        }
        store.set(next)
    }

    // ---- Photos ----

    private var photoFor: String? = null

    @Suppress("DEPRECATION")
    override fun pickPhoto(name: String) {
        photoFor = name
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Intent(MediaStore.ACTION_PICK_IMAGES)
        } else {
            Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*")
        }
        runCatching { startActivityForResult(intent, REQUEST_PHOTO) }.onFailure {
            photoFor = null
            notice(getString(R.string.photo_failed), Nihil.DISARM)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val widget = widgetPending
        when (requestCode) {
            REQUEST_BIND -> if (widget >= 0) {
                if (resultCode == RESULT_OK) setUp(widget) else letGo(widget)
                return
            }
            REQUEST_CONFIGURE -> if (widget >= 0) {
                val info = android.appwidget.AppWidgetManager.getInstance(this).getAppWidgetInfo(widget)
                if (resultCode == RESULT_OK && info != null) place(widget, info) else letGo(widget)
                return
            }
            REQUEST_RECONFIGURE -> return
        }
        if (requestCode != REQUEST_PHOTO) return
        val name = photoFor ?: return
        photoFor = null
        val uri = data?.data
        if (resultCode == RESULT_OK && uri != null) setPhoto(name, uri)
    }

    // Copied on a thread: beside it as name.staged while the home is arranged, in its place otherwise.
    private fun setPhoto(name: String, uri: Uri) {
        val staged = arrange.active
        val dir = store.dir
        val to = java.io.File(dir, if (staged) "$name.staged" else name)
        val resolver = contentResolver
        photos.execute {
            val ok = runCatching { PhotoWidget.copy(resolver, uri, to) }.isSuccess
            main.post {
                when {
                    !ok -> notice(getString(R.string.photo_failed), Nihil.DISARM)
                    staged && arrange.active -> arrange.picture(name)
                    else -> {
                        if (staged) to.renameTo(java.io.File(dir, name))
                        store.update { Home.option(it, name, "v", ((it.opts[name]?.get("v") as? Long) ?: 0L) + 1) }
                    }
                }
            }
        }
    }

    override fun browse(url: String) {
        if (Markdown.host(url).isEmpty()) return
        start(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
    }

    override fun notice(text: CharSequence, hold: Long) = noticeView.show(text, hold = hold)

    override fun say(text: CharSequence, wrong: Boolean) = noticeView.show(text, wrong = wrong)

    override fun closeMenu() = popup.dismiss()

    override fun openTasks() {
        start(Intent(this, TasksActivity::class.java))
    }

    override fun openDeck() {
        start(Intent(this, DeckActivity::class.java))
    }

    override fun openSettings() {
        startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun notice(text: String, wrong: Boolean) = noticeView.show(text, wrong)

    override fun nextAlarmText(): String? {
        val next = getSystemService(AlarmManager::class.java)?.nextAlarmClock ?: return null
        val inMs = next.triggerTime - System.currentTimeMillis()
        val skeleton = (if (DateFormat.is24HourFormat(this)) "Hm" else "hm").let { if (inMs > DAY) "EEE$it" else it }
        val pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton)
        val text = SimpleDateFormat(pattern, Locale.getDefault()).format(next.triggerTime)
        if (inMs <= DAY) return text
        // Only the abbreviated day loses its full stop, not the "a. m." of a 12 hour clock.
        val day = SimpleDateFormat("EEE", Locale.getDefault()).format(next.triggerTime)
        return text.replace(day, day.removeSuffix("."))
    }

    override fun onUnread(packages: List<String>) {
        home.updateUnread(if (prefs.glyph) packages else emptyList(), prefs.iconStyle)
    }

    override fun onPulse(pulse: Glyph.Pulse) {
        if (prefs.glyph && Glyph.homeShowing) frame.pulse(pulse)
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_TIME_TICK -> home.updateClock(animate = true)
                Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_DATE_CHANGED -> {
                    home.updateClock(animate = true)
                    updateAlarm()
                }
                Intent.ACTION_BATTERY_CHANGED -> battery(intent)
                AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED -> updateAlarm()
            }
        }
    }

    private fun register() {
        if (receiving) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
        }
        val sticky = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(receiver, filter)
        }
        receiving = true
        sticky?.let { battery(it) }
    }

    private fun unregister() {
        if (!receiving) return
        runCatching { unregisterReceiver(receiver) }
        receiving = false
        charging = null
    }

    private fun battery(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (level < 0 || scale <= 0) return
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        if (charging == false && plugged && prefs.glyph && Glyph.homeShowing) frame.pulse(Glyph.Pulse.CHARGE)
        charging = plugged
        home.updateBattery(level * 100 / scale, plugged)
    }

    private fun offerWallpaper() {
        prefs.wallpaperSeeded = true
        val info = runCatching { packageManager.getPackageInfo(packageName, 0) }.getOrNull() ?: return
        if (info.firstInstallTime != info.lastUpdateTime) return
        Sheet(this, getString(R.string.wallpaper_title)).show(getString(R.string.wallpaper_use), getString(R.string.wallpaper_keep)) {
            seedWallpaper()
            true
        }
    }

    private fun seedWallpaper() {
        val bounds = windowManager.maximumWindowMetrics.bounds
        val (width, height) = DotMatrix.wallpaperSize(bounds.width(), bounds.height(), isTablet)
        val pitch = prefs.dotPitch
        val app = applicationContext
        Thread {
            val done = runCatching {
                val photo = DotRender.decodeCover(ImageDecoder.createSource(app.assets, DEFAULT_WALLPAPER), width, height)
                val dots = DotRender.render(DotRender.grid(photo, pitch), width, height)
                val id = WallpaperManager.getInstance(app).setBitmap(dots, null, true, WallpaperManager.FLAG_SYSTEM)
                Glass.remember(app, dots, id)
            }.isSuccess
            if (!done) runOnUiThread { if (!isDestroyed) notice(getString(R.string.wallpaper_failed), wrong = true) }
        }.start()
    }

    private fun updateAlarm() {
        home.updateAlarm(nextAlarmText()?.let { getString(R.string.alarm_next, it) })
    }

    override fun askCalendar() {
        requestPermissions(arrayOf(android.Manifest.permission.READ_CALENDAR), REQUEST_CALENDAR)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CALENDAR) CalendarWidget.permissionChanged()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        photoFor?.let { outState.putString(PHOTO_FOR, it) }
        if (widgetPending >= 0) outState.putInt(WIDGET_PENDING, widgetPending)
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        photoFor = savedInstanceState.getString(PHOTO_FOR)
        widgetPending = savedInstanceState.getInt(WIDGET_PENDING, -1)
    }

    private companion object {
        const val DAY = 24L * 60 * 60 * 1000
        const val DEFAULT_WALLPAPER = "wallpapers/night.jpg"
        const val REQUEST_PHOTO = 21
        const val REQUEST_CALENDAR = 22
        const val REQUEST_BIND = 23
        const val REQUEST_CONFIGURE = 24
        const val REQUEST_RECONFIGURE = 25
        const val WIDGET_PENDING = "widget.pending"
        const val PHOTO_FOR = "photo.for"
    }
}
