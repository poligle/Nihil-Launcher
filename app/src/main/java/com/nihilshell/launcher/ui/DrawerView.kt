package com.nihilshell.launcher.ui

import android.content.Context
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.graphics.drawable.InsetDrawable
import android.view.inputmethod.EditorInfo
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import com.nihilshell.launcher.R
import com.nihilshell.launcher.core.Action
import com.nihilshell.launcher.core.AppEntry
import com.nihilshell.launcher.core.Entry
import com.nihilshell.launcher.core.Calculator
import com.nihilshell.launcher.core.Fit
import com.nihilshell.launcher.core.IconStyle
import com.nihilshell.launcher.core.Search
import java.util.concurrent.Callable
import java.util.concurrent.FutureTask
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

class DrawerView(context: Context, private val host: Host) : FrameLayout(context) {
    interface Host {
        fun launch(entry: Entry, from: View)
        fun menu(entry: Entry, from: View)
        fun run(action: Action)
        fun copy(text: String)
        fun webSearch(query: String)
        fun openSettings()
        fun openDeck()
        fun openTasks()
        fun hideKeyboard()
        fun showKeyboard(view: View)
    }

    private sealed class Item {
        class Tiles(val entries: List<Entry>, val first: Int) : Item()
        class Single(val row: Search.Row, val index: Int) : Item()
    }

    private val fonts = Nihil.fonts(context)
    private val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val list = ListView(context)
    private val field = LinearLayout(context)
    private val search = EditText(context)
    private val count = context.mono()
    private val clear = ImageView(context)
    private val hintWords = ArrayList<Pair<TextView, TextView>>()
    private val adapter = Rows()

    private var apps: List<Entry> = emptyList()
    private var hidden: Set<String> = emptySet()
    private var actions: List<Action> = emptyList()
    private var style = IconStyle.MONO
    private var rows: List<Search.Row> = emptyList()
    private var items: List<Item> = emptyList()
    private var columns = 4
    private var topInset = 0
    private var bottomInset = 0

    // The calculator on a thread of its own: what is typed next drops what came before, and two seconds is the most it gets.
    private val worker = ThreadPoolExecutor(0, 1, 10, TimeUnit.SECONDS, LinkedBlockingQueue()) {
        Thread(null, it, "calculator", 8L shl 20).apply { isDaemon = true }
    }
    private var job: FutureTask<Calculator.Answer?>? = null
    private var asked: String? = null
    private var answer: Calculator.Answer? = null
    private var answered = true
    private var waiting = false
    private val giveUp = Runnable {
        job?.cancel(true)
        if (!answered) {
            answered = true
            refresh()
        }
    }

