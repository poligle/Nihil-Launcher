package com.nihilshell.launcher.core

import com.nihilshell.launcher.core.HomeGrid.Box
import com.nihilshell.launcher.core.HomeGrid.Card
import com.nihilshell.launcher.core.HomeGrid.Desk
import com.nihilshell.launcher.core.HomeGrid.Edge
import com.nihilshell.launcher.core.HomeGrid.Place

/**
 * The home as home.json keeps it, as the desktop's widgets.json: { v, on, page, at, size, opts }. Photos,
 * notes, lists of apps and Android's widgets can be several, each named as its kind and then -2, -3…; of the
 * rest there's one each. Places and sizes are kept by class, the columns of the grid ("4", "6", "8").
 */
object Home {
    const val VERSION = 1
    val KINDS = listOf("clock", "apps", "media", "note", "photo", "weather", "calendar", "github", "system", "usage", "tasks", "deck", "android")
    val SEVERAL = setOf("apps", "note", "photo", "android")
    /** Their height follows what's in them: only their width changes. */
    val FITTED = setOf("clock", "media", "weather", "github", "system", "usage", "deck")
    /** A class: the grid's columns, plus [WIDE] for a window wider than tall ("8" and "8w" in the file). */
    const val WIDE = 100
    val CLASSES = listOf(4, 6, 8, 104, 106, 108)

    fun classOf(desk: Desk, wide: Boolean) = desk.columns + if (wide) WIDE else 0

    fun columnsOf(cls: Int) = cls % WIDE

    fun key(cls: Int) = if (cls >= WIDE) "${cls - WIDE}w" else "$cls"

    private fun cls(key: String): Int? = if (key.endsWith("w")) key.dropLast(1).toIntOrNull()?.plus(WIDE) else key.toIntOrNull()
    const val MAX_PAGES = 16
    const val MAX_KEYS = 500
    const val MAX_TEXT = 20_000

    /** Columns and dp; a height of 0 reaches to the next one (or, for one whose height follows its content, says nothing). */
    data class Size(val w: Int, val h: Int)

    data class State(
        val on: List<String> = emptyList(),
        val page: Map<String, Int> = emptyMap(),
        val at: Map<String, Map<Int, Place>> = emptyMap(),
        val size: Map<String, Map<Int, Size>> = emptyMap(),
        val opts: Map<String, Map<String, Any>> = emptyMap(),
    )

    private val NUMBERED = Regex("^([a-z]+)-([2-9]|[1-9][0-9]+)$")

    fun kindOf(name: String): String {
        val m = NUMBERED.matchEntire(name)
        return if (m != null && m.groupValues[1] in SEVERAL) m.groupValues[1] else name
    }

    fun several(name: String) = kindOf(name) in SEVERAL

    fun known(name: String) = kindOf(name) in KINDS

    fun number(name: String) = if (kindOf(name) == name) 1 else name.substringAfterLast('-').toInt()

    /** Those of a kind that are on, the first first, by number and not by name. */
    fun instances(on: List<String>, kind: String) = on.filter { kindOf(it) == kind }.sortedBy { number(it) }

    /** The first name of a kind nothing has: not on, and none of [taken] (one thrown away while arranging). */
    fun freeName(kind: String, on: Collection<String>, taken: Collection<String>): String =
        generateSequence(1) { it + 1 }.map { if (it == 1) kind else "$kind-$it" }.first { it !in on && it !in taken }

    // ---- The file ----------------------------------------------------------------------------------

    /** What home.json holds, of things there are and in shapes that make sense; null if it isn't JSON. */
    fun read(text: String): State? {
        val kept = Json.parse(text) as? Map<*, *> ?: return null
        val on = (kept["on"] as? List<*>).orEmpty().filterIsInstance<String>().filter { known(it) }.distinct()
        val page = LinkedHashMap<String, Int>()
        for ((k, v) in kept["page"] as? Map<*, *> ?: emptyMap<Any, Any>()) {
            val n = (v as? Long)?.toInt()
            if (k is String && known(k) && n != null && n in 0 until MAX_PAGES) page[k] = n
        }
        // One on with no page is on the first: nothing kept disappears.
        for (name in on) if (name !in page) page[name] = 0
        val at = byClass(kept["at"]) { place(it) }
        val size = byClass(kept["size"]) { size(it) }
        val opts = LinkedHashMap<String, Map<String, Any>>()
        for ((k, v) in kept["opts"] as? Map<*, *> ?: emptyMap<Any, Any>()) {
            if (k !is String || !known(k) || v !is Map<*, *>) continue
            val mine = LinkedHashMap<String, Any>()
            for ((key, value) in v) {
                if (key !is String) continue
                when (value) {
                    is String -> if (value.length <= MAX_TEXT) mine[key] = value
                    is Boolean, is Long -> mine[key] = value
                    is Double -> if (value.isFinite()) mine[key] = value
                    is List<*> -> if (value.size <= MAX_KEYS && value.all { it is String }) mine[key] = value.map { it as String }.distinct()
                }
            }
            opts[k] = mine
        }
        return State(on, page.filterKeys { it in on }, at, size, opts)
    }

