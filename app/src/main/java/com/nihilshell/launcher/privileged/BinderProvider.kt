package com.nihilshell.launcher.privileged

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import moe.shizuku.api.BinderContainer

/**
 * content://<package>.shizuku, where Shizuku's server hands over its binder. Guarded by
 * INTERACT_ACROSS_USERS_FULL, which the shell has and apps don't.
 */
class BinderProvider : ContentProvider() {
    override fun onCreate(): Boolean {
        context?.let { Privileged.watch(it) }
        return true
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method != ShizukuWire.SEND_BINDER || extras == null) return null
        extras.classLoader = BinderContainer::class.java.classLoader
        @Suppress("DEPRECATION")
        val binder = runCatching { extras.getParcelable<BinderContainer>(ShizukuWire.EXTRA_BINDER)?.binder }.getOrNull()
        val pkg = context?.packageName ?: return null
        if (binder != null) Shizuku.received(binder, pkg)
        return Bundle()
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, order: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
}
