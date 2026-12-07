package com.nihilshell.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherLogicTest {
    @Test
    fun letters() {
        assertEquals("A", Search.letterOf("Ábaco"))
        assertEquals("Z", Search.letterOf("  zoom"))
        assertEquals("#", Search.letterOf("7-Zip"))
        assertEquals("#", Search.letterOf(""))
        assertEquals("N", Search.letterOf("Ñandú"))
    }

    @Test
    fun mathDetection() {
        assertTrue(Search.isMath("12*7"))
        assertTrue(Search.isMath("sqrt(2)"))
        assertTrue(Search.isMath("5!"))
        assertTrue(Search.isMath("(1+2)/3"))
        assertFalse(Search.isMath("2048"))
        assertFalse(Search.isMath("whatsapp"))
        assertFalse(Search.isMath("pi"))
    }

    @Test
    fun packageWords() {
        assertEquals(300, Search.packageScore("com.android.settings", "sett"))
        assertEquals(-1, Search.packageScore("com.android.settings", "and"))
        assertEquals(-1, Search.packageScore("com.whatsapp", "wh"))
        assertEquals(300, Search.packageScore("org.mozilla.firefox", "fire"))
    }

    @Test
    fun webAddresses() {
        assertEquals("https://nihilshell.com", WebAddress.normalize(" nihilshell.com "))
        assertEquals("http://192.168.1.20:8080/a?b=c", WebAddress.normalize("http://192.168.1.20:8080/a?b=c"))
        assertNull(WebAddress.normalize("ftp://nihilshell.com"))
        assertNull(WebAddress.normalize("two words"))
        assertNull(WebAddress.normalize("nihil"))
        assertEquals("youtube.com", WebAddress.title("https://www.youtube.com/watch?v=1"))
        assertEquals("https://nixos.org/download", WebAddress.find("NixOS https://nixos.org/download "))
        assertEquals(300, Search.hostScore("www.youtube.com", "yout"))
        assertEquals(-1, Search.hostScore("youtube.com", "com"))
    }

    @Test
    fun layerStats() {
        val white = 0xFFFFFFFF.toInt()
        val pixels = IntArray(100) { if (it < 50) white else 0 }
        val stats = LayerStats.of(pixels, circleArea = 100.0)
        assertEquals(0.5, stats.coverage, 1e-9)
        assertEquals(1.0, stats.mean, 1e-9)
        assertEquals(1.0, stats.peak, 1e-9)
        val darkStats = LayerStats.of(IntArray(10) { 0xFF101010.toInt() }, circleArea = 100.0)
        assertTrue(darkStats.mean < 0.1)
        assertEquals(0.1, darkStats.coverage, 1e-9)
    }
}
