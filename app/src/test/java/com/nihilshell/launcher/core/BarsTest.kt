package com.nihilshell.launcher.core

import com.nihilshell.launcher.core.Bars.Send
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BarsTest {
    @Test
    fun theLevelsHideInOrder() {
        assertFalse(Bars.hides(Bars.SHOWN))
        assertTrue(Bars.hides(Bars.HIDDEN))
        assertTrue(Bars.hides(Bars.EVERYWHERE))
    }

    @Test
    fun onlyGesturesHaveABarToHide() {
        assertTrue(Bars.gestural(2))
        assertFalse(Bars.gestural(0))
        assertFalse(Bars.gestural(1))
        assertFalse(Bars.gestural(-1))
    }

    @Test
    fun hidingIsSentEachTimeAndShowingOnlyAfterHiding() {
        assertEquals(Send.HIDE, Bars.send(Bars.EVERYWHERE, sent = false, shell = true))
        assertEquals(Send.HIDE, Bars.send(Bars.EVERYWHERE, sent = true, shell = true))
        assertEquals(Send.SHOW, Bars.send(Bars.HIDDEN, sent = true, shell = true))
        assertEquals(Send.SHOW, Bars.send(Bars.SHOWN, sent = true, shell = true))
        assertEquals(Send.NOTHING, Bars.send(Bars.HIDDEN, sent = false, shell = true))
        assertEquals(Send.NOTHING, Bars.send(Bars.SHOWN, sent = false, shell = true))
    }

    @Test
    fun withoutShizukuNothingIsSent() {
        for (level in Bars.SHOWN..Bars.EVERYWHERE) {
            for (sent in listOf(false, true)) assertEquals(Send.NOTHING, Bars.send(level, sent, shell = false))
        }
    }
}
