package com.aigaming.agent

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

data class Stats(val sessions: Int, val steps: Int, val errors: Int, val seconds: Long)
data class ProviderCfg(val id: String, val key: String, val model: String)
data class ProviderDef(val id: String, val title: String, val defaultModel: String)

val providerDefs = listOf(
    ProviderDef("openai", "OpenAI", "gpt-4o-mini"),
    ProviderDef("gemini", "Google Gemini", "gemini-2.5-flash")
)

object Store {
    private var sec: SharedPreferences? = null
    private fun p(c: Context) = c.getSharedPreferences("agent", Context.MODE_PRIVATE)

    fun lang(c: Context): String = p(c).getString("lang", "system") ?: "system"
    fun setLang(c: Context, v: String) = p(c).edit().putString("lang", v).apply()
    fun accepted(c: Context) = p(c).getBoolean("accepted", false)
    fun setAccepted(c: Context, v: Boolean) = p(c).edit().putBoolean("accepted", v).apply()

    fun loadProfile(c: Context, pkg: String): GameProfile {
        val s = p(c)
        val sk = Skill.values().firstOrNull { it.name == s.getString("$pkg.skill", null) } ?: Skill.PROFESSIONAL
        val ps = Personality.values().firstOrNull { it.name == s.getString("$pkg.pers", null) } ?: Personality.BALANCED
        return GameProfile(pkg, s.getString("$pkg.name", "AI Agent") ?: "AI Agent", sk, ps, s.getString("$pkg.ins", "") ?: "")
    }

    fun saveProfile(c: Context, g: GameProfile) = p(c).edit()
        .putString("${g.pkg}.name", g.aiName).putString("${g.pkg}.skill", g.skill.name)
        .putString("${g.pkg}.pers", g.personality.name).putString("${g.pkg}.ins", g.instructions).apply()

    fun added(c: Context): Set<String> = (p(c).getStringSet("added", emptySet()) ?: emptySet()).toSet()
    fun setAdded(c: Context, s: Set<String>) = p(c).edit().putStringSet("added", s).apply()

    fun addSession(c: Context, game: String, skill: String, steps: Int, secs: Long, errs: Int) {
        val s = p(c)
        val hist = ((s.getString("history", "") ?: "").split("\n").filter { it.isNotBlank() } +
            "$game|$skill|$steps|$secs|$errs").takeLast(30)
        s.edit().putInt("sessions", s.getInt("sessions", 0) + 1).putInt("steps", s.getInt("steps", 0) + steps)
            .putInt("errors", s.getInt("errors", 0) + errs).putLong("secs", s.getLong("secs", 0) + secs)
            .putString("history", hist.joinToString("\n")).apply()
    }

    fun stats(c: Context): Stats { val s = p(c); return Stats(s.getInt("sessions", 0), s.getInt("steps", 0), s.getInt("errors", 0), s.getLong("secs", 0)) }
    fun history(c: Context): List<String> = (p(c).getString("history", "") ?: "").split("\n").filter { it.isNotBlank() }.reversed()

    fun secure(c: Context): SharedPreferences {
        sec?.let { return it }
        val s = EncryptedSharedPreferences.create(
            c, "secure_keys", MasterKey.Builder(c).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
        sec = s
        return s
    }

    fun activeProvider(c: Context): ProviderCfg? {
        val s = secure(c)
        val order = listOfNotNull(s.getString("active", null)) + providerDefs.map { it.id }
        for (id in order) {
            val def = providerDefs.firstOrNull { it.id == id } ?: continue
            val k = (s.getString("$id.key", "") ?: "").trim()
            if (k.isEmpty()) continue
            val m = (s.getString("$id.model", "") ?: "").trim().ifEmpty { def.defaultModel }
            return ProviderCfg(id, k, m)
        }
        return null
    }
}
