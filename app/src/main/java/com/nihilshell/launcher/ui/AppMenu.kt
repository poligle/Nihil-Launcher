package com.nihilshell.launcher.ui

import android.content.Context
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import com.nihilshell.launcher.core.Apps
import com.nihilshell.launcher.core.IconStyle

class AppMenu(private val context: Context) {
    class Item(
        val icon: LineIcon.Shape,
        val label: String,
        // What can't be undone: the first tap arms it ("Again to…", ringed in red), the second does it.
        val confirm: Boolean = false,
        val run: () -> Unit,
    )

    private var popup: PopupWindow? = null
    private val fonts = Nihil.fonts(context)

    val showing: Boolean get() = popup?.isShowing == true

    fun dismiss() {
        popup?.dismiss()
        popup = null
    }

    fun show(
        anchor: View,
        title: String,
        items: List<Item>,
        shortcuts: List<ShortcutInfo> = emptyList(),
        style: IconStyle = IconStyle.MONO,
        point: Pair<Int, Int>? = null,
        onShortcut: (ShortcutInfo, View) -> Unit = { _, _ -> },
    ) {
        dismiss()
        val root = anchor.rootView
        val margin = context.dp(12)
        val width = width(root, margin, shortcuts.map { it.shortLabel?.toString().orEmpty() } +
            items.flatMap { listOfNotNull(it.label, if (it.confirm) context.againTo(it.label) else null) })
        val panel = object : LinearLayout(context) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean = escape(event) { dismiss() } || super.dispatchKeyEvent(event)
        }.apply {
            // Focused itself in touch mode, so that Esc reaches it; with a keyboard its first row is.
            isFocusableInTouchMode = true
            descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
            defaultFocusHighlightEnabled = false
            orientation = LinearLayout.VERTICAL
            background = rounded(Nihil.VOID, context.dp(Nihil.Radius.CARD), context.dp(1), Nihil.LINE)
            setPadding(context.dp(6), context.dp(8), context.dp(6), context.dp(8))
        }

        panel.addView(context.mono(title).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(context.dp(14), context.dp(6), context.dp(14), context.dp(8))
        })

        if (shortcuts.isNotEmpty()) {
            for (shortcut in shortcuts) {
                val row = row(shortcut.shortLabel?.toString().orEmpty(), Nihil.INK)
                val icon = row.getChildAt(0) as ImageView
                val size = context.dp(20)
                icon.tag = shortcut.id
                val cached = Apps.shortcutIcon(shortcut, size, style) { bitmap ->
                    if (icon.tag == shortcut.id) icon.setImageBitmap(bitmap)
                }
                if (cached != null) icon.setImageBitmap(cached)
                row.setOnClickListener {
                    dismiss()
                    onShortcut(shortcut, anchor)
                }
                panel.addView(row)
            }
            panel.addView(context.rule(), llp(MATCH, context.dp(1)).apply {
                setMargins(context.dp(14), context.dp(6), context.dp(14), context.dp(6))
            })
        }

        val armings = ArrayList<Arming>()
        for (item in items) {
            val row = row(item.label, Nihil.DIM)
            val icon = row.getChildAt(0) as ImageView
            val label = row.getChildAt(1) as TextView
            icon.setImageDrawable(LineIcon(item.icon, Nihil.MUTED))
            if (!item.confirm) {
                row.setOnClickListener {
                    dismiss()
                    item.run()
                }
            } else {
                val radius = context.dp(Nihil.Radius.CONTROL)
                val arming = Arming(row) { armed ->
                    label.text = if (armed) context.againTo(item.label) else item.label
                    label.setTextColor(if (armed) Nihil.INK else Nihil.DIM)
                    icon.setImageDrawable(LineIcon(item.icon, if (armed) Nihil.INK else Nihil.MUTED))
                    row.background = if (armed) ripple(radius, rounded(0, radius, context.dp(1), Nihil.SIGNAL)) else ripple(radius)
                }
                armings += arming
                row.setOnClickListener {
                    armings.filter { it !== arming }.forEach { it.set(false) }
                    arming.tap {
                        dismiss()
                        item.run()
                    }
                }
            }
            panel.addView(row)
        }

        panel.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val height = panel.measuredHeight

        val frame = Rect().also { root.getWindowVisibleDisplayFrame(it) }
        val x: Int
        val y: Int
        if (point != null) {
            x = point.first - width / 2
            y = point.second - height / 2
        } else {
            val at = IntArray(2).also { anchor.getLocationInWindow(it) }
            x = at[0] + context.dp(8)
            val below = at[1] + anchor.height + context.dp(4)
            y = if (below + height <= frame.bottom - margin) below else at[1] - height - context.dp(4)
        }
        val px = x.coerceIn(margin, (root.width - width - margin).coerceAtLeast(margin))
        val py = y.coerceIn(frame.top + margin, (frame.bottom - height - margin).coerceAtLeast(frame.top + margin))

        val window = PopupWindow(panel, width, ViewGroup.LayoutParams.WRAP_CONTENT, true).apply {
            setBackgroundDrawable(ColorDrawable(0))
            isOutsideTouchable = true
            elevation = 0f
            animationStyle = 0
        }
        popup = window
        panel.alpha = 0f
        panel.scaleX = 0.96f
        panel.scaleY = 0.96f
        window.showAtLocation(root, Gravity.NO_GRAVITY, px, py)
        panel.requestFocus()
        panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(Nihil.FAST).setInterpolator(EASE).start()
    }

    /** As wide as its longest line, the armed "Again to…" ones too: from 248 up to the screen less its margins. */
    private fun width(root: View, margin: Int, labels: List<String>): Int {
        val probe = context.text("", Nihil.Text.BODY, Nihil.INK, fonts.sans)
        val longest = labels.maxOfOrNull { probe.paint.measureText(it) }?.let { kotlin.math.ceil(it).toInt() } ?: 0
        val around = 2 * context.dp(6) + 2 * context.dp(14) + context.dp(20) + context.dp(14)
        val screen = (root.width.takeIf { it > 0 } ?: context.resources.displayMetrics.widthPixels) - 2 * margin
        return (longest + around).coerceIn(minOf(context.dp(248), screen), screen)
    }

    private fun row(label: String, color: Int): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = context.dp(Nihil.TOUCH)
        setPadding(context.dp(14), 0, context.dp(14), 0)
        background = ripple(context.dp(Nihil.Radius.CONTROL))
        addView(ImageView(context), llp(context.dp(20), context.dp(20)).apply { marginEnd = context.dp(14) })
        addView(context.text(label, Nihil.Text.BODY, color, fonts.sans).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }, llp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
    }
}
