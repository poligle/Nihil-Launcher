package com.nihilshell.launcher.deck

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.Socket
import java.security.KeyStore
import java.security.cert.X509Certificate
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager
import kotlin.concurrent.thread
import kotlin.random.Random

class WireTest {
    @Test
    fun bluetoothsUuidIsTheOneTheComputerMakesFromThePin() {
        assertEquals("3d584b8e-5936-80b5-8114-c814fc5d2506", BleLink.uuid("8-eMVPli0fpzjeUBe-b_bmRtjDMwo1bNYXaVTyPSbVc").toString())
    }

    @Test
    fun aHeadIsReadToItsBlankLineAndNoFurther() {
        val input = ByteArrayInputStream("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: 2\r\n\r\n{}next".toByteArray())
        val head = Http.head(input)
        assertEquals(200, head.status)
        assertEquals("application/json", head.type)
        assertTrue(head.reusable)
        assertEquals("{}", String(Http.body(input, head, 1024)))
        assertEquals('n'.code, input.read())
    }

    @Test
    fun aLineThatClosesOrDoesntSayHowLongIsntUsedAgain() {
        val closing = Http.head(ByteArrayInputStream("HTTP/1.1 200 OK\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray()))
        assertFalse(closing.reusable)
        val input = ByteArrayInputStream("HTTP/1.1 200 OK\r\n\r\nto the end".toByteArray())
        val endless = Http.head(input)
        assertFalse(endless.reusable)
        assertEquals("to the end", String(Http.body(input, endless, 1024)))
        assertFalse(Http.head(ByteArrayInputStream("HTTP/1.1 101 Switching Protocols\r\n\r\n".toByteArray())).reusable)
    }

    @Test
    fun aBodyLongerThanAllowedOrCutShortFails() {
        val big = ByteArrayInputStream("HTTP/1.1 200 OK\r\nContent-Length: 10\r\n\r\n0123456789".toByteArray())
        assertTrue(fails { Http.body(big, Http.head(big), 5) } is Http.TooBig)
        val short = ByteArrayInputStream("HTTP/1.1 200 OK\r\nContent-Length: 10\r\n\r\n01234".toByteArray())
        assertTrue(fails { Http.body(short, Http.head(short), 1024) } is IOException)
        assertTrue(fails { Http.head(ByteArrayInputStream("SSH-2.0-OpenSSH\r\n\r\n".toByteArray())) } is IOException)
    }

    @Test
    fun blankLinesBeforeAHeadCountAsItsLines() {
        val endless = object : java.io.InputStream() {
            override fun read() = '\n'.code
        }
        assertTrue(fails { Http.head(endless) } is IOException)
        val few = ByteArrayInputStream("\r\n\r\nHTTP/1.1 204 No Content\r\n\r\n".toByteArray())
        assertEquals(204, Http.head(few).status)
    }

    @Test
    fun aLineThatEndsBeforeAnyAnswerIsToldFromOneCutShort() {
        assertTrue(fails { Http.head(ByteArrayInputStream(ByteArray(0))) } is Http.Ended)
        val cut = fails { Http.head(ByteArrayInputStream("HTTP/1.1 200".toByteArray())) }
        assertTrue(cut is IOException && cut !is Http.Ended)
    }

    @Test
    fun anExchangeSaysHowFarItWent() {
        val ok = "HTTP/1.1 200 OK\r\nContent-Length: 2\r\n\r\n{}".toByteArray()
        val read: (Http.Head, java.io.InputStream) -> String = { head, input -> String(Http.body(input, head, 1024)) }
        val sent = ByteArrayOutputStream()
        val answered = Http.exchange(ByteArrayInputStream(ok), sent, { it.write("GET / HTTP/1.1\r\n\r\n".toByteArray()) }, read)
        assertEquals("{}", (answered as Http.Sent.Answered).value)
        assertEquals("GET / HTTP/1.1\r\n\r\n", sent.toString("UTF-8"))
        val broken = object : java.io.OutputStream() {
            override fun write(b: Int) = throw IOException("broken pipe")
        }
        assertEquals(Http.Sent.Unsent, Http.exchange(ByteArrayInputStream(ok), broken, { it.write(1) }, read))
        assertEquals(Http.Sent.Dropped, Http.exchange(ByteArrayInputStream(ByteArray(0)), ByteArrayOutputStream(), { it.write(1) }, read))
        val short = "HTTP/1.1 200 OK\r\nContent-Length: 9\r\n\r\n{}".toByteArray()
        assertEquals(Http.Sent.Lost, Http.exchange(ByteArrayInputStream(short), ByteArrayOutputStream(), { it.write(1) }, read))
    }

    @Test
    fun whatIsAnsweredBeforeALongBodyIsAllTakenCounts() {
        val server = java.net.ServerSocket(0, 4, InetAddress.getLoopbackAddress())
        thread(isDaemon = true) {
            server.accept().use { socket ->
                val head = StringBuilder()
                while (!head.endsWith("\r\n\r\n")) head.append(socket.getInputStream().read().toChar())
                socket.getOutputStream().write("HTTP/1.1 507 Insufficient Storage\r\nContent-Length: 2\r\nConnection: close\r\n\r\n{}".toByteArray())
                socket.getOutputStream().flush()
            }
        }
        val socket = Socket(InetAddress.getLoopbackAddress(), server.localPort)
        val body = ByteArray(64 * 1024)
        val sent = Http.exchange(socket.getInputStream(), socket.getOutputStream(), { output ->
            Http.request(output, "POST", "/v1/vector", "nihil", listOf("Content-Length" to (1L shl 32).toString()))
            while (true) output.write(body)
        }, { head, input -> Http.body(input, head, 1024).size }, early = true)
        assertEquals(507, (sent as Http.Sent.Answered).head.status)
        socket.close()
        server.close()
    }

    @Test
    fun aPipeEndsAtItsDeadlineHoweverBusy() {
        val server = server()
        val socket = Socket(InetAddress.getLoopbackAddress(), server.localPort)
        val client = SSLContext.getInstance("TLS").apply { init(null, arrayOf(TRUSTING), null) }
        val pipe = TlsPipe(client.createSSLEngine("nihil", 443).apply { useClientMode = true }, socket.getInputStream(), socket.getOutputStream()) { socket.close() }
        pipe.idle(10_000)
        pipe.handshake()
        pipe.until(1500)
        val dripping = thread(isDaemon = true) {
            runCatching {
                while (true) {
                    pipe.output.write(1)
                    pipe.output.flush()
                    Thread.sleep(200)
                }
            }
        }
        val started = System.nanoTime()
        assertTrue(fails { while (true) if (pipe.input.read() < 0) break } is IOException)
        assertTrue((System.nanoTime() - started) / 1_000_000 in 1200..6000)
        assertTrue(pipe.closed)
        dripping.join(2000)
        server.close()
    }

    @Test
    fun aBigAnswerHasTheTimeItsLengthNeeds() {
        assertEquals(30_000L, Http.reading(null))
        assertTrue(Http.reading(1000) < 40_000)
        val slow = 30L * 1024
        assertTrue(Http.reading(4L shl 20) > (4L shl 20) * 1000 / slow)
        assertTrue(Http.reading(2L shl 20) > 30_000 + (2L shl 20) * 1000 / slow)
    }

    @Test
    fun aRequestIsOneHead() {
        val output = ByteArrayOutputStream()
        Http.request(output, "POST", "/v1/vector", "nihil", listOf("Content-Length" to "3", "X-Vector-Name" to "Caf%C3%A9.mp4"))
        assertEquals("POST /v1/vector HTTP/1.1\r\nHost: nihil\r\nContent-Length: 3\r\nX-Vector-Name: Caf%C3%A9.mp4\r\n\r\n", output.toString("UTF-8"))
    }

    @Test
    fun tlsOnTwoStreamsGoesBothWaysAtOnce() {
        val server = server()
        val socket = Socket(InetAddress.getLoopbackAddress(), server.localPort)
        val client = SSLContext.getInstance("TLS").apply { init(null, arrayOf(TRUSTING), null) }
        val engine = client.createSSLEngine("nihil", 443).apply { useClientMode = true }
        val pipe = TlsPipe(engine, socket.getInputStream(), socket.getOutputStream()) { socket.close() }
        pipe.idle(10_000)
        pipe.handshake()
        val sent = ByteArray(1024 * 1024).also { Random(7).nextBytes(it) }
        val failed = AtomicReference<Throwable?>()
        val writer = thread {
            try {
                val sizes = Random(3)
                var at = 0
                while (at < sent.size) {
                    val count = minOf(sizes.nextInt(1, 40_000), sent.size - at)
                    pipe.output.write(sent, at, count)
                    at += count
                }
                pipe.output.flush()
            } catch (e: Throwable) {
                failed.set(e)
            }
        }
        val back = ByteArray(sent.size)
        var got = 0
        while (got < back.size) {
            val count = pipe.input.read(back, got, back.size - got)
            if (count < 0) break
            got += count
        }
        writer.join()
        assertEquals(null, failed.get())
        assertArrayEquals(sent, back)
        pipe.close()
        assertTrue(pipe.closed)
        assertTrue(fails { pipe.input.read() } is IOException)
        server.close()
    }

    @Test
    fun aQuietPipeClosesOnItsOwn() {
        val server = server()
        val socket = Socket(InetAddress.getLoopbackAddress(), server.localPort)
        val client = SSLContext.getInstance("TLS").apply { init(null, arrayOf(TRUSTING), null) }
        val pipe = TlsPipe(client.createSSLEngine("nihil", 443).apply { useClientMode = true }, socket.getInputStream(), socket.getOutputStream()) { socket.close() }
        pipe.idle(10_000)
        pipe.handshake()
        pipe.idle(1000)
        val started = System.nanoTime()
        assertTrue(fails { pipe.input.read() } is IOException)
        assertTrue((System.nanoTime() - started) / 1_000_000 in 900..6000)
        assertTrue(pipe.closed)
        server.close()
    }

    private fun fails(block: () -> Unit): Throwable? = try {
        block()
        null
    } catch (e: Throwable) {
        e
    }

    /** An echo over TLS, with a key keytool makes for the test (none when there's no keytool). */
    private fun server(): SSLServerSocket {
        val keytool = File(System.getProperty("java.home"), "bin/keytool")
        assumeTrue(keytool.canExecute())
        val store = File.createTempFile("wire", ".p12").apply { delete() }
        store.deleteOnExit()
        val made = ProcessBuilder(
            keytool.path, "-genkeypair", "-alias", "deck", "-keyalg", "EC", "-groupname", "secp256r1", "-dname", "CN=nihil",
            "-validity", "2", "-storetype", "PKCS12", "-keystore", store.path, "-storepass", PASSWORD, "-keypass", PASSWORD,
        ).redirectErrorStream(true).start().run {
            inputStream.readBytes()
            waitFor()
        }
        assumeTrue(made == 0)
        val keys = KeyStore.getInstance("PKCS12").apply { store.inputStream().use { load(it, PASSWORD.toCharArray()) } }
        val managers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(keys, PASSWORD.toCharArray()) }
        val context = SSLContext.getInstance("TLS").apply { init(managers.keyManagers, null, null) }
        val server = context.serverSocketFactory.createServerSocket(0, 4, InetAddress.getLoopbackAddress()) as SSLServerSocket
        thread(isDaemon = true) {
            runCatching {
                while (true) {
                    val connection = server.accept() as SSLSocket
                    thread(isDaemon = true) {
                        runCatching {
                            connection.use {
                                val buffer = ByteArray(16 * 1024)
                                while (true) {
                                    val count = it.inputStream.read(buffer)
                                    if (count < 0) break
                                    it.outputStream.write(buffer, 0, count)
                                }
                            }
                        }
                    }
                }
            }
        }
        return server
    }

    private companion object {
        const val PASSWORD = "nihil-test"

        val TRUSTING = object : X509TrustManager {
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = Unit

            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit

            override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
        }
    }
}
