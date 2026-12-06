package com.aigaming.agent

import org.json.JSONArray
import org.json.JSONObject

const val ARENA_PKG = "builtin.arena"

enum class Skill(val guide: String) {
    BEGINNER("Play like a complete beginner: slow, simple and safe."),
    CASUAL("Play casually: simple decisions, occasional mistakes."),
    INTERMEDIATE("Play at an intermediate level: solid basics, some tactics."),
    ADVANCED("Play at an advanced level: good tactics and timing."),
    PROFESSIONAL("Play like a professional: precise timing, smart positioning, exploit weaknesses, keep the tempo."),
    ELITE("Play like an elite competitor: near-perfect decisions and execution."),
    MASTER("Play like the best player in the world: flawless and efficient.")
}

enum class Personality(val guide: String) {
    AGGRESSIVE("Style: aggressive, take the initiative and attack."),
    DEFENSIVE("Style: defensive, protect and counter."),
    BALANCED("Style: balanced between attack and defense."),
    TACTICAL("Style: tactical and patient, plan before acting."),
    ADAPTIVE("Style: adaptive, react to what the opponent does."),
    CREATIVE("Style: creative, try unexpected options.")
}

data class GameProfile(
    val pkg: String, val aiName: String = "AI Agent", val skill: Skill = Skill.PROFESSIONAL,
    val personality: Personality = Personality.BALANCED, val instructions: String = ""
)

data class NStroke(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val startMs: Long, val durMs: Long)
data class Plan(val thought: String, val state: String, val strokes: List<NStroke>, val waitMs: Long)
data class ChatMsg(val id: Long, val user: Boolean, val text: String)
data class ChatIntent(
    val stop: Boolean = false, val pause: Boolean = false, val resume: Boolean = false, val ask: Boolean = false,
    val skill: Skill? = null, val personality: Personality? = null
)

object PlanParser {
    private fun c(v: Double) = v.coerceIn(0.0, 1.0).toFloat()
    fun parse(raw: String): Plan {
        val a = raw.indexOf('{'); val b = raw.lastIndexOf('}')
        require(a in 0 until b) { "No JSON in model reply" }
        val o = JSONObject(raw.substring(a, b + 1))
        val arr = o.optJSONArray("strokes") ?: JSONArray()
        val list = ArrayList<NStroke>()
        for (i in 0 until minOf(arr.length(), 5)) {
            val j = arr.optJSONObject(i) ?: continue
            val x1 = j.optDouble("x1", Double.NaN); val y1 = j.optDouble("y1", Double.NaN)
            if (x1.isNaN() || y1.isNaN()) continue
            val x2 = j.optDouble("x2", x1); val y2 = j.optDouble("y2", y1)
            list.add(NStroke(c(x1), c(y1), c(x2), c(y2), j.optLong("start", 0).coerceIn(0, 3500), j.optLong("dur", 60).coerceIn(20, 3500)))
        }
        return Plan(o.optString("thought", ""), o.optString("state", "unknown"), list, o.optLong("wait", 300).coerceIn(50, 2000))
    }
}

object CommandParser {
    private fun has(t: String, vararg k: String) = k.any { t.contains(it) }
    private val pro = Regex("\\bpro\\b")
    fun parse(raw: String): ChatIntent {
        val t = raw.lowercase().trim()
        val negStop = has(t, "don't stop", "dont stop", "do not stop", "لا تتوقف", "لاتتوقف", "n'arrête pas")
        val skill = when {
            has(t, "master", "ماستر") -> Skill.MASTER
            has(t, "elite", "نخبة") -> Skill.ELITE
            has(t, "professional", "محترف", "احتراف") || pro.containsMatchIn(t) -> Skill.PROFESSIONAL
            has(t, "advanced", "متقدم") -> Skill.ADVANCED
            has(t, "intermediate", "متوسط") -> Skill.INTERMEDIATE
            has(t, "casual") -> Skill.CASUAL
            has(t, "beginner", "مبتدئ", "سهل", "easy") -> Skill.BEGINNER
            else -> null
        }
        val pers = when {
            has(t, "aggress", "هجوم", "attaque") -> Personality.AGGRESSIVE
            has(t, "defens", "دفاع", "défens") -> Personality.DEFENSIVE
            has(t, "balanced", "متوازن") -> Personality.BALANCED
            has(t, "tactic", "تكتيك") -> Personality.TACTICAL
            has(t, "creative", "إبداع", "ابداع") -> Personality.CREATIVE
            else -> null
        }
        return ChatIntent(
            stop = !negStop && has(t, "stop", "توقف", "أوقف", "اوقف", "arrête", "arrete", "كفى"),
            pause = has(t, "pause", "مؤقت"),
            resume = has(t, "resume", "continue", "أكمل", "اكمل", "استأنف", "استانف", "reprend"),
            ask = t.endsWith("?") || t.endsWith("؟") || has(t, "analy", "حلل", "ماذا ترى", "what do you see", "explain", "اشرح"),
            skill = skill, personality = pers
        )
    }
}
