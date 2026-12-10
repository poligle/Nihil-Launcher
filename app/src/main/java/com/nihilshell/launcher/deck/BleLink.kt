package com.nihilshell.launcher.deck

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.ParcelUuid
import android.os.SystemClock
import org.json.JSONObject
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.util.ArrayDeque
import java.util.Base64
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.SSLEngine

/**
 * The computer over Bluetooth LE, for when the phone reaches none of its addresses: found by the
 * UUID its key makes for the epoch (its pin's, before it gave a key), and an LE channel (L2CAP)
 * to it on the PSM it said, with nothing to pair in the system's settings. On the channel go the
 * same TLS, the pin checked, and the same HTTP as over the network (Wire.kt); a channel left
 * after an answer is kept a few seconds for the next request, as a browser keeps a connection.
 */
object BleLink {
    val PERMISSIONS = arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    const val HOST = "nihil"

    private const val LOOK = 5000L          // to find the computer, which announces itself every second or so
    private const val CONNECT = 6000L       // for a channel to open
    private const val HANDSHAKE = 9000L
    private const val AGAIN = 20_000L       // after the computer wasn't found or didn't open, before trying again
    private const val AWAY = 10 * 60_000L   // the same, for what runs in the background: a look is a radio on full for seconds
    private const val LATELY = 30_000L      // Bluetooth first, for this long after it answered where the network didn't
    private const val KEEP = 6000L          // a channel kept for the next request: the computer lets one go at 10 s
    private const val SPARE = 2
    private const val PINS = 60_000L        // a device found by the pin's UUID, kept this long
    private const val PASSED = 3 * 60_000L  // a device that failed the pin, passed over this long
    const val EPOCH = 900L                  // seconds each UUID of the key's is announced
    private val KEY = Regex("[A-Za-z0-9_-]{43}")
    private val INFO = "nihil-deck ble v2\u0000".toByteArray(Charsets.UTF_8)

    /** What the computer is found by: its key's UUIDs, or its pin's without one; skew, its clock less this phone's. */
    class Beacon(val pin: String, val key: ByteArray? = null, val skew: Long = 0)

    /** What the computer says of its Bluetooth: its channel, and the key its UUIDs come from. */
    class Said(val psm: Int, val key: ByteArray?)

    private class Seen(val pin: String, val device: BluetoothDevice, val until: Long)

    private class Spare(val pin: String, val pipe: TlsPipe, val at: Long)

    class Line(val pipe: TlsPipe, val kept: Boolean)

    @Volatile
    private var app: Context? = null

    @Volatile
    private var seen: Seen? = null

    @Volatile
    private var missed = 0L

    @Volatile
    private var answered = 0L

    private val looking = Any()
    private val spares = ArrayDeque<Spare>()
    private val passed = HashMap<String, Long>()
    private val clock = Executors.newSingleThreadScheduledExecutor { task -> Thread(task, "nihil-ble").apply { isDaemon = true } }

    fun attach(context: Context) {
        if (app == null) app = context.applicationContext
    }

    /**
     * The pin's UUID, the one a computer not updated announces: the first 16 bytes of SHA-256 over
     * "nihil-deck ble", a zero byte and the pin, with the version (8) and the variant set as RFC 9562 has them.
     */
    fun uuid(pin: String): UUID = v8(MessageDigest.getInstance("SHA-256").digest("nihil-deck ble\u0000$pin".toByteArray(Charsets.UTF_8)))

