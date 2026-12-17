package com.nihilshell.launcher.ui

import android.app.Dialog
import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowInsets
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.nihilshell.launcher.R

/**
 * NIHIL's own sheet, for what asks a yes or a few words: flat, opaque, no shadow, over the scrim, in
 * the desktop's type and greys, its fields as the desktop's. In place of Android's dialogs.
 */
class Sheet(private val context: Context, title: CharSequence) {
    private val dialog = Dialog(context)
    private val panel = LinearLayout(context)
    private val fields = ArrayList<EditText>()
    private val alert = Status(context)

    init {
        panel.orientation = LinearLayout.VERTICAL
        panel.background = rounded(Nihil.VOID, context.dp(Nihil.Radius.CARD), context.dp(1), Nihil.LINE)
        val side = context.dp(Nihil.Space.DRAWER_PADDING)
        panel.setPadding(side, context.dp(22), side, context.dp(14))
        panel.isClickable = true
        panel.addView(context.text(title, Nihil.Text.LARGE, Nihil.INK).apply { setLineSpacing(context.dp(2f), 1f) })
        alert.visibility = View.GONE
    }

    fun message(text: CharSequence): Sheet {
        panel.addView(context.text(text, Nihil.Text.BODY, Nihil.DIM), llp(MATCH, WRAP).apply { topMargin = context.dp(8) })
        return this
    }

    /** A field as the desktop's: surface, a line that turns muted with the focus, Space Mono. */
    fun field(value: CharSequence, hint: CharSequence, type: Int = InputType.TYPE_CLASS_TEXT): EditText {
        val radius = context.dp(Nihil.Radius.CONTROL)
        val field = EditText(context).apply {
            setText(value)
            setSelection(text.length)
            this.hint = hint
            typeface = Nihil.fonts(context).mono
            setTextSize(TypedValue.COMPLEX_UNIT_SP, Nihil.Text.SMALL)
            setTextColor(Nihil.INK)
            setHintTextColor(Nihil.MUTED)
            highlightColor = withAlpha(Nihil.INK, 0.3f)
            textCursorDrawable = rounded(Nihil.INK, 0f).apply { setSize(context.dp(2), 0) }
            isSingleLine = true
            inputType = type
            imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
            setPadding(context.dp(Nihil.Space.FIELD_PADDING), 0, context.dp(Nihil.Space.FIELD_PADDING), 0)
            background = rounded(Nihil.SURFACE, radius, context.dp(1), Nihil.LINE)
            setOnFocusChangeListener { view, focused ->
                view.background = rounded(Nihil.SURFACE, radius, context.dp(1), if (focused) Nihil.MUTED else Nihil.LINE)
            }
        }
        Emoji.follow(field)
        panel.addView(field, llp(MATCH, context.dp(Nihil.TOUCH)).apply { topMargin = context.dp(if (fields.isEmpty()) 16 else 8) })
        fields += field
        return field
    }

    /** What went wrong, in ink after a red LED, under the fields. */
    fun wrong(text: CharSequence) {
        alert.wrong(text)
        alert.visibility = View.VISIBLE
    }

    fun dismiss() = dialog.dismiss()

    /** Something of its own under the title: a list, a grid. */
    fun add(view: View): Sheet {
        panel.addView(view, llp(MATCH, WRAP).apply { topMargin = context.dp(16) })
        return this
    }

    /** Shown without keys: what's in it does what it does, and a tap outside it, back or Esc close it. */
    fun open(onDismiss: () -> Unit = {}) = present(onDismiss)

    /** [onConfirm] answers whether the sheet is done; [onDismiss] comes however it goes. */
    fun show(
        confirm: CharSequence,
        cancel: CharSequence = context.getString(R.string.cancel),
        onDismiss: () -> Unit = {},
        onConfirm: () -> Boolean,
    ) {
        panel.addView(alert, llp(MATCH, WRAP).apply { topMargin = context.dp(10) })
        val no = KeyButton(context, cancel).apply { setOnClickListener { dialog.dismiss() } }
        val yes = KeyButton(context, confirm, accent = true).apply { setOnClickListener { if (onConfirm()) dialog.dismiss() } }
        val gap = context.dp(8)
        val room = width() - panel.paddingLeft - panel.paddingRight
        val keys = LinearLayout(context)
        if (listOf(no, yes).sumOf { it.measure(0, 0); it.measuredWidth } + gap <= room) {
            keys.orientation = LinearLayout.HORIZONTAL
            keys.gravity = Gravity.END or Gravity.CENTER_VERTICAL
            keys.addView(no)
            keys.addView(yes, llp(WRAP, WRAP).apply { marginStart = gap })
        } else {
            keys.orientation = LinearLayout.VERTICAL
            keys.addView(yes, llp(MATCH, WRAP))
            keys.addView(no, llp(MATCH, WRAP))
        }
        panel.addView(keys, llp(MATCH, WRAP).apply { topMargin = context.dp(12) })
        fields.lastOrNull()?.setOnEditorActionListener { _, _, _ ->
            if (onConfirm()) dialog.dismiss()
            true
        }
        present(onDismiss)
    }

    private fun width() = minOf(context.resources.displayMetrics.widthPixels - 2 * context.dp(Nihil.Space.DRAWER_PADDING), context.dp(MAX_WIDTH))

    private fun present(onDismiss: () -> Unit) {
        // Taller than the window, it stands clear of its edges and what's in it scrolls.
        val lp = FrameLayout.LayoutParams(width(), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER).apply {
            topMargin = context.dp(Nihil.Space.DRAWER_PADDING)
            bottomMargin = context.dp(Nihil.Space.DRAWER_PADDING)
        }
        val root = FrameLayout(context).apply {
            setOnClickListener { dialog.dismiss() }
            addView(panel, lp)
        }
        dialog.nihil(root, keyboard = fields.isNotEmpty(), onDismiss)
        panel.alpha = 0f
        panel.scaleX = 0.96f
        panel.scaleY = 0.96f
        dialog.show()
        fields.firstOrNull()?.requestFocus()
        panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(Nihil.FAST).setInterpolator(EASE).start()
    }

    private companion object {
        const val MAX_WIDTH = 440
    }
}

/**
 * A dialog of NIHIL's, as its sheets: no title, a window of its own over the scrim with no animation of
 * Android's, [root] clear of the bars, the keyboard and the cutout, and Esc as back.
 */
fun Dialog.nihil(root: View, keyboard: Boolean, onDismiss: () -> Unit = {}) {
    root.setOnApplyWindowInsetsListener { view, insets ->
        val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime() or WindowInsets.Type.displayCutout())
        view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
        insets
    }
    requestWindowFeature(Window.FEATURE_NO_TITLE)
    setContentView(root)
    setOnDismissListener { onDismiss() }
    setOnKeyListener { _, _, event -> escape(event) { dismiss() } }
    window?.apply {
        setBackgroundDrawable(ColorDrawable(0))
        setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        setDimAmount((Nihil.SCRIM ushr 24) / 255f)
        setElevation(0f)
        setWindowAnimations(0)
        @Suppress("DEPRECATION")
        setDecorFitsSystemWindows(false)
        setSoftInputMode(if (keyboard) WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE else WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
    }
}
