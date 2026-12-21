package com.nihilshell.launcher.core

/**
 * How the deck lays itself out for the room it has, in dp (text in sp): where the dots of its pages
 * go and how far its edges are, how big the cover is and where the words go. Pure, with tests at
 * every size it runs on.
 */
object DeckFit {
    /** The rail the dots stand on in landscape, as the desktop's workspaces on its bar. */
    const val RAIL = 48

    /** Between the header and the pages. */
    const val UNDER_HEADER = 12

    /** Between cards, and from a cover to its words. */
    const val GAP = 16

    /** A card's padding, at its sides and at its top and bottom. */
    const val SIDE = 20
    const val END = 16

    /** The cover's dots are 4 apart, as the dashboard's: a cover is a whole number of them across. */
    const val PITCH = 4
    const val LEAST_COVER = 96
    private const val MOST_BESIDE = 320
    private const val MOST_STACKED = 640

    /** A card at least this tall inside puts the cover above the words. */
    const val TALL = 400

    /** A line's height with no font padding, per sp of its size: Space Grotesk, Space Mono, Doto. */
    const val SANS = 1.276f
    const val MONO = 1.481f
    const val DOTO = 1.2f

    /** How wide a figure of Doto and a letter of Space Mono are, per sp. */
    private const val FIGURE = 0.6f
    private const val LETTER = 0.612f

    /** Doto's sizes, as Nihil.Dots: a figure that fills its card, and a smaller one. */
    const val LARGE = 56f
    const val TITLE = 34f

    /** The volume's LEDs: 6 across, 5 apart. */
    const val LED = 6
    const val LED_GAP = 5

    class Edges(val left: Int, val top: Int, val right: Int, val bottom: Int)

    /** Previous, play and next, drawn [skip] and [play] across, [gap] apart. */
    class Keys(val skip: Int, val play: Int, val gap: Int) {
        val width: Int get() = 2 * skip + play + 2 * gap
    }

    // Round keys stand 16 apart, 20 when there is room: never so close they seem to touch.
    val BESIDE = Keys(48, 56, 16)
    val STACKED = Keys(52, 64, 20)

    /** The music's card: its [cover], the lines of its [title], and how tall the [block] of all of it is. */
    class Music(val stacked: Boolean, val cover: Int, val titleLines: Int, val block: Float, val keys: Keys)

    /** The volume's figure, in sp, how many [leds], and its keys as the music's. */
    class Volume(val figure: Float, val leds: Int, val keys: Keys)

    /** Landscape, where height is short: the dots on a rail at the start. Upright, in a row at the foot. */
    fun rail(width: Float, height: Float): Boolean = width > height

    /** From the system's bars to what the deck shows; full screen, only the trackpad, close to them. */
    fun edges(rail: Boolean, full: Boolean): Edges = when {
        full -> Edges(8, 8, 8, 8)
        rail -> Edges(8, 16, 24, 16)
        else -> Edges(24, 16, 24, 8)
    }

    /** The player, the title and the artist, as tall as [sp] (how big text of a size is here, in dp) makes them. */
    private fun words(titleLines: Int, sp: (Float) -> Float): Float =
        sp(11f) * MONO + 8 + sp(16f) * SANS * titleLines + 4 + sp(14f) * SANS

    /**
     * The music's card, [width] by [height] inside its padding. Short, as a phone lying down, it is the
     * desktop's dashboard: the cover at the start, as tall as the card, at most 0.45 of its width, the
     * words beside it and the keys under them. Tall, the cover above, as wide as the card up to 640,
     * and the words and the keys centred under it.
     */
    fun music(width: Float, height: Float, sp: (Float) -> Float): Music {
        val titleLines = if (sp(16f) > 16f * 1.3f + 0.01f) 1 else 2
        val words = words(titleLines, sp)
        val stacked = height >= TALL || width < LEAST_COVER + GAP + BESIDE.width
        if (stacked) {
            val keys = STACKED
            val cover = cover(minOf(width, height - words - keys.play - 2 * GAP, MOST_STACKED.toFloat()), width, height)
            return Music(true, cover, titleLines, cover + GAP + words + GAP + keys.play, keys)
        }
        val keys = BESIDE
        val cover = cover(minOf(height, width * 0.45f, width - GAP - keys.width, MOST_BESIDE.toFloat()), width, height)
        return Music(false, cover, titleLines, maxOf(cover.toFloat(), words + 8 + keys.play), keys)
    }

    /** As much of [room] as is whole dots, and no less than [LEAST_COVER] where the card has it. */
    private fun cover(room: Float, width: Float, height: Float): Int {
        val least = minOf(LEAST_COVER.toFloat(), width, height)
        return dots(maxOf(room, least))
    }

    private fun dots(size: Float): Int = (size / PITCH).toInt().coerceAtLeast(1) * PITCH

    fun leds(count: Int): Int = count * LED + (count - 1) * LED_GAP

    /**
     * The volume's card beside the music's, [width] inside: its figure as big as the music's [block]
     * lets it be over the LEDs and the keys, from [TITLE] to [LARGE], as a clock is as big as its place,
     * and smaller where "100%" wouldn't fit across.
     */
    fun volume(width: Float, block: Float, stacked: Boolean, sp: (Float) -> Float): Volume {
        val keys = if (stacked) STACKED else BESIDE
        val room = block - sp(11f) * MONO - 12 - LED - 8 - keys.skip
        val figure = (room / (DOTO * sp(LARGE) / LARGE)).coerceIn(TITLE, LARGE)
        return Volume(shrink(figure, width, sp), if (stacked) 16 else 10, keys)
    }

    /**
     * The volume's card upright, a strip under the music's, [width] inside: its title and its figure,
     * [TITLE], at the start, and sixteen LEDs and its keys at the end, or ten LEDs where it is narrow.
     */
    fun strip(width: Float, sp: (Float) -> Float): Volume {
        val keys = BESIDE
        val end = 24 + 2 * keys.skip + keys.gap
        val leds = if (width - leds(16) - end - GAP >= 96) 16 else 10
        return Volume(shrink(TITLE, width - leds(leds) - end - GAP, sp), leds, keys)
    }

    /** How many apps or sites a row of [width] holds: a cell 72 across at the least, wider with large text. */
    fun columns(width: Float, scale: Float, least: Int, most: Int): Int = Fit.columns(width, 72f, scale, least, most)

    /**
     * How tall a row of apps is, as drawn: 104, or half of [height] down to 88 where two rows of 104
     * wouldn't fit, so that two do; 104 where the height isn't known (-1).
     */
    fun cell(height: Float): Int = if (height < 0f) 104 else (height / 2).toInt().coerceIn(88, 104)

    /** [figure], or smaller, so that "100%" fits in [room]. */
    private fun shrink(figure: Float, room: Float, sp: (Float) -> Float): Float {
        val wide = 3 * sp(figure) * FIGURE + 6 + sp(11f) * LETTER
        return if (room > 0f && wide > room) figure * (room - 6 - sp(11f) * LETTER).coerceAtLeast(1f) / (wide - 6 - sp(11f) * LETTER) else figure
    }
}
