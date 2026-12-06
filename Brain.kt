package com.aigaming.agent

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object Brain {
    private const val DESCRIBE = "You are an expert gaming assistant who can see the user's phone screen. Answer briefly (at most 4 sentences) in the same language as the user's message."

    private fun errText(t: String): String = try {
        JSONObject(t).optJSONObject("error")?.optString("message").orEmpty().take(180)
    } catch (e: Exception) { t.take(120) }

    private fun post(url: String, headers: Map<String, String>, body: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.connectTimeout = 15000; c.readTimeout = 45000; c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json")
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        c.outputStream.use { it.write(body.toByteArray()) }
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) throw IOException("HTTP $code ${errText(text)}")
        return text
    }

    private fun call(cfg: ProviderCfg, system: String, user: String, b64: String, json: Boolean): String {
        if (cfg.id == "gemini") {
            val gen = JSONObject().put("maxOutputTokens", 2048)
            if (json) gen.put("responseMimeType", "application/json")
            val body = JSONObject()
                .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
                .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray()
                    .put(JSONObject().put("text", user))
                    .put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", b64))))))
                .put("generationConfig", gen)
            val res = post("https://generativelanguage.googleapis.com/v1beta/models/${cfg.model}:generateContent",
                mapOf("x-goog-api-key" to cfg.key), body.toString())
            val parts = JSONObject(res).optJSONArray("candidates")?.optJSONObject(0)
                ?.optJSONObject("content")?.optJSONArray("parts") ?: throw IOException("Empty reply")
            val sb = StringBuilder()
            for (i in 0 until parts.length()) sb.append(parts.optJSONObject(i)?.optString("text").orEmpty())
            return sb.toString()
        }
        val content = JSONArray()
            .put(JSONObject().put("type", "text").put("text", user))
            .put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$b64")))
        val body = JSONObject().put("model", cfg.model).put("max_completion_tokens", 700)
            .put("messages", JSONArray()
                .put(JSONObject().put("role", "system").put("content", system))
                .put(JSONObject().put("role", "user").put("content", content)))
        if (json) body.put("response_format", JSONObject().put("type", "json_object"))
        val res = post("https://api.openai.com/v1/chat/completions", mapOf("Authorization" to "Bearer ${cfg.key}"), body.toString())
        return JSONObject(res).getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content")
    }

    fun plan(cfg: ProviderCfg, system: String, user: String, b64: String): Plan =
        PlanParser.parse(call(cfg, system, user, b64, true))

    fun describe(cfg: ProviderCfg, question: String, b64: String): String =
        call(cfg, DESCRIBE, question, b64, false)

    suspend fun test(id: String, key: String): String = withContext(Dispatchers.IO) {
        try {
            val url = if (id == "gemini") "https://generativelanguage.googleapis.com/v1beta/models" else "https://api.openai.com/v1/models"
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 8000; c.readTimeout = 8000
            if (id == "gemini") c.setRequestProperty("x-goog-api-key", key) else c.setRequestProperty("Authorization", "Bearer $key")
            if (c.responseCode == 200) "OK" else "HTTP ${c.responseCode}"
        } catch (e: Exception) { e.message ?: "Error" }
    }
}
