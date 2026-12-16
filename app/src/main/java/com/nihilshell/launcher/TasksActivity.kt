package com.nihilshell.launcher

import android.app.Activity
import android.app.PendingIntent
import android.content.ClipData
import android.content.Intent
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.TextUtils
import android.text.format.Formatter
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowInsets
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.nihilshell.launcher.core.Bars
import com.nihilshell.launcher.core.Order
import com.nihilshell.launcher.core.SyncGate
import com.nihilshell.launcher.core.TaskBoard
import com.nihilshell.launcher.deck.DeckClient
import com.nihilshell.launcher.deck.DeckStore
import com.nihilshell.launcher.deck.TasksStore
import com.nihilshell.launcher.deck.Vector
import com.nihilshell.launcher.deck.VectorAction
import com.nihilshell.launcher.ui.AppMenu
import com.nihilshell.launcher.ui.BUTTON
import com.nihilshell.launcher.ui.Arming
import com.nihilshell.launcher.ui.Choice
import com.nihilshell.launcher.ui.Emoji
import com.nihilshell.launcher.ui.EASE
import com.nihilshell.launcher.ui.IN_CUBIC
import com.nihilshell.launcher.ui.LineIcon
import com.nihilshell.launcher.ui.MATCH
import com.nihilshell.launcher.ui.Nihil
import com.nihilshell.launcher.ui.Notice
import com.nihilshell.launcher.ui.OUT_CUBIC
import com.nihilshell.launcher.ui.ReorderList
import com.nihilshell.launcher.ui.Sheet
import com.nihilshell.launcher.ui.Status
import com.nihilshell.launcher.ui.VectorBox
import com.nihilshell.launcher.ui.WRAP
import com.nihilshell.launcher.ui.againTo
import com.nihilshell.launcher.ui.dp
import com.nihilshell.launcher.ui.escape
import com.nihilshell.launcher.ui.llp
import com.nihilshell.launcher.ui.lp
import com.nihilshell.launcher.ui.mono
import com.nihilshell.launcher.ui.pad
import com.nihilshell.launcher.ui.role
import com.nihilshell.launcher.ui.rounded
import com.nihilshell.launcher.ui.ripple
import com.nihilshell.launcher.ui.text
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

