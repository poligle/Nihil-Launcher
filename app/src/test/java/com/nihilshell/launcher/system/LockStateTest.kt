package com.nihilshell.launcher.system

import com.nihilshell.launcher.system.LockState.BLOCKED
import com.nihilshell.launcher.system.LockState.NEEDS_SERVICE
import com.nihilshell.launcher.system.LockState.QUIET
import org.junit.Assert.assertEquals
import org.junit.Test

class LockStateTest {
    private val android16 = 36
    private val android17 = 37

    @Test
    fun aRunningServiceHasNothingToSay() {
        for (protection in listOf(false, true)) {
            assertEquals(QUIET, LockState.of(asked = true, running = true, protection = protection, sdk = android17))
        }
    }

    @Test
    fun androidSeventeenBlocksItUnderAdvancedProtection() {
        assertEquals(BLOCKED, LockState.of(asked = true, running = false, protection = true, sdk = android17))
        assertEquals(BLOCKED, LockState.of(asked = false, running = false, protection = true, sdk = android17))
    }

    @Test
    fun beforeSeventeenAdvancedProtectionLeavesItAlone() {
        assertEquals(NEEDS_SERVICE, LockState.of(asked = true, running = false, protection = true, sdk = android16))
        assertEquals(QUIET, LockState.of(asked = false, running = false, protection = true, sdk = android16))
    }

    @Test
    fun withoutProtectionItIsAskedForOrQuiet() {
        assertEquals(NEEDS_SERVICE, LockState.of(asked = true, running = false, protection = false, sdk = android17))
        assertEquals(QUIET, LockState.of(asked = false, running = false, protection = false, sdk = android17))
    }
}
