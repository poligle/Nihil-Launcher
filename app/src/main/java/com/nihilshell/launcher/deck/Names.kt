package com.nihilshell.launcher.deck

/** What the computer calls a thing and says it is, as the computer itself would take them. Plain Kotlin, tested on the computer. */
object Names {
    private val MIME = Regex("[a-z0-9][a-z0-9!#$&^_.+-]{0,63}/[a-z0-9][a-z0-9!#$&^_.+-]{0,126}")

    /** A file's own name, without folders or what isn't seen as it is written (controls, bidi marks, line breaks); else kind. */
    fun file(value: String, kind: String): String {
        val bare = value.substringAfterLast('/').substringAfterLast('\\')
        val seen = StringBuilder()
        bare.codePoints().forEach { if (shown(it)) seen.appendCodePoint(it) }
        val name = seen.toString().trim().let { if (it.codePointCount(0, it.length) > 160) it.substring(0, it.offsetByCodePoints(0, 160)).trimEnd() else it }
        return if (name.isEmpty() || name.startsWith('.')) kind else name
    }

    /** A type as type/subtype, without its parameters; anything else, a file's. */
    fun mime(value: String): String = value.substringBefore(';').trim().lowercase().takeIf { MIME.matches(it) } ?: "application/octet-stream"

    private fun shown(point: Int): Boolean = when (Character.getType(point).toByte()) {
        Character.CONTROL, Character.FORMAT, Character.LINE_SEPARATOR, Character.PARAGRAPH_SEPARATOR, Character.SURROGATE -> false
        else -> true
    }
}
