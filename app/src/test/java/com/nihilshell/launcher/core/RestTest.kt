package com.nihilshell.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class RestTest {
    @Test
    fun itMovesNoFurtherThanTwoDp() {
        for (step in -20..40) {
            val (x, y) = Rest.place(step)
            assertTrue("step $step", abs(x) <= Rest.REACH && abs(y) <= Rest.REACH)
        }
    }

    @Test
    fun itGoesRoundNinePlacesAndBack() {
        val places = (0 until Rest.count).map { Rest.place(it) }
        assertEquals(9, places.toSet().size)
        assertEquals(0 to 0, Rest.place(0))
        assertEquals(Rest.place(0), Rest.place(Rest.count))
        assertEquals(Rest.place(4), Rest.place(4 + 7 * Rest.count))
    }

    @Test
    fun aMinuteUntouchedDimsItToAFifth() {
        assertEquals(60_000L, Rest.AFTER)
        assertTrue(Rest.AGAIN > Rest.AFTER)
        // The play key's ink under the veil: F2 at a fifth.
        assertEquals(0x30, (0xF2 * (1 - Rest.VEIL)).toInt())
    }
}