    /** The UUID of an epoch: HMAC-SHA256 with the key over "nihil-deck ble v2", a zero byte and the epoch, big-endian. */
    fun uuid(key: ByteArray, epoch: Long): UUID {
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }
        mac.update(INFO)
        return v8(mac.doFinal(ByteBuffer.allocate(8).putLong(epoch).array()))
    }

    private fun v8(hash: ByteArray): UUID {
        hash[6] = ((hash[6].toInt() and 0x0F) or 0x80).toByte()
        hash[8] = ((hash[8].toInt() and 0x3F) or 0x80).toByte()
        val bytes = ByteBuffer.wrap(hash, 0, 16)
        return UUID(bytes.long, bytes.long)
    }

    fun epochOf(unixMillis: Long): Long = Math.floorDiv(unixMillis, EPOCH * 1000)

    /** The epochs looked for, on the computer's clock: this one and the two beside it. */
    fun epochs(unixMillis: Long): List<Long> = epochOf(unixMillis).let { listOf(it - 1, it, it + 1) }.filter { it >= 0 }

    /** Each UUID to look for, with its epoch; the pin's, with -1, only without a key. */
    fun uuids(beacon: Beacon, unixMillis: Long): Map<UUID, Long> {
        val key = beacon.key ?: return mapOf(uuid(beacon.pin) to -1L)
        return epochs(unixMillis + beacon.skew).associateBy { uuid(key, it) }
    }

    /**
     * What the computer says of its Bluetooth ({"psm", "key", "epoch", "uuid"}): the key when
     * its epochs are the ones known here, and the channel if there is a key or the UUID is the pin's.
     */
    fun said(ble: JSONObject?, pin: String): Said? =
        ble?.let { said(it.optInt("psm", 0), it.optString("key"), it.optLong("epoch"), it.optString("uuid"), pin) }

    fun said(psm: Int, key: String, epoch: Long, uuid: String, pin: String): Said? {
        if (psm !in 0x80..0xFF) return null
        val bytes = key.takeIf { KEY.matches(it) && epoch == EPOCH }
            ?.let { runCatching { Base64.getUrlDecoder().decode(it) }.getOrNull() }?.takeIf { it.size == 32 }
        return Said(psm, bytes).takeIf { bytes != null || uuid == uuid(pin).toString() }
    }

    fun allowed(context: Context): Boolean = PERMISSIONS.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    /** Whether Bluetooth answered lately where the network didn't: then it goes first. */
    fun lately(): Boolean = SystemClock.elapsedRealtime() - answered < LATELY

    fun answered() {
        answered = SystemClock.elapsedRealtime()
    }

    /** A line to the computer: a channel kept from the last answer, or a new one with TLS on it. */
    fun line(beacon: Beacon, psm: Int, background: Boolean = false, engine: () -> SSLEngine): Line? {
        kept(beacon.pin)?.let { return Line(it, true) }
        return fresh(beacon, psm, engine, background)?.let { Line(it, false) }
    }

    /** Whether to look for the computer again: soon for what someone asked, rarely for the background. */
    private fun rested(background: Boolean): Boolean {
        val last = missed
        return last == 0L || SystemClock.elapsedRealtime() - last >= if (background) AWAY else AGAIN
    }

    /** Keeps a channel whose answer was read whole for the next request, a few seconds. */
    fun keep(pin: String, pipe: TlsPipe) {
        if (pipe.closed) return
        pipe.until(0)
        pipe.idle(KEEP)
        synchronized(spares) {
            spares.addLast(Spare(pin, pipe, SystemClock.elapsedRealtime()))
            while (spares.size > SPARE) spares.pollFirst()?.pipe?.close()
        }
    }

    private fun kept(pin: String): TlsPipe? {
        synchronized(spares) {
            val now = SystemClock.elapsedRealtime()
            while (true) {
                val spare = spares.pollLast() ?: return null
                if (spare.pin == pin && !spare.pipe.closed && now - spare.at < KEEP - 1000) return spare.pipe
                spare.pipe.close()
            }
        }
    }

    /**
     * A device found is used while its UUID lasts; one that doesn't open is looked for again, and
     * one that fails the pin, as anything near can announce the UUID it heard, is passed over a while.
     */
    @SuppressLint("MissingPermission")
    private fun fresh(beacon: Beacon, psm: Int, engine: () -> SSLEngine, background: Boolean): TlsPipe? {
        val context = app ?: return null
        if (!allowed(context) || !rested(background)) return null
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return null
        if (!adapter.isEnabled) return null
        var device = known(beacon.pin)
        var socket = device?.let { channel(it, psm) }
        if (socket == null) {
            seen = null
            device = find(adapter, beacon)
            socket = device?.let { channel(it, psm) }
        }
        if (device == null || socket == null) {
            seen = null
            missed = SystemClock.elapsedRealtime()
            return null
        }
        val pipe = TlsPipe(engine(), socket.inputStream, socket.outputStream) { socket.close() }
        return try {
            pipe.idle(HANDSHAKE)
            pipe.handshake()
            missed = 0L
            pipe
        } catch (e: Exception) {
            pipe.close()
            seen = null
            if (impostor(e)) synchronized(passed) { passed[device.address] = SystemClock.elapsedRealtime() + PASSED }
            missed = SystemClock.elapsedRealtime()
            null
        }
    }

    /** A handshake that failed on the pin: not the computer. One cut short, at the edge of range or busy, may well be. */
    fun impostor(e: Throwable): Boolean = generateSequence(e) { it.cause }.take(8).any { it is CertificateException }

    private fun known(pin: String): BluetoothDevice? = seen?.takeIf { it.pin == pin && SystemClock.elapsedRealtime() < it.until }?.device

    private fun passed(address: String): Boolean = synchronized(passed) {
        val now = SystemClock.elapsedRealtime()
        passed.values.removeAll { it <= now }
        address in passed
    }

    /**
     * Looks for the computer's advertisement, one look at a time: Android allows an app only a few
     * a minute. The UUIDs are made again for each look, so one after the turn of an epoch has the new ones.
     */
    @SuppressLint("MissingPermission")
    private fun find(adapter: BluetoothAdapter, beacon: Beacon): BluetoothDevice? {
        synchronized(looking) {
            known(beacon.pin)?.let { return it }
            val scanner = adapter.bluetoothLeScanner ?: return null
            val wanted = uuids(beacon, System.currentTimeMillis())
            val found = AtomicReference<ScanResult?>()
            val done = CountDownLatch(1)
            val callback = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    if (passed(result.device.address)) return
                    found.compareAndSet(null, result)
                    done.countDown()
                }

                override fun onScanFailed(errorCode: Int) = done.countDown()
            }
            val filters = wanted.keys.map { ScanFilter.Builder().setServiceUuid(ParcelUuid(it)).build() }
            val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
            try {
                scanner.startScan(filters, settings, callback)
            } catch (e: RuntimeException) {
                return null
            }
            done.await(LOOK, TimeUnit.MILLISECONDS)
            runCatching { scanner.stopScan(callback) }
            val result = found.get() ?: return null
            val epoch = result.scanRecord?.serviceUuids?.firstNotNullOfOrNull { wanted[it.uuid] } ?: -1L
            seen = Seen(beacon.pin, result.device, SystemClock.elapsedRealtime() + lasts(epoch, beacon.skew))
            return result.device
        }
    }

    /** How long a device found by an epoch's UUID keeps it: to the epoch's end on the computer's clock. */
    fun lasts(epoch: Long, skew: Long, unixMillis: Long = System.currentTimeMillis()): Long =
        if (epoch < 0) PINS else ((epoch + 1) * EPOCH * 1000 - (unixMillis + skew)).coerceIn(0L, EPOCH * 1000)

    /** An LE channel to the device; insecure, as Android calls one with no bonding: TLS is the check. */
    @SuppressLint("MissingPermission")
    private fun channel(device: BluetoothDevice, psm: Int): BluetoothSocket? {
        val socket = try {
            device.createInsecureL2capChannel(psm)
        } catch (e: Exception) {
            return null
        }
        val stop = clock.schedule({ runCatching { socket.close() } }, CONNECT, TimeUnit.MILLISECONDS)
        return try {
            socket.connect()
            socket
        } catch (e: Exception) {
            runCatching { socket.close() }
            null
        } finally {
            stop.cancel(false)
        }
    }
}
