package com.nihilshell.launcher.deck

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.util.Base64
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException

/** The rotating UUID, with the vectors of the computer's test_deck.py and of the watch's tests. */
class BleRotationTest {
    private val key = ByteArray(32) { it.toByte() }
    private val key2 = MessageDigest.getInstance("SHA-256").digest("another key".toByteArray())
    private val pin = "UxUkvmf2BcRUymzV2yJtiwhrxiq9VYmk2jUr4vfOsmg"
    private val text = Base64.getUrlEncoder().withoutPadding().encodeToString(key)

    @Test
    fun vectors() {
        assertEquals("adb45a20-b3d3-8038-9135-e156a8d84e75", BleLink.uuid(pin).toString())
        assertEquals("c0544d9a-fc20-827d-af31-7b510328f7af", BleLink.uuid(key, 0).toString())
        assertEquals("09aa89f7-be56-8b63-9eb1-bc2efca99439", BleLink.uuid(key, 1).toString())
        assertEquals("0aad18c7-6e4b-8e26-bf54-54c6e5498078", BleLink.uuid(key, 1996000).toString())
        assertEquals("27c2cb4d-731b-8f61-93a8-d65f07e6aa20", BleLink.uuid(key, 1996001).toString())
        assertEquals("b5f9d2df-344e-86ab-8cda-daf8fbcf77bb", BleLink.uuid(key, 1L shl 32).toString())
        assertEquals("934d06bf-99a9-8979-aa4f-b21e5ffdedbb", BleLink.uuid(key2, 1996000).toString())
    }

    @Test
    fun epochs() {
        assertEquals(0L, BleLink.epochOf(0))
        assertEquals(0L, BleLink.epochOf(899_999))
        assertEquals(1L, BleLink.epochOf(900_000))
        assertEquals(1996000L, BleLink.epochOf(1_796_400_000_000))
        assertEquals(1996000L, BleLink.epochOf(1_796_400_899_999))
        assertEquals(1996001L, BleLink.epochOf(1_796_400_900_000))
        assertEquals(listOf(1995999L, 1996000L, 1996001L), BleLink.epochs(1_796_400_000_000))
        assertEquals(listOf(0L, 1L), BleLink.epochs(0))
    }

    @Test
    fun theThreeEpochsOnTheComputersClockOrThePinsWithoutAKey() {
        val now = 1_796_400_000_000
        assertEquals(listOf(1995999L, 1996000L, 1996001L).associateBy { BleLink.uuid(key, it) }, BleLink.uuids(BleLink.Beacon(pin, key), now))
        // The computer's clock 20 minutes ahead of this phone's: its epochs, not this phone's.
        val ahead = BleLink.uuids(BleLink.Beacon(pin, key, 20 * 60_000L), now)
        assertEquals(listOf(1996000L, 1996001L, 1996002L), ahead.values.toList())
        assertEquals(mapOf(BleLink.uuid(pin) to -1L), BleLink.uuids(BleLink.Beacon(pin), now))
    }

    @Test
    fun theKeyIsTakenWithItsEpochsAndThePinsUuidWithout() {
        val withKey = BleLink.said(129, text, 900, "", pin)!!
        assertEquals(129, withKey.psm)
        assertArrayEquals(key, withKey.key)
        val legacy = BleLink.said(129, "", 0, BleLink.uuid(pin).toString(), pin)!!
        assertNull(legacy.key)
        assertEquals(129, BleLink.said(129, text, 900, BleLink.uuid(pin).toString(), pin)!!.psm)
        // Epochs of another length, a key cut short or of another kind, or another pin's UUID: not this computer's way.
        assertNull(BleLink.said(129, text, 600, "", pin))
        assertNull(BleLink.said(129, text.dropLast(1), 900, "", pin))
        assertNull(BleLink.said(129, text.dropLast(1) + "=", 900, "", pin))
        assertNull(BleLink.said(129, "", 0, BleLink.uuid(pin.reversed()).toString(), pin))
        assertNull(BleLink.said(42, text, 900, "", pin))
        assertNull(BleLink.said(129, BleLink.uuid(pin).toString(), 900, "", pin.reversed()))
    }

    @Test
    fun aDeviceFoundIsKeptToItsEpochsEnd() {
        val start = 1_796_400_000_000
        assertEquals(900_000L, BleLink.lasts(1996000, 0, start))
        assertEquals(1_000L, BleLink.lasts(1996000, 0, start + 899_000))
        assertEquals(0L, BleLink.lasts(1995999, 0, start))
        assertEquals(900_000L, BleLink.lasts(1996001, 0, start))
        assertEquals(890_000L, BleLink.lasts(1996000, 10_000, start))
        assertEquals(60_000L, BleLink.lasts(-1, 0, start))
    }

    @Test
    fun theComputersClockFromItsDate() {
        assertEquals(1_796_400_000_000L, Http.date(Http.Head(200, mapOf("date" to "Fri, 04 Dec 2026 16:00:00 GMT"))))
        assertNull(Http.date(Http.Head(200, mapOf("date" to "yesterday"))))
        assertNull(Http.date(Http.Head(200, emptyMap())))
    }

    @Test
    fun onlyAPinThatDoesntMatchPassesADeviceOver() {
        val pin = SSLHandshakeException("certificate_unknown").apply { initCause(CertificateException("not this computer")) }
        assertTrue(BleLink.impostor(pin))
        assertTrue(BleLink.impostor(IOException(pin)))
        // Cut short, at the edge of range, or the computer busy: it may well be the computer.
        assertFalse(BleLink.impostor(IOException("closed in the handshake")))
        assertFalse(BleLink.impostor(IOException("idle")))
        assertFalse(BleLink.impostor(SocketTimeoutException()))
        assertFalse(BleLink.impostor(SSLException("Connection reset")))
    }
}
