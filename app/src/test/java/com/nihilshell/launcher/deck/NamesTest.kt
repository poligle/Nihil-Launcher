package com.nihilshell.launcher.deck

import org.junit.Assert.assertEquals
import org.junit.Test

class NamesTest {
    @Test
    fun aNameIsWhatItShows() {
        assertEquals("photogpj.desktop", Names.file("photo\u202Egpj.desktop", "file"))
        assertEquals("notes.txt", Names.file("../../.config/notes.txt", "file"))
        assertEquals("ab", Names.file("a\u2028b\u0007", "file"))
        assertEquals("image", Names.file(".hidden", "image"))
        assertEquals("text", Names.file("\u200B", "text"))
        assertEquals("Café 😀.png", Names.file("C:\\Users\\x\\Café 😀.png", "file"))
    }

    @Test
    fun aLongNameIsCutBetweenCharacters() {
        val name = Names.file("😀".repeat(200), "file")
        assertEquals(160, name.codePointCount(0, name.length))
        assertEquals("😀".repeat(160), name)
    }

    @Test
    fun aTypeIsTypeAndSubtypeOrAFiles() {
        assertEquals("text/plain", Names.mime("text/plain; charset=utf-8"))
        assertEquals("image/png", Names.mime(" IMAGE/PNG "))
        assertEquals("application/octet-stream", Names.mime("text/html\r\nX: y"))
        assertEquals("application/octet-stream", Names.mime(""))
        assertEquals("application/octet-stream", Names.mime("nothing"))
    }
}
