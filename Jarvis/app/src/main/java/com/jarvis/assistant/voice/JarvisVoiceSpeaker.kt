package com.jarvis.assistant.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class VoiceOption(
    val name: String,
    val displayLabel: String,
    val localeTag: String,
    val isOffline: Boolean
)

class JarvisVoiceSpeaker(context: Context) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = TextToSpeech(appContext, this)
    private var isReady = false
    private val callbacks = ConcurrentHashMap<String, () -> Unit>()

    private val _availableVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<VoiceOption>> = _availableVoices.asStateFlow()

    private var desiredVoiceName: String = ""
    private var desiredRate: Float = 1.0f
    private var desiredPitch: Float = 0.96f
    private var pendingSpeech: Pair<String, (() -> Unit)?>? = null

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            isReady = false
            return
        }
        val engine = tts ?: return
        isReady = true
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit

            override fun onDone(utteranceId: String?) {
                val cb = utteranceId?.let { callbacks.remove(it) }
                if (cb != null) mainHandler.post(cb)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                val cb = utteranceId?.let { callbacks.remove(it) }
                if (cb != null) mainHandler.post(cb)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                val cb = utteranceId?.let { callbacks.remove(it) }
                if (cb != null) mainHandler.post(cb)
            }
        })

        // Default to UK English if available for the classic Jarvis tone
        val preferredLocale = Locale.UK
        val langResult = engine.isLanguageAvailable(preferredLocale)
        if (langResult >= TextToSpeech.LANG_AVAILABLE) {
            engine.language = preferredLocale
        } else {
            engine.language = Locale.US
        }

        loadVoiceList(engine)
        applySettings(desiredVoiceName, desiredRate, desiredPitch)
        pendingSpeech?.let { (text, callback) ->
            pendingSpeech = null
            speak(text, callback)
        }
    }

    private fun loadVoiceList(engine: TextToSpeech) {
        val voices = engine.voices.orEmpty()
            .filter { it.locale.language.equals("en", ignoreCase = true) }
            .sortedWith(
                compareByDescending<Voice> { it.locale.country.equals("GB", ignoreCase = true) }
                    .thenBy { it.isNetworkConnectionRequired }
                    .thenBy { it.name }
            )
            .take(24)
            .map { voice ->
                val region = voice.locale.displayCountry.ifBlank { voice.locale.language.uppercase() }
                val mode = if (voice.isNetworkConnectionRequired) "Online" else "Offline"
                val shortName = voice.name
                    .substringAfterLast("-")
                    .replaceFirstChar { it.uppercase() }
                VoiceOption(
                    name = voice.name,
                    displayLabel = "English ($region) · $shortName · $mode",
                    localeTag = voice.locale.toLanguageTag(),
                    isOffline = !voice.isNetworkConnectionRequired
                )
            }
        _availableVoices.value = voices
    }

    fun applySettings(voiceName: String, rate: Float, pitch: Float) {
        desiredVoiceName = voiceName
        desiredRate = rate.coerceIn(0.6f, 1.6f)
        desiredPitch = pitch.coerceIn(0.6f, 1.4f)

        val engine = tts ?: return
        if (!isReady) return

        engine.setSpeechRate(desiredRate)
        engine.setPitch(desiredPitch)

        if (voiceName.isNotBlank()) {
            val match = engine.voices?.firstOrNull { it.name == voiceName }
            if (match != null) {
                engine.voice = match
            }
        } else {
            // Try choosing a refined offline en-GB voice automatically
            val defaultUk = engine.voices?.firstOrNull {
                it.locale.language.equals("en", ignoreCase = true) &&
                    it.locale.country.equals("GB", ignoreCase = true) &&
                    !it.isNetworkConnectionRequired &&
                    it.name.contains("male", ignoreCase = true)
            } ?: engine.voices?.firstOrNull {
                it.locale.language.equals("en", ignoreCase = true) &&
                    it.locale.country.equals("GB", ignoreCase = true) &&
                    !it.isNetworkConnectionRequired
            }
            if (defaultUk != null) {
                engine.voice = defaultUk
            }
        }
    }

    fun speak(text: String, onDone: (() -> Unit)? = null) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) {
            onDone?.let { mainHandler.post(it) }
            return
        }
        if (!isReady) {
            pendingSpeech = cleaned to onDone
            return
        }
        val engine = tts ?: run {
            onDone?.let { mainHandler.post(it) }
            return
        }

        val utteranceId = UUID.randomUUID().toString()
        if (onDone != null) {
            callbacks[utteranceId] = onDone
        }
        val result = engine.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (result == TextToSpeech.ERROR) {
            callbacks.remove(utteranceId)
            onDone?.let { mainHandler.post(it) }
        }
    }

    fun stop() {
        callbacks.clear()
        pendingSpeech = null
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        callbacks.clear()
        pendingSpeech = null
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        isReady = false
    }
}
