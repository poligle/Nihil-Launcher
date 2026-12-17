package com.nihilshell.launcher.home

import android.app.Dialog
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.nihilshell.launcher.R
import com.nihilshell.launcher.core.Home
import com.nihilshell.launcher.core.Markdown
import com.nihilshell.launcher.ui.LineIcon
import com.nihilshell.launcher.ui.MATCH
import com.nihilshell.launcher.ui.MarkdownSpans
import com.nihilshell.launcher.ui.MarkdownView
import com.nihilshell.launcher.ui.Nihil
import com.nihilshell.launcher.ui.RoundKey
import com.nihilshell.launcher.ui.WRAP
import com.nihilshell.launcher.ui.dp
import com.nihilshell.launcher.ui.llp
import com.nihilshell.launcher.ui.lp
import com.nihilshell.launcher.ui.nihil
import com.nihilshell.launcher.ui.rounded
import com.nihilshell.launcher.ui.withAlpha

/**
 * A note, as the desktop's: Markdown in a card, its tasks ticked with a touch and its links of the web
 * opened, what doesn't fit scrolled. The pencil writes it in a sheet over the keyboard, kept as it's
 * written; + makes another beside it, as big, and opens that. There can be as many as wanted.
 */
class NoteWidget(context: Context, name: String, private val host: Host) : Widget(context, name) {
    private val fonts = Nihil.fonts(context)
    private var text = ""
    private var bound = false
    private var arranged = false
    private var sheet: Writing? = null

    private val words = MarkdownView(context).apply {
        typeface = fonts.sans
        setTextSize(TypedValue.COMPLEX_UNIT_SP, SIZE)
        setTextColor(Nihil.INK)
        setLineSpacing(0f, LINE)
        includeFontPadding = false
        hint = context.getString(R.string.note_placeholder)
        setHintTextColor(Nihil.MUTED)
    }
    private val page = ScrollView(context).apply {
        isVerticalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_NEVER
        isVerticalFadingEdgeEnabled = true
        setFadingEdgeLength(context.dp(24))
        addView(words, ViewGroup.LayoutParams(MATCH, WRAP))
    }
    private val plus = key(LineIcon.Shape.PLUS, R.string.note_another) { host.another(name) }
    private val pencil = key(LineIcon.Shape.PENCIL, R.string.note_write) { write() }

