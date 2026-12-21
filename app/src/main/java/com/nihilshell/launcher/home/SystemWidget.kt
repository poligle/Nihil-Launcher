package com.nihilshell.launcher.home

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.nihilshell.launcher.R
import com.nihilshell.launcher.ui.DotMeter
import com.nihilshell.launcher.ui.MATCH
import com.nihilshell.launcher.ui.Nihil
import com.nihilshell.launcher.ui.WRAP
import com.nihilshell.launcher.ui.dp
import com.nihilshell.launcher.ui.llp
import com.nihilshell.launcher.ui.mono
import com.nihilshell.launcher.ui.rounded
import kotlin.math.roundToInt

/**
 * How the phone is, as the desktop's system card: the battery, its temperature, the memory and the storage,
 * each a row of dots with its figure; the temperature's dots light red from 45 °C. Read only while in sight: the
 * battery as Android says it changes, the memory every 10 s, the storage when it comes into sight.
 */
class SystemWidget(context: Context, name: String) : Widget(context, name) {
    private val main = Handler(Looper.getMainLooper())
    private var shown = false

    private class Row(val name: TextView, val meter: DotMeter, val figure: TextView, val line: LinearLayout)

    private val card = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(Nihil.VOID, context.dp(Nihil.Radius.DRAWER), context.dp(1), Nihil.LINE)
        setPadding(context.dp(20), context.dp(18), context.dp(20), context.dp(18))
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
    }
    private val battery = row(R.string.system_battery, first = true)
    private val heat = row(R.string.system_temp)
    private val memory = row(R.string.system_ram)
    private val storage = row(R.string.system_storage)
    private val rows = listOf(battery, heat, memory, storage)

    override val view: FrameLayout = FrameLayout(context).apply {
        addView(card, FrameLayout.LayoutParams(MATCH, WRAP))
    }

    init {
        // The names and the figures each take the room of their widest, so the dots start and end together.
        val names = rows.maxOf { kotlin.math.ceil(it.name.paint.measureText(it.name.text.toString())).toInt() }
        val figure = rows.first().figure
        val figures = listOf(context.getString(R.string.battery_percent, 100), context.getString(R.string.system_degrees, 100))
            .maxOf { kotlin.math.ceil(figure.paint.measureText(it)).toInt() }
        for (r in rows) {
            r.name.minWidth = names
            r.figure.minWidth = figures
        }
    }

    private fun row(label: Int, first: Boolean = false): Row {
        val name = context.mono(context.getString(label)).apply { maxLines = 1 }
        val meter = DotMeter(context)
        val figure = context.mono("--", color = Nihil.DIM).apply {
            gravity = Gravity.END
            maxLines = 1
        }
        val line = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(name, llp(WRAP, WRAP))
            addView(meter, llp(0, WRAP, 1f).apply {
                marginStart = context.dp(10)
                marginEnd = context.dp(10)
            })
            addView(figure, llp(WRAP, WRAP))
        }
        card.addView(line, llp(MATCH, WRAP).apply { if (!first) topMargin = context.dp(10) })
        return Row(name, meter, figure, line)
    }

    override val node: View get() = card

    override fun outline(out: android.graphics.Rect) = out.set(card.left, card.top, card.right, card.bottom)

    override fun solidAt(x: Float, y: Float): Boolean = x >= card.left && x < card.right && y >= card.top && y < card.bottom

    private val batteryChanged = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) = showBattery(intent)
    }

    private val memoryTick = object : Runnable {
        override fun run() {
            showMemory()
            if (shown) main.postDelayed(this, MEMORY_EVERY)
        }
    }

    override fun onShown() {
        shown = true
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val sticky = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(batteryChanged, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(batteryChanged, filter)
        }
        sticky?.let(::showBattery)
        main.removeCallbacks(memoryTick)
        memoryTick.run()
        showStorage()
    }

    override fun onHidden() {
        shown = false
        main.removeCallbacks(memoryTick)
        runCatching { context.unregisterReceiver(batteryChanged) }
    }

    private fun showBattery(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        if (level >= 0) {
            val percent = (level * 100f / scale).roundToInt().coerceIn(0, 100)
            show(battery, percent / 100f, context.getString(R.string.battery_percent, percent))
        }
        val tenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        if (tenths != Int.MIN_VALUE) {
            val degrees = (tenths / 10f).roundToInt()
            show(heat, degrees / 100f, context.getString(R.string.system_degrees, degrees), alert = degrees >= HOT)
        }
    }

    private fun showMemory() {
        val info = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(info) ?: return
        if (info.totalMem <= 0) return
        val used = 1f - info.availMem.toFloat() / info.totalMem
        show(memory, used, context.getString(R.string.battery_percent, (used * 100).roundToInt()))
    }

    private fun showStorage() {
        val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull() ?: return
        if (stat.totalBytes <= 0) return
        val used = 1f - stat.availableBytes.toFloat() / stat.totalBytes
        show(storage, used, context.getString(R.string.battery_percent, (used * 100).roundToInt()))
    }

    private fun show(row: Row, value: Float, figure: String, alert: Boolean = false) {
        row.meter.set(value, alert)
        // Red only in the dots: never in small text.
        if (row.figure.text.toString() != figure) row.figure.text = figure
        card.contentDescription = rows.joinToString { "${it.name.text} ${it.figure.text}" }
    }

    private companion object {
        const val HOT = 45
        const val MEMORY_EVERY = 10_000L
    }
}
