package com.nihilshell.launcher

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowInsets
import android.widget.FrameLayout
import com.nihilshell.launcher.core.Prefs
import com.nihilshell.launcher.core.WebAddress
import com.nihilshell.launcher.ui.Notice
import com.nihilshell.launcher.ui.WRAP
import com.nihilshell.launcher.ui.WebDialog
import com.nihilshell.launcher.ui.dp
import com.nihilshell.launcher.ui.lp

class WebShareActivity : Activity() {
    private val main = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val notice = Notice(this)
        val root = FrameLayout(this)
        root.addView(notice, lp(WRAP, WRAP, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        setContentView(root)
        root.setOnApplyWindowInsetsListener { _, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            (notice.layoutParams as FrameLayout.LayoutParams).bottomMargin = bars.bottom + dp(28)
            insets
        }
        val text = intent?.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        val url = WebAddress.find(text) ?: WebAddress.normalize(text)
        if (url == null) {
            notice.show(getString(R.string.deck_no_url), wrong = true)
            main.postDelayed({ finish() }, 1800)
            return
        }
        val title = intent?.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty().trim().take(40)
        WebDialog.show(this, null, address = url, name = title, onDone = { finish() }) { web ->
            Prefs.get(this).saveWeb(web)
            notice.show(getString(R.string.web_added, web.label))
            main.postDelayed({ finish() }, 1600)
        }
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
