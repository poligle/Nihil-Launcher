package com.nihilshell.launcher.deck

import android.content.Context
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager

class DeckClient(private val computer: Computer, val token: String?) {
    class TooBig : IOException("too big")

    /** An answer; air, whether it came over Bluetooth. */
    class Reply(val status: Int, val type: String?, val bytes: ByteArray, val air: Boolean = false) {
        /** The computer's clock less this phone's, from the answer's Date. */
        var skew: Long? = null
            private set

        val json: JSONObject?
            get() = if (type?.startsWith("application/json") == true) runCatching { JSONObject(String(bytes, Charsets.UTF_8)) }.getOrNull() else null

        val error: String? get() = json?.optString("error")?.takeIf { it.isNotEmpty() }

        /** Another key answered where the computer was: not the computer paired, or it has a new one. */
        val stranger: Boolean get() = status == STRANGER

        fun aired() = Reply(status, type, bytes, true)

        fun dated(head: Http.Head): Reply = apply { skew = Http.date(head)?.let { it - System.currentTimeMillis() } }
    }

    /** A request: what goes, and how its answer is read; early, listened for while a long body goes. */
    private class Ask(
        val method: String,
        val path: String,
        val fields: List<Pair<String, String>>,
        val idle: Long,
        val total: Long = 0,
        val early: Boolean = false,
        val send: (OutputStream) -> Unit = {},
        val receive: (Http.Head, InputStream) -> Reply = { head, input -> Reply(head.status, head.type, Http.body(input, head, MAX_REPLY)) },
    )

    /** A request; air, whether Bluetooth may be tried for it. */
    fun call(method: String, path: String, body: JSONObject? = null, context: Context? = null, air: Boolean = true): Reply? =
        each(method == "GET", context, json(token, method, path, body, CALL_IDLE), if (air) Air.NOW else Air.NEVER)

    /** A request held open by the computer; from the background, Bluetooth is looked for again only now and then. */
    fun listen(path: String, timeout: Int, context: Context? = null, background: Boolean = false): Reply? =
        each(true, context, Ask("GET", path, fields(token, null, -1), timeout.toLong(), timeout + CALL_TOTAL), if (background) Air.LATER else Air.NOW)

    /** A file from the computer; air, whether Bluetooth may carry it. */
    fun download(path: String, into: File, max: Long, air: Boolean = true): Reply? = each(true, null, Ask("GET", path, fields(token, null, -1), 30000, receive = { head, input ->
        if (head.status != 200) return@Ask Reply(head.status, head.type, Http.body(input, head, MAX_REPLY))
        into.outputStream().use { output -> Http.copy(input, head, output, max) }
        Reply(head.status, head.type, ByteArray(0))
    }), if (air) Air.NOW else Air.NEVER)

    /** A file to the computer; what it answers before taking all of it (401, 409, 507) is read too. */
    fun upload(path: String, type: String, name: String, file: File, context: Context? = null): Reply? {
        val fields = fields(token, type, file.length(), "X-Vector-Name" to Uri.encode(name))
        return each(false, context, Ask("POST", path, fields, 60000, early = true, send = { output -> file.inputStream().use { it.copyTo(output, CHUNK) } }))
    }

    /**
     * Each of the computer's addresses until one answers, then the ones mDNS finds (with a
     * context); then Bluetooth, if the computer is on it. Bluetooth goes first for a while after
     * it answered where the network didn't, so each request doesn't wait for the network to fail.
     * Once a request may have reached the computer, only one that can be asked again (again) is
     * tried another way: a key pressed twice would do twice what it does.
     */
    private fun each(again: Boolean, context: Context?, ask: Ask, air: Air = Air.NOW): Reply? {
        var stranger: Reply? = null
        fun done(reply: Reply?): Boolean {
            reply?.skew?.let { computer.skew = it }
            if (reply?.stranger == true) stranger = reply
            return reply != null && !reply.stranger && (reply.status != LOST || !again)
        }
        val psm = computer.psm.takeIf { air != Air.NEVER }
        val background = air == Air.LATER
        val first = psm != null && BleLink.lately()
        if (first) air(computer.beacon(), psm, ask, background).let { if (done(it)) return it!!.found() }
        val tried = LinkedHashSet<String>()
        val hosts = listOfNotNull(computer.last) + computer.hosts
        for (host in hosts.asSequence() + (if (context != null) discovered(context) else emptySequence())) {
            if (!tried.add(host)) continue
            val reply = net(host, computer.port, computer.pin, ask)
            if (reply != null && !reply.stranger) computer.last = host
            if (done(reply)) return reply!!.found()
        }
        if (first) return stranger
        val reply = air(computer.beacon(), psm, ask, background)
        if (reply != null && !reply.stranger && reply.status != LOST) BleLink.answered()
        if (done(reply)) return reply!!.found()
        return stranger
    }

