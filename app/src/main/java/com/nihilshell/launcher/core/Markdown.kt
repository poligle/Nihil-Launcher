package com.nihilshell.launcher.core

/**
 * The desktop's Markdown (nilo/Markdown.js) as blocks of runs, where the desktop makes HTML: titles, bold,
 * italics, struck through, lists, tasks that tick by the line they're on, quotes, code and links of the web.
 * Nothing written is ever a tag: what looks like one is text. A link goes to the address it was written with,
 * whole, and never to a piece of something else.
 */
object Markdown {
    data class Run(
        val text: String,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val struck: Boolean = false,
        val code: Boolean = false,
        val link: String? = null,
    )

    sealed class Block {
        data class Para(val runs: List<Run>) : Block()

        data class Quote(val runs: List<Run>) : Block()

        /** # to ####: [level] 1 to 4. */
        data class Title(val level: Int, val runs: List<Run>) : Block()

        /** - [ ] or - [x], on [line] of the text: what [toggled] ticks. */
        data class Task(val done: Boolean, val line: Int, val runs: List<Run>) : Block()

        data class Items(val numbered: Boolean, val items: List<List<Run>>) : Block()

        data class Code(val text: String) : Block()
    }

    /** Titles against the text's size, # to ####, and code, inline and in a block, no smaller than [CODE_LEAST]. */
    val TITLES = floatArrayOf(4f / 3f, 6f / 5f, 16f / 15f, 1f)
    const val CODE_INLINE = 13f / 15f
    const val CODE_BLOCK = 12f / 15f
    const val CODE_LEAST = 11

    /** A size against the text's [size], whole, and [least] at the least. */
    fun sized(size: Float, times: Float, least: Int): Int = maxOf(least, Math.round(size * times))

    private val HOST = Regex("^https?://([^/?#]+)", RegexOption.IGNORE_CASE)

    /** The host a link goes to; empty for anything but the web, which is never opened. */
    fun host(link: String): String = HOST.find(link)?.groupValues?.get(1).orEmpty()

    private val TICK = Regex("(\\s*[-*]\\s+\\[)([ xX])(].*)")

    /** The text with the task on [line] ticked, or unticked; as it was if there's no task there. */
    fun toggled(text: String, line: Int): String {
        val lines = text.split("\n").toMutableList()
        if (line !in lines.indices) return text
        val m = TICK.matchEntire(lines[line]) ?: return text
        lines[line] = m.groupValues[1] + (if (m.groupValues[2] == " ") "x" else " ") + m.groupValues[3]
        return lines.joinToString("\n")
    }

    // ---- Blocks ------------------------------------------------------------------------------------

    private val FENCE = Regex("^(\\s*)```")
    private val HEADING = Regex("(#{1,4})\\s+(.+)")
    private val TODO = Regex("\\s*[-*]\\s+\\[([ xX])]\\s+(.*)")
    private val SAID = Regex("\\s*>\\s?(.*)")
    private val BULLET = Regex("\\s*[-*•]\\s+(.*)")
    private val NUMBER = Regex("\\s*\\d+[.)]\\s+(.*)")
    private val MORE = Regex("^\\s{2,}\\S")

    private fun fence(line: String): Int = FENCE.find(line)?.groupValues?.get(1)?.length ?: -1

    private fun dedent(line: String, indent: Int): String {
        var i = 0
        while (i < indent && i < line.length && (line[i] == ' ' || line[i] == '\t')) i++
        return line.substring(i)
    }

    /** [text] in blocks; with [breaks], as in a note, a line's end is one in what shows too, rather than a space. */
    fun parse(text: String, breaks: Boolean = true): List<Block> {
        val out = ArrayList<Block>()
        val para = ArrayList<String>()
        val quote = ArrayList<String>()
        var numbered = false
        var items: MutableList<String>? = null
        var code: MutableList<String>? = null
        var indent = 0
        val join = if (breaks) "\n" else " "

        fun flushPara() {
            if (para.isNotEmpty()) out += Block.Para(inline(para.joinToString(join)))
            para.clear()
            if (quote.isNotEmpty()) out += Block.Quote(inline(quote.joinToString(join)))
            quote.clear()
        }

        fun flushList() {
            items?.let { list -> out += Block.Items(numbered, list.map { inline(it) }) }
            items = null
        }

        for ((at, line) in text.split("\n").withIndex()) {
            val open = code
            if (open != null) {
                if (fence(line) >= 0) {
                    out += Block.Code(open.joinToString("\n"))
                    code = null
                } else {
                    open += dedent(line, indent)
                }
                continue
            }
            if (fence(line) >= 0) {
                flushPara()
                flushList()
                code = ArrayList()
                indent = fence(line)
                continue
            }
            val heading = HEADING.matchEntire(line)
            if (heading != null) {
                flushPara()
                flushList()
                out += Block.Title(heading.groupValues[1].length, inline(heading.groupValues[2]))
                continue
            }
            val todo = TODO.matchEntire(line)
            if (todo != null) {
                flushPara()
                flushList()
                out += Block.Task(todo.groupValues[1] != " ", at, inline(todo.groupValues[2]))
                continue
            }
            val said = SAID.matchEntire(line)
            if (said != null) {
                if (para.isNotEmpty()) flushPara()
                flushList()
                quote += said.groupValues[1].trim()
                continue
            }
            val item = BULLET.matchEntire(line) ?: NUMBER.matchEntire(line)
            if (item != null) {
                flushPara()
                val isNumber = BULLET.matchEntire(line) == null
                if (items == null || numbered != isNumber) {
                    flushList()
                    items = ArrayList()
                    numbered = isNumber
                }
                items?.add(item.groupValues[1])
                continue
            }
            if (line.isBlank()) {
                flushPara()
                flushList()
                continue
            }
            val list = items
            if (list != null && MORE.containsMatchIn(line)) {
                list[list.size - 1] = list.last() + " " + line.trim()
                continue
            }
            flushList()
            if (quote.isNotEmpty()) flushPara()
            para += line.trim()
        }
        code?.let { out += Block.Code(it.joinToString("\n")) }
        flushPara()
        flushList()
        return out
    }

