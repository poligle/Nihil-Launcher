package com.nihilshell.launcher.home

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.nihilshell.launcher.R
import com.nihilshell.launcher.core.TaskBoard
import com.nihilshell.launcher.deck.TasksStore
import com.nihilshell.launcher.deck.TasksSync
import com.nihilshell.launcher.ui.Choice
import com.nihilshell.launcher.ui.MATCH
import com.nihilshell.launcher.ui.Nihil
import com.nihilshell.launcher.ui.Sheet
import com.nihilshell.launcher.ui.WRAP
import com.nihilshell.launcher.ui.dp
import com.nihilshell.launcher.ui.llp
import com.nihilshell.launcher.ui.mono
import com.nihilshell.launcher.ui.rounded
import com.nihilshell.launcher.ui.text

/**
 * A column of the board, as Tasks has it: its name and count, and as many cards as its box holds, whole, one
 * line each; a tap opens Tasks. In sight, it sends the board if it last went more than 5 min ago, by the
 * network only: from the home NIHIL never looks for the computer by Bluetooth.
 */
class TasksWidget(context: Context, name: String, private val host: Host) : Widget(context, name) {
    private val tasks = TasksStore.get(context)
    private var column = 0
    private var arranged = false

    private val title = context.mono(columnName(0))
    private val count = context.mono(color = Nihil.DIM).apply { gravity = Gravity.END }
    private val lines = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val card = object : LinearLayout(context) {
        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (h != oldh) post { paint() }
        }
    }.apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(Nihil.VOID, context.dp(Nihil.Radius.DRAWER), context.dp(1), Nihil.LINE)
        setPadding(context.dp(20), context.dp(18), context.dp(20), context.dp(18))
        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(title, llp(0, WRAP, 1f))
            addView(count, llp(WRAP, WRAP).apply { marginStart = context.dp(10) })
        }
        addView(head, llp(MATCH, WRAP))
        addView(lines, llp(MATCH, 0, 1f).apply { topMargin = context.dp(GAP) })
        isClickable = true
        isFocusable = true
        setOnClickListener { if (!arranged) host.openTasks() }
    }

    override val view: FrameLayout = FrameLayout(context).apply {
        addView(card, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    override val node: View get() = card

    override fun bind(opts: Map<String, Any>) {
        val chosen = ((opts["column"] as? Long) ?: 0L).toInt().coerceIn(0, TaskBoard.COLUMNS - 1)
        if (chosen == column && lines.childCount > 0) return
        column = chosen
        paint()
    }

    // In the arranging, a tap on it: which column it shows.
    override fun options(): Boolean {
        val sheet = Sheet(context, label())
        val names = (0 until TaskBoard.COLUMNS).map { columnName(it) }
        val choice = Choice(context, names, column) { index ->
            host.option(name, "column", index.toLong())
            sheet.dismiss()
        }
        sheet.add(choice).open()
        return true
    }

    override fun arranging(on: Boolean) {
        arranged = on
    }

    private val changed: () -> Unit = { paint() }

    override fun onShown() {
        tasks.listen(changed)
        paint()
        if (TasksSync.stale(STALE)) TasksSync.quietly(context) { }
    }

    override fun onHidden() {
        tasks.unlisten(changed)
    }

    private fun columnName(index: Int): String = context.getString(
        when (index) {
            0 -> R.string.tasks_todo
            1 -> R.string.tasks_doing
            else -> R.string.tasks_done
        },
    )

    // As many cards as the box holds, each whole on one line: none is cut by the frame.
    private fun paint() {
        val cards = TaskBoard.ordered(tasks.board.cards.filter { it.column == column })
        title.text = columnName(column)
        count.text = cards.size.toString()
        val probe = line("")
        val each = probe.lineHeight + context.dp(GAP)
        val room = lines.height + context.dp(GAP)
        val fit = if (lines.height <= 0) 0 else (room / each).coerceAtLeast(0)
        val shown = if (cards.isEmpty()) listOf(context.getString(R.string.tasks_empty)) else cards.take(fit).map { it.text }
        val wanted = minOf(shown.size, fit)
        while (lines.childCount > wanted) lines.removeViewAt(lines.childCount - 1)
        while (lines.childCount < wanted) lines.addView(line(""), llp(MATCH, WRAP).apply { if (lines.childCount > 0) topMargin = context.dp(GAP) })
        for (i in 0 until wanted) {
            val row = lines.getChildAt(i) as TextView
            row.text = shown[i]
            row.setTextColor(if (cards.isEmpty()) Nihil.MUTED else Nihil.INK)
        }
        card.contentDescription = listOf(label(), title.text, count.text).joinToString()
    }

    private fun line(value: String): TextView = context.text(value, Nihil.Text.BODY, Nihil.INK).apply {
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private companion object {
        const val GAP = 10
        const val STALE = 5 * 60 * 1000L
    }
}
