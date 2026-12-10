package com.nihilshell.launcher.core

/** When the board goes to the computer: one send at a time, and another at once for what changed while it went. */
class SyncGate {
    var busy = false
        private set

    /** Changed since the board last left. */
    var dirty = false
        private set

    fun changed() {
        dirty = true
    }

    /** Whether a send starts now: what has changed so far goes with it. */
    fun start(): Boolean {
        if (busy) return false
        busy = true
        dirty = false
        return true
    }

    /** Whether to send again at once: something changed while it went, and the computer took it. */
    fun done(took: Boolean): Boolean {
        busy = false
        return took && dirty
    }
}
