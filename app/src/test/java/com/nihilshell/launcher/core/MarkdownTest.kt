package com.nihilshell.launcher.core

import com.nihilshell.launcher.core.Markdown.Block
import com.nihilshell.launcher.core.Markdown.Run
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// The desktop's tests of nilo/Markdown.js (tests/markdown.test.js), on blocks and runs where they read HTML.
class MarkdownTest {
    private fun runs(block: Block): List<Run> = when (block) {
        is Block.Para -> block.runs
        is Block.Quote -> block.runs
        is Block.Title -> block.runs
        is Block.Task -> block.runs
        is Block.Items -> block.items.flatten()
        is Block.Code -> emptyList()
    }

    private fun all(text: String, breaks: Boolean = true) = Markdown.parse(text, breaks).flatMap { runs(it) }

    private fun links(text: String) = all(text).mapNotNull { it.link }.distinct()

    private fun plain(block: Block) = runs(block).joinToString("") { it.text }

    @Test
    fun aLinksAddressCantEndItsAttribute() {
        // The quotes are the address's: the one link is all of it, an address of the web, to no file.
        val out = all("[the manual](https://nixos.org\"href=\"file:///etc/passwd)")
        assertEquals(listOf("https://nixos.org\"href=\"file:///etc/passwd"), out.mapNotNull { it.link })
        assertEquals("the manual", out.single().text)
    }

    @Test
    fun norCanABareOne() {
        val text = "See https://nixos.org\"onclick=\"x for more"
        assertEquals(listOf("https://nixos.org\"onclick=\"x"), links(text))
        assertEquals(text, plain(Markdown.parse(text).single()))
    }

    @Test
    fun quotesInTheTextStillReadAsQuotes() {
        val text = "He said \"hi\" and it's fine"
        assertEquals(listOf(Block.Para(listOf(Run(text)))), Markdown.parse(text))
    }

    @Test
    fun aLinkShowsWhereItGoes() {
        assertEquals("nixos.org", Markdown.host("https://nixos.org/manual/nixos"))
        assertEquals("example.com:8080", Markdown.host("http://example.com:8080?q=1"))
        assertEquals("", Markdown.host("file:///etc/passwd"))
        assertEquals("", Markdown.host(""))
        assertEquals("", Markdown.host("javascript:alert(1)"))
    }

    @Test
    fun anAddressKeepsItsParenthesesAndStaysOutOfWhatEndsTheSentence() {
        val wiki = "https://es.wikipedia.org/wiki/Nix_(gestor_de_paquetes)"
        assertEquals(listOf(Run("Mira "), Run(wiki, link = wiki), Run(".")), all("Mira $wiki."))
        assertEquals(
            listOf(Run("Nix", link = wiki), Run(" y ("), Run("https://nixos.org", link = "https://nixos.org"), Run(")")),
            all("[Nix]($wiki) y (https://nixos.org)"),
        )
    }

    @Test
    fun emphasisDoesntReachIntoAnAddress() {
        val url = "https://example.com/_priv_/a"
        assertEquals(listOf(Run("See "), Run(url, link = url), Run(" and "), Run("this", italic = true)), all("See $url and *this*"))
        assertEquals(
            listOf(Run("the", bold = true, link = "https://nixos.org/a_b_c"), Run(" manual", link = "https://nixos.org/a_b_c")),
            all("[**the** manual](https://nixos.org/a_b_c)"),
        )
    }

    @Test
    fun strikethroughAndAQuoteSetOff() {
        assertEquals(listOf(Run("done", struck = true), Run(" and not")), all("~~done~~ and not"))
        assertEquals(
            listOf(
                Block.Para(listOf(Run("Before"))),
                Block.Quote(listOf(Run("said once\nand twice"))),
                Block.Para(listOf(Run("After"))),
            ),
            Markdown.parse("Before\n> said once\n> and twice\nAfter"),
        )
    }

    @Test
    fun aNotesLinesAreLinesNilosRunOn() {
        assertEquals(listOf(Run("milk\neggs")), all("milk\neggs"))
        assertEquals(listOf(Run("milk eggs")), all("milk\neggs", breaks = false))
    }

    @Test
    fun tasksAMarkToTickByTheLineItsOn() {
        assertEquals(
            listOf(
                Block.Title(1, listOf(Run("Shopping"))),
                Block.Task(false, 1, listOf(Run("milk"))),
                Block.Task(true, 2, listOf(Run("eggs", bold = true))),
                Block.Items(false, listOf(listOf(Run("bread")))),
            ),
            Markdown.parse("# Shopping\n- [ ] milk\n- [x] **eggs**\n- bread"),
        )
        assertEquals("# Shopping\n- [x] milk\n- [x] eggs", Markdown.toggled("# Shopping\n- [ ] milk\n- [x] eggs", 1))
        assertEquals("# Shopping\n- [ ] milk\n- [ ] eggs", Markdown.toggled("# Shopping\n- [ ] milk\n- [X] eggs", 2))
        assertEquals("# Shopping\n- milk", Markdown.toggled("# Shopping\n- milk", 1))
        assertEquals("a", Markdown.toggled("a", 7))
        assertEquals("a", Markdown.toggled("a", -1))
    }

