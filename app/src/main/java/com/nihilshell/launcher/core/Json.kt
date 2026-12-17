package com.nihilshell.launcher.core

/**
 * JSON for the home's file, in plain Kotlin so it is tested on the JVM (Android's org.json is a stub there):
 * objects as maps in their order, arrays as lists, whole numbers as Long, others as Double. null if it isn't JSON.
 */
object Json {
    fun parse(text: String): Any? = runCatching { Reader(text).whole() }.getOrNull()

    fun write(value: Any?): String = StringBuilder().also { put(it, value) }.toString()

    private fun put(out: StringBuilder, value: Any?) {
        when (value) {
            null -> out.append("null")
            is Boolean -> out.append(value)
            is Int, is Long -> out.append(value)
            is Float, is Double -> {
                val d = (value as Number).toDouble()
                require(d.isFinite()) { "not finite" }
                if (d == Math.rint(d) && kotlin.math.abs(d) < 1e15) out.append(d.toLong()) else out.append(d)
            }
            is String -> quote(out, value)
            is Map<*, *> -> {
                out.append('{')
                var first = true
                for ((k, v) in value) {
                    if (!first) out.append(',')
                    first = false
                    quote(out, k.toString())
                    out.append(':')
                    put(out, v)
                }
                out.append('}')
            }
            is Iterable<*> -> {
                out.append('[')
                value.forEachIndexed { i, v ->
                    if (i > 0) out.append(',')
                    put(out, v)
                }
                out.append(']')
            }
            else -> error("not JSON: ${value::class.simpleName}")
        }
    }

    private fun quote(out: StringBuilder, s: String) {
        out.append('"')
        for (c in s) {
            when {
                c == '"' -> out.append("\\\"")
                c == '\\' -> out.append("\\\\")
                c == '\n' -> out.append("\\n")
                c == '\r' -> out.append("\\r")
                c == '\t' -> out.append("\\t")
                c < ' ' || c == '\u2028' || c == '\u2029' -> out.append("\\u").append(String.format("%04x", c.code))
                else -> out.append(c)
            }
        }
        out.append('"')
    }

    private class Reader(val s: String) {
        var i = 0

        fun whole(): Any? {
            val v = value(0)
            space()
            require(i == s.length) { "trailing" }
            return v
        }

        fun space() {
            while (i < s.length && s[i] in " \t\r\n") i++
        }

        fun value(depth: Int): Any? {
            require(depth < 64) { "too deep" }
            space()
            require(i < s.length) { "end" }
            return when (s[i]) {
                '{' -> obj(depth)
                '[' -> arr(depth)
                '"' -> str()
                't' -> word("true", true)
                'f' -> word("false", false)
                'n' -> word("null", null)
                else -> num()
            }
        }

        fun word(w: String, v: Any?): Any? {
            require(s.startsWith(w, i)) { "word" }
            i += w.length
            return v
        }

        fun obj(depth: Int): Map<String, Any?> {
            val out = LinkedHashMap<String, Any?>()
            i++
            space()
            if (s.getOrNull(i) == '}') return out.also { i++ }
            while (true) {
                space()
                require(s.getOrNull(i) == '"') { "key" }
                val k = str()
                space()
                require(s.getOrNull(i) == ':') { "colon" }
                i++
                out[k] = value(depth + 1)
                space()
                when (s.getOrNull(i)) {
                    ',' -> i++
                    '}' -> return out.also { i++ }
                    else -> error("object")
                }
            }
        }

        fun arr(depth: Int): List<Any?> {
            val out = ArrayList<Any?>()
            i++
            space()
            if (s.getOrNull(i) == ']') return out.also { i++ }
            while (true) {
                out += value(depth + 1)
                space()
                when (s.getOrNull(i)) {
                    ',' -> i++
                    ']' -> return out.also { i++ }
                    else -> error("array")
                }
            }
        }

        fun str(): String {
            val out = StringBuilder()
            i++
            while (true) {
                require(i < s.length) { "string" }
                val c = s[i++]
                when {
                    c == '"' -> return out.toString()
                    c == '\\' -> {
                        when (val e = s[i++]) {
                            '"', '\\', '/' -> out.append(e)
                            'b' -> out.append('\b')
                            'f' -> out.append('\u000c')
                            'n' -> out.append('\n')
                            'r' -> out.append('\r')
                            't' -> out.append('\t')
                            'u' -> {
                                out.append(s.substring(i, i + 4).toInt(16).toChar())
                                i += 4
                            }
                            else -> error("escape")
                        }
                    }
                    c < ' ' -> error("control")
                    else -> out.append(c)
                }
            }
        }

        fun num(): Any {
            val start = i
            if (s.getOrNull(i) == '-') i++
            while (i < s.length && (s[i].isDigit() || s[i] in ".eE+-")) i++
            val t = s.substring(start, i)
            require(Regex("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?").matches(t)) { "number" }
            return if (t.any { it in ".eE" }) t.toDouble() else t.toLongOrNull() ?: t.toDouble()
        }
    }
}
