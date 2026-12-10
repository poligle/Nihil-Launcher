package com.nihilshell.launcher.core

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.AlarmClock
import android.provider.Settings
import com.nihilshell.launcher.R
import com.nihilshell.launcher.privileged.Privileged
import com.nihilshell.launcher.privileged.Switches
import com.nihilshell.launcher.privileged.Switches.Kind
import com.nihilshell.launcher.ui.LineIcon

class Action(
    val id: String,
    val label: String,
    keywords: String,
    val icon: LineIcon.Shape,
    val shown: () -> Boolean = { true },
    val hint: () -> String,
) {
    val searchLabel: String = Fuzzy.normalize(label)
    val words: List<String> = Fuzzy.normalize(keywords).split(' ').filter { it.isNotBlank() }

    fun score(q: String): Int =
        maxOf(Fuzzy.score(searchLabel, q), words.maxOfOrNull { w -> if (w.startsWith(q)) 600 - w.length else -1 } ?: -1)
}

interface ActionHost {
    val context: Context
    fun start(vararg intents: Intent): Boolean
    fun lockScreen()
    fun openStudio()
    fun openSettings()
    fun openDeck()
    fun openTasks()
    fun notice(text: String, wrong: Boolean = false)
    fun nextAlarmText(): String?
}

object Actions {
    const val TORCH = "torch"
    const val WIFI = "wifi"
    const val BLUETOOTH = "bluetooth"
    const val SOUND = "sound"
    const val BATTERY = "battery"
    const val ALARMS = "alarms"
    const val LOCK = "lock"
    const val WALLPAPER = "wallpaper"
    const val NIHIL = "nihil"
    const val SYSTEM = "system"
    const val DECK = "deck"
    const val TASKS = "tasks"
    const val DATA = "data"
    const val AIRPLANE = "airplane"
    const val LOCATION = "location"
    const val DND = "dnd"
    const val SAVER = "saver"
    const val DARK = "dark"
    const val GREY = "grey"
    const val FOCUS = "focus"

    private val KINDS = mapOf(
        WIFI to Kind.WIFI, BLUETOOTH to Kind.BLUETOOTH, DATA to Kind.DATA, AIRPLANE to Kind.AIRPLANE, LOCATION to Kind.LOCATION,
        DND to Kind.DND, SAVER to Kind.SAVER, DARK to Kind.DARK, GREY to Kind.GREY,
    )

    fun all(context: Context, host: ActionHost): List<Action> {
        fun s(id: Int) = context.getString(id)
        // The state, as the torch's, when NIHIL can switch it; otherwise where it takes you.
        fun state(kind: Kind, otherwise: Int): String {
            val on = if (Switches.inPlace(Privileged.way(context, kind))) Privileged.on(context, kind) else null
            if (on == null) return s(otherwise)
            return s(
                when (Switches.agreement(kind)) {
                    Switches.Agreement.MASCULINE -> if (on) R.string.hint_on_m else R.string.hint_off_m
                    Switches.Agreement.FEMININE -> if (on) R.string.hint_on_f else R.string.hint_off_f
                    Switches.Agreement.PLURAL -> if (on) R.string.hint_on_p else R.string.hint_off_p
                },
            )
        }
        val phone = context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        return listOf(
            Action(TORCH, s(R.string.act_torch), "torch flashlight linterna flash luz light", LineIcon.Shape.TORCH) {
                s(if (Torch.on) R.string.hint_on else R.string.hint_off)
            },
            Action(WIFI, s(R.string.act_wifi), "wifi internet red network", LineIcon.Shape.WIFI) { state(Kind.WIFI, R.string.hint_panel) },
            Action(BLUETOOTH, s(R.string.act_bluetooth), "bluetooth bt auriculares headphones", LineIcon.Shape.BLUETOOTH) {
                state(Kind.BLUETOOTH, R.string.hint_system)
            },
            Action(DATA, s(R.string.act_data), "data datos mobile movil cellular 4g 5g lte", LineIcon.Shape.DATA, shown = { phone }) {
                state(Kind.DATA, R.string.hint_panel)
            },
            Action(AIRPLANE, s(R.string.act_airplane), "airplane aeroplane plane flight avion vuelo", LineIcon.Shape.PLANE) {
                state(Kind.AIRPLANE, R.string.hint_system)
            },
            Action(LOCATION, s(R.string.act_location), "location ubicacion localizacion gps", LineIcon.Shape.PIN) {
                state(Kind.LOCATION, R.string.hint_system)
            },
            Action(DND, s(R.string.act_dnd), "dnd disturb molestar silence silencio quiet", LineIcon.Shape.BELL_OFF) {
                state(Kind.DND, R.string.hint_panel)
            },
            Action(
                FOCUS, s(R.string.act_focus), "focus concentracion concentrarse quiet silencio work trabajo", LineIcon.Shape.FOCUS,
                shown = { Focus.available(context) },
            ) { s(if (Focus.on(context)) R.string.hint_on_f else R.string.hint_off_f) },
            Action(SOUND, s(R.string.act_sound), "sound volume sonido volumen audio", LineIcon.Shape.SOUND) { s(R.string.hint_panel) },
            Action(BATTERY, s(R.string.act_battery), "battery bateria energia power", LineIcon.Shape.BATTERY) { s(R.string.hint_system) },
            Action(SAVER, s(R.string.act_saver), "saver ahorro battery bateria energia power", LineIcon.Shape.BOLT) {
                state(Kind.SAVER, R.string.hint_system)
            },
            Action(DARK, s(R.string.act_dark), "dark oscuro theme tema night noche", LineIcon.Shape.MOON) {
                state(Kind.DARK, R.string.hint_system)
            },
            Action(
                GREY, s(R.string.act_grey), "grey gray greyscale grayscale grises escala monochrome monocromo", LineIcon.Shape.GREY,
                shown = { Privileged.way(context, Kind.GREY) != Switches.Way.NONE },
            ) { state(Kind.GREY, R.string.hint_system) },
            Action(ALARMS, s(R.string.act_alarms), "alarm alarma reloj clock despertador", LineIcon.Shape.ALARM) {
                host.nextAlarmText() ?: s(R.string.hint_system)
            },
            Action(LOCK, s(R.string.act_lock), "lock bloquear pantalla screen", LineIcon.Shape.LOCK) { s(R.string.hint_screen) },
            Action(WALLPAPER, s(R.string.act_wallpaper), "wallpaper fondo studio estudio led", LineIcon.Shape.IMAGE) {
                s(R.string.hint_studio)
            },
            Action(NIHIL, s(R.string.act_nihil), "nihil settings preferences ajustes preferencias launcher", LineIcon.Shape.SETTINGS) { "" },
            Action(DECK, s(R.string.deck_title), "deck ordenador computer pc portatil laptop escritorio desktop remote mando", LineIcon.Shape.LAPTOP) {
                s(R.string.hint_deck)
            },
            Action(TASKS, s(R.string.tasks_title), "tasks tareas kanban todo pendientes board tablero", LineIcon.Shape.TASKS) {
                s(R.string.hint_deck)
            },
            Action(SYSTEM, s(R.string.act_system), "settings ajustes sistema system", LineIcon.Shape.GEAR) { s(R.string.hint_system) },
        )
    }

