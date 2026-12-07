package com.nihilshell.launcher.ui

import android.content.Context
import android.text.InputType
import com.nihilshell.launcher.R
import com.nihilshell.launcher.core.WebAddress
import com.nihilshell.launcher.core.WebEntry

object WebDialog {
    /** [onDone] comes when it is left without saving. */
    fun show(
        context: Context,
        web: WebEntry?,
        address: String = web?.url.orEmpty(),
        name: String = web?.label.orEmpty(),
        onDone: () -> Unit = {},
        onSave: (WebEntry) -> Unit,
    ) {
        val sheet = Sheet(context, context.getString(if (web == null) R.string.web_add else R.string.web_edit))
        val addressField = sheet.field(address, context.getString(R.string.deck_add_web_hint), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        val nameField = sheet.field(name, context.getString(R.string.web_name_hint), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        var saved = false
        sheet.show(context.getString(R.string.save), onDismiss = { if (!saved) onDone() }) {
            val url = WebAddress.normalize(addressField.text.toString())
            if (url == null) {
                sheet.wrong(context.getString(R.string.web_invalid))
                addressField.requestFocus()
                false
            } else {
                saved = true
                onSave(WebEntry(url, nameField.text.toString()))
                true
            }
        }
    }
}