    private fun <T> byClass(value: Any?, one: (Any?) -> T?): Map<String, Map<Int, T>> {
        val out = LinkedHashMap<String, Map<Int, T>>()
        for ((k, v) in value as? Map<*, *> ?: emptyMap<Any, Any>()) {
            if (k !is String || !known(k) || v !is Map<*, *>) continue
            val mine = LinkedHashMap<Int, T>()
            for ((cls, x) in v) {
                val c = (cls as? String)?.let { cls(it) } ?: continue
                if (c in CLASSES) one(x)?.let { mine[c] = it }
            }
            if (mine.isNotEmpty()) out[k] = mine
        }
        return out
    }

    /** [x, y, "top" or "bottom"]: x within the widest class, y from that edge. */
    fun place(v: Any?): Place? {
        val a = v as? List<*> ?: return null
        if (a.size != 3) return null
        val x = (a[0] as? Long)?.toInt() ?: return null
        val y = (a[1] as? Long)?.toInt() ?: return null
        val edge = when (a[2]) {
            "top" -> Edge.TOP
            "bottom" -> Edge.BOTTOM
            else -> return null
        }
        return if (x in 0 until 8 && y in 0..20_000) Place(x, y, edge) else null
    }

    /** [w, h]: whole columns, and 0 or a height a phone can show. */
    fun size(v: Any?): Size? {
        val a = v as? List<*> ?: return null
        if (a.size != 2) return null
        val w = (a[0] as? Long)?.toInt() ?: return null
        val h = (a[1] as? Long)?.toInt() ?: return null
        return if (w in 1..8 && (h == 0 || h in 48..8000)) Size(w, h) else null
    }

    fun write(s: State): String {
        fun <T> classes(m: Map<String, Map<Int, T>>, one: (T) -> List<Any>) =
            m.filterKeys { known(it) }.mapValues { (_, byCls) -> byCls.toSortedMap().entries.associate { (c, v) -> key(c) to one(v) } }
        return Json.write(
            linkedMapOf(
                "v" to VERSION,
                "on" to s.on,
                "page" to s.on.associateWith { s.page[it] ?: 0 },
                "at" to classes(s.at) { listOf(it.x, it.y, if (it.edge == Edge.TOP) "top" else "bottom") },
                "size" to classes(s.size) { listOf(it.w, it.h) },
                "opts" to s.opts,
            ),
        )
    }

    /**
     * The first time: the home as it was, the card and the favourites on the first page, the favourites in
     * their order. With [favorites] null (never chosen), the list has no keys yet: the defaults go in once the
     * apps are read, as today.
     */
    fun migrate(favorites: List<String>?): State = State(
        on = listOf("clock", "apps"),
        page = mapOf("clock" to 0, "apps" to 0),
        opts = if (favorites == null) emptyMap() else mapOf("apps" to mapOf("keys" to favorites.distinct().take(MAX_KEYS))),
    )

    fun pages(s: State): Int = (s.on.mapNotNull { s.page[it] }.maxOrNull() ?: 0) + 1

    /** Pages left with nothing on them go, and the rest close up; those off keep no page. */
    fun compact(s: State): State {
        val used = s.on.mapNotNull { s.page[it] }.distinct().sorted()
        val to = used.withIndex().associate { (i, p) -> p to i }
        return s.copy(page = s.on.associateWith { to.getValue(s.page[it] ?: 0) })
    }

    fun keys(s: State, list: String): List<String> = (s.opts[list]?.get("keys") as? List<*>).orEmpty().filterIsInstance<String>()

    /** Whether a list was ever given its apps: one that never was takes the defaults once the apps are read. */
    fun chosen(s: State, list: String): Boolean = s.opts[list]?.containsKey("keys") == true

    private fun withOpt(s: State, name: String, key: String, value: Any?): State {
        val mine = LinkedHashMap(s.opts[name].orEmpty())
        if (value == null) mine.remove(key) else mine[key] = value
        return s.copy(opts = s.opts + (name to mine))
    }

