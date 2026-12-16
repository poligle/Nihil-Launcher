package com.nihilshell.launcher.core

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

enum class IconStyle {
    MONO,
    GREY,
    COLOR;

    companion object {
        fun from(value: String?): IconStyle = entries.firstOrNull { it.name == value } ?: MONO
    }
}

class Prefs private constructor(context: Context) {
    private val sp: SharedPreferences = context.getSharedPreferences("nihil", Context.MODE_PRIVATE)

    /** The favourites as versions before home.json kept them: read once, to move them there, and left for those versions. */
    val favorites: List<String>
        get() = sp.getString(FAVORITES, null)?.split('\n')?.filter { it.isNotBlank() } ?: emptyList()

    val favoritesChosen: Boolean get() = sp.contains(FAVORITES)

    var hidden: Set<String>
        get() = sp.getStringSet(HIDDEN, null)?.toSet() ?: emptySet()
        set(value) = sp.edit().putStringSet(HIDDEN, value).apply()

    var iconStyle: IconStyle
        get() = IconStyle.from(sp.getString(ICONS, null))
        set(value) = sp.edit().putString(ICONS, value.name).apply()

    var favoriteIcons: Boolean
        get() = sp.getBoolean(FAVORITE_ICONS, true)
        set(value) = sp.edit().putBoolean(FAVORITE_ICONS, value).apply()

    var dimWallpaper: Boolean
        get() = sp.getBoolean(DIM, false)
        set(value) = sp.edit().putBoolean(DIM, value).apply()

    var keyboardOnOpen: Boolean
        get() = sp.getBoolean(KEYBOARD, true)
        set(value) = sp.edit().putBoolean(KEYBOARD, value).apply()

    var glyph: Boolean
        get() = sp.getBoolean(GLYPH, true)
        set(value) = sp.edit().putBoolean(GLYPH, value).apply()

    var doubleTapLock: Boolean
        get() = sp.getBoolean(DOUBLE_TAP, false)
        set(value) = sp.edit().putBoolean(DOUBLE_TAP, value).apply()

    var glass: Boolean
        get() = sp.getBoolean(GLASS, false)
        set(value) = sp.edit().putBoolean(GLASS, value).apply()

    var glassWallpaperId: Int
        get() = sp.getInt(GLASS_WALLPAPER, -1)
        set(value) = sp.edit().putInt(GLASS_WALLPAPER, value).apply()

    /** The apps NIHIL's menu paused: only these are offered Resume. */
    val paused: Set<String>
        get() = sp.getStringSet(PAUSED, null)?.toSet() ?: emptySet()

    fun paused(packageName: String, on: Boolean) {
        val now = paused
        if ((packageName in now) != on) sp.edit().putStringSet(PAUSED, if (on) now + packageName else now - packageName).apply()
    }

    var wallpaperSeeded: Boolean
        get() = sp.getBoolean(SEEDED, false)
        set(value) = sp.edit().putBoolean(SEEDED, value).apply()

    /** The colour correction as it was before NIHIL's greyscale. */
    var colourBefore: String?
        get() = sp.getString(COLOUR_BEFORE, null)
        set(value) = sp.edit().putString(COLOUR_BEFORE, value).apply()

    /** Focus, and what it turned on itself, to turn off again. */
    var focus: Boolean
        get() = sp.getBoolean(FOCUS, false)
        set(value) = sp.edit().putBoolean(FOCUS, value).apply()

    var focusDnd: Boolean
        get() = sp.getBoolean(FOCUS_DND, false)
        set(value) = sp.edit().putBoolean(FOCUS_DND, value).apply()

    var focusGrey: Boolean
        get() = sp.getBoolean(FOCUS_GREY, false)
        set(value) = sp.edit().putBoolean(FOCUS_GREY, value).apply()

    /** [Bars.SHOWN], [Bars.HIDDEN] in NIHIL's windows, or [Bars.EVERYWHERE]. */
    var statusBar: Int
        get() = sp.getInt(STATUS_BAR, Bars.SHOWN).coerceIn(Bars.SHOWN, Bars.EVERYWHERE)
        set(value) = sp.edit().putInt(STATUS_BAR, value).apply()

    /** The status bar was hidden everywhere by NIHIL and not shown again yet. */
    var statusBarSent: Boolean
        get() = sp.getBoolean(STATUS_BAR_SENT, false)
        set(value) = sp.edit().putBoolean(STATUS_BAR_SENT, value).apply()

    var gestureBarHidden: Boolean
        get() = sp.getBoolean(GESTURE_BAR, false)
        set(value) = sp.edit().putBoolean(GESTURE_BAR, value).apply()

    var dotPitch: Int
        get() = sp.getInt(PITCH, 20)
        set(value) = sp.edit().putInt(PITCH, value).apply()

    var webs: List<WebEntry>
        get() = runCatching {
            val list = JSONArray(sp.getString(WEBS, "[]"))
            List(list.length()) { list.getJSONObject(it).let { o -> WebEntry(o.getString("url"), o.optString("title")) } }
        }.getOrDefault(emptyList())
        set(value) {
            val list = JSONArray()
            value.forEach { list.put(JSONObject().put("url", it.url).put("title", it.label)) }
            sp.edit().putString(WEBS, list.toString()).apply()
        }

    fun saveWeb(web: WebEntry, replacing: String? = null) {
        val list = webs.toMutableList()
        val at = list.indexOfFirst { it.url == (replacing ?: web.url) }
        list.removeAll { it.url == web.url || it.url == replacing }
        list.add(if (at >= 0) at.coerceAtMost(list.size) else list.size, web)
        webs = list
    }

    fun removeWeb(url: String) {
        webs = webs.filter { it.url != url }
    }

    fun hide(key: String) {
        hidden = hidden + key
    }

    fun unhide(key: String) {
        hidden = hidden - key
    }

    fun listen(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        sp.registerOnSharedPreferenceChangeListener(listener)

    fun unlisten(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        sp.unregisterOnSharedPreferenceChangeListener(listener)

    companion object {
        const val FAVORITES = "favorites"
        const val HIDDEN = "hidden"
        const val ICONS = "icons"
        const val FAVORITE_ICONS = "favorite_icons"
        const val DIM = "dim"
        const val KEYBOARD = "keyboard"
        const val GLYPH = "glyph"
        const val DOUBLE_TAP = "double_tap"
        const val PITCH = "pitch"
        const val SEEDED = "wallpaper_seeded"
        const val GLASS = "glass"
        const val GLASS_WALLPAPER = "glass_wallpaper"
        const val PAUSED = "paused"
        const val WEBS = "webs"
        const val COLOUR_BEFORE = "colour_before"
        const val FOCUS = "focus"
        const val FOCUS_DND = "focus_dnd"
        const val FOCUS_GREY = "focus_grey"
        const val STATUS_BAR = "status_bar"
        const val STATUS_BAR_SENT = "status_bar_sent"
        const val GESTURE_BAR = "gesture_bar"

        @Volatile
        private var instance: Prefs? = null

        fun get(context: Context): Prefs =
            instance ?: synchronized(this) { instance ?: Prefs(context.applicationContext).also { instance = it } }
    }
}