    @Test
    fun noTagGetsThrough() {
        val text = "<img src=\"https://example.com/x.png\"> ![x](https://example.com/y.png) <b onclick=\"x\">"
        val out = all(text)
        // Text, as written; the picture a link with its words, and nothing bold.
        assertEquals("<img src=\"https://example.com/x.png\"> !x <b onclick=\"x\">", out.joinToString("") { it.text })
        assertEquals(listOf("https://example.com/y.png"), out.mapNotNull { it.link })
        assertFalse(out.any { it.bold || it.italic || it.code })
    }

    @Test
    fun titlesAndCodeGoWithTheTextsSize() {
        val text = "# Title\n#### Small\nSome `code`\n\n```\nblock\n```"
        val blocks = Markdown.parse(text)
        assertEquals(listOf(1, 4), blocks.filterIsInstance<Block.Title>().map { it.level })
        assertEquals(Run("code", code = true), all(text).last())
        assertEquals(Block.Code("block"), blocks.last())
        fun sizes(size: Float) = listOf(
            Markdown.sized(size, Markdown.TITLES[0], 0),
            Markdown.sized(size, Markdown.TITLES[3], 0),
            Markdown.sized(size, Markdown.CODE_INLINE, Markdown.CODE_LEAST),
            Markdown.sized(size, Markdown.CODE_BLOCK, Markdown.CODE_LEAST),
        )
        assertEquals(listOf(20, 15, 13, 12), sizes(15f))
        // A note's, at 13: smaller titles, and code no smaller than 11.
        assertEquals(listOf(17, 13, 11, 11), sizes(13f))
    }

    // ---- What the desktop's tests don't reach -----------------------------------------------------

    @Test
    fun whatsSetAsideCantBeWritten() {
        // The marks it uses to set code and links aside are taken out of the text: no link from nowhere.
        val out = all("\u00020\u0002 and \u00010\u0001 and \u0010bold\u0011")
        assertEquals(listOf(Run("0 and 0 and bold")), out)
    }

    @Test
    fun codeInAnAddressStaysOutOfIt() {
        val out = all("https://example.com/`a`b")
        assertEquals(listOf(Run("https://example.com/", link = "https://example.com/"), Run("a", code = true), Run("b")), out)
    }

    @Test
    fun aLinkInALinksWordsIsJustWords() {
        assertEquals(
            listOf(Run("see https://a.org", link = "https://b.org")),
            all("[see https://a.org](https://b.org)"),
        )
    }

    @Test
    fun onlyTheWebIsALink() {
        assertEquals(emptyList<String>(), links("file:///etc/passwd and javascript:alert(1)"))
        assertEquals(emptyList<String>(), links("[x](javascript:alert(1)) [y](file:///etc/passwd) [z](HTTPS://nixos.org)"))
        // As the desktop's: an address goes after a space or a parenthesis, not after a <.
        assertEquals(emptyList<String>(), links("<http://nixos.org/a>"))
        assertTrue(links("https://").isEmpty())
    }

    @Test
    fun listsNumberedOrNotAndLinesThatGoOn() {
        assertEquals(
            listOf(
                Block.Items(true, listOf(listOf(Run("one")), listOf(Run("two and more")))),
                Block.Items(false, listOf(listOf(Run("dot")), listOf(Run("star")))),
                Block.Para(listOf(Run("after"))),
            ),
            Markdown.parse("1. one\n2) two\n   and more\n• dot\n* star\nafter"),
        )
    }

    @Test
    fun codeKeepsItsLinesAndItsIndentAsTheFenceHasIt() {
        assertEquals(
            listOf(Block.Code("a\n  *b*\nc"), Block.Para(listOf(Run("d")))),
            Markdown.parse("  ```kotlin\n  a\n    *b*\nc\n  ```\nd"),
        )
        // One never closed goes to the end.
        assertEquals(listOf(Block.Para(listOf(Run("x"))), Block.Code("- [ ] y")), Markdown.parse("x\n```\n- [ ] y"))
        // A task in code isn't one: toggled leaves alone what isn't a task where parse found none.
        assertEquals(emptyList<Block.Task>(), Markdown.parse("```\n- [ ] y\n```").filterIsInstance<Block.Task>())
    }

    @Test
    fun emphasisAsTheDesktopsAndNoneInsideWords() {
        assertEquals(listOf(Run("snake_case_name")), all("snake_case_name"))
        assertEquals(listOf(Run("a", italic = true), Run(" "), Run("b", italic = true)), all("_a_ *b*"))
        assertEquals(listOf(Run("2*3*4")), all("2*3*4"))
        assertEquals(listOf(Run("both", bold = true, italic = true)), all("***both***"))
    }
}
