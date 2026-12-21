package com.nihilshell.launcher.deck

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * What Tasks and the home share to send the board: one thread for the whole app, so a send begun as Tasks
 * closes still ends and one for what changed meanwhile follows it, and when the computer last took it.
 */
object TasksSync {
    val SENDER = ThreadPoolExecutor(0, 1, 30, TimeUnit.SECONDS, LinkedBlockingQueue())

    /** When the computer last took the board, as elapsedRealtime; 0 if it never has since NIHIL started. */
    @Volatile
    var last = 0L
        private set

    fun took() {
        last = SystemClock.elapsedRealtime()
    }

    /** Whether the board was last sent more than [age] ago, or never. */
    fun stale(age: Long): Boolean = last == 0L || SystemClock.elapsedRealtime() - last > age

    /**
     * From the home: the board sent and the computer's merged back, by the network only, never by Bluetooth;
     * [done] on the main thread with whether it took. Nothing without a computer.
     */
    fun quietly(context: Context, done: (Boolean) -> Unit) {
        val store = DeckStore.get(context)
        val computer = store.computer ?: return done(false)
        val tasks = TasksStore.get(context)
        val body = tasks.json()
        val app = context.applicationContext
        val main = Handler(Looper.getMainLooper())
        SENDER.execute {
            val client = DeckClient(computer, store.token())
            val reply = client.call("POST", "/v1/tasks", body, app, air = false)
            store.save(computer)
            if (reply?.status == 401) store.unpaired(client.token)
            main.post {
                val json = reply?.json
                val ok = reply?.status == 200 && json != null
                if (ok) {
                    tasks.received(json!!)
                    took()
                }
                done(ok)
            }
        }
    }
}
