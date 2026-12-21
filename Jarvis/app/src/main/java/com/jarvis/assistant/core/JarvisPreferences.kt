package com.jarvis.assistant.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "jarvis_preferences"
)

enum class FloatingBarStyle(val displayName: String, val subtitle: String) {
    ARC_GLOW("Arc Glow", "Full glassmorphism bar with dual purple-blue aura"),
    MINIMAL_PILL("Minimal Pill", "Compact floating capsule with reactive waveform"),
    REACTOR_PULSE("Reactor Pulse", "Centered glowing arc core with subtle response tray")
}

enum class WakeWordMode(val displayName: String, val subtitle: String) {
    BATTERY_SAVER_VAD(
        "Low Memory",
        "Uses a lightweight speech gate and only opens recognition when you speak"
    ),
    HIGH_RESPONSIVENESS(
        "Offline Wake Model",
        "Keeps the offline Vosk model loaded for direct wake phrase spotting"
    )
}

enum class JarvisThemeStyle(val displayName: String, val subtitle: String) {
    DARK("Dark", "Classic purple and cyan"),
    FOREST("Forest", "Calm green tones"),
    NEON("Neon", "Bright electric accents"),
    OCEAN("Ocean", "Deep blue and aqua"),
    SUNSET("Sunset", "Warm coral and amber")
}

enum class AiProvider(
    val displayName: String,
    val baseUrl: String,
    val defaultModel: String,
    val apiKeyUrl: String
) {
    CHATGPT(
        "ChatGPT",
        "https://api.openai.com/v1",
        "gpt-4o-mini",
        "https://platform.openai.com/api-keys"
    ),
    GROK(
        "Grok",
        "https://api.x.ai/v1",
        "grok-3-mini",
        "https://console.x.ai/"
    ),
    GEMINI(
        "Gemini",
        "https://generativelanguage.googleapis.com/v1beta",
        "gemini-3.5-flash-lite",
        "https://aistudio.google.com/apikey"
    )
}

enum class AccountMode {
    GOOGLE,
    GUEST
}

data class JarvisSettings(
    val onboardingComplete: Boolean = false,
    val accountMode: AccountMode = AccountMode.GUEST,
    val googleAccountEmail: String = "",
    val themeStyle: JarvisThemeStyle = JarvisThemeStyle.DARK,
    val aiProvider: AiProvider = AiProvider.CHATGPT,
    val wakeWordEnabled: Boolean = true,
    val wakeWordSensitivity: Float = 0.62f, // 0.1f (less sensitive) .. 1.0f (most sensitive)
    val wakeWordMode: WakeWordMode = WakeWordMode.BATTERY_SAVER_VAD,
    val startOnBoot: Boolean = true,
    val floatingBarStyle: FloatingBarStyle = FloatingBarStyle.ARC_GLOW,
    val expandedChatHeightFraction: Float = 0.5f,
    val barDismissTimeoutSec: Int = 6,
    val glowIntensity: Float = 0.85f,
    val glassOpacity: Float = 0.88f,
    val speechFeedbackEnabled: Boolean = true,
    val instantWakeGreeting: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val confirmBeforeCalling: Boolean = false,
    val selectedVoiceName: String = "",
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 0.96f,
    val enableAppControl: Boolean = true,
    val enableCalls: Boolean = true,
    val enableSystemControls: Boolean = true,
    val enableWeather: Boolean = true,
    val enableAiConversation: Boolean = true,
    val weatherCityFallback: String = "London",
    val userTitle: String = "sir",
    val aiApiBaseUrl: String = "https://api.openai.com/v1",
    val aiApiKey: String = "",
    val aiModel: String = "gpt-4o-mini",
    val customWakeAliases: String = "hey jarvis"
)

