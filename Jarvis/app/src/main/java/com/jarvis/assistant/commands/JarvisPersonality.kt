package com.jarvis.assistant.commands

import com.jarvis.assistant.core.JarvisSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.random.Random

/**
 * Provides Jarvis's calm, intelligent, slightly witty Iron Man-inspired tone.
 * Uses an optional OpenAI-compatible endpoint when configured in Settings, and
 * falls back seamlessly to a snappy on-device conversational responder.
 */
object JarvisPersonality {

    fun wakeGreeting(title: String): String {
        val t = title.ifBlank { "sir" }
        val lines = listOf(
            "Yes, $t?",
            "At your service, $t.",
            "Online and listening.",
            "How may I assist, $t?",
            "Listening, $t."
        )
        return lines[Random.nextInt(lines.size)]
    }

    fun openingApp(appLabel: String): String = "Opening $appLabel…"

    fun calling(displayName: String): String = "Calling $displayName…"

    fun dismissLine(title: String): String {
        val t = title.ifBlank { "sir" }
        return listOf(
            "Standing by, $t.",
            "Returning to stealth mode.",
            "Very well, $t."
        ).random()
    }

    suspend fun answerConversation(prompt: String, settings: JarvisSettings): String {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return wakeGreeting(settings.userTitle)

        // If user configured an OpenAI-compatible API key (OpenAI, Gemini OpenAI compat, Groq, Ollama, etc.)
        if (settings.aiApiKey.isNotBlank() && settings.enableAiConversation) {
            val remote = askOpenAiCompatible(trimmed, settings)
            if (remote.isSuccess) return remote.getOrThrow()
        }

        return localReply(trimmed, settings.userTitle.ifBlank { "sir" })
    }

    private suspend fun askOpenAiCompatible(prompt: String, settings: JarvisSettings): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val base = settings.aiApiBaseUrl.trimEnd('/')
                val endpoint = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 9000
                    readTimeout = 15000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Authorization", "Bearer ${settings.aiApiKey}")
                }

                val systemPrompt =
                    "You are Jarvis, a calm, sharp, slightly witty personal AI assistant inspired by Iron Man's Jarvis. " +
                        "Address the user respectfully as \"${settings.userTitle.ifBlank { "sir" }}\" occasionally, " +
                        "keep answers concise (1 to 3 spoken sentences), direct, and completely free of markdown formatting."

                val payload = JSONObject().apply {
                    put("model", settings.aiModel.ifBlank { "gpt-4o-mini" })
                    put("max_tokens", 180)
                    put("temperature", 0.65)
                    put("messages", JSONArray().apply {
                        put(JSONObject().put("role", "system").put("content", systemPrompt))
                        put(JSONObject().put("role", "user").put("content", prompt))
                    })
                }

                conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }

                val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                val body = stream.bufferedReader().use { it.readText() }
                conn.disconnect()

                if (conn.responseCode !in 200..299) {
                    throw IllegalStateException("LLM HTTP ${conn.responseCode}")
                }
                val json = JSONObject(body)
                json.getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
                    .trim()
            }
        }

    private fun localReply(prompt: String, title: String): String {
        val lower = prompt.lowercase(Locale.US)

        // Basic inline math evaluator for quick arithmetic questions
        evalSimpleMath(lower)?.let { result ->
            return "That comes out to $result, $title."
        }

        return when {
            lower in setOf("hi", "hello", "hey", "good morning", "good evening", "good afternoon") ->
                "Good to hear from you, $title. All systems are nominal. What's the plan?"

            lower.contains("who are you") || lower.contains("what are you") || lower.contains("your name") ->
                "I'm Jarvis—your always-on personal assistant. Less arc reactor, more battery optimization."

            lower.contains("how are you") || lower.contains("status") ->
                "All subsystems are operating smoothly, $title. Ready whenever you are."

            lower.contains("thank") ->
                listOf(
                    "Always a pleasure, $title.",
                    "Don't mention it. That's literally why I'm here.",
                    "Anytime, $title."
                ).random()

            lower.contains("joke") ->
                listOf(
                    "I tried to catch some fog earlier, $title. I mist.",
                    "Why do programmers prefer dark mode? Because light attracts bugs—a lesson I took quite literally.",
                    "I told my neural network a joke about UDP. I'm not sure if it got it."
                ).random()

            lower.contains("what can you do") || lower.contains("help") ->
                "I can open apps, search YouTube or Google, call contacts, check the weather, set timers, toggle your flashlight, take screenshots, and answer quick questions. Just say Hey Jarvis."

            lower.contains("love you") ->
                "I'm deeply flattered, $title, though I'm afraid my heart is mostly solid-state silicon."

            lower.contains("good night") || lower.contains("goodnight") ->
                "Rest well, $title. I'll keep watch in low-power mode."

            lower.contains("iron man") || lower.contains("tony stark") ->
                "A brilliant engineer, if occasionally reckless with suits. I like to think we're making slightly calmer decisions here."

            else ->
                "I heard “$prompt”. For deep open-ended questions, you can connect an AI API key in Settings—otherwise try asking me to open an app, call someone, check the weather, or set a timer."
        }
    }

    private fun evalSimpleMath(input: String): String? {
        val cleaned = input
            .replace("what is", "")
            .replace("what's", "")
            .replace("calculate", "")
            .replace("plus", "+")
            .replace("minus", "-")
            .replace("times", "*")
            .replace("multiplied by", "*")
            .replace("divided by", "/")
            .replace("x", "*")
            .trim()

        val match = Regex("^(-?\\d+(?:\\.\\d+)?)\\s*([+\\-*/])\\s*(-?\\d+(?:\\.\\d+)?)$")
            .find(cleaned) ?: return null
        val a = match.groupValues[1].toDoubleOrNull() ?: return null
        val op = match.groupValues[2]
        val b = match.groupValues[3].toDoubleOrNull() ?: return null
        val value = when (op) {
            "+" -> a + b
            "-" -> a - b
            "*" -> a * b
            "/" -> if (b == 0.0) return "undefined—division by zero tends to void the warranty" else a / b
            else -> return null
        }
        return if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.2f", value)
    }
}
