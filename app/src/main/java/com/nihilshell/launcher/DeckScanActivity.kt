package com.nihilshell.launcher

import android.Manifest
import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.SessionConfiguration
import android.hardware.display.DisplayManager
import android.media.ImageReader
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.provider.Settings
import android.util.Size
import android.view.Gravity
import android.view.KeyEvent
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.nihilshell.launcher.core.Fit
import com.nihilshell.launcher.core.QrDecoder
import com.nihilshell.launcher.deck.BleLink
import com.nihilshell.launcher.deck.DeckClient
import com.nihilshell.launcher.deck.DeckStore
import com.nihilshell.launcher.deck.Vector
import com.nihilshell.launcher.ui.KeyButton
import com.nihilshell.launcher.ui.MATCH
import com.nihilshell.launcher.ui.Nihil
import com.nihilshell.launcher.ui.Status
import com.nihilshell.launcher.ui.WRAP
import com.nihilshell.launcher.ui.dp
import com.nihilshell.launcher.ui.escape
import com.nihilshell.launcher.ui.llp
import com.nihilshell.launcher.ui.lp
import com.nihilshell.launcher.ui.mono
import com.nihilshell.launcher.ui.rounded
import com.nihilshell.launcher.ui.text
import org.json.JSONObject
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class DeckScanActivity : Activity() {
    private lateinit var texture: TextureView
    private lateinit var root: FrameLayout
    private lateinit var finder: FrameLayout
    private lateinit var column: ScrollView
    private lateinit var stack: LinearLayout
    private lateinit var top: LinearLayout
    private lateinit var bottom: LinearLayout
    private lateinit var status: Status
    private var camera: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var reader: ImageReader? = null
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var size = Size(1280, 720)
    private var sensor = 90
    private val reading = AtomicBoolean(false)
    private var luminance = ByteArray(0)
    private val worker = Executors.newSingleThreadExecutor()

    @Volatile
    private var done = false

    private var waiting: DeckClient.Invitation? = null
    private var asked = false
    private lateinit var allow: KeyButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        asked = savedInstanceState?.getBoolean(ASKED) == true
        @Suppress("DEPRECATION")
        window.setDecorFitsSystemWindows(false)
        window.isNavigationBarContrastEnforced = false
        root = FrameLayout(this).apply { setBackgroundColor(Nihil.VOID) }
        finder = FrameLayout(this)
        texture = TextureView(this)
        finder.addView(texture, lp(MATCH, MATCH))
        val square = dp(248)
        finder.addView(View(this).apply { background = rounded(0, dp(Nihil.Radius.DRAWER), dp(2), Nihil.INK) }, lp(square, square, Gravity.CENTER))
        root.addView(finder, lp(MATCH, MATCH))
        texture.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                if (thread != null) open()
            }

            override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = fit()

            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture) = true

            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
        }

        top = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Nihil.VOID)
            setPadding(dp(Nihil.Space.DRAWER_PADDING), dp(20), dp(Nihil.Space.DRAWER_PADDING), dp(20))
            addView(text(getString(R.string.deck_pair_title), Nihil.Text.HEADING, Nihil.INK).apply { isAccessibilityHeading = true })
            addView(text(getString(R.string.deck_scan_hint), Nihil.Text.SMALL, Nihil.DIM).apply { setLineSpacing(dp(2f), 1f) },
                llp(MATCH, WRAP).apply { topMargin = dp(6) })
        }
        bottom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(Nihil.VOID)
            setPadding(dp(24), dp(16), dp(24), dp(20))
        }
        status = Status(this, color = Nihil.DIM).apply {
            gravity = Gravity.CENTER
            busy(getString(R.string.deck_scan_waiting))
        }
        bottom.addView(status, llp(WRAP, WRAP))
        allow = KeyButton(this, getString(R.string.deck_camera_allow), accent = true).apply {
            visibility = View.GONE
            setOnClickListener { allowCamera() }
        }
        bottom.addView(allow, llp(WRAP, WRAP).apply { topMargin = dp(14) })
        val keys = KeyRow(this)
        keys.addView(KeyButton(this, getString(R.string.deck_paste)).apply { setOnClickListener { paste() } })
        keys.addView(KeyButton(this, getString(R.string.cancel)).apply { setOnClickListener { finish() } }, llp(WRAP, WRAP))
        bottom.addView(keys, llp(WRAP, WRAP).apply { topMargin = dp(14) })
        // Turned, top and bottom go in a column that scrolls when they need more than its height.
        stack = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(View(this@DeckScanActivity), llp(MATCH, 0, 1f))
        }
        column = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Nihil.VOID)
            addView(stack, lp(MATCH, WRAP))
        }
        root.addView(column)
        place()
        root.setOnApplyWindowInsetsListener { _, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            val side = dp(Nihil.Space.DRAWER_PADDING)
            // Turned, the text and keys are a column at the start, and the camera has the rest.
            val wide = wide()
            val rtl = root.layoutDirection == View.LAYOUT_DIRECTION_RTL
            val left = if (wide && rtl) 0 else bars.left
            val right = if (wide && !rtl) 0 else bars.right
            top.setPadding(side + left, dp(20) + bars.top, side + right, dp(20))
            bottom.setPadding(side + left, dp(16), side + right, dp(20) + bars.bottom)
            insets
        }
        setContentView(root)
    }

    private fun wide(): Boolean = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    private fun place() {
        (top.parent as? ViewGroup)?.removeView(top)
        (bottom.parent as? ViewGroup)?.removeView(bottom)
        if (wide()) {
            val screen = dp(resources.configuration.screenWidthDp)
            val width = (screen * 45 / 100).coerceIn(minOf(dp(300), screen * 6 / 10), dp(360))
            stack.addView(top, 0, llp(MATCH, WRAP))
            stack.addView(bottom, llp(MATCH, WRAP))
            column.layoutParams = lp(width, MATCH, Gravity.START)
            column.visibility = View.VISIBLE
            finder.layoutParams = lp(MATCH, MATCH).apply { marginStart = width }
        } else {
            column.visibility = View.GONE
            root.addView(top, lp(MATCH, WRAP, Gravity.TOP))
            root.addView(bottom, lp(MATCH, WRAP, Gravity.BOTTOM))
            finder.layoutParams = lp(MATCH, MATCH)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        place()
        window.decorView.requestApplyInsets()
        texture.post { fit() }
    }

    // From one side to the other the size stays and nothing else says the screen turned.
    private val turned = object : DisplayManager.DisplayListener {
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == display?.displayId) fit()
        }

        override fun onDisplayAdded(displayId: Int) = Unit

        override fun onDisplayRemoved(displayId: Int) = Unit
    }

    override fun onResume() {
        super.onResume()
        getSystemService(DisplayManager::class.java)?.registerDisplayListener(turned, Handler(Looper.getMainLooper()))
        // Paired while this screen was being made again: the deck has it.
        if (!done && DeckStore.get(this).computer != null) {
            finish()
            return
        }
        when {
            checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED -> {
                if (allow.visibility == View.VISIBLE) status.busy(getString(R.string.deck_scan_waiting))
                allow.visibility = View.GONE
                start()
            }
            !asked -> {
                asked = true
                requestPermissions(arrayOf(Manifest.permission.CAMERA), CAMERA_REQUEST)
            }
            else -> denied()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(ASKED, asked)
    }

    private fun denied() {
        if (done) return
        say(getString(R.string.deck_camera_denied))
        allow.visibility = View.VISIBLE
    }

    /** Android asks again while it still may; after that, only NIHIL's page in its settings can allow the camera. */
    private fun allowCamera() {
        if (shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), CAMERA_REQUEST)
        } else {
            runCatching { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))) }
        }
    }

    override fun onPause() {
        getSystemService(DisplayManager::class.java)?.unregisterDisplayListener(turned)
        stop()
        super.onPause()
    }

    override fun onDestroy() {
        worker.shutdown()       // a pairing on its way still ends, and is kept
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == BLUETOOTH_REQUEST) {
            waiting?.let {
                waiting = null
                pair(it)
            }
            return
        }
        if (requestCode != CAMERA_REQUEST) return
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            allow.visibility = View.GONE
            status.busy(getString(R.string.deck_scan_waiting))
            start()
        } else {
            denied()
        }
    }

    private fun start() {
        if (done || thread != null) return
        thread = HandlerThread("deck-camera").also { it.start() }
        handler = Handler(thread!!.looper)
        if (texture.isAvailable) open()
    }

    private fun open() {
        val manager = getSystemService(CameraManager::class.java) ?: return say(getString(R.string.deck_camera_none))
        val cameraHandler = handler ?: return
        // Which camera and its sizes are calls to the camera service: on the camera's thread, not the screen's.
        cameraHandler.post {
            val id = runCatching {
                manager.cameraIdList.firstOrNull {
                    manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                } ?: manager.cameraIdList.firstOrNull()
            }.getOrNull()
            val traits = id?.let { runCatching { manager.getCameraCharacteristics(it) }.getOrNull() }
            val sizes = traits?.let {
                runCatching { it.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)?.getOutputSizes(ImageFormat.YUV_420_888) }.getOrNull()
            }.orEmpty()
            val turn = traits?.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
            runOnUiThread {
                if (handler !== cameraHandler || isDestroyed) return@runOnUiThread
                sensor = turn
                if (id == null) say(getString(R.string.deck_camera_none)) else open(manager, id, sizes)
            }
        }
    }

    private fun open(manager: CameraManager, id: String, sizes: Array<out Size>) {
        size = sizes.filter { it.width <= 1920 && it.height <= 1080 }.maxByOrNull { it.width * it.height } ?: sizes.firstOrNull() ?: size
        val images = ImageReader.newInstance(size.width, size.height, ImageFormat.YUV_420_888, 2)
        images.setOnImageAvailableListener({ frame(it) }, handler)
        reader = images
        fit()
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return
        runCatching {
            manager.openCamera(id, object : CameraDevice.StateCallback() {
                override fun onOpened(device: CameraDevice) {
                    camera = device
                    preview(device, images)
                }

                override fun onDisconnected(device: CameraDevice) = device.close()

                override fun onError(device: CameraDevice, error: Int) {
                    device.close()
                    runOnUiThread { say(getString(R.string.deck_camera_none)) }
                }
            }, handler)
        }.onFailure { say(getString(R.string.deck_camera_none)) }
    }

    private fun preview(device: CameraDevice, images: ImageReader) {
        val surfaceTexture = texture.surfaceTexture ?: return
        surfaceTexture.setDefaultBufferSize(size.width, size.height)
        val surface = Surface(surfaceTexture)
        val callbacks = handler ?: return
        val executor = Executor { callbacks.post(it) }
        val outputs = listOf(OutputConfiguration(surface), OutputConfiguration(images.surface))
        runCatching {
            device.createCaptureSession(SessionConfiguration(SessionConfiguration.SESSION_REGULAR, outputs, executor,
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(configured: CameraCaptureSession) {
                        session = configured
                        val request = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                            addTarget(surface)
                            addTarget(images.surface)
                            set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                        }
                        runCatching { configured.setRepeatingRequest(request.build(), null, callbacks) }
                    }

                    override fun onConfigureFailed(failed: CameraCaptureSession) {
                        runOnUiThread { say(getString(R.string.deck_camera_none)) }
                    }
                }))
        }
    }

    /** The camera upright whichever way the screen is turned, filling the view without stretching. */
    private fun fit() {
        val w = texture.width.toFloat()
        val h = texture.height.toFloat()
        if (w == 0f || h == 0f) return
        val turn = Fit.preview(w, h, size.width, size.height, sensor, display?.rotation ?: Surface.ROTATION_0)
        val matrix = Matrix()
        matrix.setScale(turn.scaleX, turn.scaleY, w / 2, h / 2)
        matrix.postRotate(turn.degrees, w / 2, h / 2)
        matrix.postScale(turn.cover, turn.cover, w / 2, h / 2)
        texture.setTransform(matrix)
    }

    private fun frame(images: ImageReader) {
        val image = runCatching { images.acquireLatestImage() }.getOrNull() ?: return
        if (done || !reading.compareAndSet(false, true)) {
            image.close()
            return
        }
        val w = image.width
        val h = image.height
        val plane = image.planes[0]
        val buffer = plane.buffer
        // One frame is read at a time (reading): its buffer serves the next.
        if (luminance.size != w * h) luminance = ByteArray(w * h)
        val lum = luminance
        runCatching {
            for (y in 0 until h) {
                buffer.position(y * plane.rowStride)
                buffer.get(lum, y * w, w)
            }
        }
        image.close()
        worker.execute {
            val text = runCatching { QrDecoder.decode(lum, w, h) }.getOrNull()
            reading.set(false)
            if (text != null && !done) runOnUiThread { if (!isDestroyed) found(text) }
        }
    }

    private fun stop() {
        runCatching { session?.close() }
        runCatching { camera?.close() }
        runCatching { reader?.close() }
        thread?.quitSafely()
        session = null
        camera = null
        reader = null
        thread = null
        handler = null
    }

    /** Without the camera: the invitation `nihil-deck pair` prints under its QR, copied here as text. */
    private fun paste() {
        if (done) return
        val clip = getSystemService(ClipboardManager::class.java)?.primaryClip?.takeIf { it.itemCount > 0 }
        val text = clip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
        if (DeckClient.Invitation.parse(text) == null) say(getString(R.string.deck_not_invitation)) else found(text)
    }

    private fun found(text: String) {
        val invitation = DeckClient.Invitation.parse(text)
        if (invitation == null) {
            say(getString(R.string.deck_not_qr))
            return
        }
        done = true
        stop()
        // The computer is on Bluetooth too: Android asks once for nearby devices, then the pairing goes on.
        val store = DeckStore.get(this)
        if (invitation.psm != null && !store.askedBluetooth && !BleLink.allowed(this)) {
            store.askedBluetooth = true
            waiting = invitation
            requestPermissions(BleLink.PERMISSIONS, BLUETOOTH_REQUEST)
            return
        }
        pair(invitation)
    }

    private fun pair(invitation: DeckClient.Invitation) {
        status.busy(getString(R.string.deck_pairing, invitation.name))
        val device = Settings.Global.getString(contentResolver, Settings.Global.DEVICE_NAME)?.takeIf { it.isNotBlank() }
            ?: android.os.Build.MODEL
        val app = applicationContext
        worker.execute {
            val result = DeckClient.pair(invitation, device)
            // The computer has the phone now: kept even if this screen is gone.
            if (result is DeckClient.Pairing.Paired) {
                val before = DeckStore.get(app).paired(result.computer, result.token)
                Vector.start(app)
                before?.let { (computer, token) ->
                    Thread({ DeckClient(computer, token).call("POST", "/v1/unpair", JSONObject()) }, "deck-unpair").start()
                }
            }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                when (result) {
                    is DeckClient.Pairing.Paired -> {
                        val deck = Intent(this, DeckActivity::class.java)
                            .putExtra(DeckActivity.EXTRA_PAIRED, true)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        startActivity(deck)
                        finish()
                    }
                    is DeckClient.Pairing.Failed -> {
                        say(getString(when (result.reason) {
                            "wrong" -> R.string.deck_error_wrong
                            "declined" -> R.string.deck_error_declined
                            "wait" -> R.string.deck_error_wait
                            else -> R.string.deck_error_unreachable
                        }, invitation.name))
                        done = false
                        start()
                    }
                }
            }
        }
    }

    private fun say(message: String) = status.wrong(message)

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = escape(event) { finish() } || super.onKeyDown(keyCode, event)

    /** Keys side by side, or one under the other when they don't fit across. */
    private class KeyRow(context: Context) : LinearLayout(context) {
        private val gap = context.dp(8)

        init {
            gravity = Gravity.CENTER
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val free = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
            var across = 0
            for (i in 0 until childCount) {
                val key = getChildAt(i)
                if (key.visibility == GONE) continue
                key.measure(free, free)
                across += key.measuredWidth + if (across > 0) gap else 0
            }
            val fits = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED || across <= MeasureSpec.getSize(widthMeasureSpec)
            val way = if (fits) HORIZONTAL else VERTICAL
            if (orientation != way) orientation = way
            for (i in 1 until childCount) (getChildAt(i).layoutParams as LayoutParams).apply {
                marginStart = if (fits) gap else 0
                topMargin = if (fits) 0 else gap
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }
    }

    private companion object {
        const val CAMERA_REQUEST = 4
        const val BLUETOOTH_REQUEST = 5
        const val ASKED = "asked"
    }
}