    override val view = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(Nihil.VOID, context.dp(Nihil.Radius.DRAWER), context.dp(1), Nihil.LINE)
        setPadding(context.dp(22), context.dp(16), context.dp(18), context.dp(16))
        // The keys' circles 28 across where the desktop draws them, each 40 to the touch.
        val keys = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            addView(plus, llp(context.dp(KEY), context.dp(KEY)))
            addView(pencil, llp(context.dp(KEY), context.dp(KEY)).apply { marginStart = context.dp(KEY_GAP) })
        }
        val reach = (KEY - CIRCLE) / 2
        addView(keys, llp(MATCH, context.dp(KEY)).apply {
            topMargin = -context.dp(reach)
            marginEnd = -context.dp(reach)
        })
        addView(page, llp(MATCH, 0, 1f).apply { topMargin = context.dp(4) - context.dp(reach) })
    }

    init {
        view.clipToPadding = false
        view.clipChildren = false
        // Leaving the home as it's written (a new language, a new size of text) keeps what was written.
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit

            override fun onViewDetachedFromWindow(v: View) {
                sheet?.close()
            }
        })
    }

    private fun key(shape: LineIcon.Shape, label: Int, does: () -> Unit) = RoundKey(context, shape, CIRCLE).apply {
        set(Nihil.SURFACE, Nihil.LINE, Nihil.DIM)
        contentDescription = context.getString(label)
        setOnClickListener { if (!arranged) does() }
    }

    override val node: View get() = words

    override fun bind(opts: Map<String, Any>) {
        val now = opts["text"] as? String ?: ""
        if (bound && now == text) return
        bound = true
        text = now
        words.text = if (now.isBlank()) "" else MarkdownSpans.render(
            context,
            Markdown.parse(now),
            SIZE,
            onTask = { line -> host.option(name, "text", Markdown.toggled(text, line)) },
            onLink = { url -> host.browse(url) },
        )
    }

    override fun scrollsAt(x: Float, y: Float, dy: Float): Boolean =
        x >= page.left && x < page.right && y >= page.top && y < page.bottom && page.canScrollVertically(if (dy < 0) 1 else -1)

    override fun arranging(on: Boolean) {
        arranged = on
        words.live = !on
        plus.isEnabled = !on
        pencil.isEnabled = !on
        if (on) sheet?.close()
    }

    override fun added() = write()

    override fun onHidden() {
        sheet?.keep()
    }

    /** The pencil: its sheet over the keyboard, kept as it's written and once more as it's left. */
    fun write() {
        if (arranged || sheet != null) return
        sheet = Writing().also { it.open() }
    }

    // The sheet, as wide as the screen, over the keyboard: the Markdown in Space Mono, ✓ at its top.
    private inner class Writing {
        private val dialog = Dialog(context)
        private val handler = Handler(Looper.getMainLooper())
        private val saving = Runnable { keep() }
        private val input = EditText(context).apply {
            setText(this@NoteWidget.text)
            setSelection(length())
            hint = context.getString(R.string.note_placeholder)
            typeface = fonts.mono
            setTextSize(TypedValue.COMPLEX_UNIT_SP, Nihil.Text.SMALL)
            setTextColor(Nihil.INK)
            setHintTextColor(Nihil.MUTED)
            highlightColor = withAlpha(Nihil.INK, 0.3f)
            textCursorDrawable = rounded(Nihil.INK, 0f).apply { setSize(context.dp(2), 0) }
            background = null
            gravity = Gravity.TOP or Gravity.START
            setPadding(0, 0, 0, 0)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
            // No more than home.json keeps of it.
            filters = arrayOf(InputFilter.LengthFilter(Home.MAX_TEXT))
            isVerticalScrollBarEnabled = false
        }

        fun open() {
            val done = RoundKey(context, LineIcon.Shape.CHECK, CIRCLE).apply {
                set(Nihil.SURFACE, Nihil.LINE, Nihil.DIM)
                contentDescription = context.getString(R.string.home_done)
                setOnClickListener { close() }
            }
            val reach = (KEY - CIRCLE) / 2
            val panel = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                isClickable = true
                background = rounded(Nihil.VOID, context.dp(Nihil.Radius.DRAWER), context.dp(1), Nihil.INK)
                setPadding(context.dp(22), context.dp(16), context.dp(18), context.dp(16))
                accessibilityPaneTitle = label()
                addView(done, llp(context.dp(KEY), context.dp(KEY)).apply {
                    gravity = Gravity.END
                    topMargin = -context.dp(reach)
                    marginEnd = -context.dp(reach)
                })
                addView(input, llp(MATCH, 0, 1f).apply { topMargin = context.dp(4) - context.dp(reach) })
            }
            val side = context.dp(SIDE)
            val root = FrameLayout(context).apply {
                setOnClickListener { close() }
                addView(panel, lp(MATCH, MATCH, Gravity.BOTTOM).apply {
                    setMargins(side, context.dp(TOP), side, side)
                })
            }
            input.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit

                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit

                override fun afterTextChanged(s: Editable?) {
                    handler.removeCallbacks(saving)
                    handler.postDelayed(saving, SAVE)
                }
            })
            dialog.nihil(root, keyboard = true) {
                keep()
                if (sheet === this) sheet = null
            }
            dialog.show()
            input.requestFocus()
        }

        /** What's written, into home.json if it changed. */
        fun keep() {
            handler.removeCallbacks(saving)
            val now = input.text.toString()
            if (now != text) host.option(name, "text", now)
        }

        fun close() {
            keep()
            if (dialog.isShowing) runCatching { dialog.dismiss() }
            if (sheet === this) sheet = null
        }
    }

    private companion object {
        const val SIZE = Nihil.Text.SMALL
        const val LINE = 1.25f
        const val CIRCLE = 28
        const val KEY = 40
        const val KEY_GAP = 6 - (KEY - CIRCLE)
        const val SIDE = 6
        const val TOP = 56
        const val SAVE = 800L
    }
}
