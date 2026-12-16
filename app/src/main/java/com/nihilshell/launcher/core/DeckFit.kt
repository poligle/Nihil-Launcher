package com.nihilshell.launcher.core

/**
 * How the deck lays itself out for the room it has, in dp (text in sp): where the dots of its pages
 * go and how far its edges are. Pure, with tests at every size it runs on.
 */
object DeckFit {
    /** The rail the dots stand on in landscape, as the desktop's workspaces on its bar. */
    const val RAIL = 48

    /** Between the header and the pages. */
    const val UNDER_HEADER = 12

    class Edges(val left: Int, val top: Int, val right: Int, val bottom: Int)

    /** Landscape, where height is short: the dots on a rail at the start. Upright, in a row at the foot. */
    fun rail(width: Float, height: Float): Boolean = width > height

    /** From the system's bars to what the deck shows; full screen, only the trackpad, close to them. */
    fun edges(rail: Boolean, full: Boolean): Edges = when {
        full -> Edges(8, 8, 8, 8)
        rail -> Edges(8, 16, 24, 16)
        else -> Edges(24, 16, 24, 8)
    }
}