    private fun discovered(context: Context): Sequence<String> = sequence { yieldAll(discover(context)) }

    private fun Reply.found(): Reply? = takeIf { it.status != LOST }

    private enum class Air { NOW, LATER, NEVER }

    /** A connection upgraded to another protocol, over the network or Bluetooth. */
    class Stream(val input: InputStream, val output: OutputStream, private val untime: () -> Unit, private val end: () -> Unit) {
        /** Reads wait as long as they take, from now on. */
        fun untimed() {
            runCatching { untime() }
        }

        fun close() {
            runCatching { end() }
        }
    }

    fun upgrade(path: String, protocol: String): Pair<Stream?, Reply?> {
        var stranger: Reply? = null
        val first = BleLink.lately()
        if (first) upgradeAir(path, protocol)?.let { if (it.second?.stranger == true) stranger = it.second else return it }
        for (host in (listOfNotNull(computer.last) + computer.hosts).distinct()) {
            refused.set(false)
            val socket = runCatching {
                (tls(computer.pin).socketFactory.createSocket() as SSLSocket).apply {
                    connect(InetSocketAddress(host, computer.port), CONNECT)
                    soTimeout = 9000
                    tcpNoDelay = true
                    startHandshake()
                }
            }.getOrNull()
            if (socket == null) {
                if (refused.get() == true) stranger = STRANGE
                continue
            }
            val answer = runCatching { ask(socket, host, path, protocol) }.getOrNull()
            if (answer == null) {
                runCatching { socket.close() }
                continue
            }
            computer.last = host
            if (answer.status == 101) return Stream(socket.inputStream, socket.outputStream, { socket.soTimeout = 0 }, socket::close) to null
            runCatching { socket.close() }
            return null to answer
        }
        if (first) return null to stranger
        val aired = upgradeAir(path, protocol)
        if (aired != null && aired.second?.stranger != true) BleLink.answered()
        return aired?.takeIf { it.second?.stranger != true } ?: (null to (aired?.second ?: stranger))
    }

    private fun ask(socket: SSLSocket, host: String, path: String, protocol: String): Reply {
        val address = if (host.contains(':')) "[$host]" else host
        Http.request(socket.outputStream, "GET", path, "$address:${computer.port}", fields(token, null, -1, *upgrading(protocol)))
        socket.outputStream.flush()
        val head = Http.head(socket.inputStream)
        if (head.status == 101) return Reply(101, null, ByteArray(0))
        return Reply(head.status, head.type, Http.body(socket.inputStream, head, 65536))
    }

    private fun upgradeAir(path: String, protocol: String): Pair<Stream?, Reply?>? {
        val psm = computer.psm ?: return null
        val write: (OutputStream) -> Unit = { output -> Http.request(output, "GET", path, BleLink.HOST, fields(token, null, -1, *upgrading(protocol))) }
        val read: (Http.Head, InputStream) -> Reply = { head, input ->
            if (head.status == 101) Reply(101, null, ByteArray(0), true) else Reply(head.status, head.type, Http.body(input, head, 65536), true)
        }
        for (attempt in 0..1) {
            val line = line(computer.beacon(), psm) ?: return if (refused.get() == true) null to STRANGE else null
            val pipe = line.pipe
            pipe.idle(CALL_IDLE)
            val sent = Http.exchange(pipe.input, BufferedOutputStream(pipe.output, CHUNK), write, read)
            if (sent is Http.Sent.Answered) {
                if (sent.value.status == 101) return Stream(pipe.input, pipe.output, { pipe.idle(0) }, pipe::close) to null
                pipe.close()
                return null to sent.value
            }
            val again = line.kept && !pipe.closed && (sent == Http.Sent.Unsent || sent == Http.Sent.Dropped)
            pipe.close()
            if (!again) return null
        }
        return null
    }