    init {
        clipChildren = true

        list.apply {
            adapter = this@DrawerView.adapter
            divider = null
            dividerHeight = 0
            selector = focused(context.dp(Nihil.Radius.ROW))
            setDrawSelectorOnTop(true)
            itemsCanFocus = true
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            setPadding(context.dp(SIDE - 4), context.dp(14), context.dp(SIDE - 4), context.dp(10))
            setOnItemClickListener { _, view, position, _ ->
                val item = items.getOrNull(position) as? Item.Single ?: return@setOnItemClickListener
                activate(item.index, view)
            }
            setOnScrollListener(object : AbsListView.OnScrollListener {
                override fun onScrollStateChanged(view: AbsListView?, state: Int) {
                    if (state == AbsListView.OnScrollListener.SCROLL_STATE_TOUCH_SCROLL) host.hideKeyboard()
                }

                override fun onScroll(view: AbsListView?, first: Int, visible: Int, total: Int) = Unit
            })
        }
        column.addView(list, llp(MATCH, 0, 1f))

        field.apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(context.dp(16), 0, context.dp(10), 0)
            minimumHeight = context.dp(52)
            background = rounded(Nihil.SURFACE, context.dp(Nihil.Radius.CARD), context.dp(1), Nihil.LINE)
        }
        val glass = ImageView(context).apply { setImageDrawable(LineIcon(LineIcon.Shape.SEARCH, Nihil.MUTED)) }
        field.addView(glass, llp(context.dp(18), context.dp(18)).apply { marginEnd = context.dp(12) })
        search.apply {
            typeface = fonts.mono
            setTextSize(TypedValue.COMPLEX_UNIT_SP, Nihil.Text.SMALL)
            setTextColor(Nihil.INK)
            setHintTextColor(Nihil.MUTED)
            hint = context.getString(R.string.search_hint)
            background = null
            setPadding(0, 0, 0, 0)
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or InputType.TYPE_TEXT_VARIATION_FILTER
            imeOptions = EditorInfo.IME_ACTION_GO or EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
            textCursorDrawable = rounded(Nihil.INK, 0f).apply { setSize(context.dp(2), 0) }
            setOnEditorActionListener { _, actionId, event ->
                val enter = actionId == EditorInfo.IME_ACTION_GO ||
                    (event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
                if (enter) activate(0, null)
                enter
            }
            setOnFocusChangeListener { _, focused ->
                field.background = rounded(Nihil.SURFACE, context.dp(Nihil.Radius.CARD), context.dp(1), if (focused) Nihil.MUTED else Nihil.LINE)
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) = refresh()
            })
        }
        Emoji.follow(search)
        field.addView(search, llp(0, MATCH, 1f))
        field.addView(count, llp(WRAP, WRAP).apply { marginStart = context.dp(10) })
        clear.apply {
            setImageDrawable(LineIcon(LineIcon.Shape.CLOSE, Nihil.DIM))
            pad(context.dp(16))
            background = InsetDrawable(ripple(context.dp(16f)), context.dp(8))
            visibility = View.GONE
            contentDescription = context.getString(R.string.search_clear)
            role(BUTTON)
            setOnClickListener { search.setText("") }
        }
        field.addView(clear, llp(context.dp(Nihil.TOUCH), context.dp(Nihil.TOUCH)).apply {
            marginStart = context.dp(-4)
            marginEnd = context.dp(-8)
        })
        column.addView(field, llp(MATCH, WRAP).apply {
            leftMargin = context.dp(SIDE)
            rightMargin = context.dp(SIDE)
        })

        // On a narrow screen, or with large text, the hints keep their keys and lose their words.
        val keys = object : LinearLayout(context) {
            override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
                super.onSizeChanged(w, h, oldw, oldh)
                if (w != oldw) post { words(wanted(this) <= width - paddingLeft - paddingRight) }
            }
        }.apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        keys.addView(hint(">", R.string.keys_actions) { start("> ") })
        keys.addView(hint("=", R.string.keys_calc) { start("= ") }, llp(WRAP, WRAP).apply { marginStart = context.dp(18) })
        keys.addView(View(context), llp(0, 1, 1f))
        val deck = ImageView(context).apply {
            setImageDrawable(LineIcon(LineIcon.Shape.LAPTOP, Nihil.DIM))
            pad(context.dp(15))
            val r = context.dp(17f)
            background = InsetDrawable(ripple(r, rounded(Nihil.SURFACE, r, context.dp(1), Nihil.LINE)), context.dp(7))
            contentDescription = context.getString(R.string.deck_title)
            role(BUTTON)
            setOnClickListener { host.openDeck() }
        }
        val tasks = ImageView(context).apply {
            setImageDrawable(LineIcon(LineIcon.Shape.TASKS, Nihil.DIM))
            pad(context.dp(15))
            val r = context.dp(17f)
            background = InsetDrawable(ripple(r, rounded(Nihil.SURFACE, r, context.dp(1), Nihil.LINE)), context.dp(7))
            contentDescription = context.getString(R.string.tasks_title)
            role(BUTTON)
            setOnClickListener { host.openTasks() }
        }
        keys.addView(tasks, llp(context.dp(Nihil.TOUCH), context.dp(Nihil.TOUCH)))
        keys.addView(deck, llp(context.dp(Nihil.TOUCH), context.dp(Nihil.TOUCH)))
        val settings = ImageView(context).apply {
            setImageDrawable(LineIcon(LineIcon.Shape.SETTINGS, Nihil.DIM))
            pad(context.dp(15))
            val r = context.dp(17f)
            background = InsetDrawable(ripple(r, rounded(Nihil.SURFACE, r, context.dp(1), Nihil.LINE)), context.dp(7))
            contentDescription = context.getString(R.string.act_nihil)
            role(BUTTON)
            setOnClickListener { host.openSettings() }
        }
        keys.addView(settings, llp(context.dp(Nihil.TOUCH), context.dp(Nihil.TOUCH)))
        column.addView(keys, llp(MATCH, WRAP).apply {
            leftMargin = context.dp(SIDE)
            rightMargin = context.dp(SIDE - 7)
            topMargin = context.dp(3)
            bottomMargin = context.dp(5)
        })

        addView(column, lp(MATCH, MATCH))
        refresh()
    }

    private fun words(shown: Boolean) {
        val visibility = if (shown) View.VISIBLE else View.GONE
        for ((_, word) in hintWords) if (word.visibility != visibility) word.visibility = visibility
    }

    /** What [row] takes side by side with the hints' words shown: its keys, its hints whole, its spacer nothing. */
    private fun wanted(row: LinearLayout): Int = (0 until row.childCount).sumOf { i ->
        val child = row.getChildAt(i)
        val params = child.layoutParams as LinearLayout.LayoutParams
        val hint = hintWords.firstOrNull { it.first.parent === child }
        val own = when {
            params.weight > 0f -> 0
            hint != null -> natural(hint.first) + context.dp(Nihil.Space.GRID_GAP) + natural(hint.second) + child.paddingEnd
            params.width > 0 -> params.width
            else -> child.measuredWidth
        }
        own + params.marginStart + params.marginEnd
    }

    private fun natural(view: TextView): Int =
        maxOf(view.minWidth, view.paddingLeft + view.paddingRight + kotlin.math.ceil(view.paint.measureText(view.text.toString())).toInt())

    private fun hint(key: String, word: Int, onTap: () -> Unit): View = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = context.dp(Nihil.TOUCH)
        minimumWidth = context.dp(Nihil.TOUCH)
        setPadding(0, 0, context.dp(6), 0)
        background = ripple(context.dp(Nihil.Radius.CONTROL))
        val cap = context.keycap(key)
        val label = context.text(context.getString(word), Nihil.Text.CAPTION, Nihil.MUTED)
        hintWords += cap to label
        addView(cap)
        addView(label, llp(WRAP, WRAP).apply { marginStart = context.dp(Nihil.Space.GRID_GAP) })
        contentDescription = context.getString(word)
        role(BUTTON)
        setOnClickListener { onTap() }
    }

    private fun start(prefix: String) {
        if (!query.startsWith(prefix.trim())) search.setText(prefix)
        search.setSelection(search.text.length)
        search.requestFocus()
        host.showKeyboard(search)
    }

    fun setInsets(left: Int, top: Int, right: Int, bottom: Int) {
        if (top == topInset && bottom == bottomInset && left == paddingLeft && right == paddingRight) return
        topInset = top
        bottomInset = bottom
        setPadding(left, 0, right, 0)
        column.setPadding(0, top, 0, bottom)
        fit(width)
    }

    fun setContent(apps: List<Entry>, hidden: Set<String>, actions: List<Action>, style: IconStyle) {
        this.apps = apps
        this.hidden = hidden
        this.actions = actions
        this.style = style
        refresh()
    }

    /** With [keyboard], the one on the screen; with [keys] or something typed, the search takes the focus. */
    fun opened(keyboard: Boolean, keys: Boolean) {
        if (keyboard || keys || query.isNotEmpty()) search.requestFocus()
        if (keyboard) host.showKeyboard(search)
    }

    /** What was typed on a keyboard of keys before the search had the focus. */
    fun type(text: CharSequence) {
        search.append(text)
        search.setSelection(search.text.length)
        if (isShown) search.requestFocus()
    }

    fun closed() {
        search.clearFocus()
        if (search.text.isNotEmpty()) search.setText("")
        list.setSelection(0)
    }

    fun canCloseFrom(y: Float): Boolean = y > column.top + field.top || !list.canScrollVertically(-1)

    val query: String get() = search.text.toString()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        (column.layoutParams as? LayoutParams)?.apply {
            width = minOf(MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight, context.dp(MAX_WIDTH)).coerceAtLeast(0)
            gravity = Gravity.CENTER_HORIZONTAL
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        fit(w)
    }

    private fun fit(w: Int) {
        if (w == 0) return
        val room = (minOf(w - paddingLeft - paddingRight, context.dp(MAX_WIDTH)) - context.dp(2 * (SIDE - 4))).toFloat()
        val wanted = Fit.columns(room, context.dp(92f), context.resources.configuration.fontScale, least = 4)
        if (wanted != columns) {
            columns = wanted
            refresh()
        }
    }

    private fun calculate(expression: String): Calculator.Answer? {
        if (expression == asked) {
            waiting = !answered
            return answer
        }
        job?.cancel(true)
        removeCallbacks(giveUp)
        asked = expression
        answer = null
        answered = false
        val task = object : FutureTask<Calculator.Answer?>(Callable { Calculator.calculate(expression) }) {
            override fun done() {
                if (isCancelled) return
                val task = this
                val value = try {
                    get()
                } catch (e: Exception) {
                    null
                }
                post {
                    if (job === task && !answered) {
                        answer = value
                        answered = true
                        removeCallbacks(giveUp)
                        refresh()
                    }
                }
            }
        }
        job = task
        worker.execute(task)
        try {
            answer = task.get(50, TimeUnit.MILLISECONDS)
            answered = true
        } catch (e: TimeoutException) {
            waiting = true
            postDelayed(giveUp, 2000)
        } catch (e: Exception) {
            answered = true
        }
        return answer
    }

    private fun refresh() {
        val q = query
        clear.visibility = if (q.isEmpty()) View.GONE else View.VISIBLE
        waiting = false
        val result = Search.run(q, apps, hidden, actions, ::calculate)
        count.text = when (result.mode) {
            Search.Mode.APPS -> apps.count { it is AppEntry && it.key !in hidden }.let { context.resources.getQuantityString(R.plurals.apps_count, it, it) }
            Search.Mode.ACTIONS -> context.getString(R.string.mode_actions)
            Search.Mode.CALCULATOR -> context.getString(R.string.mode_calculator)
            Search.Mode.SEARCH -> context.resources.getQuantityString(R.plurals.results, result.matches, result.matches)
        }
        if (result.mode == Search.Mode.CALCULATOR && waiting) return
        rows = result.rows
        items = group(rows)
        adapter.notifyDataSetChanged()
        if (q.isNotEmpty()) list.setSelection(0)
    }

    private fun group(rows: List<Search.Row>): List<Item> {
        val out = ArrayList<Item>()
        var run = ArrayList<Entry>()
        var runStart = 0
        fun flush() {
            run.chunked(columns).forEachIndexed { i, chunk -> out += Item.Tiles(chunk, runStart + i * columns) }
            run = ArrayList()
        }
        rows.forEachIndexed { index, row ->
            when (row) {
                is Search.Row.App -> {
                    if (run.isEmpty()) runStart = index
                    run += row.entry
                }
                is Search.Row.Letter -> Unit
                else -> {
                    flush()
                    out += Item.Single(row, index)
                }
            }
        }
        flush()
        return out
    }

    private fun activate(index: Int, view: View?) {
        val row = rows.getOrNull(index) ?: return
        if (row is Search.Row.Calc && waiting) return
        when (row) {
            is Search.Row.App -> host.launch(row.entry, view ?: firstTile() ?: list)
            is Search.Row.Act -> host.run(row.action)
            is Search.Row.Calc -> host.copy(row.text)
            is Search.Row.Web -> host.webSearch(row.query)
            is Search.Row.Letter, is Search.Row.Message -> Unit
        }
    }

    private fun firstTile(): View? = ((list.getChildAt(0) as? ViewGroup)?.getChildAt(0)).takeIf { list.firstVisiblePosition == 0 }

    private inner class Rows : BaseAdapter() {
        override fun getCount() = items.size
        override fun getItem(position: Int) = items[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getViewTypeCount() = 4
        override fun hasStableIds() = false

        override fun getItemViewType(position: Int) = when (val item = items[position]) {
            is Item.Tiles -> 0
            is Item.Single -> when (item.row) {
                is Search.Row.Calc -> 2
                is Search.Row.Message -> 3
                else -> 1
            }
        }

        override fun isEnabled(position: Int) = when (val item = items[position]) {
            is Item.Tiles -> false
            is Item.Single -> item.row !is Search.Row.Message
        }

        override fun areAllItemsEnabled() = false

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val selectedFirst = query.isNotBlank()
            return when (val item = items[position]) {
                is Item.Tiles -> (convertView as? TileRow ?: TileRow(parent.context)).bind(item, selectedFirst)
                is Item.Single -> {
                    val first = selectedFirst && item.index == 0
                    when (val row = item.row) {
                        is Search.Row.Act -> line(convertView, parent).bindAction(row.action, first)
                        is Search.Row.Web -> line(convertView, parent).bindWeb(row.query, first)
                        is Search.Row.App -> line(convertView, parent).bindApp(row.entry, first)
                        is Search.Row.Calc -> calc(convertView, row)
                        is Search.Row.Message -> message(convertView, row.text)
                        is Search.Row.Letter -> message(convertView, 0)
                    }
                }
            }
        }

        private fun line(convertView: View?, parent: ViewGroup): LineView =
            convertView as? LineView ?: LineView(parent.context)

        private fun calc(convertView: View?, row: Search.Row.Calc): View {
            val view = convertView as? LinearLayout ?: LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(context.dp(18), context.dp(14), context.dp(18), context.dp(16))
                val r = context.dp(Nihil.Radius.CARD)
                background = ripple(r, rounded(Nihil.RAISED, r, context.dp(1), Nihil.LINE))
                addView(context.text("", Nihil.Dots.LARGE, Nihil.INK, fonts.dot).apply {
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.START
                })
                addView(context.mono(), llp(MATCH, WRAP).apply { topMargin = context.dp(8) })
            }
            (view.getChildAt(0) as TextView).text = row.text
            (view.getChildAt(1) as TextView).text = "= ${row.expression.trim()}"
            return view
        }

        private fun message(convertView: View?, text: Int): View {
            val view = convertView as? TextView ?: context.mono().apply {
                gravity = Gravity.CENTER
                setPadding(context.dp(16), context.dp(28), context.dp(16), context.dp(28))
            }
            view.text = if (text != 0) context.getString(text) else ""
            return view
        }
    }

    private inner class TileRow(context: Context) : LinearLayout(context) {
        private val cells = ArrayList<Tile>()

        init {
            orientation = HORIZONTAL
            layoutParams = AbsListView.LayoutParams(MATCH, WRAP)
        }

        fun bind(item: Item.Tiles, selectedFirst: Boolean): TileRow {
            while (cells.size < columns) {
                val cell = Tile(context)
                cells += cell
                addView(cell, llp(0, MATCH, 1f))
            }
            while (cells.size > columns) removeView(cells.removeAt(cells.size - 1))
            cells.forEachIndexed { i, cell ->
                val entry = item.entries.getOrNull(i)
                if (entry == null) {
                    cell.empty()
                } else {
                    cell.bind(entry, selected = selectedFirst && item.first + i == 0)
                }
            }
            return this
        }
    }

    private inner class Tile(context: Context) : LinearLayout(context) {
        private val icon = ImageView(context)
        private val name = context.mono().apply {
            gravity = Gravity.CENTER_HORIZONTAL
            maxLines = context.nameLines
            ellipsize = TextUtils.TruncateAt.END
        }
        private val iconSize = context.dp(46)
        private val plain = ripple(context.dp(Nihil.Radius.CARD))
        private val raised = context.dp(Nihil.Radius.CARD).let { ripple(it, rounded(Nihil.RAISED, it, context.dp(1), Nihil.LINE)) }
        private var key: String? = null

        init {
            orientation = VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            minimumHeight = context.dp(108)
            setPadding(context.dp(4), context.dp(14), context.dp(4), context.dp(10))
            addView(icon, llp(iconSize, iconSize))
            addView(name, llp(MATCH, WRAP).apply { topMargin = context.dp(10) })
        }

        fun empty() {
            key = null
            visibility = View.INVISIBLE
            setOnClickListener(null)
            setOnLongClickListener(null)
        }

        fun bind(entry: Entry, selected: Boolean) {
            visibility = View.VISIBLE
            val wanted = if (selected) raised else plain
            if (background !== wanted) background = wanted
            name.text = if (entry.key in hidden) "${entry.label} (${context.getString(R.string.hint_hidden).lowercase()})" else entry.label
            name.setTextColor(if (selected) Nihil.INK else Nihil.MUTED)
            contentDescription = if (entry.key in hidden) "${entry.label}, ${context.getString(R.string.hint_hidden)}" else entry.label
            key = entry.key
            icon.bindIcon(entry, iconSize, if (selected) IconStyle.COLOR else style)
            setOnClickListener { host.launch(entry, this) }
            setOnLongClickListener {
                host.menu(entry, this)
                true
            }
        }
    }

    private inner class LineView(context: Context) : LinearLayout(context) {
        private val icon = ImageView(context)
        private val label = context.text("", Nihil.Text.BODY, Nihil.DIM).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        private val hint = context.mono()
        private val iconSize = context.dp(22)
        private val plain = ripple(context.dp(Nihil.Radius.ROW))
        private val raised = context.dp(Nihil.Radius.ROW).let { ripple(it, rounded(Nihil.RAISED, it)) }
        private var key: String? = null

        init {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(context.dp(Nihil.Space.ROW_PADDING), 0, context.dp(Nihil.Space.ROW_PADDING), 0)
            addView(icon, llp(iconSize, iconSize).apply { marginEnd = context.dp(14) })
            addView(label, llp(0, WRAP, 1f))
            addView(hint, llp(WRAP, WRAP).apply { marginStart = context.dp(10) })
            minimumHeight = context.dp(Nihil.TOUCH)
            layoutParams = AbsListView.LayoutParams(MATCH, WRAP)
        }

        private fun frame(first: Boolean) {
            val wanted = if (first) raised else plain
            if (background !== wanted) background = wanted
            label.setTextColor(if (first) Nihil.INK else Nihil.DIM)
            label.typeface = if (first) fonts.sansMedium else fonts.sans
        }

        fun bindApp(entry: Entry, first: Boolean): LineView {
            frame(first)
            label.text = entry.label
            hint.text = if (entry.key in hidden) context.getString(R.string.hint_hidden) else ""
            hint.visibility = if (hint.text.isEmpty()) View.GONE else View.VISIBLE
            key = entry.key
            icon.setPadding(0, 0, 0, 0)
            icon.bindIcon(entry, iconSize, style)
            return this
        }

        fun bindAction(action: Action, first: Boolean): LineView {
            frame(first)
            key = null
            label.text = action.label
            hint.text = action.hint()
            icon.tag = null
            hint.visibility = if (hint.text.isEmpty()) View.GONE else View.VISIBLE
            icon.setImageDrawable(LineIcon(action.icon, if (first) Nihil.INK else Nihil.MUTED))
            icon.setPadding(context.dp(1), context.dp(1), context.dp(1), context.dp(1))
            return this
        }

        fun bindWeb(query: String, first: Boolean): LineView {
            frame(first)
            key = null
            label.text = context.getString(R.string.web_search, query.trim())
            icon.tag = null
            hint.visibility = View.GONE
            icon.setImageDrawable(LineIcon(LineIcon.Shape.WEB, if (first) Nihil.INK else Nihil.MUTED))
            icon.setPadding(context.dp(1), context.dp(1), context.dp(1), context.dp(1))
            return this
        }
    }

    private companion object {
        const val MAX_WIDTH = 860
        const val SIDE = Nihil.Space.DRAWER_PADDING
    }
}
