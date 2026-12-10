package com.nihilshell.launcher.deck

import android.content.ClipDescription
import com.nihilshell.launcher.deck.Vector.Arrival
import com.nihilshell.launcher.deck.Vector.Arrival.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VectorTest {
    @Test
    fun aSecretIsMarkedAsAndroidMarksIt() {
        assertEquals(ClipDescription.EXTRA_IS_SENSITIVE, Vector.SENSITIVE)
    }

    @Test
    fun overBluetoothOnlyWhatIsSmallComesAlone() {
        val mb = 1024L * 1024
        assertEquals(Step.NOTHING, Arrival.step("a", "a", 50 * mb, air = true))
        assertEquals(Step.CLEARED, Arrival.step("", "a", 0, air = true))
        assertEquals(Step.FETCH, Arrival.step("b", "a", 5 * mb, air = true))
        assertEquals(Step.HOLD, Arrival.step("b", "a", 5 * mb + 1, air = true))
        assertEquals(Step.HOLD, Arrival.step("b", "a", Vector.MAX, air = true))
        assertEquals(Step.FETCH, Arrival.step("b", "a", 50 * mb, air = false))
        assertEquals(Step.FETCH, Arrival.step("b", "a", Vector.MAX + 1, air = true))
        assertTrue(Arrival.aired(Vector.SLOW))
        assertFalse(Arrival.aired(Vector.SLOW + 1))
    }
}
