package com.nihilshell.launcher.core

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.nihilshell.launcher.R
import com.nihilshell.launcher.deck.DeckClient
import com.nihilshell.launcher.deck.DeckStore
import com.nihilshell.launcher.privileged.Privileged
import com.nihilshell.launcher.privileged.Switches
import com.nihilshell.launcher.privileged.Switches.Kind
import org.json.JSONObject
import java.util.concurrent.Executors

/** What Focus changes on the phone; null leaves it as it is. Going off undoes only what it did. */
object FocusPlan {
    data class Steps(val dnd: Boolean?, val grey: Boolean?)

    fun on(dnd: Boolean, greyAllowed: Boolean, grey: Boolean) = Steps(dnd = if (dnd) null else true, grey = if (greyAllowed && !grey) true else null)

    fun off(dndByFocus: Boolean, greyByFocus: Boolean) = Steps(dnd = if (dndByFocus) false else null, grey = if (greyByFocus) false else null)

    data class Owned(val dnd: Boolean, val grey: Boolean)

    /** What Focus holds as its own after [steps]: on again, what it turned before stays its own. */
    fun owned(on: Boolean, steps: Steps, before: Owned) =
        if (on) Owned(dnd = steps.dnd == true || before.dnd, grey = steps.grey == true || before.grey) else Owned(false, false)
}

/** Focus: Do not disturb on the phone and on the computer at once, and greyscale when NIHIL may. */
object Focus {
    enum class Computer { QUIET, NONE, UNREACHABLE, FORGOTTEN, OLDER, BUSY, STRANGER, REFUSED }

    private val pool = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    /** It needs Do not disturb on the phone, turned where you are. */
    fun available(context: Context) = Switches.inPlace(Privileged.way(context, Kind.DND))

    fun on(context: Context) = Prefs.get(context).focus && Privileged.on(context, Kind.DND) == true

    /** The phone's side; [done] says whether its Do not disturb took it. */
    fun phone(context: Context, on: Boolean, done: (Boolean) -> Unit) {
        val prefs = Prefs.get(context)
        val steps = if (on) {
            FocusPlan.on(
                Privileged.on(context, Kind.DND) == true,
                Privileged.way(context, Kind.GREY) == Switches.Way.SECURE,
                Privileged.on(context, Kind.GREY) == true,
            )
        } else {
            FocusPlan.off(prefs.focusDnd, prefs.focusGrey)
        }
        val owned = FocusPlan.owned(on, steps, FocusPlan.Owned(prefs.focusDnd, prefs.focusGrey))
        prefs.focus = on
        prefs.focusDnd = owned.dnd
        prefs.focusGrey = owned.grey
        steps.grey?.let { grey -> Privileged.set(context, Kind.GREY, grey) {} }
        val dnd = steps.dnd ?: return done(true)
        val taken: (Boolean) -> Unit = { ok ->
            if (!ok && on) {
                if (owned.grey) Privileged.set(context, Kind.GREY, false) {}
                prefs.focus = false
                prefs.focusDnd = false
                prefs.focusGrey = false
            }
            done(ok)
        }
        if (!Privileged.set(context, Kind.DND, dnd, taken)) taken(false)
    }

    /** Both sides, the computer once the phone has taken it. */
    fun turn(context: Context, on: Boolean, phoneDone: (Boolean) -> Unit, computerDone: (String?, Computer) -> Unit) =
        phone(context, on) { ok ->
            phoneDone(ok)
            if (ok) computer(context, on, computerDone)
        }

    /** The computer's side, when the phone is paired: its own Do not disturb. */
    fun computer(context: Context, on: Boolean, done: (String?, Computer) -> Unit) {
        val app = context.applicationContext
        val store = DeckStore.get(app)
        pool.execute {
            val computer = store.computer
            if (computer == null) {
                main.post { done(null, Computer.NONE) }
                return@execute
            }
            val client = DeckClient(computer, store.token())
            val reply = client.call("POST", "/v1/dnd", JSONObject().put("action", if (on) "on" else "off"), app)
            store.save(computer)
            val outcome = when {
                reply == null -> Computer.UNREACHABLE
                reply.status == 200 -> Computer.QUIET
                reply.status == 401 -> if (store.unpaired(client.token)) Computer.FORGOTTEN else Computer.REFUSED
                reply.status == 404 -> Computer.OLDER
                reply.status == 503 -> Computer.BUSY
                reply.stranger -> Computer.STRANGER
                else -> Computer.REFUSED
            }
            main.post { done(computer.name, outcome) }
        }
    }

    /** What to say of the computer's side, and whether it went wrong; nothing without a computer. */
    fun said(context: Context, on: Boolean, name: String?, outcome: Computer): Pair<String, Boolean>? {
        name ?: return null
        val wrong = when (outcome) {
            Computer.QUIET -> return (if (on) context.getString(R.string.deck_focus_on, name) else context.getString(R.string.deck_focus_off)) to false
            Computer.NONE -> return null
            Computer.UNREACHABLE -> R.string.deck_unreachable_status
            Computer.FORGOTTEN -> R.string.deck_forgotten
            Computer.OLDER -> R.string.deck_older
            Computer.BUSY -> R.string.deck_busy
            Computer.STRANGER -> R.string.deck_stranger
            Computer.REFUSED -> R.string.deck_refused
        }
        return context.getString(wrong, name) to true
    }
}
