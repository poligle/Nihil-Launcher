package com.nihilshell.launcher.system

/** What the Accessibility row says, from what the phone says about NIHIL's service. */
enum class LockState {
    /** Nothing to say: it is off and wasn't asked for, or it runs. */
    QUIET,

    /** Asked for and not running: Android's Accessibility turns it on. */
    NEEDS_SERVICE,

    /** Android 17's Advanced Protection lets only accessibility tools run, and NIHIL isn't one. */
    BLOCKED;

    companion object {
        private const val ANDROID_17 = 37

        fun of(asked: Boolean, running: Boolean, protection: Boolean, sdk: Int): LockState = when {
            running -> QUIET
            protection && sdk >= ANDROID_17 -> BLOCKED
            asked -> NEEDS_SERVICE
            else -> QUIET
        }
    }
}
