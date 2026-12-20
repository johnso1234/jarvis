package com.jarvis.assistant.commands

import com.jarvis.assistant.core.JarvisSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.URL
import java.security.cert.CertPathValidatorException
import java.util.Locale
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import kotlin.random.Random

/**
 * Provides Jarvis's calm, intelligent, slightly witty Iron Man-inspired tone.
 * Uses an optional OpenAI-compatible endpoint when configured in Settings.
 */
object JarvisPersonality {

    data class ConversationAnswer(val text: String, val succeeded: Boolean)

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

    suspend fun answerConversation(prompt: String, settings: JarvisSettings): ConversationAnswer {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return ConversationAnswer(wakeGreeting(settings.userTitle), succeeded = true)

        // If the user configured an OpenAI-compatible HTTPS endpoint and API key.
        if (settings.aiApiKey.isNotBlank() && settings.enableAiConversation) {
            val remote = askOpenAiCompatible(trimmed, settings)
            if (remote.isSuccess) return ConversationAnswer(remote.getOrThrow(), succeeded = true)
            val error = (remote.exceptionOrNull()?.message ?: "unknown connection error")
                .replace(settings.aiApiKey, "[hidden]")
                .replace(settings.aiApiBaseUrl, "[endpoint]")
            return ConversationAnswer("I couldn't connect to the configured AI service: $error", succeeded = false)
        }

        return ConversationAnswer(
            localReply(trimmed, settings.userTitle.ifBlank { "sir" }),
            succeeded = true
        )
    }

    suspend fun testConnection(baseUrl: String, model: String, apiKey: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                require(apiKey.isNotBlank()) { "Enter an API key first." }
                require(model.isNotBlank()) { "Enter a model name first." }
                requestCompletion(
                    baseUrl = baseUrl,
                    model = model,
                    apiKey = apiKey,
                    systemPrompt = "Reply only with the word OK.",
                    prompt = "Connection test",
                    maxTokens = 24
                )
                Result.success(Unit)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Result.failure(IllegalStateException(userFacingApiError(error), error))
            }
        }

    private suspend fun askOpenAiCompatible(prompt: String, settings: JarvisSettings): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val systemPrompt =
                    "You are Jarvis, a calm, sharp, slightly witty personal AI assistant inspired by Iron Man's Jarvis. " +
                        "Address the user respectfully as \"${settings.userTitle.ifBlank { "sir" }}\" occasionally, " +
                        "keep answers concise (1 to 3 spoken sentences), direct, and completely free of markdown formatting."
                Result.success(
                    requestCompletion(
                        baseUrl = settings.aiApiBaseUrl,
                        model = settings.aiModel,
                        apiKey = settings.aiApiKey,
                        systemPrompt = systemPrompt,
                        prompt = prompt,
                        maxTokens = 180
                    )
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Result.failure(IllegalStateException(userFacingApiError(error), error))
            }
        }

    private fun userFacingApiError(error: Exception): String = when (error) {
        is SocketTimeoutException ->
            "The API took too long to respond. Check your connection, then try again."
        is UnknownHostException ->
            "Jarvis couldn't reach the API host. Check your internet connection and API Base URL."
        is SSLException, is CertPathValidatorException ->
            "The secure connection failed. Check your device date, network, and API Base URL."
        else -> {
            val message = error.message ?: "Unknown API error."
            when {
                message.startsWith("HTTP 400") ->
                    "$message. Check that the selected model supports chat completions."
                message.startsWith("HTTP 401") ->
                    "$message. Check that the API key is correct and active."
                message.startsWith("HTTP 403") ->
                    "$message. Check that this key and account have access to the selected model."
                message.startsWith("HTTP 404") ->
                    "$message. Check the API Base URL and exact model name. For Gemini, try gemini-2.5-flash."
                message.startsWith("HTTP 429") ->
                    "$message. Check your provider's rate limits, quota, or billing."
                else -> message
            }
        }
    }

    private fun requestCompletion(
        baseUrl: String,
        model: String,
        apiKey: String,
        systemPrompt: String,
        prompt: String,
        maxTokens: Int
    ): String {
        val base = baseUrl.trim().trimEnd('/')
        val parsedBase = URL(base)
        require(parsedBase.protocol == "https") {
            "The API URL must use HTTPS to protect your key."
        }
        require(!parsedBase.host.isNullOrBlank()) { "Enter a valid API base URL." }
        val endpoint = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 30_000
            instanceFollowRedirects = false
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer $apiKey")
        }
        try {
            val payload = JSONObject().apply {
                put("model", model)
                put("max_tokens", maxTokens)
                put("temperature", 0.2)
                put("messages", JSONArray().apply {
                    put(JSONObject().put("role", "system").put("content", systemPrompt))
                    put(JSONObject().put("role", "user").put("content", prompt))
                })
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val responseCode = conn.responseCode
            val stream = if (responseCode in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (responseCode !in 200..299) {
                val providerMessage = runCatching {
                    val json = JSONObject(body)
                    json.optJSONObject("error")?.optString("message")
                        ?.takeIf { it.isNotBlank() }
                        ?: json.optString("message").takeIf { it.isNotBlank() }
                }.getOrNull()
                throw IllegalStateException(
                    "HTTP $responseCode" +
                        (providerMessage?.let { ": ${it.take(240)}" } ?: "")
                )
            }
            return JSONObject(body)
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
                .trim()
                .also { require(it.isNotBlank()) { "The API returned an empty response." } }
        } finally {
            conn.disconnect()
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
                "I can open apps, search YouTube or Google, call or text contacts, open the camera for video, check the weather, set timers, toggle your flashlight, take screenshots, and answer questions. Just say Hey Jarvis."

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
