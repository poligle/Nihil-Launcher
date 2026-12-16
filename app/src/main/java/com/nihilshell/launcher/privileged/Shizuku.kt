package com.nihilshell.launcher.privileged

import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.os.ParcelFileDescriptor
import java.io.ByteArrayOutputStream
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

/** A client of Shizuku's server without its library: attach, ask, and run commands as the shell. */
object Shizuku {
    enum class State { STOPPED, ASK, ALLOWED }

    class Result(val exit: Int, val out: String, val err: String) {
        val ok: Boolean get() = exit == 0
    }

    @Volatile
    var state = State.STOPPED
        private set

    /** 2000 over adb, 0 as root; -1 until the server says. */
    @Volatile
    var uid = -1
        private set

    @Volatile
    private var server: IBinder? = null

    private val main = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArrayList<(State) -> Unit>()
    private val pool = Executors.newSingleThreadExecutor()

    private val death = IBinder.DeathRecipient {
        server = null
        uid = -1
        set(State.STOPPED)
    }

    /** What the server calls: bindApplication once attached, and the answer to asking. */
    private val application = object : Binder() {
        init {
            attachInterface(null, ShizukuWire.APPLICATION)
        }

        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            when (code) {
                ShizukuWire.BIND_APPLICATION -> {
                    data.enforceInterface(ShizukuWire.APPLICATION)
                    val args = data.readTypedObject(Bundle.CREATOR) ?: Bundle()
                    uid = args.getInt(ShizukuWire.REPLY_UID, -1)
                    val allowed = ShizukuWire.allowed(args.getInt(ShizukuWire.REPLY_VERSION, -1), args.getBoolean(ShizukuWire.REPLY_GRANTED))
                    set(if (allowed) State.ALLOWED else State.ASK)
                    return true
                }
                ShizukuWire.PERMISSION_RESULT -> {
                    data.enforceInterface(ShizukuWire.APPLICATION)
                    data.readInt()
                    val args = data.readTypedObject(Bundle.CREATOR) ?: Bundle()
                    set(if (args.getBoolean(ShizukuWire.REPLY_ALLOWED)) State.ALLOWED else State.ASK)
                    return true
                }
            }
            return super.onTransact(code, data, reply, flags)
        }
    }

    fun listen(listener: (State) -> Unit) {
        listeners += listener
        listener(state)
    }

    fun unlisten(listener: (State) -> Unit) {
        listeners -= listener
    }

    private fun set(value: State) {
        state = value
        main.post { for (listener in listeners) listener(value) }
    }

    /** The installed managers: the owner of Shizuku's permission, then the known ones. */
    fun managers(context: Context): List<String> {
        val pm = context.packageManager
        val owner = runCatching { pm.getPermissionInfo(Managers.PERMISSION, 0).packageName }.getOrNull()
        @Suppress("DEPRECATION")
        return Managers.order(owner) { name -> runCatching { pm.getApplicationInfo(name, 0) }.isSuccess }
    }

    /** The manager's own app, to start its server: null when none is installed. */
    fun manager(context: Context): Intent? =
        managers(context).firstNotNullOfOrNull { context.packageManager.getLaunchIntentForPackage(it) }

    /** An installed manager too old for Android 17: it runs, and can't hand NIHIL the binder. */
    fun outdated(context: Context): Boolean = managers(context).any { name ->
        @Suppress("DEPRECATION")
        Managers.outdated(Build.VERSION.SDK_INT, runCatching { context.packageManager.getPackageInfo(name, 0).versionName }.getOrNull())
    }

    /** From [BinderProvider]: a new server, or the same one again. */
    @Synchronized
    fun received(binder: IBinder, packageName: String) {
        if (binder == server && binder.pingBinder()) return
        server?.let { old -> runCatching { old.unlinkToDeath(death, 0) } }
        server = binder
        runCatching { binder.linkToDeath(death, 0) }
        val args = Bundle()
        for ((key, value) in ShizukuWire.attach(packageName)) {
            if (value is Int) args.putInt(key, value) else args.putString(key, value.toString())
        }
        val attached = call(ShizukuWire.ATTACH_APPLICATION) { data ->
            data.writeStrongBinder(application)
            data.writeInt(1)
            args.writeToParcel(data, 0)
        }?.use { true } == true
        if (!attached) set(State.STOPPED)
    }

    /** Shizuku asks in its own dialog; the answer comes back through [application]. */
    fun ask(): Boolean = call(ShizukuWire.REQUEST_PERMISSION) { it.writeInt(1) }?.use { true } == true

    /** Runs [argv] as the shell, off the main thread; [done] on the main thread, null when it couldn't run. */
    fun run(argv: Array<String>, done: (Result?) -> Unit = {}) {
        pool.execute {
            val result = runCatching { runNow(argv) }.getOrNull()
            main.post { done(result) }
        }
    }

    /** Each in turn, stopping at the first that fails; [done] says whether all went. */
    fun runAll(commands: List<Array<String>>, done: (Boolean) -> Unit) {
        pool.execute {
            val ok = commands.all { argv -> runCatching { runNow(argv)?.ok == true }.getOrDefault(false) }
            main.post { done(ok) }
        }
    }

    private fun runNow(argv: Array<String>): Result? {
        if (state != State.ALLOWED) return null
        val process = call(ShizukuWire.NEW_PROCESS) { data ->
            data.writeStringArray(argv)
            data.writeStringArray(null)
            data.writeString(null)
        }?.use { it.readStrongBinder() } ?: return null
        val out = stream(process, ShizukuWire.STDOUT)
        val err = stream(process, ShizukuWire.STDERR)
        val readOut = Thread { out?.drain() }.apply { start() }
        val readErr = Thread { err?.drain() }.apply { start() }
        val finished = remote(process, ShizukuWire.WAIT_FOR_TIMEOUT) { data ->
            data.writeLong(TIMEOUT)
            data.writeString("SECONDS")
        }?.use { it.readInt() != 0 } == true
        if (!finished) remote(process, ShizukuWire.DESTROY) {}?.recycle()
        readOut.join(2000)
        readErr.join(2000)
        val exit = if (finished) remote(process, ShizukuWire.EXIT_VALUE) {}?.use { it.readInt() } ?: -1 else -1
        return Result(exit, out?.text.orEmpty(), err?.text.orEmpty())
    }

    private class Pipe(val fd: ParcelFileDescriptor) {
        @Volatile
        var text: String? = null

        fun drain() {
            text = runCatching {
                ParcelFileDescriptor.AutoCloseInputStream(fd).use { input ->
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (out.size() < MAX_OUTPUT) out.write(buffer, 0, minOf(count, MAX_OUTPUT - out.size()))
                    }
                    out.toString("UTF-8")
                }
            }.getOrNull()
        }
    }

    private fun stream(process: IBinder, code: Int): Pipe? =
        remote(process, code) {}?.use { it.readTypedObject(ParcelFileDescriptor.CREATOR) }?.let { Pipe(it) }

    private fun call(code: Int, write: (Parcel) -> Unit): Parcel? {
        val target = server ?: return null
        return transact(target, ShizukuWire.SERVICE, code, write)
    }

    private fun remote(process: IBinder, code: Int, write: (Parcel) -> Unit): Parcel? = transact(process, ShizukuWire.PROCESS, code, write)

    /** The reply past its exception header, or null when the call failed. */
    private fun transact(target: IBinder, descriptor: String, code: Int, write: (Parcel) -> Unit): Parcel? {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(descriptor)
            write(data)
            target.transact(code, data, reply, 0)
            reply.readException()
            reply
        } catch (failed: Exception) {
            reply.recycle()
            null
        } finally {
            data.recycle()
        }
    }

    private inline fun <T> Parcel.use(block: (Parcel) -> T): T = try {
        block(this)
    } finally {
        recycle()
    }

    private const val TIMEOUT = 8L
    private const val MAX_OUTPUT = 1024 * 1024
}
