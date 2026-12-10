package com.nihilshell.launcher.privileged

/** enabled_accessibility_services: components apart with ':', NIHIL's added or taken out, the others left as they are. */
object SecureList {
    fun with(current: String?, component: String): String {
        val items = parse(current)
        return if (items.any { same(it, component) }) items.joinToString(":") else (items + component).joinToString(":")
    }

    fun without(current: String?, component: String): String =
        parse(current).filterNot { same(it, component) }.joinToString(":")

    fun has(current: String?, component: String) = parse(current).any { same(it, component) }

    private fun parse(value: String?) =
        value.orEmpty().takeUnless { it == "null" }.orEmpty().split(':').map { it.trim() }.filter { it.isNotEmpty() }

    private fun same(a: String, b: String) = expand(a).equals(expand(b), ignoreCase = true)

    // "pkg/.Class" is short for "pkg/pkg.Class".
    private fun expand(c: String): String {
        val pkg = c.substringBefore('/')
        val cls = c.substringAfter('/', "")
        return if (cls.startsWith(".")) "$pkg/$pkg$cls" else c
    }
}
