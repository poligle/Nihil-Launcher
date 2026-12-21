package com.nihilshell.launcher.home

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nihilshell.launcher.core.Home

/**
 * Restored on another phone, the ids of the other apps' widgets aren't the same: Android says which became
 * which, and home.json follows. One it doesn't name says it couldn't be loaded, with a key to add it again.
 */
class WidgetsRestored : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getIntExtra(AppWidgetManager.EXTRA_HOST_ID, -1) != AndroidWidgets.HOST_ID) return
        val old = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_OLD_IDS) ?: return
        val now = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS) ?: return
        val map = old.indices.filter { it < now.size }.associate { old[it].toLong() to now[it].toLong() }
        val store = HomeStore.get(context)
        store.update { s ->
            var next = s
            for ((name, opts) in s.opts) {
                val id = opts["id"] as? Long ?: continue
                val to = map[id] ?: continue
                next = Home.option(next, name, "id", to)
            }
            next
        }
    }
}
