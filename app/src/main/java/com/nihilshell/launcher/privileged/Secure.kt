package com.nihilshell.launcher.privileged

import android.content.Context
import android.content.pm.PackageManager

/** WRITE_SECURE_SETTINGS, granted once by adb or Shizuku: it lasts until NIHIL is uninstalled. */
object Secure {
    fun granted(context: Context) = context.checkSelfPermission(Commands.SECURE) == PackageManager.PERMISSION_GRANTED
}
