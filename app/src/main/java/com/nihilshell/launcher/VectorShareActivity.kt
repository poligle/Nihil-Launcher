package com.nihilshell.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowInsets
import android.widget.FrameLayout
import com.nihilshell.launcher.deck.DeckStore
import com.nihilshell.launcher.deck.Vector
import com.nihilshell.launcher.ui.Notice
import com.nihilshell.launcher.ui.WRAP
import com.nihilshell.launcher.ui.dp
import com.nihilshell.launcher.ui.lp

class VectorShareActivity : Activity() {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var notice: Notice

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        notice = Notice(this)
        val root = FrameLayout(this)
        root.addView(notice, lp(WRAP, WRAP, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        setContentView(root)
        root.setOnApplyWindowInsetsListener { _, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            (notice.layoutParams as FrameLayout.LayoutParams).bottomMargin = bars.bottom + dp(28)
            insets
        }
        val computer = DeckStore.get(this).computer
        if (computer == null) {
            startActivity(Intent(this, DeckActivity::class.java))
            finish()
            return
        }
        val payload = shared(intent)
        if (payload == null) {
            notice.show(getString(R.string.vector_nothing), wrong = true)
            main.postDelayed({ finish() }, 1800)
            return
        }
        // Any app can start this, not only the share sheet: nothing goes without a yes.
        val label = payload.label.trim().let { if (it.length > 60) it.take(59).trimEnd() + "…" else it }
        var confirmed = false
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setMessage(if (label.isEmpty()) getString(R.string.vector_send_it, computer.name) else getString(R.string.vector_send_confirm, label, computer.name))
            .setPositiveButton(R.string.vector_send) { _, _ ->
                confirmed = true
                send(payload)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .setOnDismissListener { if (!confirmed) finish() }
            .show()
    }

    private fun send(payload: Vector.Payload) {
        Vector.start(this)
        Vector.send(this, payload, slow = { if (!isDestroyed) notice.show(getString(R.string.vector_slow)) }) { outcome, computer ->
            if (isDestroyed || isFinishing) return@send false
            if (outcome == Vector.Outcome.SENT && Vector.notifies(this)) {
                finish()
            } else {
                notice.show(Vector.say(this, outcome, computer), wrong = outcome != Vector.Outcome.SENT)
                main.postDelayed({ finish() }, 1800)
            }
            true
        }
    }

    private fun shared(intent: Intent?): Vector.Payload? {
        val sent = intent ?: return null
        if (sent.action != Intent.ACTION_SEND) return null
        stream(sent)?.let { return Vector.payload(this, it) }
        val text = sent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty()
        return if (text.isBlank()) null else Vector.text(text)
    }

    @Suppress("DEPRECATION")
    private fun stream(intent: Intent): Uri? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
