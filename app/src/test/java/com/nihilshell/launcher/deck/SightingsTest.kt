package com.nihilshell.launcher.deck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SightingsTest {
    @Test
    fun onlyWhatIsAnnouncedAsTheComputerIs() {
        assertTrue(Sightings.announced("NIHIL"))
        assertTrue(Sightings.announced("NIHIL #2"))
        assertTrue(Sightings.announced("NIHIL\\032#3"))
        for (name in listOf("nihil", "NIHIL-laptop", "Living room printer", "NIHIL #", "", "xNIHIL")) {
            assertFalse(name, Sightings.announced(name))
        }
    }

    @Test
    fun threeAtMostAndEachOnce() {
        val sightings = Sightings<String>()
        assertFalse(sightings.seen("Printer", "p"))
        assertFalse(sightings.seen(null, "n"))
        assertTrue(sightings.seen("NIHIL", "a"))
        assertFalse(sightings.seen("NIHIL", "a again"))
        assertTrue(sightings.seen("NIHIL #2", "b"))
        assertTrue(sightings.seen("NIHIL #3", "c"))
        assertFalse(sightings.seen("NIHIL #4", "d"))
    }

    @Test
    fun resolvedOneAtATimeEachAddressOnce() {
        val sightings = Sightings<String>()
        sightings.seen("NIHIL", "a")
        sightings.seen("NIHIL #2", "b")
        assertEquals("a", sightings.next())
        assertNull(sightings.next())
        sightings.resolved("192.168.1.20")
        assertEquals("b", sightings.next())
        sightings.resolved("192.168.1.20")
        assertNull(sightings.next())
        assertEquals(listOf("192.168.1.20"), sightings.hosts())
        assertFalse(sightings.full())
        sightings.seen("NIHIL #3", "c")
        assertEquals("c", sightings.next())
        assertFalse(sightings.full())
        sightings.resolved(null)
        assertTrue(sightings.full())
        assertEquals(listOf("192.168.1.20"), sightings.hosts())
    }
}