    /** Done in place, so the drawer closes: the torch, and a switch NIHIL can turn. */
    fun closes(action: Action, context: Context): Boolean =
        action.id == TORCH || (action.id == FOCUS && Focus.available(context)) ||
            KINDS[action.id]?.let { Switches.inPlace(Privileged.way(context, it)) } == true

    private fun elsewhere(kind: Kind): List<Intent> = when (kind) {
        Kind.WIFI -> listOf(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY), Intent(Settings.ACTION_WIFI_SETTINGS))
        Kind.BLUETOOTH -> listOf(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        Kind.DATA -> listOf(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY), Intent(Settings.ACTION_WIRELESS_SETTINGS))
        Kind.AIRPLANE -> listOf(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
        Kind.LOCATION -> listOf(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        Kind.DND -> listOf(Intent(Settings.Panel.ACTION_VOLUME), Intent(Settings.ACTION_SOUND_SETTINGS))
        Kind.SAVER -> listOf(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
        Kind.DARK -> listOf(Intent(Settings.ACTION_DISPLAY_SETTINGS))
        Kind.GREY -> emptyList()
    }

    private fun switch(action: Action, kind: Kind, host: ActionHost): Boolean {
        val context = host.context
        val turned = Privileged.toggle(context, kind) { ok ->
            if (!ok) host.notice(context.getString(R.string.switch_failed, action.label), wrong = true)
        }
        if (turned) return true
        val intents = elsewhere(kind)
        return intents.isNotEmpty() && host.start(*intents.toTypedArray())
    }

    private fun focus(action: Action, host: ActionHost): Boolean {
        val context = host.context
        if (!Focus.available(context)) return false
        val on = !Focus.on(context)
        Focus.turn(
            context, on,
            phoneDone = { ok -> if (!ok) host.notice(context.getString(R.string.switch_failed, action.label), wrong = true) },
            computerDone = { name, outcome -> Focus.said(context, on, name, outcome)?.let { (text, wrong) -> host.notice(text, wrong) } },
        )
        return true
    }

    fun run(action: Action, host: ActionHost): Boolean = when (action.id) {
        TORCH -> Torch.toggle().also { ok -> if (!ok) host.notice(host.context.getString(R.string.torch_unavailable), wrong = true) }
        in KINDS -> switch(action, KINDS.getValue(action.id), host)
        FOCUS -> focus(action, host)
        SOUND -> host.start(Intent(Settings.Panel.ACTION_VOLUME), Intent(Settings.ACTION_SOUND_SETTINGS))
        BATTERY -> host.start(Intent(Intent.ACTION_POWER_USAGE_SUMMARY), Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
        ALARMS -> host.start(Intent(AlarmClock.ACTION_SHOW_ALARMS))
        LOCK -> {
            host.lockScreen()
            true
        }
        WALLPAPER -> {
            host.openStudio()
            true
        }
        DECK -> {
            host.openDeck()
            true
        }
        TASKS -> {
            host.openTasks()
            true
        }
        NIHIL -> {
            host.openSettings()
            true
        }
        SYSTEM -> host.start(Intent(Settings.ACTION_SETTINGS))
        else -> false
    }
}
