package com.nihilshell.launcher.home

import android.content.Context
import android.graphics.Rect
import android.view.View
import com.nihilshell.launcher.R
import com.nihilshell.launcher.core.Entry
import com.nihilshell.launcher.core.Home

/**
 * One thing on the home screen, as the desktop's widgets: a view laid out in the box the grid gives it,
 * and what the grid needs to know of it. Its sizes are [Home.SPECS]; one whose kind is in [Home.FITTED]
 * says how tall it is at a width with [tall]. It works only while its page is in sight and the home is in
 * front ([onShown], [onHidden]): nothing with the screen off, nothing on pages out of sight.
 */
abstract class Widget(val context: Context, val name: String) {
    /** What it asks of the home screen. */
    interface Host {
        fun launch(entry: Entry, from: View)
        fun menu(entry: Entry, from: View, list: String)
        fun openShade()
        fun closeMenu()
        fun order(list: String, keys: List<String>)

        /** A row held and moved: the home is arranged from there, with the row in the finger. False if it can't be. */
        fun lift(list: String, key: String, row: View, rawX: Float, rawY: Float): Boolean

        /** While arranging, without dragging: the lists a row can go to. */
        fun moveTo(list: String, key: String, row: View)

        /**
         * One of [name]'s settings in home.json, [key] of its opts (null takes it away): kept at once, or, while
         * the home is arranged, with the rest of what's done there. It comes back through [Widget.bind].
         */
        fun option(name: String, key: String, value: Any?)

        /** One more of [name]'s kind beside it, as big, and [Widget.added] for it; false where the page has no room. */
        fun another(name: String): Boolean

        /** An address of the web, opened by the browser; nothing else is. */
        fun browse(url: String)

        /** Android's photo picker for [name]: the one chosen is copied into the home and drawn there. */
        fun pickPhoto(name: String)

        fun openTasks()

        fun openDeck()

        /** Android's question for the calendar; the calendar widgets read again with its answer. */
        fun askCalendar()

        /** The catalog, to add a widget: arranging, with it open. */
        fun addWidget()

        /** An Android widget's own settings, opened again by its app. */
        fun configureWidget(id: Int)

        /** What a widget has to say, as a notice at the foot of the home; [wrong] for what went wrong. */
        fun say(text: CharSequence, wrong: Boolean)
    }

    val kind: String get() = Home.kindOf(name)

    abstract val view: View

    /** What TalkBack takes for the whole of it: its actions go there. */
    open val node: View get() = view

    /** Its name, as TalkBack and the catalog say it: Clock, Apps, Apps 2. */
    fun label(): String = Kinds.label(context, name)

    /** What it draws as itself, in its view's pixels: its border goes round that while arranging. */
    open fun outline(out: Rect) = out.set(0, 0, view.width, view.height)

    /** How tall it is, in pixels, [width] pixels wide. */
    open fun tall(width: Int): Int {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        return view.measuredHeight
    }

    /** Whether (x, y), in its view's pixels, is on something of it rather than on the home's background. */
    open fun solidAt(x: Float, y: Float): Boolean = true

    /** Whether a long press at (x, y) lifts it: on a card, yes; on a list, its rows have their own. */
    open fun holds(x: Float, y: Float): Boolean = solidAt(x, y)

    /** Its options while arranging (a place, a name, a photo); false if it has none. */
    open fun options(): Boolean = false

    /** What home.json keeps for it, its opts: when it's made, and each time the home changes. */
    open fun bind(opts: Map<String, Any>) = Unit

    /** Just put on the home by one of its kind ([Host.another]): a note opens to be written. */
    open fun added() = Unit

    /** Whether what's under (x, y) scrolls that way before the home takes the swipe: [dy] < 0, the finger going up. */
    open fun scrollsAt(x: Float, y: Float, dy: Float): Boolean = false

    /** Its box reaches the foot of the grid: [foot] pixels more under it, down to the screen's edge, behind the frame. */
    open fun foot(foot: Int) = Unit

    /** Its page came into sight with the home in front, or went. */
    open fun onShown() = Unit

    open fun onHidden() = Unit

    /** Whether it's being arranged: it then takes no touch of its own, nor its long press. */
    open fun arranging(on: Boolean) = Unit
}

/**
 * The kinds this home can show: one more is a line in [make] and in [LABELS], its sizes in [Home.SPECS],
 * and its place in the catalog ([Catalog.NIHIL]).
 */
object Kinds {
    fun make(context: Context, name: String, host: Widget.Host): Widget? = when (Home.kindOf(name)) {
        "clock" -> ClockWidget(context, name, host)
        "apps" -> AppsWidget(context, name, host)
        "note" -> NoteWidget(context, name, host)
        "media" -> MediaWidget(context, name, host)
        "photo" -> PhotoWidget(context, name, host)
        "system" -> SystemWidget(context, name)
        "tasks" -> TasksWidget(context, name, host)
        "deck" -> DeckWidget(context, name, host)
        "calendar" -> CalendarWidget(context, name, host)
        "android" -> AndroidWidget(context, name, host)
        "usage" -> UsageWidget(context, name)
        else -> null
    }

    val LABELS = mapOf(
        "clock" to R.string.widget_clock,
        "apps" to R.string.widget_apps,
        "note" to R.string.widget_note,
        "media" to R.string.widget_media,
        "photo" to R.string.widget_photo,
        "system" to R.string.widget_system,
        "tasks" to R.string.widget_tasks,
        "deck" to R.string.widget_deck,
        "calendar" to R.string.widget_calendar,
        "android" to R.string.widget_android,
        "usage" to R.string.widget_usage,
    )

    /** Clock, Apps; the second list Apps 2, as the desktop numbers its photos. */
    fun label(context: Context, name: String): String {
        val kind = Home.kindOf(name)
        val base = LABELS[kind]?.let { context.getString(it) } ?: kind
        val n = Home.number(name)
        return if (n > 1) "$base $n" else base
    }
}