    class Invitation(val name: String, val hosts: List<String>, val port: Int, val code: String, val pin: String, val psm: Int? = null) {
        companion object {
            private val CODE = Regex("[A-HJ-NP-Z2-9]{8}")
            private val PIN = Regex("[A-Za-z0-9_-]{43}")

            fun parse(text: String): Invitation? = runCatching {
                val uri = Uri.parse(text.trim())
                if (uri.scheme != "nihil-deck" || uri.host != "pair" || uri.getQueryParameter("v") != "1") return null
                val hosts = uri.getQueryParameter("hosts").orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
                val port = uri.getQueryParameter("port")?.toIntOrNull() ?: return null
                val code = uri.getQueryParameter("code").orEmpty()
                val pin = uri.getQueryParameter("pin").orEmpty()
                if (port !in 1..65535 || !CODE.matches(code) || !PIN.matches(pin)) return null
                // Over Bluetooth only when the UUID it announces is the one this pin makes.
                val psm = uri.getQueryParameter("psm")?.toIntOrNull()?.takeIf { it in 0x80..0xFF && uri.getQueryParameter("ble") == BleLink.uuid(pin).toString() }
                if (hosts.isEmpty() && psm == null) return null
                val name = uri.getQueryParameter("name").orEmpty().ifEmpty { hosts.firstOrNull() ?: "NIHIL" }
                Invitation(name, hosts, port, code, pin, psm)
            }.getOrNull()
        }
    }

    sealed class Pairing {
        class Paired(val computer: Computer, val token: String) : Pairing()

        class Failed(val reason: String) : Pairing()
    }

