package com.nihilshell.launcher.system

import android.app.Notification
import android.app.NotificationManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class GlyphListener : NotificationListenerService() {
    private val seen = HashSet<String>()

    /** The keys of those that count, as last seen: what doesn't count, coming or going, changes nothing. */
    private val counted = HashSet<String>()

    // All of them and their ranking, from the system, on a thread of its own: the callbacks come on the home's.
    private val worker = Executors.newSingleThreadExecutor()
    private val queued = AtomicBoolean(false)

    override fun onListenerConnected() {
        instance = this
        Glyph.setConnected(true)
        seen.clear()
        counted.clear()
        current().forEach {
            seen += it.key
            if (counts(it)) counted += it.key
        }
        publish()
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
        seen.clear()
        counted.clear()
        Glyph.setConnected(false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification, rankingMap: RankingMap) {
        val fresh = seen.add(sbn.key)
        val counts = counts(sbn)
        val was = if (counts) !counted.add(sbn.key) else counted.remove(sbn.key)
        if (counts && alerts(sbn, rankingMap, fresh)) {
            val category = sbn.notification.category
            val signal = category == Notification.CATEGORY_CALL || category == Notification.CATEGORY_ALARM
            Glyph.pulse(if (signal) Glyph.Pulse.SIGNAL else Glyph.Pulse.NOTIFY)
        }
        if (counts || was) publish()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap) {
        seen.remove(sbn.key)
        if (counted.remove(sbn.key)) publish()
    }

    private fun current(): List<StatusBarNotification> =
        runCatching { activeNotifications?.toList() }.getOrNull().orEmpty()

    /** Once for however many come while it waits. */
    private fun publish() {
        if (!queued.compareAndSet(false, true)) return
        runCatching {
            worker.execute {
                queued.set(false)
                val ranking = runCatching { currentRanking }.getOrNull()
                val packages = current()
                    .filter { counts(it) && (ranking == null || !isSilent(it, ranking)) }
                    .sortedByDescending { it.postTime }
                    .map { it.packageName }
                    .distinct()
                Glyph.publish(packages)
            }
        }.onFailure { queued.set(false) }
    }

    private fun counts(sbn: StatusBarNotification): Boolean {
        val flags = sbn.notification.flags
        return sbn.packageName != packageName &&
            flags and Notification.FLAG_ONGOING_EVENT == 0 &&
            flags and Notification.FLAG_FOREGROUND_SERVICE == 0
    }

    private fun isSilent(sbn: StatusBarNotification, map: RankingMap): Boolean {
        val r = Ranking()
        if (!map.getRanking(sbn.key, r)) return false
        return r.isAmbient || r.importance < NotificationManager.IMPORTANCE_DEFAULT
    }

    private fun alerts(sbn: StatusBarNotification, map: RankingMap, fresh: Boolean): Boolean {
        val again = sbn.notification.flags and Notification.FLAG_ONLY_ALERT_ONCE == 0
        if (!fresh && !again) return false
        if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return false
        val r = Ranking()
        if (!map.getRanking(sbn.key, r)) return fresh
        return r.matchesInterruptionFilter() && !r.isAmbient && r.importance >= NotificationManager.IMPORTANCE_DEFAULT
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        worker.shutdown()
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instance: GlyphListener? = null

        val bound: Boolean get() = instance != null

        /** Do not disturb by the listener's own right; from Android 15, a mode of NIHIL's in Settings → Modes. */
        fun quiet(on: Boolean): Boolean {
            val listener = instance ?: return false
            return runCatching {
                listener.requestInterruptionFilter(if (on) INTERRUPTION_FILTER_PRIORITY else INTERRUPTION_FILTER_ALL)
            }.isSuccess
        }
    }
}
