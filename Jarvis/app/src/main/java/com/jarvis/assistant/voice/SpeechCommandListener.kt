package com.jarvis.assistant.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

class SpeechCommandListener(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var isListening = false

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    fun startListening(
        preferOffline: Boolean = false,
        maxSilenceMs: Long = 2200L,
        onReady: () -> Unit = {},
        onPartial: (String) -> Unit = {},
        onRms: (Float) -> Unit = {},
        onResult: (String) -> Unit,
        onError: (errorCode: Int, message: String) -> Unit
    ) {
        mainHandler.post {
            stopInternal()
            if (!isAvailable()) {
                onError(-1, "Speech recognition service is not available on this device.")
                return@post
            }

            val sr = runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }.getOrNull()
            if (sr == null) {
                onError(-2, "Unable to initialize speech recognizer.")
                return@post
            }
            recognizer = sr

            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    onReady()
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    // Map typical Android SpeechRecognizer RMS dB (-2..12) to 0..1
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    onRms(normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    isListening = false
                    onRms(0f)
                }

                override fun onError(error: Int) {
                    isListening = false
                    onRms(0f)
                    onError(error, mapErrorMessage(error))
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    onRms(0f)
                    val matches = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        .orEmpty()
                    val best = matches.firstOrNull().orEmpty().trim()
                    if (best.isNotEmpty()) {
                        onResult(best)
                    } else {
                        onError(SpeechRecognizer.ERROR_NO_MATCH, "Didn't catch that.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                        .trim()
                    if (partial.isNotEmpty()) onPartial(partial)
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
                putExtra(
                    RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                    maxSilenceMs
                )
                putExtra(
                    RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                    maxSilenceMs - 400L
                )
            }

            runCatching {
                sr.startListening(intent)
                isListening = true
            }.onFailure { err ->
                isListening = false
                onError(-3, err.message ?: "Failed to start listening.")
            }
        }
    }

    fun cancel() {
        mainHandler.post { stopInternal() }
    }

    fun destroy() {
        mainHandler.post { stopInternal() }
    }

    private fun stopInternal() {
        isListening = false
        recognizer?.let { sr ->
            runCatching { sr.cancel() }
            runCatching { sr.destroy() }
        }
        recognizer = null
    }

    fun isActive(): Boolean = isListening

    private fun mapErrorMessage(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio recording issue."
        SpeechRecognizer.ERROR_CLIENT -> "Speech client interrupted."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Network unavailable for speech recognition."
        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy."
        SpeechRecognizer.ERROR_SERVER -> "Speech server error."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out."
        else -> "Recognition error ($code)."
    }
}
