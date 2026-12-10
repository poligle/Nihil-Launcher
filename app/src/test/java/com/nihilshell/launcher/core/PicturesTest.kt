package com.nihilshell.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PicturesTest {
    @Test
    fun aBigCoverIsDecodedNearTheSizeItIsShown() {
        // 7000 by 5000 for 104 dp at 3x: a sixteenth, 437 by 312, where it was 35 megapixels.
        assertEquals(16, Pictures.sample(7000, 5000, 312))
        assertEquals(1, Pictures.sample(300, 200, 312))
    }

    @Test
    fun iconsAndFaviconsNoBiggerThanTheirCell() {
        assertEquals(1, Pictures.sample(128, 128, 138))
        assertEquals(2, Pictures.sample(256, 256, 128))
        assertEquals(512, Pictures.sample(100_000, 100, 128))
    }

    @Test
    fun neverMoreThanTheMostPixels() {
        val sample = Pictures.sample(30_000, 30_000, 30_000)
        assertEquals(16, sample)
        assertTrue((30_000L / sample) * (30_000L / sample) <= Pictures.MOST_PIXELS)
    }

    @Test
    fun whatHasNoSizeIsTakenAsItIs() {
        assertEquals(1, Pictures.sample(0, 100, 128))
        assertEquals(1, Pictures.sample(-1, -1, 128))
    }
}