    /**
     * One of a widget's settings, [key] of [name]'s opts, as home.json keeps them: text, yes or no, a number or
     * a list of text; null takes it away. One that the file wouldn't keep is left as it was.
     */
    fun option(s: State, name: String, key: String, value: Any?): State {
        val ok = when (value) {
            null, is Boolean, is Long -> true
            is Int -> return option(s, name, key, value.toLong())
            is String -> value.length <= MAX_TEXT
            is Double -> value.isFinite()
            is List<*> -> value.size <= MAX_KEYS && value.all { it is String }
            else -> false
        }
        return if (ok && known(name)) withOpt(s, name, key, value) else s
    }

    /**
     * One more of [kind] on [page], in [box] of class [cls] on a grid [height] tall and kept by its nearest edge, at
     * [size]: of a kind there can be several of, under the first name nothing has nor is in [taken]; of the rest,
     * the one there is, back on. The state with it, and its name.
     */
    fun added(s: State, kind: String, page: Int, cls: Int, box: Box, height: Int, size: Size, opts: Map<String, Any> = emptyMap(), taken: Collection<String> = emptyList()): Pair<State, String> {
        val name = if (kind in SEVERAL) freeName(kind, s.on, taken) else kind
        val moved = (s.page[name] ?: 0) != page
        val places = (if (moved) emptyMap() else s.at[name].orEmpty()) + (cls to HomeGrid.anchor(box, height))
        return s.copy(
            on = s.on.filter { it != name } + name,
            page = s.page + (name to page),
            at = s.at + (name to places),
            size = s.size + (name to (s.size[name].orEmpty() + (cls to size))),
            opts = if (opts.isEmpty()) s.opts else s.opts + (name to opts),
        ) to name
    }

    fun setKeys(s: State, list: String, keys: List<String>): State = withOpt(s, list, "keys", keys.distinct().take(MAX_KEYS))

    /** Where the drawer's Add to home puts an app: the first list of [page], else the first list, else a new one there. */
    fun listFor(s: State, page: Int): String? =
        instances(s.on, "apps").firstOrNull { s.page[it] == page } ?: instances(s.on, "apps").firstOrNull()

    /** The list Add to home puts an app in: [listFor], or a new one on [page] if there is none. */
    fun listOn(s: State, page: Int): Pair<State, String> {
        listFor(s, page)?.let { return s to it }
        val name = freeName("apps", s.on, emptyList())
        return s.copy(on = s.on + name, page = s.page + (name to page)) to name
    }

    /** Add to home: at the end of the list, once. */
    fun addKey(s: State, list: String, key: String): State = if (key in keys(s, list)) s else setKeys(s, list, keys(s, list) + key)

    /** Move up or down: [by] places within its list. */
    fun moveKey(s: State, list: String, key: String, by: Int): State {
        val keys = keys(s, list).toMutableList()
        val from = keys.indexOf(key)
        if (from < 0) return s
        keys.removeAt(from)
        keys.add((from + by).coerceIn(0, keys.size), key)
        return setKeys(s, list, keys)
    }

    /** The list on [page] that has [key], else any that has it. */
    fun listWith(s: State, key: String, page: Int): String? {
        val lists = instances(s.on, "apps").filter { key in keys(s, it) }
        return lists.firstOrNull { s.page[it] == page } ?: lists.firstOrNull()
    }

    /** An app gone from the phone, or hidden: out of every list. */
    fun forget(s: State, key: String): State =
        instances(s.on, "apps").fold(s) { acc, list -> if (key in keys(acc, list)) setKeys(acc, list, keys(acc, list) - key) else acc }

    /** A site given another address: the same place in every list. */
    fun rename(s: State, from: String, to: String): State =
        instances(s.on, "apps").fold(s) { acc, list -> setKeys(acc, list, keys(acc, list).map { if (it == from) to else it }) }

    // ---- Where things go -----------------------------------------------------------------------------

    /** A kind as it comes, [natural] in dp (the height says nothing for those in [FITTED]), and at its [least] in columns and dp. */
    class Spec(val natural: Size, val least: Size)

