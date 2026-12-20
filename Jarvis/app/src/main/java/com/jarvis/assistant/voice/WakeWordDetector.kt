package com.jarvis.assistant.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.jarvis.assistant.core.WakeWordMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.sqrt

data class WakeMatchResult(
    val matched: Boolean,
    val inlineCommand: String = "",
    val matchedPhrase: String = ""
)

/**
 * Matches complete configured wake phrases and extracts any command spoken in
 * the same breath, e.g. "Hey Jarvis, open YouTube".
 */
object WakeWordMatcher {

    fun match(transcript: String, customAliasesCsv: String): WakeMatchResult {
        val normalized = transcript
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (normalized.isEmpty()) return WakeMatchResult(false)

        val parsedAliases = customAliasesCsv
            .split(",")
            .map { it.lowercase(Locale.US).trim() }
            .filter { it.isNotEmpty() }
        val legacyDefaults = setOf("hey jarvis", "hi jarvis", "ok jarvis", "jarvis")
        val customAliases = if (parsedAliases.toSet() == legacyDefaults) {
            listOf("hey jarvis")
        } else {
            parsedAliases.filter { it != "jarvis" }
        }

        val candidates = (customAliases + "hey jarvis")
            .distinct()
            .sortedByDescending { it.length }

        for (alias in candidates) {
            if (normalized == alias || normalized.startsWith("$alias ")) {
                val after = normalized.removePrefix(alias).trim()
                return WakeMatchResult(
                    matched = true,
                    inlineCommand = after,
                    matchedPhrase = alias
                )
            }
        }

        return WakeMatchResult(false)
    }
}

/**
 * Battery-efficient on-device Voice Activity Detector (VAD) built on AudioRecord.
 *
 * Monitors ambient RMS energy with an adaptive noise floor and triggers a short
 * recognition window only when sustained speech energy crosses the user's
 * sensitivity threshold. This keeps SpeechRecognizer asleep during silence.
 *
 * Swap point: if you add Picovoice Porcupine or Vosk later, implement the same
 * start()/stop() contract and invoke [onVoiceActivityDetected] on keyword hit.
 */
class WakeWordDetector(
    private val scope: CoroutineScope,
    private val onVoiceActivityDetected: () -> Unit,
    private val onAudioLevel: (Float) -> Unit
) {

    @Volatile
    private var running = false
    private var workerJob: Job? = null

    @Volatile
    private var sensitivity: Float = 0.62f

    @Volatile
    private var mode: WakeWordMode = WakeWordMode.BATTERY_SAVER_VAD

    fun configure(sensitivity: Float, mode: WakeWordMode) {
        this.sensitivity = sensitivity.coerceIn(0.1f, 1.0f)
        this.mode = mode
    }

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (running) return true
        val sampleRate = 16000
        val channelConfig = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, encoding)
        if (minBuf <= 0) return false

        val bufferSize = maxOf(minBuf, sampleRate / 5 * 2) // ~200ms frame buffer
        val audioRecord = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                sampleRate,
                channelConfig,
                encoding,
                bufferSize
            )
        }.getOrNull() ?: return false

        if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { audioRecord.release() }
            return false
        }

        running = true
        workerJob = scope.launch(Dispatchers.IO) {
            val readBuffer = ShortArray(1600) // 100ms chunks at 16kHz
            var ambientRms = 180.0
            var consecutiveSpeechFrames = 0
            var lastTriggerMs = 0L

            try {
                audioRecord.startRecording()
                while (currentCoroutineContext().isActive && running) {
                    val read = audioRecord.read(readBuffer, 0, readBuffer.size)
                    if (read <= 0) {
                        delay(40)
                        continue
                    }

                    val rms = computeRms(readBuffer, read)
                    val normalizedLevel = ((rms - 120.0) / 3600.0).toFloat().coerceIn(0f, 1f)
                    onAudioLevel(normalizedLevel)

                    // Adapt ambient noise floor slowly when quiet
                    if (rms < ambientRms * 1.8) {
                        ambientRms = ambientRms * 0.94 + rms * 0.06
                        ambientRms = ambientRms.coerceIn(90.0, 1400.0)
                    }

                    // Higher sensitivity lowers the multiplier and absolute floor
                    val baseFloor = when (mode) {
                        WakeWordMode.BATTERY_SAVER_VAD -> 1300.0 - (sensitivity * 820.0)
                        WakeWordMode.HIGH_RESPONSIVENESS -> 920.0 - (sensitivity * 580.0)
                    }
                    val multiplier = when (mode) {
                        WakeWordMode.BATTERY_SAVER_VAD -> 2.8 - (sensitivity * 1.2)
                        WakeWordMode.HIGH_RESPONSIVENESS -> 2.1 - (sensitivity * 0.9)
                    }
                    val threshold = maxOf(baseFloor, ambientRms * multiplier)
                    val requiredFrames = when (mode) {
                        WakeWordMode.BATTERY_SAVER_VAD -> 2
                        WakeWordMode.HIGH_RESPONSIVENESS -> 1
                    }

                    if (rms > threshold) {
                        consecutiveSpeechFrames++
                        val now = System.currentTimeMillis()
                        if (consecutiveSpeechFrames >= requiredFrames && now - lastTriggerMs > 1800L) {
                            lastTriggerMs = now
                            consecutiveSpeechFrames = 0
                            // Release AudioRecord before handing microphone to SpeechRecognizer
                            running = false
                            onVoiceActivityDetected()
                            break
                        }
                    } else {
                        consecutiveSpeechFrames = 0
                    }

                    // Gentle pacing to reduce CPU wake-ups in battery saver mode
                    if (mode == WakeWordMode.BATTERY_SAVER_VAD) {
                        delay(35)
                    }
                }
            } catch (_: Exception) {
                // Handled silently; caller restarts when appropriate
            } finally {
                running = false
                runCatching {
                    if (audioRecord.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        audioRecord.stop()
                    }
                }
                runCatching { audioRecord.release() }
                onAudioLevel(0f)
            }
        }
        return true
    }

    fun stop() {
        running = false
        workerJob?.cancel()
        workerJob = null
    }

    fun isRunning(): Boolean = running

    private fun computeRms(samples: ShortArray, count: Int): Double {
        var sumSq = 0.0
        for (i in 0 until count) {
            val s = samples[i].toDouble()
            sumSq += s * s
        }
        return sqrt(sumSq / count)
    }
}