    companion object {
        const val SERVICE = "_nihil-deck._tcp"
        private const val GRACE = 300L

        /** A request that may have reached the computer, with no answer; never handed out. */
        private const val LOST = -1

        /** The key that answered isn't the one pinned. */
        const val STRANGER = -2

        private val GONE = Reply(LOST, null, ByteArray(0))
        private val STRANGE = Reply(STRANGER, null, ByteArray(0))

        fun pair(invitation: Invitation, device: String): Pairing {
            val body = JSONObject().put("code", invitation.code).put("device", device).put("ble", 2)
            for (host in invitation.hosts) {
                val hello = net(host, invitation.port, invitation.pin, json(null, "GET", "/v1/hello", null, CALL_IDLE)) ?: continue
                if (hello.status != 200) continue
                val reply = net(host, invitation.port, invitation.pin, json(null, "POST", "/v1/pair", body, PAIR_IDLE))
                    ?.takeIf { it.status != LOST } ?: return Pairing.Failed("unreachable")
                return paired(invitation, reply, host)
            }
            val psm = invitation.psm ?: return Pairing.Failed("unreachable")
            val beacon = BleLink.Beacon(invitation.pin)
            val hello = air(beacon, psm, json(null, "GET", "/v1/hello", null, CALL_IDLE))
            if (hello?.status != 200) return Pairing.Failed("unreachable")
            val reply = air(beacon, psm, json(null, "POST", "/v1/pair", body, PAIR_IDLE))
                ?.takeIf { it.status != LOST } ?: return Pairing.Failed("unreachable")
            return paired(invitation, reply, null)
        }

        private fun paired(invitation: Invitation, reply: Reply, host: String?): Pairing {
            val json = reply.json
            if (reply.status != 200 || json == null) return Pairing.Failed(reply.error ?: "unreachable")
            val name = json.optString("name").ifEmpty { invitation.name }
            val said = BleLink.said(json.optJSONObject("ble"), invitation.pin)
            val psm = if (json.has("ble")) said?.psm else invitation.psm
            val computer = Computer(name, invitation.pin, invitation.port, invitation.hosts, host, json.optString("device"), psm, said?.key, reply.skew ?: 0)
            return Pairing.Paired(computer, json.getString("token"))
        }

        private const val CHUNK = 64 * 1024
        private const val CONNECT = 2500
        private const val CALL_IDLE = 9000L
        private const val CALL_TOTAL = 30_000L         // for the head of an answer; its body, as long as Http.reading says
        private const val PAIR_IDLE = 12_000L           // the computer waits 8 s for someone to allow it
        private const val MAX_REPLY = 32L * 1024 * 1024

        /** Whether the pin refused the key on this thread's last handshake. */
        private val refused = ThreadLocal<Boolean>()

        private fun upgrading(protocol: String) = arrayOf("Connection" to "Upgrade", "Upgrade" to protocol)

        private fun fields(token: String?, type: String?, length: Long, vararg more: Pair<String, String>): List<Pair<String, String>> {
            val fields = ArrayList<Pair<String, String>>()
            if (token != null) fields += "Authorization" to "Bearer $token"
            if (type != null) fields += "Content-Type" to type
            if (length >= 0) fields += "Content-Length" to length.toString()
            fields += more
            return fields
        }

        /** A request with JSON, or none. */
        private fun json(token: String?, method: String, path: String, body: JSONObject?, idle: Long): Ask {
            val bytes = body?.toString()?.toByteArray(Charsets.UTF_8)
            val length = bytes?.size?.toLong() ?: if (method == "POST") 0L else -1L
            val fields = fields(token, if (bytes != null) "application/json" else null, length)
            return Ask(method, path, fields, idle, CALL_TOTAL, send = { output -> if (bytes != null) output.write(bytes) })
        }

        /** A request over the network: a connection of its own, closed after its answer; null while it can't have reached the computer. */
        private fun net(host: String, port: Int, pin: String, ask: Ask): Reply? {
            refused.set(false)
            val pipe = wire(host, port, pin) ?: return if (refused.get() == true) STRANGE else null
            pipe.idle(ask.idle)
            pipe.until(ask.total)
            val address = if (host.contains(':')) "[$host]" else host
            val sent = try {
                Http.exchange(pipe.input, BufferedOutputStream(pipe.output, CHUNK), { output ->
                    Http.request(output, ask.method, ask.path, "$address:$port", ask.fields + ("Connection" to "close"))
                    ask.send(output)
                }, paced(pipe, ask), ask.early)
            } finally {
                pipe.close()
            }
            return (sent as? Http.Sent.Answered)?.let { it.value.dated(it.head) } ?: GONE
        }

        /** With a deadline, its body has as long as its length needs once the head came. */
        private fun paced(pipe: TlsPipe, ask: Ask): (Http.Head, InputStream) -> Reply {
            if (ask.total <= 0) return ask.receive
            return { head, input ->
                pipe.until(Http.reading(head.length))
                ask.receive(head, input)
            }
        }

        /** TLS over TCP, as over Bluetooth: the same pipe, its pin checked in the handshake. */
        private fun wire(host: String, port: Int, pin: String): TlsPipe? {
            val socket = Socket()
            return try {
                socket.connect(InetSocketAddress(host, port), CONNECT)
                socket.tcpNoDelay = true
                val pipe = TlsPipe(tls(pin).createSSLEngine(host, port).apply { useClientMode = true }, socket.getInputStream(), socket.getOutputStream()) {
                    socket.close()
                }
                pipe.idle(CALL_IDLE)
                try {
                    pipe.handshake()
                } catch (e: Exception) {
                    pipe.close()
                    throw e
                }
                pipe
            } catch (e: Exception) {
                runCatching { socket.close() }
                null
            }
        }

        /**
         * A request over Bluetooth, on a line kept from the last answer or a new one. A kept line
         * the computer had let go fails before any answer: then once more, on a new one.
         */
        private fun air(beacon: BleLink.Beacon, psm: Int?, ask: Ask, background: Boolean = false): Reply? {
            if (psm == null) return null
            for (attempt in 0..1) {
                val line = line(beacon, psm, background) ?: return if (refused.get() == true) STRANGE else null
                val pipe = line.pipe
                pipe.idle(ask.idle)
                pipe.until(ask.total)
                val sent = Http.exchange(pipe.input, BufferedOutputStream(pipe.output, CHUNK), { output ->
                    Http.request(output, ask.method, ask.path, BleLink.HOST, ask.fields)
                    ask.send(output)
                }, paced(pipe, ask), ask.early)
                if (sent is Http.Sent.Answered) {
                    if (sent.head.reusable && !pipe.closed) BleLink.keep(beacon.pin, pipe) else pipe.close()
                    return sent.value.aired().dated(sent.head)
                }
                val again = line.kept && !pipe.closed && (sent == Http.Sent.Unsent || sent == Http.Sent.Dropped)
                pipe.close()
                if (!again) return GONE
            }
            return GONE
        }

        private fun line(beacon: BleLink.Beacon, psm: Int, background: Boolean = false): BleLink.Line? {
            refused.set(false)
            return BleLink.line(beacon, psm, background) { engine(beacon.pin) }
        }

        private fun engine(pin: String): SSLEngine = tls(pin).createSSLEngine(BleLink.HOST, 443).apply { useClientMode = true }

        fun copy(input: InputStream, output: OutputStream, max: Long): Long {
            val buffer = ByteArray(CHUNK)
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) return total
                total += count
                if (total > max) throw TooBig()
                output.write(buffer, 0, count)
            }
        }

        @Volatile
        private var context: Pair<String, SSLContext>? = null

        /** One TLS context for the computer's pin, kept: its sessions are taken up again instead of a whole handshake each time. */
        private fun tls(pin: String): SSLContext {
            context?.takeIf { it.first == pin }?.let { return it.second }
            return SSLContext.getInstance("TLS").apply { init(null, arrayOf(Pinned(pin)), null) }.also { context = pin to it }
        }

        /**
         * The computer's addresses on this network, as it announces itself: NIHIL's services only,
         * three at most, and no longer than it takes the first to answer and a moment more.
         */
        fun discover(context: Context, timeout: Long = 3000): List<String> {
            val nsd = context.getSystemService(NsdManager::class.java) ?: return emptyList()
            val sightings = Sightings<NsdServiceInfo>()
            val first = CountDownLatch(1)
            val all = CountDownLatch(1)
            fun settle() {
                if (sightings.hosts().isNotEmpty()) first.countDown()
                if (sightings.full()) all.countDown()
            }
            val resolver = object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = answered(null)

                @Suppress("DEPRECATION")
                override fun onServiceResolved(info: NsdServiceInfo) = answered(info.host?.hostAddress)

                fun answered(host: String?) {
                    sightings.resolved(host)
                    settle()
                    resolve()
                }

                fun resolve() {
                    val info = sightings.next() ?: return
                    @Suppress("DEPRECATION")
                    runCatching { nsd.resolveService(info, this) }.onFailure { answered(null) }
                }
            }
            val listener = object : NsdManager.DiscoveryListener {
                override fun onServiceFound(info: NsdServiceInfo) {
                    if (sightings.seen(info.serviceName, info)) resolver.resolve()
                }

                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    first.countDown()
                    all.countDown()
                }

                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit

                override fun onDiscoveryStarted(serviceType: String) = Unit

                override fun onDiscoveryStopped(serviceType: String) = Unit

                override fun onServiceLost(info: NsdServiceInfo) = Unit
            }
            runCatching { nsd.discoverServices(SERVICE, NsdManager.PROTOCOL_DNS_SD, listener) }.onFailure { return emptyList() }
            val start = System.nanoTime()
            if (first.await(timeout, TimeUnit.MILLISECONDS)) {
                val left = timeout - (System.nanoTime() - start) / 1_000_000
                all.await(minOf(GRACE, left).coerceAtLeast(0), TimeUnit.MILLISECONDS)
            }
            runCatching { nsd.stopServiceDiscovery(listener) }
            return sightings.hosts()
        }
    }

    private class Pinned(private val pin: String) : X509TrustManager {
        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
            val hash = MessageDigest.getInstance("SHA-256").digest(chain.firstOrNull()?.publicKey?.encoded ?: throw CertificateException("none"))
            val seen = android.util.Base64.encodeToString(hash, android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING or android.util.Base64.NO_WRAP)
            if (!MessageDigest.isEqual(seen.toByteArray(), pin.toByteArray())) {
                refused.set(true)
                throw CertificateException("not this computer")
            }
        }

        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = throw CertificateException("no clients")

        override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
    }
}
