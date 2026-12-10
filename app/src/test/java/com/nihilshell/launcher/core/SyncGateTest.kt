package com.nihilshell.launcher.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncGateTest {
    @Test
    fun aChangeWhileTheBoardIsOutGoesRightAfter() {
        val gate = SyncGate()
        gate.changed()
        assertTrue(gate.start())
        gate.changed()
        assertFalse(gate.start())
        assertTrue(gate.done(took = true))
        assertTrue(gate.start())
        assertFalse(gate.done(took = true))
    }

    @Test
    fun nothingChangedNothingMoreGoes() {
        val gate = SyncGate()
        assertTrue(gate.start())
        assertFalse(gate.dirty)
        assertFalse(gate.done(took = true))
        assertFalse(gate.busy)
    }

    @Test
    fun notTakenItIsntSentAgainAtOnceButStillToGo() {
        val gate = SyncGate()
        assertTrue(gate.start())
        gate.changed()
        assertFalse(gate.done(took = false))
        assertTrue(gate.dirty)
        assertTrue(gate.start())
        assertFalse(gate.dirty)
    }
}
