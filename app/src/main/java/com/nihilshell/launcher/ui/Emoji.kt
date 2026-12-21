package com.nihilshell.launcher.ui

import android.text.Editable
import android.text.SpannableString
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.RelativeSizeSpan
import android.widget.EditText

/**
 * Android draws an emoji from its own font, about one and a half times as tall as the capitals of
 * NIHIL's: beside them, in a task, an app's name or a song, it looked twice the size of the words.
 * Here it is brought down to their height.
 */
object Emoji {
    const val SCALE = 0.8f

    /** [text] with its emoji at [SCALE], or [text] itself when it has none. */
    fun fit(text: CharSequence): CharSequence {
        val runs = runs(text)
        if (runs.isEmpty()) return text
        val out = SpannableString(text)
        for (run in runs) out.setSpan(Scaled(), run.first, run.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return out
    }

    /** What is typed in [field] has its emoji at the height of its words as well. */
    fun follow(field: EditText) = field.addTextChangedListener(object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
        override fun afterTextChanged(s: Editable) {
            for (span in s.getSpans(0, s.length, Scaled::class.java)) s.removeSpan(span)
            for (run in runs(s)) s.setSpan(Scaled(), run.first, run.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    })

    /** An emoji's span, apart from any other size a field may hold. */
    private class Scaled : RelativeSizeSpan(SCALE)

    /** The first letter of [text] for a tile with no picture, whole when it takes two chars. */
    fun initial(text: String): String {
        val t = text.trim()
        if (t.isEmpty()) return ""
        val run = runs(t).firstOrNull()
        return if (run != null && run.first == 0) t.substring(0, run.last + 1) else t.substring(0, t.offsetByCodePoints(0, 1)).uppercase()
    }

    /** Where in [text] (in chars) Android draws emoji: each with its skin tone, keycap, flag or joined parts. */
    fun runs(text: CharSequence): List<IntRange> {
        var runs: ArrayList<IntRange>? = null
        var i = 0
        while (i < text.length) {
            val cp = Character.codePointAt(text, i)
            val next = i + Character.charCount(cp)
            if (!starts(text, cp, next)) {
                i = next
                continue
            }
            var end = next
            while (end < text.length) {
                val c = Character.codePointAt(text, end)
                end += when {
                    extends(c) -> Character.charCount(c)
                    c == ZWJ && end + 1 < text.length -> 1 + Character.charCount(Character.codePointAt(text, end + 1))
                    else -> break
                }
            }
            (runs ?: ArrayList<IntRange>().also { runs = it }).add(i until end)
            i = end
        }
        return runs ?: emptyList()
    }

    // An emoji begins at a pictograph shown as one by default, or at a symbol that asks to be one (U+FE0F after it,
    // or a keycap); U+FE0E asks for the text glyph instead.
    private fun starts(text: CharSequence, cp: Int, next: Int): Boolean {
        val after = if (next < text.length) Character.codePointAt(text, next) else -1
        return when (after) {
            TEXT -> false
            EMOJI, KEYCAP -> true
            else -> pictograph(cp)
        }
    }

    private fun extends(cp: Int): Boolean =
        cp == EMOJI || cp == KEYCAP || cp in 0x1F3FB..0x1F3FF || cp in 0xE0020..0xE007F

    private fun pictograph(cp: Int): Boolean = when {
        cp >= 0x1F000 -> cp <= 0x1FAFF && cp !in 0x1F100..0x1F16F
        else -> PRESENTED.binarySearch(cp).let { at -> at >= 0 || (-at - 1) % 2 == 1 }
    }

    private const val ZWJ = 0x200D
    private const val EMOJI = 0xFE0F
    private const val TEXT = 0xFE0E
    private const val KEYCAP = 0x20E3

    // The symbols below U+1F000 that Unicode shows as emoji by default (Emoji_Presentation), as pairs of
    // first and last, sorted: a code point is one when it falls inside a pair.
    private val PRESENTED = intArrayOf(
        0x231A, 0x231B, 0x23E9, 0x23EC, 0x23F0, 0x23F0, 0x23F3, 0x23F3, 0x25FD, 0x25FE, 0x2614, 0x2615,
        0x2648, 0x2653, 0x267F, 0x267F, 0x2693, 0x2693, 0x26A1, 0x26A1, 0x26AA, 0x26AB, 0x26BD, 0x26BE,
        0x26C4, 0x26C5, 0x26CE, 0x26CE, 0x26D4, 0x26D4, 0x26EA, 0x26EA, 0x26F2, 0x26F3, 0x26F5, 0x26F5,
        0x26FA, 0x26FA, 0x26FD, 0x26FD, 0x2705, 0x2705, 0x270A, 0x270B, 0x2728, 0x2728, 0x274C, 0x274C,
        0x274E, 0x274E, 0x2753, 0x2755, 0x2757, 0x2757, 0x2795, 0x2797, 0x27B0, 0x27B0, 0x27BF, 0x27BF,
        0x2B1B, 0x2B1C, 0x2B50, 0x2B50, 0x2B55, 0x2B55,
    )
}
