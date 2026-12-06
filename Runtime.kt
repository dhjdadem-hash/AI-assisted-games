package com.aigaming.agent

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume

enum class RunState { IDLE, RUNNING, PAUSED }
data class Frame(val b64: String, val w: Int, val h: Int)
interface FrameSource { suspend fun capture(): Frame? }

class AgentAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() { instance = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val ev = event ?: return
        val p = ev.packageName?.toString() ?: return
        if (ev.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && p != packageName && p != "com.android.systemui") fgPkg = p
    }
    override fun onInterrupt() {}
    override fun onUnbind(intent: Intent?): Boolean { instance = null; return super.onUnbind(intent) }
    companion object {
        @Volatile var instance: AgentAccessibilityService? = null
        @Volatile var fgPkg: String = ""
    }
}

object AccessibilityInput {
    suspend fun perform(strokes: List<NStroke>, w: Int, h: Int): Boolean {
        val svc = AgentAccessibilityService.instance ?: return false
        if (strokes.isEmpty()) return true
        val b = GestureDescription.Builder()
        val maxDur = GestureDescription.getMaxGestureDuration()
        for (s in strokes.take(GestureDescription.getMaxStrokeCount())) {
            val path = Path().apply {
                moveTo(s.x1 * w, s.y1 * h)
                if (s.x2 != s.x1 || s.y2 != s.y1) lineTo(s.x2 * w, s.y2 * h)
            }
            val dur = s.durMs.coerceAtMost(maxDur - s.startMs).coerceAtLeast(1)
            b.addStroke(GestureDescription.StrokeDescription(path, s.startMs, dur))
        }
        return suspendCancellableCoroutine { c ->
            val ok = svc.dispatchGesture(b.build(), object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(g: GestureDescription?) { if (c.isActive) c.resume(true) }
                override fun onCancelled(g: GestureDescription?) { if (c.isActive) c.resume(false) }
            }, null)
            if (!ok && c.isActive) c.resume(false)
        }
    }
}

object AgentRuntime {
    private lateinit var app: Context
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var job: Job? = null
    private val ids = AtomicLong(1)
    private var startMs = 0L
    private var errs = 0
    private val recent = ArrayDeque<String>()

    val state = MutableStateFlow(RunState.IDLE)
    val chat = MutableStateFlow<List<ChatMsg>>(emptyList())
    val steps = MutableStateFlow(0)
    @Volatile var gameName = ""
    @Volatile var pkg = ""
    @Volatile var profile = GameProfile("")
    @Volatile var goal = ""
    @Volatile var frames: FrameSource? = null

    fun init(c: Context) { if (!::app.isInitialized) app = c.applicationContext }
    fun t(id: Int, vararg a: Any): String = Lang.wrap(app).getString(id, *a)
    fun say(text: String, user: Boolean = false) {
        chat.value = (chat.value + ChatMsg(ids.getAndIncrement(), user, text)).takeLast(200)
    }

    fun setGame(name: String, p: String) {
        gameName = name; pkg = p; profile = Store.loadProfile(app, p); goal = ""
    }

    private fun langName(): String = Lang.wrap(app).resources.configuration.locales[0].displayLanguage

    private fun systemPrompt(): String = """
You are an autonomous game-playing agent that controls an Android phone with touch gestures. Each turn you receive a screenshot of the phone. Understand the game and the current screen, then decide the next 1 to 4 seconds of play.
Reply with ONLY a JSON object:
{"thought":"one short sentence","state":"menu|playing|paused|finished|unknown","strokes":[{"x1":0.5,"y1":0.5,"x2":0.5,"y2":0.5,"start":0,"dur":60}],"wait":300}
Coordinates are fractions of the screenshot (0,0 is top-left, 1,1 is bottom-right). All strokes of one step run at the same time (multi-touch). start is the delay in ms before the stroke begins, dur is how long it lasts in ms. A tap has x2=x1, y2=y1 and dur about 60. To hold or steer a virtual joystick, drag from its center toward the wanted direction for the needed duration (up to 3500). At most 5 strokes. wait is the pause in ms after the step before the next screenshot.
Rules: dismiss popups and menus that block play and move toward starting or continuing the match. Ignore the small round AI bubble and the floating control panel. Never buy anything, never tap shop, ad or purchase buttons, never type passwords or grant permissions. Use state finished only when the match or level is completely over with results showing, and send no strokes then.
${profile.skill.guide}
${profile.personality.guide}
Write the thought in ${langName()}.
""".trimIndent()

