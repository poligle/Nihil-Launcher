package com.nihilshell.launcher.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class EmojiTest {
    private fun shown(text: String): List<String> = Emoji.runs(text).map { text.substring(it.first, it.last + 1) }

    @Test
    fun wordsAloneHaveNone() {
        assertEquals(emptyList<String>(), shown(""))
        assertEquals(emptyList<String>(), shown("Antenas: memoria 3, 10 % → 20 °C"))
        assertEquals(emptyList<String>(), shown("Mamá «café» ¿sí? ñ ü ∞ π ⋮ − …"))
    }

    @Test
    fun pictographsOnTheirOwn() {
        assertEquals(listOf("📚", "🎧"), shown("📚 Antenas 🎧"))
        assertEquals(listOf("⚡", "✅", "⭐"), shown("⚡ hecho ✅ ⭐"))
        assertEquals(listOf("🔥", "🔥"), shown("🔥🔥"))
    }

    @Test
    fun symbolsOnlyWhenTheyAskToBeEmoji() {
        assertEquals(listOf("❤️"), shown("Mamá ❤️"))
        assertEquals(emptyList<String>(), shown("Mamá ❤ ☀ ✓ ★"))
        assertEquals(listOf("☀️"), shown("☀️ y ☀"))
        assertEquals(emptyList<String>(), shown("⚡︎ text"))
    }

    @Test
    fun sequencesStayWhole() {
        assertEquals(listOf("👍🏽"), shown("ok 👍🏽"))
        assertEquals(listOf("👩‍💻"), shown("👩‍💻 trabajo"))
        assertEquals(listOf("🏳️‍🌈"), shown("🏳️‍🌈"))
        assertEquals(listOf("1️⃣", "#️⃣"), shown("1️⃣ uno #️⃣"))
        assertEquals(listOf("🇪", "🇸"), shown("🇪🇸"))
        assertEquals(listOf("🏴󠁧󠁢󠁳󠁣󠁴󠁿"), shown("🏴󠁧󠁢󠁳󠁣󠁴󠁿"))
    }

    @Test
    fun aJoinerAtTheEndJoinsNothing() {
        assertEquals(listOf("👩"), shown("👩\u200D"))
    }

    @Test
    fun aTileTakesItsFirstLetterWhole() {
        assertEquals("N", Emoji.initial(" nihil "))
        assertEquals("Á", Emoji.initial("ábaco"))
        assertEquals("📚", Emoji.initial("📚 Antenas"))
        assertEquals("👩‍💻", Emoji.initial("👩‍💻 trabajo"))
        assertEquals("𝔸", Emoji.initial("𝔸lgebra"))
        assertEquals("", Emoji.initial("  "))
    }
}
