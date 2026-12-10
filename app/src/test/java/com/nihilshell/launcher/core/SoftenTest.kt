package com.nihilshell.launcher.core

import org.junit.Assert.assertArrayEquals
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

class SoftenTest {
    // As soften was, with the sums of the whole frame.
    private fun reference(lum: ByteArray, w: Int, h: Int): ByteArray {
        val rows = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val o = y * w
            rows[o + x] = (lum[o + max(x - 1, 0)].toInt() and 0xFF) + (lum[o + x].toInt() and 0xFF) + (lum[o + min(x + 1, w - 1)].toInt() and 0xFF)
        }
        val out = ByteArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            out[y * w + x] = ((rows[max(y - 1, 0) * w + x] + rows[y * w + x] + rows[min(y + 1, h - 1) * w + x]) / 9).toByte()
        }
        return out
    }

    @Test
    fun threeRowsAtATimeSoftenAsTheWholeFrameDid() {
        val random = Random(7)
        for ((w, h) in listOf(1 to 1, 1 to 5, 5 to 1, 2 to 2, 3 to 3, 4 to 7, 37 to 21, 160 to 90)) {
            val lum = ByteArray(w * h).also { random.nextBytes(it) }
            assertArrayEquals("$w x $h", reference(lum, w, h), QrDecoder.soften(lum, w, h))
        }
    }
}