    private fun userPrompt(f: Frame): String {
        val g = goal.ifBlank { "Play the game well and win." }
        val extra = if (profile.instructions.isNotBlank()) "Extra instructions: ${profile.instructions}\n" else ""
        return "Game: $gameName ($pkg). Foreground app: ${AgentAccessibilityService.fgPkg}.\nUser goal: $g\n${extra}Recent steps: ${recent.joinToString(" | ").ifBlank { "none" }}\nScreen: ${f.w}x${f.h}. Step ${steps.value + 1}."
    }

    fun start() {
        if (state.value != RunState.IDLE) return
        val cfg = Store.activeProvider(app)
        if (cfg == null) { say(t(R.string.ag_no_key)); return }
        if (AgentAccessibilityService.instance == null) { say(t(R.string.ag_no_access)); return }
        if (frames == null) { say(t(R.string.ag_no_capture)); return }
        state.value = RunState.RUNNING; steps.value = 0; errs = 0; recent.clear(); startMs = System.currentTimeMillis()
        say(t(R.string.ag_started, profile.aiName, t(profile.skill.labelRes())))
        job = scope.launch { loop() }
    }

    private suspend fun loop() {
        var bad = 0
        while (currentCoroutineContext().isActive) {
            if (state.value == RunState.PAUSED) { delay(200); continue }
            try {
                val cfg = Store.activeProvider(app) ?: throw IllegalStateException(t(R.string.ag_no_key))
                val f = frames?.capture() ?: throw IllegalStateException(t(R.string.ag_no_frame))
                val plan = withContext(Dispatchers.IO) { Brain.plan(cfg, systemPrompt(), userPrompt(f), f.b64) }
                steps.value = steps.value + 1
                bad = 0
                if (plan.thought.isNotBlank()) {
                    say(plan.thought)
                    recent.addLast(plan.thought.take(80)); if (recent.size > 4) recent.removeFirst()
                }
                if (plan.state == "finished") { stop(t(R.string.ag_finished)); break }
                AccessibilityInput.perform(plan.strokes, f.w, f.h)
                delay(plan.waitMs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errs++; bad++
                say(t(R.string.ag_error, e.message ?: e.javaClass.simpleName))
                if (bad >= 4) { stop(); break }
                delay(1500)
            }
        }
    }

    fun stop(reason: String? = null) {
        job?.cancel(); job = null
        if (state.value != RunState.IDLE) {
            Store.addSession(app, gameName, profile.skill.name, steps.value, (System.currentTimeMillis() - startMs) / 1000, errs)
            state.value = RunState.IDLE
            say(reason ?: t(R.string.ag_stopped))
        }
    }
    fun emergencyStop() = stop(t(R.string.ag_emergency))
    fun pause() { if (state.value == RunState.RUNNING) { state.value = RunState.PAUSED; say(t(R.string.ag_paused)) } }
    fun resume() { if (state.value == RunState.PAUSED) { state.value = RunState.RUNNING; say(t(R.string.ag_resumed)) } }

    private fun ask(q: String) {
        scope.launch {
            try {
                val cfg = Store.activeProvider(app) ?: throw IllegalStateException(t(R.string.ag_no_key))
                val f = frames?.capture() ?: throw IllegalStateException(t(R.string.ag_no_frame))
                say(withContext(Dispatchers.IO) { Brain.describe(cfg, q, f.b64) })
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { say(t(R.string.ag_error, e.message ?: e.javaClass.simpleName)) }
        }
    }

    fun userMessage(text: String) {
        say(text, true)
        val i = CommandParser.parse(text)
        i.skill?.let { profile = profile.copy(skill = it); Store.saveProfile(app, profile); say(t(R.string.ag_skill, t(it.labelRes()))) }
        i.personality?.let { profile = profile.copy(personality = it); Store.saveProfile(app, profile); say(t(R.string.ag_style, t(it.labelRes()))) }
        when {
            i.stop -> stop()
            i.pause -> pause()
            i.resume -> resume()
            i.ask -> ask(text)
            else -> { goal = text; if (state.value == RunState.IDLE) start() else say(t(R.string.ag_goal_updated)) }
        }
    }
}