class TasksActivity : Activity() {
    private lateinit var tasks: TasksStore
    private lateinit var status: Status
    private lateinit var tabs: Choice
    private lateinit var list: LinearLayout
    private lateinit var field: EditText
    private lateinit var notice: Notice
    private lateinit var box: VectorBox
    private lateinit var content: LinearLayout
    private lateinit var preview: ImageView
    private lateinit var vectorTitle: TextView
    private lateinit var vectorDetail: TextView
    private lateinit var emptyKeys: LinearLayout
    private lateinit var itemKeys: LinearLayout
    private lateinit var outgoing: LinearLayout
    private lateinit var outgoingPicture: ImageView
    private lateinit var outgoingTitle: TextView
    private var shown = false
    private var shownId: String? = null
    private var tapDoes = R.string.vector_pick
    private val vector: (String) -> Unit = { what -> vectorEvent(what) }
    private val popup by lazy { AppMenu(this) }
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val syncSoon = Runnable { sync() }
    private val gate = SyncGate()
    private var column = 0
    private var visible = false
    private var sheet: Sheet? = null
    private var editing: Pair<String, EditText>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tasks = TasksStore.get(this)
        @Suppress("DEPRECATION")
        window.setDecorFitsSystemWindows(false)
        window.isNavigationBarContrastEnforced = false
        Bars.apply(window, this)
        val fonts = Nihil.fonts(this)
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        column.addView(text(getString(R.string.tasks_title), Nihil.Text.HEADING, Nihil.INK).apply { isAccessibilityHeading = true }, llp(MATCH, WRAP))
        status = Status(this)
        column.addView(status, llp(MATCH, WRAP).apply { topMargin = dp(6) })
        column.addView(vectorBox(), llp(MATCH, WRAP).apply { topMargin = dp(18) })
        val chosen = savedInstanceState?.getInt(STATE_COLUMN, 0)?.coerceIn(0, TaskBoard.COLUMNS - 1) ?: 0
        tabs = Choice(this, titles(), chosen) { show(it) }
        column.addView(tabs, llp(MATCH, WRAP).apply { topMargin = dp(18) })
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(list, llp(MATCH, WRAP))
        }
        column.addView(scroll, llp(MATCH, 0, 1f).apply { topMargin = dp(12) })

        field = EditText(this).apply {
            typeface = fonts.mono
            setTextSize(TypedValue.COMPLEX_UNIT_SP, Nihil.Text.SMALL)
            setTextColor(Nihil.INK)
            setHintTextColor(Nihil.MUTED)
            hint = "+ " + getString(R.string.tasks_new)
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = EditorInfo.IME_ACTION_DONE
            setPadding(dp(Nihil.Space.FIELD_PADDING), 0, dp(Nihil.Space.FIELD_PADDING), 0)
            background = rounded(Nihil.SURFACE, dp(Nihil.Radius.CONTROL), dp(1), Nihil.LINE)
            setOnFocusChangeListener { _, focused ->
                background = rounded(Nihil.SURFACE, dp(Nihil.Radius.CONTROL), dp(1), if (focused) Nihil.MUTED else Nihil.LINE)
            }
            setOnEditorActionListener { _, _, _ ->
                val typed = text.toString()
                if (typed.isNotBlank()) {
                    tasks.add(typed)
                    setText("")
                    changed()
                }
                true
            }
        }
        Emoji.follow(field)
        column.addView(field, llp(MATCH, dp(Nihil.TOUCH)).apply { topMargin = dp(10) })

        notice = Notice(this)
        val root = FrameLayout(this).apply { setBackgroundColor(Nihil.VOID) }
        root.addView(column, lp(MATCH, MATCH))
        root.addView(notice, lp(WRAP, WRAP, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        root.setOnApplyWindowInsetsListener { _, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime() or WindowInsets.Type.displayCutout())
            val bottom = Bars.bottom(this, insets, bars.bottom)
            column.setPadding(bars.left + dp(Nihil.Space.DRAWER_PADDING), bars.top + dp(Nihil.Space.DRAWER_PADDING), bars.right + dp(Nihil.Space.DRAWER_PADDING), bottom + dp(16))
            (notice.layoutParams as FrameLayout.LayoutParams).bottomMargin = bottom + dp(84)
            insets
        }
        setContentView(root)
        show(chosen)
        savedInstanceState?.getString(STATE_TYPED)?.let { field.setText(it) }
        val editingId = savedInstanceState?.getString(STATE_EDITING)
        val card = tasks.board.cards.firstOrNull { it.id == editingId }
        if (card != null) {
            edit(card, savedInstanceState?.getString(STATE_EDITED) ?: card.text)
        } else {
            Vector.askToNotify(this)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_COLUMN, column)
        outState.putString(STATE_TYPED, field.text.toString())
        editing?.let { (id, input) ->
            outState.putString(STATE_EDITING, id)
            outState.putString(STATE_EDITED, input.text.toString())
        }
    }

    override fun onStart() {
        super.onStart()
        visible = true
        box.visibility = if (DeckStore.get(this).computer != null) View.VISIBLE else View.GONE
        Vector.listen(vector)
        Vector.start(this)
        box.busy = Vector.sending
        showVector(false)
    }

    override fun onResume() {
        super.onResume()
        Bars.apply(window, this)
        Vector.watching++
        sync()
    }

    override fun onPause() {
        Vector.watching--
        super.onPause()
    }

    override fun onStop() {
        visible = false
        // Changed just before leaving: it goes now, not when Tasks opens again.
        if (gate.dirty) sync()
        Vector.unlisten(vector)
        // With no one listening the lap would run on unseen; onStart puts it back.
        box.busy = false
        super.onStop()
    }

    override fun onDestroy() {
        sheet?.dismiss()
        main.removeCallbacks(syncSoon)
        worker.shutdown()
        super.onDestroy()
    }

    private fun vectorBox(): View {
        box = VectorBox(this).apply {
            isClickable = true
            contentDescription = getString(R.string.vector)
            setOnClickListener { tapVector() }
            accessibilityDelegate = object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.addAction(AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, getString(tapDoes)))
                }
            }
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(8), dp(12))
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(60)
        }
        preview = picture()
        row.addView(preview, llp(dp(48), dp(48)).apply { marginEnd = dp(14) })
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(mono(getString(R.string.vector)), llp(WRAP, WRAP))
        vectorTitle = text("", Nihil.Text.BODY, Nihil.INK).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        texts.addView(vectorTitle, llp(MATCH, WRAP).apply { topMargin = dp(5) })
        vectorDetail = mono()
        texts.addView(vectorDetail, llp(MATCH, WRAP).apply { topMargin = dp(4) })
        row.addView(texts, llp(0, WRAP, 1f))
        emptyKeys = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        emptyKeys.addView(vectorKey(getDrawable(R.drawable.mdi_clipboard), R.string.vector_paste) { paste() }, llp(dp(Nihil.TOUCH), dp(Nihil.TOUCH)).apply { marginStart = dp(4) })
        emptyKeys.addView(vectorKey(LineIcon(LineIcon.Shape.PLUS, Nihil.DIM), R.string.vector_pick) { pick() }, llp(dp(Nihil.TOUCH), dp(Nihil.TOUCH)))
        row.addView(emptyKeys, llp(WRAP, WRAP))
        content.addView(row, llp(MATCH, WRAP))
        itemKeys = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        content.addView(itemKeys, llp(MATCH, WRAP).apply { topMargin = dp(6) })
        box.addView(content, lp(MATCH, WRAP))

        outgoing = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            visibility = View.GONE
        }
        outgoingPicture = picture()
        outgoing.addView(outgoingPicture, llp(dp(48), dp(48)).apply { marginEnd = dp(14) })
        outgoingTitle = text("", Nihil.Text.BODY, Nihil.INK).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        outgoing.addView(outgoingTitle, llp(0, WRAP, 1f))
        box.addView(outgoing, lp(MATCH, MATCH))
        return box
    }

    private fun picture(): ImageView = ImageView(this).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, dp(Nihil.Radius.SMALL))
        }
    }

    /** Drawn 40 across, 8 apart, in 48 to the touch. */
    private fun vectorKey(icon: Drawable?, description: Int, onTap: () -> Unit): ImageView = ImageView(this).apply {
        val r = dp(20f)
        setImageDrawable(icon?.mutate()?.apply { setTint(Nihil.DIM) })
        pad(dp(14))
        background = InsetDrawable(ripple(r, rounded(Nihil.SURFACE, r, dp(1), Nihil.LINE)), dp(4))
        contentDescription = getString(description)
        role(BUTTON)
        setOnClickListener { onTap() }
    }

    private fun actionsOf(kind: String): List<String> = when (kind) {
        "text" -> listOf("copy", "save", "share", "discard")
        "image" -> listOf("copy", "save", "open", "share", "discard")
        else -> listOf("save", "open", "share", "discard")
    }

    private fun showVector(animate: Boolean) {
        val item = Vector.waiting(this)
        val key = Vector.held?.let { HELD + it.id } ?: item?.id
        if (shown && key == shownId) return
        when {
            !animate || !shown -> render(item)
            key == null -> content.animate().scaleX(0.25f).scaleY(0.25f).alpha(0f).setDuration(LEAVE)
                .setInterpolator(IN_CUBIC)
                .withEndAction {
                    if (isDestroyed) return@withEndAction
                    render(Vector.waiting(this))
                    content.scaleX = 1f
                    content.scaleY = 1f
                    content.alpha = 1f
                }.start()
            else -> {
                render(item)
                content.scaleX = 0.82f
                content.scaleY = 0.82f
                content.alpha = 0f
                content.animate().scaleX(1f).scaleY(1f).setDuration(Nihil.DRAWER).setInterpolator(OUT_CUBIC).start()
                android.animation.ObjectAnimator.ofFloat(content, View.ALPHA, 1f).apply {
                    duration = Nihil.NORMAL
                    interpolator = OUT_CUBIC
                }.start()
            }
        }
    }

    private fun render(item: Vector.Item?) {
        shown = true
        shownId = item?.id
        preview.setImageDrawable(null)
        preview.setPadding(0, 0, 0, 0)
        preview.visibility = View.VISIBLE
        Vector.held?.let {
            renderHeld(it)
            return
        }
        vectorTitle.visibility = if (item == null) View.GONE else View.VISIBLE
        vectorDetail.visibility = if (item == null || item.kind == "text") View.GONE else View.VISIBLE
        emptyKeys.visibility = if (item == null) View.VISIBLE else View.GONE
        itemKeys.visibility = if (item == null) View.GONE else View.VISIBLE
        itemKeys.removeAllViews()
        if (item == null) {
            preview.setImageDrawable(LineIcon(LineIcon.Shape.SWAP, Nihil.MUTED))
            preview.pad(dp(10))
            box.contentDescription = getString(R.string.vector)
            tapDoes = R.string.vector_pick
            return
        }
        vectorDetail.text = Formatter.formatShortFileSize(this, item.size)
        when (item.kind) {
            "text" -> {
                preview.visibility = View.GONE
                vectorTitle.text = item.text(2048).trim()
            }
            "image" -> {
                vectorTitle.text = item.name
                val size = dp(96)
                worker.execute {
                    val picture = Vector.thumbnail(item.file, size)
                    main.post { if (!isDestroyed && shownId == item.id) preview.setImageBitmap(picture) }
                }
            }
            else -> {
                vectorTitle.text = item.name
                preview.setImageDrawable(LineIcon(if (item.kind == "video") LineIcon.Shape.VIDEO else LineIcon.Shape.FILE, Nihil.DIM))
                preview.pad(dp(10))
            }
        }
        for (action in actionsOf(item.kind)) {
            val shape = when (action) {
                "copy" -> LineIcon.Shape.COPY
                "save" -> LineIcon.Shape.SAVE
                "open" -> LineIcon.Shape.OPEN
                "share" -> LineIcon.Shape.SHARE
                else -> LineIcon.Shape.CLOSE
            }
            itemKeys.addView(vectorKey(LineIcon(shape, Nihil.DIM), labelOf(action)) { act(action) }, llp(dp(Nihil.TOUCH), dp(Nihil.TOUCH)))
        }
        // What waits is read, not only the box's name, and a tap says what it does.
        val detail = if (vectorDetail.visibility == View.VISIBLE) vectorDetail.text else null
        box.contentDescription = listOfNotNull(getString(R.string.vector), vectorTitle.text.take(SPOKEN), detail).joinToString(", ")
        tapDoes = labelOf(actionsOf(item.kind).first())
    }

    /** What waits for the network, with its key to take it now. */
    private fun renderHeld(waits: Vector.Held) {
        shownId = HELD + waits.id
        val shape = when (waits.kind) {
            "image" -> LineIcon.Shape.IMAGE
            "video" -> LineIcon.Shape.VIDEO
            else -> LineIcon.Shape.FILE
        }
        preview.setImageDrawable(LineIcon(shape, Nihil.DIM))
        preview.pad(dp(10))
        vectorTitle.visibility = View.VISIBLE
        vectorTitle.text = waits.name
        vectorDetail.visibility = View.VISIBLE
        vectorDetail.text = getString(R.string.vector_held, Formatter.formatShortFileSize(this, waits.size))
        emptyKeys.visibility = View.GONE
        itemKeys.visibility = View.VISIBLE
        itemKeys.removeAllViews()
        itemKeys.addView(vectorKey(getDrawable(R.drawable.mdi_download), R.string.vector_take) { take() }, llp(dp(Nihil.TOUCH), dp(Nihil.TOUCH)))
        box.contentDescription = listOf(getString(R.string.vector), waits.name.take(SPOKEN), vectorDetail.text).joinToString(", ")
        tapDoes = R.string.vector_take
    }

    private fun take() {
        val computer = DeckStore.get(this).computer?.name.orEmpty()
        Vector.take(this) { got ->
            if (!got && !isDestroyed) notice.show(getString(R.string.deck_unreachable_status, computer), wrong = true)
        }
    }

    private fun labelOf(action: String): Int = when (action) {
        "copy" -> R.string.vector_copy
        "save" -> R.string.vector_save
        "open" -> R.string.vector_open
        "share" -> R.string.vector_share
        else -> R.string.vector_discard
    }

    private fun vectorEvent(what: String) {
        if (isDestroyed) return
        when (what) {
            "sending", "receiving" -> box.busy = true
            "missed" -> box.busy = Vector.sending
            "received" -> {
                box.busy = Vector.sending
                showVector(true)
                box.lap()
            }
            "used", "held" -> showVector(true)
            "sent" -> {
                box.busy = false
                box.lap()
            }
            "failed" -> {
                box.busy = false
                box.blink(Nihil.SIGNAL)
            }
        }
    }

    private fun tapVector() {
        val item = Vector.waiting(this)
        when {
            Vector.held != null -> take()
            item == null -> pick()
            else -> act(actionsOf(item.kind).first())
        }
    }

    private fun act(action: String) {
        val item = Vector.waiting(this) ?: return
        val uri = Vector.uri(this, item)
        when (action) {
            "copy" -> if (Vector.copy(this) && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                notice.show(getString(R.string.vector_copied))
            }
            "save" -> worker.execute {
                val saved = Vector.save(this)
                main.post { if (!isDestroyed) notice.show(getString(if (saved) R.string.vector_saved else R.string.vector_no_save), wrong = !saved) }
            }
            "open" -> {
                val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, item.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (runCatching { startActivity(view) }.isSuccess) Vector.use(this) else notice.show(getString(R.string.vector_none_opens), wrong = true)
            }
            "share" -> {
                val share = Intent(Intent.ACTION_SEND)
                if (item.kind == "text") {
                    share.setType("text/plain").putExtra(Intent.EXTRA_TEXT, item.text())
                } else {
                    share.setType(item.mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    share.clipData = ClipData.newRawUri(item.name, uri)
                }
                val chosen = Intent(this, VectorAction::class.java).setAction(VectorAction.SHARED)
                val callback = PendingIntent.getBroadcast(this, 2, chosen, PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                runCatching { startActivity(Intent.createChooser(share, null, callback.intentSender)) }
            }
            else -> Vector.discard(this)
        }
    }

    /** What this phone copied, unless a password manager says it is a secret: as on the computer. */
    private fun paste() {
        if (Vector.secret(this)) notice.show(getString(R.string.vector_secret), wrong = true) else send(Vector.clipboard(this))
    }

    private fun send(payload: Vector.Payload?) {
        if (payload == null) {
            notice.show(getString(R.string.vector_nothing), wrong = true)
            return
        }
        launch(payload)
        Vector.send(this, payload, slow = { if (!isDestroyed) notice.show(getString(R.string.vector_slow)) }) { outcome, computer ->
            if (isDestroyed || !visible) return@send false
            if (outcome != Vector.Outcome.SENT || !Vector.notifies(this)) notice.show(Vector.say(this, outcome, computer), wrong = outcome != Vector.Outcome.SENT)
            true
        }
    }

    private fun launch(payload: Vector.Payload) {
        val words = payload.text.isNotEmpty()
        outgoingTitle.text = if (words) payload.text.trim() else payload.name
        outgoingPicture.setPadding(0, 0, 0, 0)
        outgoingPicture.visibility = if (words) View.GONE else View.VISIBLE
        val shape = when (payload.kind) {
            "image" -> LineIcon.Shape.IMAGE
            "video" -> LineIcon.Shape.VIDEO
            else -> LineIcon.Shape.FILE
        }
        outgoingPicture.setImageDrawable(LineIcon(shape, Nihil.DIM))
        outgoingPicture.pad(dp(10))
        val size = dp(96)
        worker.execute {
            val picture = Vector.preview(this, payload, size) ?: return@execute
            main.post {
                if (isDestroyed) return@post
                outgoingPicture.setPadding(0, 0, 0, 0)
                outgoingPicture.setImageBitmap(picture)
            }
        }
        outgoing.animate().cancel()
        outgoing.scaleX = 1f
        outgoing.scaleY = 1f
        outgoing.alpha = 1f
        outgoing.visibility = View.VISIBLE
        content.alpha = 0f
        outgoing.animate().scaleX(0.06f).scaleY(0.06f).alpha(0f).setStartDelay(160).setDuration(520)
            .setInterpolator(IN_CUBIC)
            .withEndAction {
                outgoing.visibility = View.GONE
                content.animate().alpha(1f).setDuration(Nihil.NORMAL).setInterpolator(EASE).start()
            }.start()
    }

    private fun pick() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
        @Suppress("DEPRECATION")
        runCatching { startActivityForResult(intent, REQUEST_PICK) }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode == REQUEST_PICK && resultCode == RESULT_OK && uri != null) send(Vector.payload(this, uri))
    }

    private fun titles(): List<String> {
        val names = listOf(R.string.tasks_todo, R.string.tasks_doing, R.string.tasks_done)
        return names.mapIndexed { i, name -> getString(name) + " (" + tasks.board.cards.count { it.column == i } + ")" }
    }

    private fun show(index: Int) {
        column = index
        list.removeAllViews()
        val cards = tasks.board.cards.filter { it.column == index }
        if (cards.isEmpty()) {
            list.addView(text(getString(R.string.tasks_empty), Nihil.Text.BODY, Nihil.MUTED), llp(MATCH, WRAP).apply { topMargin = dp(16) })
        }
        val rows = ReorderList(this, dp(8))
        rows.onReorder = { from, to ->
            tasks.place(cards[from].id, index, to)
            changed()
        }
        for (card in cards) rows.addView(row(card, rows))
        list.addView(rows, llp(MATCH, WRAP))
        if (index == TaskBoard.COLUMNS - 1 && cards.isNotEmpty()) {
            val r = dp(22f)
            val broom = ImageView(this)
            val arming = Arming(broom) { armed ->
                broom.setImageDrawable(getDrawable(R.drawable.mdi_broom)?.mutate()?.apply { setTint(if (armed) Nihil.INK else Nihil.DIM) })
                broom.background = InsetDrawable(ripple(r, rounded(Nihil.SURFACE, r, dp(1), if (armed) Nihil.SIGNAL else Nihil.LINE)), dp(2))
                broom.contentDescription = if (armed) againTo(getString(R.string.tasks_clear_done)) else getString(R.string.tasks_clear_done)
                if (armed) notice.show(againTo(getString(R.string.tasks_clear_done)), hold = Nihil.DISARM)
            }
            list.addView(broom.apply {
                setImageDrawable(getDrawable(R.drawable.mdi_broom)?.mutate()?.apply { setTint(Nihil.DIM) })
                pad(dp(13))
                background = InsetDrawable(ripple(r, rounded(Nihil.SURFACE, r, dp(1), Nihil.LINE)), dp(2))
                contentDescription = getString(R.string.tasks_clear_done)
                role(BUTTON)
                setOnClickListener {
                    arming.tap {
                        tasks.remove(cards.map { it.id })
                        changed()
                    }
                }
            }, llp(dp(Nihil.TOUCH), dp(Nihil.TOUCH)).apply {
                topMargin = dp(14)
                gravity = Gravity.END
            })
        }
    }

    private fun row(card: TaskBoard.Card, rows: ReorderList): View = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(Nihil.TOUCH)
        setPadding(dp(14), 0, 0, 0)
        val r = dp(Nihil.Radius.ROW)
        background = ripple(r, rounded(Nihil.SURFACE, r, dp(1), Nihil.LINE))
        val dot = View(this@TasksActivity).apply {
            background = when (card.column) {
                0 -> rounded(0, dp(3f), dp(1), Nihil.MUTED)
                1 -> rounded(Nihil.INK, dp(3f))
                else -> rounded(Nihil.MUTED, dp(3f))
            }
        }
        addView(dot, llp(dp(6), dp(6)).apply { marginEnd = dp(12) })
        addView(text(card.text, Nihil.Text.BODY, if (card.column == 2) Nihil.MUTED else Nihil.INK).apply {
            setPadding(0, dp(10), 0, dp(10))
            if (card.column == 2) paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        }, llp(0, WRAP, 1f))
        addView(ImageView(this@TasksActivity).apply {
            setImageDrawable(LineIcon(LineIcon.Shape.PENCIL, Nihil.MUTED))
            pad(dp(15))
            background = InsetDrawable(ripple(dp(17f)), dp(6))
            contentDescription = getString(R.string.tasks_edit)
            role(BUTTON)
            setOnClickListener { edit(card) }
        }, llp(dp(Nihil.TOUCH), dp(Nihil.TOUCH)))
        setOnClickListener { menu(card, this) }
        rows.movable(this)
        setOnLongClickListener {
            rows.arm(it)
            true
        }
    }

    private fun menu(card: TaskBoard.Card, from: View) {
        val items = ArrayList<AppMenu.Item>()
        for (to in listOf(card.column - 1, card.column + 1)) {
            if (to !in 0 until TaskBoard.COLUMNS) continue
            val label = if (to < card.column) R.string.tasks_move_left else R.string.tasks_move_right
            items += AppMenu.Item(LineIcon.Shape.TASKS, getString(label)) {
                tasks.move(card.id, to)
                changed()
            }
        }
        // Up and down in its column, for whoever can't drag it there.
        val lane = TaskBoard.ordered(tasks.board.cards.filter { it.column == card.column })
        val at = lane.indexOfFirst { it.id == card.id }
        if (Order.step(at, -1, lane.size) != null) {
            items += AppMenu.Item(LineIcon.Shape.UP, getString(R.string.menu_move_up)) {
                tasks.shift(card.id, -1)
                changed()
            }
        }
        if (Order.step(at, 1, lane.size) != null) {
            items += AppMenu.Item(LineIcon.Shape.DOWN, getString(R.string.menu_move_down)) {
                tasks.shift(card.id, 1)
                changed()
            }
        }
        items += AppMenu.Item(LineIcon.Shape.PENCIL, getString(R.string.tasks_edit)) { edit(card) }
        items += AppMenu.Item(LineIcon.Shape.TRASH, getString(R.string.tasks_delete), confirm = true) {
            tasks.remove(listOf(card.id))
            changed()
        }
        popup.show(anchor = from, title = card.text, items = items)
    }

    private fun edit(card: TaskBoard.Card, draft: String = card.text) {
        val sheet = Sheet(this, getString(R.string.tasks_edit))
        val input = sheet.field(draft, getString(R.string.tasks_new), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        this.sheet = sheet
        editing = card.id to input
        sheet.show(getString(R.string.save), onDismiss = {
            if (this.sheet === sheet) {
                this.sheet = null
                editing = null
            }
        }) {
            val typed = input.text.toString()
            if (typed.isNotBlank()) {
                tasks.edit(card.id, typed)
                changed()
            }
            true
        }
    }

    private fun changed() {
        refresh()
        gate.changed()
        main.removeCallbacks(syncSoon)
        main.postDelayed(syncSoon, 600)
    }

    private fun refresh() {
        val keep = column
        val choice = Choice(this, titles(), keep) { show(it) }
        val parent = tabs.parent as LinearLayout
        val at = parent.indexOfChild(tabs)
        parent.removeViewAt(at)
        parent.addView(choice, at, tabs.layoutParams)
        tabs = choice
        show(keep)
    }

    private fun sync() {
        val store = DeckStore.get(this)
        val computer = store.computer
        if (computer == null) {
            status.note(getString(R.string.tasks_local))
            return
        }
        if (!gate.start()) return
        main.removeCallbacks(syncSoon)
        status.busy(getString(R.string.tasks_syncing))
        val body = tasks.json()
        val app = applicationContext
        SENDER.execute {
            val client = DeckClient(computer, store.token())
            val reply = client.call("POST", "/v1/tasks", body, app)
            store.save(computer)
            if (reply?.status == 401) store.unpaired(client.token)
            main.post {
                val json = reply?.json
                val took = reply?.status == 200 && json != null
                if (took) tasks.received(json)
                val again = gate.done(took)
                if (took && !isDestroyed) refresh()
                // What changed while it went goes now, with Tasks closed too.
                if (again) {
                    sync()
                    return@post
                }
                if (isDestroyed) return@post
                when {
                    reply == null -> status.wrong(getString(R.string.tasks_offline, computer.name))
                    reply.stranger -> status.wrong(getString(R.string.deck_stranger, computer.name))
                    reply.status == 401 -> {
                        status.wrong(getString(R.string.deck_forgotten, computer.name))
                        box.visibility = View.GONE
                    }
                    took -> status.note(getString(R.string.tasks_synced, computer.name))
                    // The computer read the board and won't take it: sending it again changes nothing.
                    reply.status == 400 -> status.wrong(getString(R.string.deck_refused, computer.name))
                    else -> status.wrong(getString(R.string.tasks_offline, computer.name))
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = escape(event) { finish() } || super.onKeyDown(keyCode, event)

    private companion object {
        // Its own thread, for the whole app: a send begun as Tasks closes still ends, and one for what changed meanwhile follows it.
        val SENDER = ThreadPoolExecutor(0, 1, 30, TimeUnit.SECONDS, LinkedBlockingQueue())
        const val REQUEST_PICK = 11
        const val LEAVE = 300L
        const val STATE_COLUMN = "column"
        const val STATE_TYPED = "typed"
        const val STATE_EDITING = "editing"
        const val STATE_EDITED = "edited"
        const val SPOKEN = 300
        const val HELD = "held:"
    }
}
