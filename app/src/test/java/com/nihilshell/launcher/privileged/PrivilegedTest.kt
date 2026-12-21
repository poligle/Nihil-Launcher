package com.nihilshell.launcher.privileged

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.nihilshell.launcher.privileged.Switches.Agreement
import com.nihilshell.launcher.privileged.Switches.Kind
import com.nihilshell.launcher.privileged.Switches.Way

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
        assertArrayEquals(
            arrayOf("appops", "set", "com.nihilshell.launcher", "GET_USAGE_STATS", "allow"),
            Commands.allowUsage("com.nihilshell.launcher"),
        )
        assertTrue(runCatching { Commands.allowUsage("x; reboot") }.isFailure)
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

    @Test
    fun switchesAreExactArgv() {
        assertArrayEquals(arrayOf("cmd", "wifi", "set-wifi-enabled", "enabled"), Commands.wifi(true))
        assertArrayEquals(arrayOf("cmd", "wifi", "set-wifi-enabled", "disabled"), Commands.wifi(false))
        assertArrayEquals(arrayOf("svc", "bluetooth", "enable"), Commands.bluetooth(true))
        assertArrayEquals(arrayOf("svc", "bluetooth", "disable"), Commands.bluetooth(false))
        assertArrayEquals(arrayOf("svc", "data", "enable"), Commands.data(true))
        assertArrayEquals(arrayOf("svc", "data", "disable"), Commands.data(false))
        assertArrayEquals(arrayOf("cmd", "connectivity", "airplane-mode", "enable"), Commands.airplane(true))
        assertArrayEquals(arrayOf("cmd", "connectivity", "airplane-mode", "disable"), Commands.airplane(false))
        assertArrayEquals(arrayOf("cmd", "uimode", "night", "yes"), Commands.dark(true))
        assertArrayEquals(arrayOf("cmd", "uimode", "night", "no"), Commands.dark(false))
        assertArrayEquals(arrayOf("cmd", "location", "set-location-enabled", "true"), Commands.location(true))
        assertArrayEquals(arrayOf("cmd", "location", "set-location-enabled", "false"), Commands.location(false))
        assertArrayEquals(arrayOf("cmd", "power", "set-mode", "1"), Commands.saver(true))
        assertArrayEquals(arrayOf("cmd", "power", "set-mode", "0"), Commands.saver(false))
        assertArrayEquals(arrayOf("cmd", "notification", "set_dnd", "priority"), Commands.dnd(true))
        assertArrayEquals(arrayOf("cmd", "notification", "set_dnd", "off"), Commands.dnd(false))
        for (kind in Kind.entries) {
            if (kind == Kind.GREY) assertNull(Switches.command(kind, true)) else assertTrue(Switches.command(kind, true)!!.isNotEmpty())
        }
    }

    @Test
    fun theStatusBarIsHiddenByItsThreeFlagsAndShownByNone() {
        assertArrayEquals(
            arrayOf("cmd", "statusbar", "send-disable-flag", "system-icons", "clock", "notification-icons"),
            Commands.statusBar(true),
        )
        assertArrayEquals(arrayOf("cmd", "statusbar", "send-disable-flag", "none"), Commands.statusBar(false))
        // The flags that would take the home and overview gestures with them, or the shade, are never sent.
        val sent = (Commands.statusBar(true) + Commands.statusBar(false)).toList()
        for (flag in listOf("home", "recents", "back", "search", "statusbar-expansion", "quick-settings", "notification-alerts")) {
            assertFalse(flag, flag in sent)
        }
    }

    @Test
    fun eachSwitchFindsItsWay() {
        // shell, secure, listener: every combination, every switch.
        for (shell in listOf(false, true)) for (secure in listOf(false, true)) for (listener in listOf(false, true)) {
            val have = Switches.Have(shell, secure, listener)
            for (kind in Kind.entries) {
                val expected = when (kind) {
                    Kind.WIFI, Kind.BLUETOOTH, Kind.DATA, Kind.AIRPLANE, Kind.DARK -> if (shell) Way.SHELL else Way.PANEL
                    Kind.LOCATION, Kind.SAVER -> if (secure) Way.SECURE else if (shell) Way.SHELL else Way.PANEL
                    Kind.GREY -> if (secure) Way.SECURE else if (shell) Way.SHELL else Way.NONE
                    Kind.DND -> if (shell) Way.SHELL else if (listener) Way.LISTENER else Way.PANEL
                }
                assertEquals("$kind with $have", expected, Switches.way(kind, have))
            }
        }
        assertTrue(Switches.inPlace(Way.SHELL) && Switches.inPlace(Way.SECURE) && Switches.inPlace(Way.LISTENER))
        assertFalse(Switches.inPlace(Way.PANEL) || Switches.inPlace(Way.NONE))
    }

    @Test
    fun theStateAgreesWithTheName() {
        assertEquals(Agreement.FEMININE, Switches.agreement(Kind.LOCATION))
        assertEquals(Agreement.FEMININE, Switches.agreement(Kind.GREY))
        assertEquals(Agreement.PLURAL, Switches.agreement(Kind.DATA))
        for (kind in listOf(Kind.WIFI, Kind.BLUETOOTH, Kind.AIRPLANE, Kind.DARK, Kind.SAVER, Kind.DND)) {
            assertEquals(Agreement.MASCULINE, Switches.agreement(kind))
        }
    }

    @Test
    fun greyscaleGivesBackTheColourCorrection() {
        assertTrue(Switches.grey(1, 0))
        assertFalse(Switches.grey(0, 0))
        assertFalse(Switches.grey(1, 12))
        // Correction on for deuteranomaly before: it comes back on, as it was.
        assertEquals(Switches.Colour(1, 12), Switches.after(Switches.before(1, 12)))
        // Off, with protanomaly chosen: off, protanomaly kept.
        assertEquals(Switches.Colour(0, 11), Switches.after(Switches.before(0, 11)))
        // Never set: off, and the mode back to the system's default.
        assertEquals(Switches.Colour(0, null), Switches.after(Switches.before(0, null)))
        // Nothing kept (greyscale was on before NIHIL): off, the mode left alone.
        assertEquals(Switches.Colour(0, null, leaveMode = true), Switches.after(null))
        assertEquals(Switches.Colour(0, null, leaveMode = true), Switches.after("x"))
    }

    @Test
    fun accessibilityKeepsTheOtherServices() {
        val nihil = "com.nihilshell.launcher/com.nihilshell.launcher.system.LockService"
        val other = "org.example.reader/org.example.reader.Speak"
        assertEquals(nihil, SecureList.with(null, nihil))
        assertEquals(nihil, SecureList.with("", nihil))
        assertEquals(nihil, SecureList.with("null", nihil))
        assertEquals("$other:$nihil", SecureList.with(other, nihil))
        // Already there, in the short form Android may write: nothing added.
        assertEquals("$other:com.nihilshell.launcher/.system.LockService", SecureList.with("$other:com.nihilshell.launcher/.system.LockService", nihil))
        assertEquals("$other:$nihil", SecureList.with("$other:$nihil", nihil))
        assertEquals(other, SecureList.without("$nihil:$other", nihil))
        assertEquals(other, SecureList.without("com.nihilshell.launcher/.system.LockService:$other", nihil))
        assertEquals("", SecureList.without(nihil, nihil))
        assertEquals(other, SecureList.without(other, nihil))
        assertEquals("", SecureList.without(null, nihil))
        assertTrue(SecureList.has("$other:com.nihilshell.launcher/.system.LockService", nihil))
        assertFalse(SecureList.has(other, nihil))
        assertFalse(SecureList.has("null", nihil))
        assertFalse(SecureList.has("com.nihilshell.launcher/.system.LockServiceOld", nihil))
    }

    @Test
    fun appsAreStoppedAndPausedByTheirPackageAlone() {
        assertArrayEquals(arrayOf("am", "force-stop", "--user", "current", "org.example.feed"), Commands.forceStop("org.example.feed"))
        assertArrayEquals(arrayOf("pm", "suspend", "--user", "current", "org.example.feed"), Commands.pause("org.example.feed", true))
        assertArrayEquals(arrayOf("pm", "unsuspend", "--user", "current", "org.example.feed"), Commands.pause("org.example.feed", false))
        for (never in listOf(
            "com.nihilshell.launcher", "moe.shizuku.privileged.api", "com.android.shell", "android", "com.android.systemui",
            "com.android.settings", "com.android.phone", "com.android.packageinstaller", "com.google.android.packageinstaller",
            "com.topjohnwu.magisk", "me.weishu.kernelsu", "me.bmax.apatch",
            "af.shizuku.plus.api", "af.shizuku.plus.dhizuku", "kerneldroid.nightzuku",
        )) {
            assertFalse(never, Commands.actable(never))
            assertTrue(never, runCatching { Commands.forceStop(never) }.isFailure)
            assertTrue(never, runCatching { Commands.pause(never, true) }.isFailure)
        }
        assertTrue(Commands.actable("org.example.feed"))
        assertFalse(Commands.actable("org.example.owner", listOf("org.example.owner")))
        assertTrue(runCatching { Commands.pause("org.example.owner", true, listOf("org.example.owner")) }.isFailure)
        assertTrue(runCatching { Commands.forceStop("org.example.feed --user 0") }.isFailure)
        assertTrue(runCatching { Commands.pause("-f", true) }.isFailure)
    }

    @Test
    fun pauseAndResumeAreOfferedWhereTheyWork() {
        assertEquals(Commands.Offer.PAUSE, Commands.offer(system = false, suspended = false, ours = false))
        // The system's apps, updated or not, are never offered Pause.
        assertEquals(Commands.Offer.NONE, Commands.offer(system = true, suspended = false, ours = false))
        assertEquals(Commands.Offer.RESUME, Commands.offer(system = false, suspended = true, ours = true))
        // Paused by Digital Wellbeing or anyone else: `pm unsuspend` as the shell wouldn't undo it.
        assertEquals(Commands.Offer.NONE, Commands.offer(system = false, suspended = true, ours = false))
        assertEquals(Commands.Offer.NONE, Commands.offer(system = true, suspended = true, ours = false))
        assertEquals(Commands.Offer.PAUSE, Commands.offer(system = false, suspended = false, ours = true))
    }

    @Test
    fun managersAreTheOwnerThenTheKnownOnesThatAreInstalled() {
        val installed = setOf("org.example.fork", "kerneldroid.nightzuku", "moe.shizuku.privileged.api")
        assertEquals(
            listOf("org.example.fork", "moe.shizuku.privileged.api", "kerneldroid.nightzuku"),
            Managers.order("org.example.fork") { it in installed },
        )
        assertEquals(listOf("moe.shizuku.privileged.api", "kerneldroid.nightzuku"), Managers.order(null) { it in installed })
        assertEquals(listOf("moe.shizuku.privileged.api"), Managers.order("moe.shizuku.privileged.api") { it == "moe.shizuku.privileged.api" })
        assertTrue(Managers.order(null) { false }.isEmpty())
    }

    @Test
    fun anOldManagerOnAndroid17CannotHandOverTheBinder() {
        assertTrue(Managers.outdated(37, "13.6.0.r1086.f3e1b7a"))
        assertTrue(Managers.outdated(37, "13.6.0.r1337-thedjchi-beta"))
        assertTrue(Managers.outdated(37, "13.5.4"))
        assertFalse(Managers.outdated(37, "13.7.0-thedjchi"))
        assertFalse(Managers.outdated(37, "14.0.32-next"))
        assertFalse(Managers.outdated(37, "2.0.4-xion"))
        assertFalse(Managers.outdated(36, "13.6.0"))
        assertFalse(Managers.outdated(37, null))
        assertFalse(Managers.outdated(37, "weird"))
    }

    @Test
    fun pausingSaysWhatItDid() {
        assertNull(Commands.suspended("", "org.example.feed"))
        assertEquals(true, Commands.suspended("Package org.example.feed new suspended state: true\n", "org.example.feed"))
        assertEquals(false, Commands.suspended("Package org.example.feed new suspended state: false\n", "org.example.feed"))
        assertNull(Commands.suspended("Package org.example.feedback new suspended state: true\n", "org.example.feed"))
        assertNull(Commands.suspended("Package orgXexample.feed new suspended state: true\n", "org.example.feed"))
        assertNull(Commands.suspended("java.lang.IllegalArgumentException: Unknown package\n", "org.example.feed"))
        assertEquals(true, Commands.suspended("Package a.b new suspended state: false\nPackage org.example.feed new suspended state: true", "org.example.feed"))
    }
}
