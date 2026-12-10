package com.nihilshell.launcher.deck

/**
 * What mDNS shows the deck, as it takes it: only services named as the computer announces itself
 * (NIHIL, or NIHIL #2 after a clash), [most] of them, resolved one at a time (before Android 14 a
 * second resolve while one is out fails), each address once. Plain Kotlin, tested on the computer.
 */
class Sightings<T>(private val most: Int = MOST) {
    private val names = HashSet<String>()
    private val waiting = ArrayDeque<T>()
    private val hosts = ArrayList<String>()
    private var resolving = false

    /** A service seen: whether it waits to be resolved. */
    @Synchronized
    fun seen(name: String?, info: T): Boolean {
        if (name == null || !announced(name) || names.size >= most || !names.add(name)) return false
        waiting.addLast(info)
        return true
    }

    /** The next to resolve, while none is out. */
    @Synchronized
    fun next(): T? {
        if (resolving) return null
        return waiting.removeFirstOrNull()?.also { resolving = true }
    }

    /** The one out answered, with its address or without one. */
    @Synchronized
    fun resolved(host: String?) {
        resolving = false
        if (!host.isNullOrEmpty() && host !in hosts) hosts += host
    }

    @Synchronized
    fun hosts(): List<String> = hosts.toList()

    /** Nothing more can come: as many as it takes were seen, and all of them answered. */
    @Synchronized
    fun full(): Boolean = names.size >= most && waiting.isEmpty() && !resolving

    companion object {
        const val MOST = 3
        private val NAME = Regex("NIHIL((?: |\\\\032)#[0-9]+)?")

        fun announced(name: String): Boolean = NAME.matches(name)
    }
}
