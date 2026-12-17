package com.nihilshell.launcher.core

/**
 * The deck at rest, with its screen kept on: a minute untouched and it dims, and each time it rests
 * what it shows moves to the next of nine places within 2 dp, so that nothing stays lit on the same
 * pixels of an OLED screen.
 */
object Rest {
    /** Untouched this long, it rests. */
    const val AFTER = 60_000L

    /** Resting this long, it moves on to the next place. */
    const val AGAIN = 300_000L

    /** How dark the veil over it is: what it shows, at a fifth. */
    const val VEIL = 0.8f

    /** How far from where it is laid out it moves, in dp, at most. */
    const val REACH = 2

    // Round a square of 2 dp, the middle first.
    private val PLACES = listOf(0 to 0, 2 to 0, 2 to 2, 0 to 2, -2 to 2, -2 to 0, -2 to -2, 0 to -2, 2 to -2)

    val count: Int get() = PLACES.size

    /** Where it is for its [step]th rest, in dp. */
    fun place(step: Int): Pair<Int, Int> = PLACES[Math.floorMod(step, PLACES.size)]
}
