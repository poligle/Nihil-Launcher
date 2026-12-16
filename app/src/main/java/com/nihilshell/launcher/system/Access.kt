package com.nihilshell.launcher.system

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.security.advancedprotection.AdvancedProtectionManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager

object Access {
    fun isDefaultHome(context: Context): Boolean =
        context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_HOME) == true

    fun defaultHomeIntent(context: Context): Intent {
        val roles = context.getSystemService(RoleManager::class.java)
        if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME) && !roles.isRoleHeld(RoleManager.ROLE_HOME)) {
            return roles.createRequestRoleIntent(RoleManager.ROLE_HOME)
        }
        return Intent(Settings.ACTION_HOME_SETTINGS)
    }

    fun glyphComponent(context: Context) = ComponentName(context, GlyphListener::class.java)

    fun hasNotificationAccess(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java)
            ?.isNotificationListenerAccessGranted(glyphComponent(context)) == true

    fun notificationAccessIntents(context: Context): List<Intent> = listOf(
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, glyphComponent(context).flattenToString()),
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
    )

    fun hasLockService(context: Context): Boolean {
        val manager = context.getSystemService(AccessibilityManager::class.java) ?: return false
        return manager.getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { it.resolveInfo.serviceInfo.let { s -> s.packageName == context.packageName && s.name == LockService::class.java.name } }
    }

    /** Whether Advanced Protection is on: from Android 17 it lets only accessibility tools run, which NIHIL's service isn't. */
    fun advancedProtection(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return false
        return runCatching {
            context.getSystemService(AdvancedProtectionManager::class.java)?.isAdvancedProtectionEnabled == true
        }.getOrDefault(false)
    }

    fun lockState(context: Context, asked: Boolean): LockState =
        LockState.of(asked, hasLockService(context), advancedProtection(context), Build.VERSION.SDK_INT)

    fun lockServiceIntent(): Intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    @SuppressLint("WrongConstant")
    fun expandNotifications(context: Context): Boolean {
        val viaReflection = runCatching {
            val service = context.getSystemService("statusbar") ?: error("no statusbar")
            Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(service)
        }.isSuccess
        return viaReflection || LockService.notifications()
    }

    fun startFirst(context: Context, intents: List<Intent>): Boolean {
        for (intent in intents) {
            val ok = runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
            if (ok) return true
        }
        return false
    }
}