    /** Every kind's sizes at a text scale of 1, a column of a phone being 81 dp: 4 of them 372, 2 of them 178. */
    val SPECS = mapOf(
        "clock" to Spec(Size(372, 0), Size(2, 0)),
        "apps" to Spec(Size(372, 224), Size(1, 120)),
        "media" to Spec(Size(372, 0), Size(3, 0)),
        "note" to Spec(Size(178, 176), Size(1, 120)),
        "photo" to Spec(Size(178, 176), Size(1, 120)),
        "weather" to Spec(Size(372, 0), Size(2, 0)),
        "calendar" to Spec(Size(372, 376), Size(3, 312)),
        "github" to Spec(Size(372, 0), Size(2, 0)),
        "system" to Spec(Size(372, 0), Size(3, 0)),
        "usage" to Spec(Size(372, 0), Size(3, 0)),
        "tasks" to Spec(Size(372, 224), Size(2, 120)),
        "deck" to Spec(Size(372, 0), Size(3, 0)),
        "android" to Spec(Size(372, 160), Size(1, 48)),
    )

    /** The clock's card is never wider than this, in the middle of its box, as the home always had it. */
    const val CARD_MOST = 520f

    /** What the views tell the model: sizes as things come, their least, and how tall the fitted ones are. */
    interface Needs {
        /** Width and height in dp as it comes; the height is ignored for those that follow their content. */
        fun natural(kind: String): Size
        /** Least columns and least height in dp. */
        fun least(kind: String): Size
        /** How tall one that follows its content is at [w] columns. */
        fun tall(name: String, w: Int): Int
    }

    class Placed(val layout: HomeGrid.Layout, val state: State)

    /** Columns of each class as wide as they are on this device, for a width kept in another to become this one's. */
    val NOMINAL = mapOf(4 to 81f, 6 to 87f, 8 to 100f)

    /**
     * Where the things of [page] show with this [desk], and the state with the places they took kept, as the
     * shell's settle(): one with no place in this class takes one where the columns had room, and keeps it,
     * unless it went under everything. The first page, with the card and the favourites and neither placed in
     * this class, starts as today: in [wide], the card left and the favourites right; else the card at the top,
     * 520 dp at most and in the middle, and the favourites from under it to the foot.
     */
    fun place(s0: State, page: Int, desk: Desk, wide: Boolean, needs: Needs, columns: Map<Int, Float> = NOMINAL): Placed {
        val cls = classOf(desk, wide)
        val n = desk.columns
        var s = s0
        val here = s.on.filter { (s.page[it] ?: 0) == page }
        if (page == 0 && "clock" in here && "apps" in here && s.at["clock"]?.get(cls) == null && s.at["apps"]?.get(cls) == null) {
            val pane = minOf((desk.width + 12f) / 2f, 440f)
            // Upright, in the middle: the fewest columns that hold it, as many as leave the same on each side.
            val most = minOf(desk.width, CARD_MOST)
            val card = if (wide) HomeGrid.span(pane - 28f, desk) else (1..n).first { HomeGrid.width(it, desk) >= most - 0.5f }.let { if ((n - it) % 2 == 1) it + 1 else it }
            val list = if (wide) HomeGrid.span(pane - 14f, desk) else n
            s = s.copy(
                at = s.at + ("clock" to (s.at["clock"].orEmpty() + (cls to Place(if (wide) 0 else (n - card) / 2, 0, Edge.TOP)))) +
                    ("apps" to (s.at["apps"].orEmpty() + (cls to Place(if (wide) n - list else 0, 0, Edge.BOTTOM)))),
                size = s.size + ("clock" to (s.size["clock"].orEmpty() + (cls to Size(card, 0)))) +
                    ("apps" to (s.size["apps"].orEmpty() + (cls to Size(list, 0)))),
            )
        }
        val cards = here.map { name -> card(s, name, cls, desk, needs, columns) }
        val layout = HomeGrid.layout(cards, desk)
        // Kept: the places taken by those with none in this class, and their sizes.
        val at = LinkedHashMap(s.at)
        val size = LinkedHashMap(s.size)
        for (c in cards) {
            val laid = layout.laid[c.name] ?: continue
            if (laid.below) continue
            if (s.at[c.name]?.get(cls) == null) {
                val place = if (c.fill) {
                    val edge = c.at?.edge ?: c.from
                    Place(laid.box.x, if (edge == Edge.BOTTOM) desk.height - laid.box.bottom else laid.box.y, edge)
                } else {
                    HomeGrid.anchor(laid.box, desk.height)
                }
                at[c.name] = at[c.name].orEmpty() + (cls to place)
            }
            if (s.size[c.name]?.get(cls) == null) {
                val kind = kindOf(c.name)
                size[c.name] = size[c.name].orEmpty() + (cls to Size(c.w, if (kind in FITTED || c.fill) 0 else c.h))
            }
        }
        return Placed(layout, s.copy(at = at, size = size))
    }

