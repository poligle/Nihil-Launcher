package com.nihilshell.launcher.privileged

/** Shizuku's binder protocol, API 13: a code is FIRST_CALL_TRANSACTION (1) plus the id in its .aidl. */
object ShizukuWire {
    const val SERVICE = "moe.shizuku.server.IShizukuService"
    const val APPLICATION = "moe.shizuku.server.IShizukuApplication"
    const val PROCESS = "moe.shizuku.server.IRemoteProcess"
    const val MANAGER = "moe.shizuku.privileged.api"

    const val API = 13

    const val NEW_PROCESS = 8
    const val REQUEST_PERMISSION = 15
    const val ATTACH_APPLICATION = 18

    const val BIND_APPLICATION = 2
    const val PERMISSION_RESULT = 3

    const val STDOUT = 2
    const val STDERR = 3
    const val EXIT_VALUE = 5
    const val DESTROY = 6
    const val WAIT_FOR_TIMEOUT = 8

    const val SEND_BINDER = "sendBinder"
    const val EXTRA_BINDER = "moe.shizuku.privileged.api.intent.extra.BINDER"
    const val ATTACH_API = "shizuku:attach-api-version"
    const val ATTACH_PACKAGE = "shizuku:attach-package-name"
    const val REPLY_UID = "shizuku:attach-reply-uid"
    const val REPLY_VERSION = "shizuku:attach-reply-version"
    const val REPLY_GRANTED = "shizuku:attach-reply-permission-granted"
    const val REPLY_ALLOWED = "shizuku:request-permission-reply-allowed"

    /** What attachApplication's Bundle carries. */
    fun attach(packageName: String): Map<String, Any> = linkedMapOf(ATTACH_API to API, ATTACH_PACKAGE to packageName)

    /** bindApplication's answer: a server older than 13 can't run what NIHIL asks of it. */
    fun allowed(version: Int, granted: Boolean) = version >= API && granted
}
