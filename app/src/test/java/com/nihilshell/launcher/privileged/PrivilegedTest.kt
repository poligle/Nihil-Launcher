package com.nihilshell.launcher.privileged

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivilegedTest {
    @Test
    fun codesAreTheAidlIdsPlusOne() {
        // IShizukuService.aidl: newProcess = 7, requestPermission = 14, attachApplication = 17
        // (the library transacts 18 for it).
        assertEquals(7 + 1, ShizukuWire.NEW_PROCESS)
        assertEquals(14 + 1, ShizukuWire.REQUEST_PERMISSION)
        assertEquals(17 + 1, ShizukuWire.ATTACH_APPLICATION)
        // IShizukuApplication.aidl: bindApplication = 1, dispatchRequestPermissionResult = 2.
        assertEquals(1 + 1, ShizukuWire.BIND_APPLICATION)
        assertEquals(2 + 1, ShizukuWire.PERMISSION_RESULT)
        // IRemoteProcess.aidl has no ids: getOutputStream, getInputStream, getErrorStream, waitFor,
        // exitValue, destroy, alive, waitForTimeout, in order from 1.
        assertEquals(listOf(2, 3, 5, 6, 8), listOf(ShizukuWire.STDOUT, ShizukuWire.STDERR, ShizukuWire.EXIT_VALUE, ShizukuWire.DESTROY, ShizukuWire.WAIT_FOR_TIMEOUT))
    }

    @Test
    fun namesAreShizukus() {
        assertEquals("moe.shizuku.server.IShizukuService", ShizukuWire.SERVICE)
        assertEquals("moe.shizuku.server.IShizukuApplication", ShizukuWire.APPLICATION)
        assertEquals("moe.shizuku.server.IRemoteProcess", ShizukuWire.PROCESS)
        assertEquals("moe.shizuku.privileged.api.intent.extra.BINDER", ShizukuWire.EXTRA_BINDER)
        assertEquals("shizuku:attach-reply-uid", ShizukuWire.REPLY_UID)
        assertEquals("shizuku:attach-reply-version", ShizukuWire.REPLY_VERSION)
        assertEquals("shizuku:attach-reply-permission-granted", ShizukuWire.REPLY_GRANTED)
        assertEquals("shizuku:request-permission-reply-allowed", ShizukuWire.REPLY_ALLOWED)
        assertEquals("moe.shizuku.api.BinderContainer", moe.shizuku.api.BinderContainer::class.java.name)
    }

    @Test
    fun attachSaysTheApiAndThePackage() {
        assertEquals(
            mapOf("shizuku:attach-api-version" to 13, "shizuku:attach-package-name" to "com.nihilshell.launcher"),
            ShizukuWire.attach("com.nihilshell.launcher"),
        )
        assertTrue(ShizukuWire.allowed(13, true))
        assertFalse(ShizukuWire.allowed(13, false))
        assertFalse(ShizukuWire.allowed(12, true))
        assertFalse(ShizukuWire.allowed(-1, true))
    }

    @Test
    fun grantingIsExactArgv() {
        assertArrayEquals(
            arrayOf("pm", "grant", "com.nihilshell.launcher", "android.permission.WRITE_SECURE_SETTINGS"),
            Commands.grantSecure("com.nihilshell.launcher"),
        )
        assertArrayEquals(
            arrayOf("cmd", "notification", "allow_listener", "com.nihilshell.launcher/com.nihilshell.launcher.system.GlyphListener"),
            Commands.allowListener("com.nihilshell.launcher/com.nihilshell.launcher.system.GlyphListener"),
        )
        assertTrue(runCatching { Commands.allowListener("a.b/.C; reboot") }.isFailure)
        assertTrue(runCatching { Commands.grantSecure("--user") }.isFailure)
    }

    @Test
    fun packagesAreChecked() {
        assertTrue(Commands.valid("org.example.app_2"))
        assertFalse(Commands.valid("org.example.app; reboot"))
        assertFalse(Commands.valid("-u"))
        assertFalse(Commands.valid("single"))
        assertFalse(Commands.valid("org..example"))
        assertFalse(Commands.valid("org.example "))
    }
}
