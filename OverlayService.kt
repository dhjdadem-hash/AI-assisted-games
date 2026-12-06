package com.aigaming.agent

import android.Manifest
import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.InputType
import android.util.Base64
import android.util.DisplayMetrics
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.abs

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private var root: FrameLayout? = null
    private lateinit var bubble: FrameLayout
    private lateinit var ring: View
    private lateinit var panel: LinearLayout
    private lateinit var titleTv: TextView
    private lateinit var subTv: TextView
    private lateinit var dot: View
    private lateinit var chatBox: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var params: WindowManager.LayoutParams
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var lastId = 0L
    private var prevState = RunState.IDLE
    private var sr: SpeechRecognizer? = null

    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var vd: VirtualDisplay? = null
    private var capW = 0
    private var capH = 0

    private val pulse = ValueAnimator.ofFloat(1f, 1.4f).apply {
        duration = 900; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE
        addUpdateListener { val v = it.animatedValue as Float; ring.scaleX = v; ring.scaleY = v; ring.alpha = 1.6f - v }
    }

    override fun attachBaseContext(base: Context) { super.attachBaseContext(Lang.wrap(base)) }
    override fun onBind(i: Intent?): IBinder? = null
    private fun Int.dp() = (this * resources.displayMetrics.density).toInt()

    override fun onCreate() {
        super.onCreate()
        AgentRuntime.init(this)
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        @Suppress("DEPRECATION")
        val data = i?.getParcelableExtra<Intent>("data")
        val code = i?.getIntExtra("code", 0) ?: 0
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("agent", getString(R.string.app_name), NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "agent").setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.notif_text)).setSmallIcon(android.R.drawable.ic_media_play).build()
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            else startForeground(1, n)
            if (data == null) { stopSelf(); return START_NOT_STICKY }
            setupProjection(code, data)
        } catch (e: Exception) { stopSelf(); return START_NOT_STICKY }
        AgentRuntime.setGame(i?.getStringExtra("name") ?: "", i?.getStringExtra("pkg") ?: "")
        if (root == null) build()
        AgentRuntime.say(getString(R.string.ov_welcome))
        return START_NOT_STICKY
    }

    private fun setupProjection(code: Int, data: Intent) {
        val mpm = getSystemService(MediaProjectionManager::class.java)
        projection?.stop()
        val proj = mpm.getMediaProjection(code, data)
        proj.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { AgentRuntime.frames = null; AgentRuntime.stop() }
        }, Handler(Looper.getMainLooper()))
        projection = proj
        vd?.release(); vd = null; reader?.close(); reader = null; capW = 0; capH = 0
        AgentRuntime.frames = object : FrameSource { override suspend fun capture(): Frame? = grab() }
    }

    private suspend fun grab(): Frame? = withContext(Dispatchers.Default) {
        val proj = projection ?: return@withContext null
        val dm = DisplayMetrics()
        getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(dm)
        val w = dm.widthPixels; val h = dm.heightPixels
        if (vd == null || w != capW || h != capH) {
            reader?.close()
            val r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
            reader = r
            if (vd == null) vd = proj.createVirtualDisplay("agent", w, h, dm.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, null)
            else { vd?.resize(w, h, dm.densityDpi); vd?.surface = r.surface }
            capW = w; capH = h
            delay(300)
        }
        var im: android.media.Image? = null
        var tries = 0
        while (im == null && tries < 25) {
            im = reader?.acquireLatestImage()
            if (im == null) { delay(80); tries++ }
        }
        val image = im ?: return@withContext null
        val iw = image.width; val ih = image.height
        val plane = image.planes[0]
        val pad = plane.rowStride - plane.pixelStride * iw
        val tmp = Bitmap.createBitmap(iw + pad / plane.pixelStride, ih, Bitmap.Config.ARGB_8888)
        tmp.copyPixelsFromBuffer(plane.buffer)
        image.close()
        val full = Bitmap.createBitmap(tmp, 0, 0, iw, ih)
        val scale = 800f / maxOf(iw, ih)
        val small = Bitmap.createScaledBitmap(full, (iw * scale).toInt(), (ih * scale).toInt(), true)
        val out = ByteArrayOutputStream()
        small.compress(Bitmap.CompressFormat.JPEG, 70, out)
        tmp.recycle(); full.recycle(); small.recycle()
        Frame(Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP), iw, ih)
    }

    private fun rr(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = radius.dp().toFloat() }

    private fun iconBtn(kind: String, bg: Int, size: Int, onClick: () -> Unit): FrameLayout = FrameLayout(this).apply {
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(bg) }
        addView(GlyphView(context, kind), FrameLayout.LayoutParams(size.dp(), size.dp()))
        layoutParams = LinearLayout.LayoutParams(size.dp(), size.dp()).apply { marginEnd = 6.dp() }
        setOnClickListener { onClick() }
    }

    private fun addBubble(m: ChatMsg) {
        val tv = TextView(this).apply {
            text = m.text; textSize = 13f; setTextColor(Color.WHITE); maxWidth = 250.dp()
            setPadding(10.dp(), 7.dp(), 10.dp(), 7.dp())
            background = rr(if (m.user) 0x662BE4FF else 0x33FFFFFF, 14)
        }
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = if (m.user) Gravity.END else Gravity.START; setMargins(0, 3.dp(), 0, 3.dp())
        }
        chatBox.addView(tv, lp)
        if (chatBox.childCount > 120) chatBox.removeViewAt(0)
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun refreshHeader() {
        val p = AgentRuntime.profile
        val st = AgentRuntime.state.value
        titleTv.text = AgentRuntime.gameName
        val stRes = when (st) { RunState.RUNNING -> R.string.ov_running; RunState.PAUSED -> R.string.ov_paused; else -> R.string.ov_idle }
        subTv.text = "${p.aiName}  \u00B7  ${getString(p.skill.labelRes())}  \u00B7  ${getString(stRes)}"
        (dot.background as GradientDrawable).setColor(when (st) {
            RunState.RUNNING -> 0xFF35E0A1.toInt(); RunState.PAUSED -> 0xFFFFC857.toInt(); else -> 0xFF6B7280.toInt() })
        if (st == RunState.RUNNING) { ring.visibility = View.VISIBLE; if (!pulse.isStarted) pulse.start() }
        else { pulse.cancel(); ring.visibility = View.INVISIBLE; ring.scaleX = 1f; ring.scaleY = 1f }
    }

    private fun build() {
        val r = FrameLayout(this)
        root = r
        ring = View(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.TRANSPARENT); setStroke(2.dp(), 0xAA2BE4FF.toInt()) }
            visibility = View.INVISIBLE
        }
        val core = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF2BE4FF.toInt(), 0xFF7B5CFF.toInt()))
                .apply { shape = GradientDrawable.OVAL }
            addView(GlyphView(context, "spark", 0xFF060913.toInt()), FrameLayout.LayoutParams(-1, -1))
        }
        bubble = FrameLayout(this).apply {
            addView(ring, FrameLayout.LayoutParams(54.dp(), 54.dp(), Gravity.CENTER))
            addView(core, FrameLayout.LayoutParams(50.dp(), 50.dp(), Gravity.CENTER))
        }
        dot = View(this).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFF6B7280.toInt()) } }
        titleTv = TextView(this).apply { setTextColor(Color.WHITE); textSize = 15f; setTypeface(typeface, android.graphics.Typeface.BOLD); maxLines = 1 }
        subTv = TextView(this).apply { setTextColor(0x99FFFFFF.toInt()); textSize = 11f; maxLines = 1 }
        val titles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; addView(titleTv); addView(subTv) }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(dot, LinearLayout.LayoutParams(10.dp(), 10.dp()).apply { marginEnd = 10.dp() })
            addView(titles, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(iconBtn("min", 0x22FFFFFF, 32) { setExpanded(false) })
        }
        chatBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(8.dp(), 6.dp(), 8.dp(), 6.dp()) }
        scroll = ScrollView(this).apply { background = rr(0x33000000, 14); addView(chatBox) }
        val input = EditText(this).apply {
            hint = getString(R.string.ov_hint); setHintTextColor(0x88FFFFFF.toInt()); setTextColor(Color.WHITE); textSize = 13f
            background = rr(0x22FFFFFF, 14); setPadding(12.dp(), 8.dp(), 12.dp(), 8.dp())
            inputType = InputType.TYPE_CLASS_TEXT; maxLines = 3; imeOptions = EditorInfo.IME_ACTION_SEND
        }
        fun send() { val t = input.text.toString().trim(); if (t.isNotEmpty()) { input.setText(""); AgentRuntime.userMessage(t) } }
        input.setOnEditorActionListener { _, a, _ -> if (a == EditorInfo.IME_ACTION_SEND) { send(); true } else false }
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(iconBtn("play", 0xFF1F8F6B.toInt(), 40) {
                if (AgentRuntime.state.value == RunState.PAUSED) AgentRuntime.resume() else AgentRuntime.start() })
            addView(iconBtn("pause", 0x33FFFFFF, 40) { AgentRuntime.pause() })
            addView(iconBtn("stop", 0x33FFFFFF, 40) { AgentRuntime.stop() })
            addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
            addView(TextView(context).apply {
                text = getString(R.string.ov_emergency); setTextColor(Color.WHITE); textSize = 12f
                setTypeface(typeface, android.graphics.Typeface.BOLD); background = rr(0xCCD50000.toInt(), 16)
                setPadding(14.dp(), 9.dp(), 14.dp(), 9.dp()); setOnClickListener { AgentRuntime.emergencyStop() }
            })
        }
        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(input, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = 6.dp() })
            addView(iconBtn("mic", 0x33FFFFFF, 38) { startVoice() })
            addView(iconBtn("send", 0xFF2B7BFF.toInt(), 38) { send() })
        }
        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE; setPadding(14.dp(), 12.dp(), 14.dp(), 12.dp())
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xF2141C3A.toInt(), 0xF20A0F20.toInt())).apply {
                cornerRadius = 24.dp().toFloat(); setStroke(1.dp(), 0x662BE4FF) }
            addView(head)
            addView(scroll, LinearLayout.LayoutParams(-1, 190.dp()).apply { topMargin = 10.dp(); bottomMargin = 10.dp() })
            addView(controls)
            addView(inputRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 10.dp() })
        }
        r.addView(bubble, FrameLayout.LayoutParams(64.dp(), 64.dp()))
        r.addView(panel, FrameLayout.LayoutParams(minOf(340.dp(), resources.displayMetrics.widthPixels - 24.dp()), -2))
        params = WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START; x = 12.dp(); y = 140.dp() }
        val drag = object : View.OnTouchListener {
            var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = params.x; oy = params.y; moved = false }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (e.rawX - sx).toInt(); val dy = (e.rawY - sy).toInt()
                        if (abs(dx) > 10 || abs(dy) > 10) moved = true
                        params.x = ox + dx; params.y = oy + dy; wm.updateViewLayout(r, params)
                    }
                    MotionEvent.ACTION_UP -> if (!moved && v === bubble) setExpanded(true)
                }
                return true
            }
        }
        bubble.setOnTouchListener(drag)
        head.setOnTouchListener(drag)
        wm.addView(r, params)
        refreshHeader()
        scope.launch { AgentRuntime.chat.collect { list ->
            list.filter { it.id > lastId }.forEach { addBubble(it); lastId = it.id }
            refreshHeader()
        } }
        scope.launch { AgentRuntime.state.collect { s ->
            if (prevState == RunState.IDLE && s == RunState.RUNNING) setExpanded(false)
            prevState = s; refreshHeader()
        } }
    }

    private fun setExpanded(on: Boolean) {
        val r = root ?: return
        panel.visibility = if (on) View.VISIBLE else View.GONE
        bubble.visibility = if (on) View.GONE else View.VISIBLE
        params.flags = if (on) WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        wm.updateViewLayout(r, params)
        if (on) scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun startVoice() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            AgentRuntime.say(getString(R.string.ov_mic_perm)); return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { AgentRuntime.say(getString(R.string.ov_no_speech)); return }
        sr?.destroy()
        val s = SpeechRecognizer.createSpeechRecognizer(this)
        sr = s
        s.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) { AgentRuntime.say(getString(R.string.ov_listening)) }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(e: Int) {}
            override fun onPartialResults(b: Bundle?) {}
            override fun onEvent(t: Int, b: Bundle?) {}
            override fun onResults(b: Bundle?) {
                val t = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!t.isNullOrBlank()) AgentRuntime.userMessage(t)
            }
        })
        s.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, resources.configuration.locales[0].toLanguageTag()))
    }

    override fun onDestroy() {
        scope.cancel(); pulse.cancel(); sr?.destroy()
        AgentRuntime.frames = null; AgentRuntime.stop()
        vd?.release(); reader?.close(); projection?.stop()
        root?.let { runCatching { wm.removeView(it) } }
        super.onDestroy()
    }
}