    // ---- Within a line -----------------------------------------------------------------------------

    // What's set aside while the rest is read: code, links, and the marks of emphasis. None of them can be
    // written: they're taken out of the text first.
    private const val CODE_MARK = '\u0001'
    private const val LINK_MARK = '\u0002'
    private const val BOLD_ON = '\u0010'
    private const val BOLD_OFF = '\u0011'
    private const val STRUCK_ON = '\u0012'
    private const val STRUCK_OFF = '\u0013'
    private const val ITALIC_ON = '\u0014'
    private const val ITALIC_OFF = '\u0015'
    private val CONTROL = Regex("[\\u0000-\\u0008\\u000B-\\u001F\\u007F]")

    // An address, with the parentheses it has in pairs: …/wiki/Nix_(package_manager) whole. Never a space,
    // a <, nor anything set aside.
    private const val CHAR = "[^\\s\\p{Z}<()\\u0000-\\u001F]"
    private const val ADDRESS = "https?://(?:$CHAR|\\($CHAR*\\))+"
    private val CODE = Regex("`([^`\\n]+)`")
    private val LABELLED = Regex("\\[([^]\\n]+)]\\(($ADDRESS)\\)")
    private val BARE = Regex("(^|[\\s\\p{Z}(])($ADDRESS)")
    private val END = Regex("[.,;:!?»”]+$")
    private val BOLD = Regex("\\*\\*([^*\\n]+)\\*\\*")
    private val STRUCK = Regex("~~([^~\\n]+)~~")
    private val STARRED = Regex("(^|[^*\\w])\\*([^*\\s][^*\\n]*?)\\*(?![*\\w])")
    private val UNDERSCORED = Regex("(^|\\W)_([^_\\s][^_\\n]*?)_(?!\\w)")

    private fun emphasis(text: String): String {
        var out = BOLD.replace(text) { "$BOLD_ON${it.groupValues[1]}$BOLD_OFF" }
        out = STRUCK.replace(out) { "$STRUCK_ON${it.groupValues[1]}$STRUCK_OFF" }
        out = STARRED.replace(out) { it.groupValues[1] + ITALIC_ON + it.groupValues[2] + ITALIC_OFF }
        return UNDERSCORED.replace(out) { it.groupValues[1] + ITALIC_ON + it.groupValues[2] + ITALIC_OFF }
    }

    // Code and links are set aside before the emphasis, so an address's _ or * stay as they are.
    private fun inline(raw: String): List<Run> {
        val codes = ArrayList<String>()
        val links = ArrayList<Pair<String, String>>()
        var out = CONTROL.replace(raw, "")
        out = CODE.replace(out) {
            codes += it.groupValues[1]
            "$CODE_MARK${codes.size - 1}$CODE_MARK"
        }
        out = LABELLED.replace(out) {
            links += it.groupValues[2] to emphasis(it.groupValues[1])
            "$LINK_MARK${links.size - 1}$LINK_MARK"
        }
        out = BARE.replace(out) {
            val url = it.groupValues[2]
            // What ends the sentence, not the address.
            val end = END.find(url)?.value.orEmpty()
            val bare = url.dropLast(end.length)
            links += bare to bare
            it.groupValues[1] + LINK_MARK + (links.size - 1) + LINK_MARK + end
        }
        return Runs(codes, links).apply { walk(emphasis(out)) }.done()
    }

    private class Runs(private val codes: List<String>, private val links: List<Pair<String, String>>) {
        private val out = ArrayList<Run>()
        private val text = StringBuilder()
        private var bold = 0
        private var italic = 0
        private var struck = 0
        private var link: String? = null

        fun walk(s: String) {
            var i = 0
            while (i < s.length) {
                when (val c = s[i]) {
                    BOLD_ON, BOLD_OFF -> {
                        flush()
                        bold += if (c == BOLD_ON) 1 else -1
                    }
                    STRUCK_ON, STRUCK_OFF -> {
                        flush()
                        struck += if (c == STRUCK_ON) 1 else -1
                    }
                    ITALIC_ON, ITALIC_OFF -> {
                        flush()
                        italic += if (c == ITALIC_ON) 1 else -1
                    }
                    CODE_MARK, LINK_MARK -> {
                        val close = s.indexOf(c, i + 1)
                        val n = if (close > i) s.substring(i + 1, close).toIntOrNull() else null
                        if (n != null) {
                            flush()
                            if (c == CODE_MARK) {
                                add(Run(codes[n], bold > 0, italic > 0, struck > 0, code = true, link = link))
                            } else {
                                val outer = link
                                link = links[n].first
                                walk(links[n].second)
                                flush()
                                link = outer
                            }
                            i = close + 1
                            continue
                        }
                    }
                    else -> text.append(c)
                }
                i++
            }
        }

        private fun flush() {
            if (text.isEmpty()) return
            add(Run(text.toString(), bold > 0, italic > 0, struck > 0, link = link))
            text.setLength(0)
        }

        private fun add(run: Run) {
            if (run.text.isEmpty()) return
            val last = out.lastOrNull()
            if (last != null && last.copy(text = "") == run.copy(text = "")) out[out.size - 1] = last.copy(text = last.text + run.text) else out += run
        }

        fun done(): List<Run> {
            flush()
            return out
        }
    }
}
