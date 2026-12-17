package com.nihilshell.launcher.home

import android.content.Context
import android.util.AtomicFile
import com.nihilshell.launcher.core.Home
import com.nihilshell.launcher.core.Prefs
import java.io.File
import java.util.concurrent.Executors

/**
 * The home as files/home.json keeps it, as the desktop's widgets.json: read once, changed on the main
 * thread, written whole on a thread of its own, never half. The first time, the favourites come from
 * Preferences, where they stay for a version before this one.
 */
class HomeStore private constructor(context: Context) {
    private val file = File(context.filesDir, FILE)

    /** The home's own files, as its photos: files/home. */
    val dir = File(context.filesDir, "home")
    private val atomic = AtomicFile(file)
    private val writer = Executors.newSingleThreadExecutor { Thread(it, "home.json").apply { isDaemon = true } }
    private val listeners = LinkedHashSet<() -> Unit>()

    var state: Home.State
        private set

    init {
        val text = runCatching { atomic.readFully().toString(Charsets.UTF_8) }.getOrNull()
        val kept = text?.let { Home.read(it) }
        state = when {
            kept != null -> kept
            else -> {
                val prefs = Prefs.get(context)
                val migrated = Home.migrate(if (prefs.favoritesChosen) prefs.favorites else null)
                // Not JSON: kept aside, and left as it is until something good is written over it.
                if (text != null) runCatching { file.copyTo(File(context.filesDir, "$FILE.bad"), overwrite = true) } else write(migrated)
                migrated
            }
        }
    }

    fun update(change: (Home.State) -> Home.State) = set(change(state))

    fun set(next: Home.State) {
        if (next == state) return
        state = next
        write(next)
        for (listener in listeners.toList()) listener()
    }

    fun listen(listener: () -> Unit) {
        listeners += listener
    }

    fun unlisten(listener: () -> Unit) {
        listeners -= listener
    }

    /** What arranging left: files of the home to take away, and those put in meanwhile ("name.staged") to move into place. */
    fun files(remove: List<String>, move: List<String>) {
        if (remove.isEmpty() && move.isEmpty()) return
        writer.execute {
            for (name in remove) runCatching { File(dir, name).delete() }
            for (name in move) runCatching { File(dir, "$name.staged").renameTo(File(dir, name)) }
        }
    }

    private fun write(s: Home.State) {
        val text = Home.write(s)
        writer.execute {
            val out = runCatching { atomic.startWrite() }.getOrNull() ?: return@execute
            runCatching {
                out.write(text.toByteArray(Charsets.UTF_8))
                atomic.finishWrite(out)
            }.onFailure { atomic.failWrite(out) }
        }
    }

    companion object {
        const val FILE = "home.json"

        @Volatile
        private var instance: HomeStore? = null

        fun get(context: Context): HomeStore =
            instance ?: synchronized(this) { instance ?: HomeStore(context.applicationContext).also { instance = it } }
    }
}