    /** What [place] found for [names] kept in [s]: only the places and sizes they have none of, as settle() adds them. */
    fun settle(s: State, names: Collection<String>, placed: State): State {
        fun <T> merged(now: Map<String, Map<Int, T>>, found: Map<String, Map<Int, T>>): Map<String, Map<Int, T>> {
            val out = LinkedHashMap(now)
            for (name in names) {
                if (name !in s.on) continue
                val add = found[name].orEmpty().filterKeys { now[name]?.containsKey(it) != true }
                if (add.isNotEmpty()) out[name] = now[name].orEmpty() + add
            }
            return out
        }
        return s.copy(at = merged(s.at, placed.at), size = merged(s.size, placed.size))
    }

    private fun card(s: State, name: String, cls: Int, desk: Desk, needs: Needs, columns: Map<Int, Float>): Card {
        val kind = kindOf(name)
        val least = needs.least(kind)
        val n = columnsOf(cls)
        val leastW = least.w.coerceAtMost(n)
        // The class it was kept in that is nearest this one, the same way up first: its width in dp here, and the edge it was kept by.
        val other = CLASSES.filter { it != cls }
            .sortedWith(compareBy({ (it >= WIDE) != (cls >= WIDE) }, { kotlin.math.abs(columnsOf(it) - n) }, { it }))
        val kept = s.size[name]?.get(cls)
        val elsewhere = other.firstOrNull { s.size[name]?.get(it) != null }
        val w = when {
            kept != null -> kept.w
            elsewhere != null -> {
                val from = s.size.getValue(name).getValue(elsewhere)
                val dp = from.w * columns.getValue(columnsOf(elsewhere)) + (from.w - 1) * HomeGrid.GAP
                HomeGrid.span(dp, desk)
            }
            else -> HomeGrid.span(needs.natural(kind).w.toFloat(), desk)
        }.coerceIn(leastW, n)
        val at = s.at[name]?.get(cls)
        val from = other.firstNotNullOfOrNull { s.at[name]?.get(it) }?.edge ?: Edge.TOP
        val h = kept?.h ?: elsewhere?.let { s.size.getValue(name).getValue(it).h } ?: if (kind == "apps") 0 else needs.natural(kind).h
        return when {
            kind in FITTED -> needs.tall(name, w).let { Card(name, w, it, at, least = it, from = from, leastW = leastW, tall = { c -> needs.tall(name, c) }) }
            h == 0 -> Card(name, w, 0, at, fill = true, least = least.h, from = from, leastW = leastW)
            else -> Card(name, w, maxOf(h, least.h), at, least = least.h, gives = true, from = from, leastW = leastW)
        }
    }

    // ---- Arranging -----------------------------------------------------------------------------------

    /** What arranging comes to: the state to keep, files to take away and to move into place, widget ids to let go. */
    class Outcome(val state: State, val remove: List<String>, val move: List<String>, val release: List<Int>)

    /**
     * Moving things about, as the shell's arranging: nothing is kept until it ends; [keep] keeps what's there,
     * [undo] puts back what was. Photos thrown away go with their pictures only once it's kept, and pictures put in
     * wait beside them as name.staged until then; Android widget ids bound meanwhile are let go if it's undone.
     */
    class Arranging(val from: State) {
        var now: State = from
            private set
        private val doomed = LinkedHashSet<String>()
        private val staged = LinkedHashSet<String>()
        private val bound = LinkedHashSet<Int>()
        private val doomedIds = LinkedHashSet<Int>()
        private val losing = LinkedHashSet<String>()

        /** Let go at [box] on [page] in class [cls], a page [height] tall: kept by its nearest edge there, and only there if it changed page. */
        fun move(name: String, page: Int, cls: Int, box: Box, height: Int, fill: Boolean = false, edge: Edge? = null) {
            val moved = (now.page[name] ?: 0) != page
            val place = if (fill && edge != null) {
                Place(box.x, if (edge == Edge.BOTTOM) height - box.bottom else box.y, edge)
            } else {
                HomeGrid.anchor(box, height)
            }
            val places = (if (moved) emptyMap() else now.at[name].orEmpty()) + (cls to place)
            now = now.copy(page = now.page + (name to page), at = now.at + (name to places))
        }

        fun resize(name: String, cls: Int, size: Size) {
            now = now.copy(size = now.size + (name to (now.size[name].orEmpty() + (cls to size))))
        }