class JarvisPreferences(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        val ACCOUNT_MODE = stringPreferencesKey("account_mode")
        val GOOGLE_ACCOUNT_EMAIL = stringPreferencesKey("google_account_email")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val THEME_STYLE = stringPreferencesKey("theme_style")
        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val WAKE_WORD_SENSITIVITY = floatPreferencesKey("wake_word_sensitivity")
        val WAKE_WORD_MODE = stringPreferencesKey("wake_word_mode")
        val START_ON_BOOT = booleanPreferencesKey("start_on_boot")
        val FLOATING_BAR_STYLE = stringPreferencesKey("floating_bar_style")
        val EXPANDED_CHAT_HEIGHT = floatPreferencesKey("expanded_chat_height_fraction")
        val BAR_DISMISS_TIMEOUT = intPreferencesKey("bar_dismiss_timeout_sec")
        val GLOW_INTENSITY = floatPreferencesKey("glow_intensity")
        val GLASS_OPACITY = floatPreferencesKey("glass_opacity")
        val SPEECH_FEEDBACK = booleanPreferencesKey("speech_feedback_enabled")
        val INSTANT_WAKE_GREETING = booleanPreferencesKey("instant_wake_greeting")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback_enabled")
        val CONFIRM_BEFORE_CALL = booleanPreferencesKey("confirm_before_calling")
        val SELECTED_VOICE = stringPreferencesKey("selected_voice_name")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val ENABLE_APP_CONTROL = booleanPreferencesKey("enable_app_control")
        val ENABLE_CALLS = booleanPreferencesKey("enable_calls")
        val ENABLE_SYSTEM_CONTROLS = booleanPreferencesKey("enable_system_controls")
        val ENABLE_WEATHER = booleanPreferencesKey("enable_weather")
        val ENABLE_AI_CONVERSATION = booleanPreferencesKey("enable_ai_conversation")
        val WEATHER_CITY_FALLBACK = stringPreferencesKey("weather_city_fallback")
        val USER_TITLE = stringPreferencesKey("user_title")
        val AI_API_BASE_URL = stringPreferencesKey("ai_api_base_url")
        val AI_API_KEY = stringPreferencesKey("ai_api_key")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val CUSTOM_WAKE_ALIASES = stringPreferencesKey("custom_wake_aliases")
    }

    val settingsFlow: Flow<JarvisSettings> = context.jarvisDataStore.data.map { prefs ->
        normalizeLegacyGeminiSettings(JarvisSettings(
            onboardingComplete = prefs[Keys.ONBOARDING_COMPLETE] ?: false,
            accountMode = runCatching {
                AccountMode.valueOf(prefs[Keys.ACCOUNT_MODE] ?: AccountMode.GUEST.name)
            }.getOrDefault(AccountMode.GUEST),
            googleAccountEmail = prefs[Keys.GOOGLE_ACCOUNT_EMAIL] ?: "",
            themeStyle = runCatching {
                JarvisThemeStyle.valueOf(prefs[Keys.THEME_STYLE] ?: JarvisThemeStyle.DARK.name)
            }.getOrDefault(JarvisThemeStyle.DARK),
            aiProvider = runCatching {
                AiProvider.valueOf(prefs[Keys.AI_PROVIDER] ?: AiProvider.CHATGPT.name)
            }.getOrDefault(AiProvider.CHATGPT),
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: true,
            wakeWordSensitivity = (prefs[Keys.WAKE_WORD_SENSITIVITY] ?: 0.62f).coerceIn(0.1f, 1.0f),
            wakeWordMode = runCatching {
                WakeWordMode.valueOf(prefs[Keys.WAKE_WORD_MODE] ?: WakeWordMode.BATTERY_SAVER_VAD.name)
            }.getOrDefault(WakeWordMode.BATTERY_SAVER_VAD),
            startOnBoot = prefs[Keys.START_ON_BOOT] ?: true,
            floatingBarStyle = runCatching {
                FloatingBarStyle.valueOf(prefs[Keys.FLOATING_BAR_STYLE] ?: FloatingBarStyle.ARC_GLOW.name)
            }.getOrDefault(FloatingBarStyle.ARC_GLOW),
            expandedChatHeightFraction = (prefs[Keys.EXPANDED_CHAT_HEIGHT] ?: 0.5f).coerceIn(0.35f, 0.75f),
            barDismissTimeoutSec = (prefs[Keys.BAR_DISMISS_TIMEOUT] ?: 6).coerceIn(3, 20),
            glowIntensity = (prefs[Keys.GLOW_INTENSITY] ?: 0.85f).coerceIn(0.25f, 1.0f),
            glassOpacity = (prefs[Keys.GLASS_OPACITY] ?: 0.88f).coerceIn(0.55f, 0.98f),
            speechFeedbackEnabled = prefs[Keys.SPEECH_FEEDBACK] ?: true,
            instantWakeGreeting = prefs[Keys.INSTANT_WAKE_GREETING] ?: true,
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            confirmBeforeCalling = prefs[Keys.CONFIRM_BEFORE_CALL] ?: false,
            selectedVoiceName = prefs[Keys.SELECTED_VOICE] ?: "",
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.6f, 1.6f),
            speechPitch = (prefs[Keys.SPEECH_PITCH] ?: 0.96f).coerceIn(0.6f, 1.4f),
            enableAppControl = prefs[Keys.ENABLE_APP_CONTROL] ?: true,
            enableCalls = prefs[Keys.ENABLE_CALLS] ?: true,
            enableSystemControls = prefs[Keys.ENABLE_SYSTEM_CONTROLS] ?: true,
            enableWeather = prefs[Keys.ENABLE_WEATHER] ?: true,
            enableAiConversation = prefs[Keys.ENABLE_AI_CONVERSATION] ?: true,
            weatherCityFallback = prefs[Keys.WEATHER_CITY_FALLBACK] ?: "London",
            userTitle = prefs[Keys.USER_TITLE] ?: "sir",
            aiApiBaseUrl = prefs[Keys.AI_API_BASE_URL]
                ?: AiProvider.CHATGPT.baseUrl,
            aiApiKey = prefs[Keys.AI_API_KEY] ?: "",
            aiModel = prefs[Keys.AI_MODEL] ?: AiProvider.CHATGPT.defaultModel,
            customWakeAliases = prefs[Keys.CUSTOM_WAKE_ALIASES]
                ?: "hey jarvis"
        ))
    }

    suspend fun update(transform: (JarvisSettings) -> JarvisSettings) {
        context.jarvisDataStore.edit { prefs ->
            val current = normalizeLegacyGeminiSettings(JarvisSettings(
                onboardingComplete = prefs[Keys.ONBOARDING_COMPLETE] ?: false,
                accountMode = runCatching {
                    AccountMode.valueOf(prefs[Keys.ACCOUNT_MODE] ?: AccountMode.GUEST.name)
                }.getOrDefault(AccountMode.GUEST),
                googleAccountEmail = prefs[Keys.GOOGLE_ACCOUNT_EMAIL] ?: "",
                themeStyle = runCatching {
                    JarvisThemeStyle.valueOf(prefs[Keys.THEME_STYLE] ?: JarvisThemeStyle.DARK.name)
                }.getOrDefault(JarvisThemeStyle.DARK),
                aiProvider = runCatching {
                    AiProvider.valueOf(prefs[Keys.AI_PROVIDER] ?: AiProvider.CHATGPT.name)
                }.getOrDefault(AiProvider.CHATGPT),
                wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: true,
                wakeWordSensitivity = prefs[Keys.WAKE_WORD_SENSITIVITY] ?: 0.62f,
                wakeWordMode = runCatching {
                    WakeWordMode.valueOf(prefs[Keys.WAKE_WORD_MODE] ?: WakeWordMode.BATTERY_SAVER_VAD.name)
                }.getOrDefault(WakeWordMode.BATTERY_SAVER_VAD),
                startOnBoot = prefs[Keys.START_ON_BOOT] ?: true,
                floatingBarStyle = runCatching {
                    FloatingBarStyle.valueOf(prefs[Keys.FLOATING_BAR_STYLE] ?: FloatingBarStyle.ARC_GLOW.name)
                }.getOrDefault(FloatingBarStyle.ARC_GLOW),
                expandedChatHeightFraction = prefs[Keys.EXPANDED_CHAT_HEIGHT] ?: 0.5f,
                barDismissTimeoutSec = prefs[Keys.BAR_DISMISS_TIMEOUT] ?: 6,
                glowIntensity = prefs[Keys.GLOW_INTENSITY] ?: 0.85f,
                glassOpacity = prefs[Keys.GLASS_OPACITY] ?: 0.88f,
                speechFeedbackEnabled = prefs[Keys.SPEECH_FEEDBACK] ?: true,
                instantWakeGreeting = prefs[Keys.INSTANT_WAKE_GREETING] ?: true,
                hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
                confirmBeforeCalling = prefs[Keys.CONFIRM_BEFORE_CALL] ?: false,
                selectedVoiceName = prefs[Keys.SELECTED_VOICE] ?: "",
                speechRate = prefs[Keys.SPEECH_RATE] ?: 1.0f,
                speechPitch = prefs[Keys.SPEECH_PITCH] ?: 0.96f,
                enableAppControl = prefs[Keys.ENABLE_APP_CONTROL] ?: true,
                enableCalls = prefs[Keys.ENABLE_CALLS] ?: true,
                enableSystemControls = prefs[Keys.ENABLE_SYSTEM_CONTROLS] ?: true,
                enableWeather = prefs[Keys.ENABLE_WEATHER] ?: true,
                enableAiConversation = prefs[Keys.ENABLE_AI_CONVERSATION] ?: true,
                weatherCityFallback = prefs[Keys.WEATHER_CITY_FALLBACK] ?: "London",
                userTitle = prefs[Keys.USER_TITLE] ?: "sir",
                aiApiBaseUrl = prefs[Keys.AI_API_BASE_URL]
                    ?: AiProvider.CHATGPT.baseUrl,
                aiApiKey = prefs[Keys.AI_API_KEY] ?: "",
                aiModel = prefs[Keys.AI_MODEL] ?: AiProvider.CHATGPT.defaultModel,
                customWakeAliases = prefs[Keys.CUSTOM_WAKE_ALIASES]
                    ?: "hey jarvis"
            ))
            val next = transform(current)
            prefs[Keys.ONBOARDING_COMPLETE] = next.onboardingComplete
            prefs[Keys.ACCOUNT_MODE] = next.accountMode.name
            prefs[Keys.GOOGLE_ACCOUNT_EMAIL] = next.googleAccountEmail.trim()
            prefs[Keys.THEME_STYLE] = next.themeStyle.name
            prefs[Keys.AI_PROVIDER] = next.aiProvider.name
            prefs[Keys.WAKE_WORD_ENABLED] = next.wakeWordEnabled
            prefs[Keys.WAKE_WORD_SENSITIVITY] = next.wakeWordSensitivity.coerceIn(0.1f, 1.0f)
            prefs[Keys.WAKE_WORD_MODE] = next.wakeWordMode.name
            prefs[Keys.START_ON_BOOT] = next.startOnBoot
            prefs[Keys.FLOATING_BAR_STYLE] = next.floatingBarStyle.name
            prefs[Keys.EXPANDED_CHAT_HEIGHT] = next.expandedChatHeightFraction.coerceIn(0.35f, 0.75f)
            prefs[Keys.BAR_DISMISS_TIMEOUT] = next.barDismissTimeoutSec.coerceIn(3, 20)
            prefs[Keys.GLOW_INTENSITY] = next.glowIntensity.coerceIn(0.25f, 1.0f)
            prefs[Keys.GLASS_OPACITY] = next.glassOpacity.coerceIn(0.55f, 0.98f)
            prefs[Keys.SPEECH_FEEDBACK] = next.speechFeedbackEnabled
            prefs[Keys.INSTANT_WAKE_GREETING] = next.instantWakeGreeting
            prefs[Keys.HAPTIC_FEEDBACK] = next.hapticFeedbackEnabled
            prefs[Keys.CONFIRM_BEFORE_CALL] = next.confirmBeforeCalling
            prefs[Keys.SELECTED_VOICE] = next.selectedVoiceName
            prefs[Keys.SPEECH_RATE] = next.speechRate.coerceIn(0.6f, 1.6f)
            prefs[Keys.SPEECH_PITCH] = next.speechPitch.coerceIn(0.6f, 1.4f)
            prefs[Keys.ENABLE_APP_CONTROL] = next.enableAppControl
            prefs[Keys.ENABLE_CALLS] = next.enableCalls
            prefs[Keys.ENABLE_SYSTEM_CONTROLS] = next.enableSystemControls
            prefs[Keys.ENABLE_WEATHER] = next.enableWeather
            prefs[Keys.ENABLE_AI_CONVERSATION] = next.enableAiConversation
            prefs[Keys.WEATHER_CITY_FALLBACK] = next.weatherCityFallback.trim()
            prefs[Keys.USER_TITLE] = next.userTitle.trim()
            prefs[Keys.AI_API_BASE_URL] = next.aiApiBaseUrl.trim()
            prefs[Keys.AI_API_KEY] = next.aiApiKey.trim()
            prefs[Keys.AI_MODEL] = next.aiModel.trim()
            prefs[Keys.CUSTOM_WAKE_ALIASES] = next.customWakeAliases.trim()
        }
    }

    private fun normalizeLegacyGeminiSettings(settings: JarvisSettings): JarvisSettings {
        if (settings.aiProvider != AiProvider.GEMINI) return settings

        val oldGeminiBaseUrl = "https://generativelanguage.googleapis.com/v1beta/openai"
        val baseUrl = if (settings.aiApiBaseUrl.trimEnd('/') == oldGeminiBaseUrl) {
            AiProvider.GEMINI.baseUrl
        } else {
            settings.aiApiBaseUrl
        }
        val model = if (settings.aiModel.equals("gemini-3.8-flash", ignoreCase = true) ||
            settings.aiModel.equals("gemini-2.5-flash", ignoreCase = true)
        ) {
            AiProvider.GEMINI.defaultModel
        } else {
            settings.aiModel
        }
        return settings.copy(aiApiBaseUrl = baseUrl, aiModel = model)
    }
}