        /** The places and sizes a page found for those with none in its class, kept with the rest. */
        fun settle(names: Collection<String>, placed: State) {
            now = settle(now, names, placed)
        }

        /** One more: of a kind there can be several of, under the first free name; of the rest, the one there is, back on. */
        fun add(kind: String, page: Int, cls: Int, box: Box, height: Int, size: Size, opts: Map<String, Any> = emptyMap()): String {
            val (next, name) = added(now, kind, page, cls, box, height, size, opts, doomed + from.on)
            now = next
            return name
        }

        /** A widget's setting changed while arranging: kept with the rest, or put back with it. */
        fun option(name: String, key: String, value: Any?) {
            now = option(now, name, key, value)
        }

        fun bind(id: Int) {
            bound += id
        }

        fun picture(name: String) {
            staged += name
            now = withOpt(now, name, "v", ((now.opts[name]?.get("v") as? Long) ?: 0L) + 1)
        }

        /**
         * Dropped on the cross: a note, a photo, a list or an Android widget goes for good, with what it holds;
         * any other is turned off, keeping its place, its size and its settings for when it's back. True if it went.
         */
        fun remove(name: String): Boolean {
            if (!several(name)) {
                now = now.copy(on = now.on - name, page = now.page - name)
                return false
            }
            if (holds(now, name)) losing += name
            if (kindOf(name) == "photo") doomed += name
            if (kindOf(name) == "android") (now.opts[name]?.get("id") as? Long)?.toInt()?.let { doomedIds += it }
            now = State(now.on - name, now.page - name, now.at - name, now.size - name, now.opts - name)
            return true
        }

        /** An app from one list to another, or to another place in the same one. */
        fun moveApp(key: String, fromList: String, toList: String, at: Int) {
            var s = setKeys(now, fromList, keys(now, fromList) - key)
            val target = keys(s, toList).filter { it != key }.toMutableList()
            target.add(at.coerceIn(0, target.size), key)
            s = setKeys(s, toList, target)
            now = s
        }

        /** An app let go where there's no list: a new one there, with it. */
        fun dropApp(key: String, fromList: String?, page: Int, cls: Int, box: Box, height: Int): String {
            if (fromList != null) now = setKeys(now, fromList, keys(now, fromList) - key)
            return add("apps", page, cls, box, height, Size(box.w, box.h), mapOf("keys" to listOf(key)))
        }

        fun removeApp(key: String, fromList: String) {
            now = setKeys(now, fromList, keys(now, fromList) - key)
        }

        /** What would be lost if it were kept now: those taken away with something in them (a list emptied first loses nothing). */
        fun lost(): List<String> = losing.filter { it !in now.on }

        /** Whether taking [name] away now would lose something: a note with text, a photo, a list with apps, an Android widget. */
        fun loses(name: String): Boolean = several(name) && holds(now, name)

        /**
         * Those that would be lost put back as they were, on their page and in their places, with what they held: what
         * stopping keeps, as the second tap they asked for never came.
         */
        fun spare() {
            for (name in lost()) {
                now = now.copy(
                    on = now.on + name,
                    page = now.page + (name to (from.page[name] ?: 0)),
                    at = from.at[name]?.let { now.at + (name to it) } ?: now.at,
                    size = from.size[name]?.let { now.size + (name to it) } ?: now.size,
                    opts = from.opts[name]?.let { now.opts + (name to it) } ?: now.opts,
                )
                doomed -= name
                (from.opts[name]?.get("id") as? Long)?.toInt()?.let { doomedIds -= it }
            }
            losing.clear()
        }

        private fun holds(s: State, name: String): Boolean = when (kindOf(name)) {
            "note" -> (s.opts[name]?.get("text") as? String).orEmpty().isNotBlank()
            "photo" -> ((s.opts[name]?.get("v") as? Long) ?: 0L) > 0
            "apps" -> keys(s, name).isNotEmpty()
            else -> true
        }

        fun keep(): Outcome {
            val on = now.on.toSet()
            val remove = doomed.flatMap { listOf(it, "$it.staged") } + staged.filter { it !in on && it !in doomed }.map { "$it.staged" }
            val move = staged.filter { it in on }
            val release = (doomedIds + bound.filter { id -> now.on.none { (now.opts[it]?.get("id") as? Long)?.toInt() == id } }).distinct()
            return Outcome(compact(now), remove, move, release)
        }

        fun undo(): Outcome = Outcome(from, staged.map { "$it.staged" }, emptyList(), bound.toList())
    }
}
