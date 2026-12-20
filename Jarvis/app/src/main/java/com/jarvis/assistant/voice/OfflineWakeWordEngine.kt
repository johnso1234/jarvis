package com.jarvis.assistant.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Model
import org.vosk.Recognizer
import kotlin.math.sqrt

/**
 * True offline, zero-API-key, zero-beep continuous wake word engine powered by
 * Vosk grammar-restricted keyword spotting on raw 16kHz PCM audio.
 *
 * Runs completely inside the foreground service even when the app is closed or
 * swiped away from Recents. Fires [onWakeWordDetected] when a configured wake
 * phrase is recognized in finalized output so the floating bar pops up
 * over any app immediately.
 */
class OfflineWakeWordEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onWakeWordDetected: (matchedPhrase: String) -> Unit,
    private val onAudioLevel: (Float) -> Unit,
    private val onEngineError: (String) -> Unit
) {

    @Volatile
    private var running = false
    private var workerJob: Job? = null
    private var cachedModel: Model? = null

    @Volatile
    private var wakeAliasesCsv: String = "hey jarvis"

    fun configure(aliasesCsv: String) {
        this.wakeAliasesCsv = aliasesCsv
    }

    fun isAvailable(): Boolean = VoskModelManager.isModelInstalled(context)

    fun isRunning(): Boolean = running

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (running) return true
        if (!isAvailable()) return false

        running = true
        workerJob = scope.launch(Dispatchers.IO) {
            var audioRecord: AudioRecord? = null
            var recognizer: Recognizer? = null

            try {
                runCatching { LibVosk.setLogLevel(LogLevel.WARNINGS) }

                val model = cachedModel ?: Model(VoskModelManager.modelDir(context).absolutePath).also {
                    cachedModel = it
                }

                val grammarJson = buildGrammarJson(wakeAliasesCsv)
                recognizer = Recognizer(model, SAMPLE_RATE.toFloat(), grammarJson)

                val minBuf = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuf <= 0) {
                    onEngineError("AudioRecord buffer initialization failed.")
                    return@launch
                }

                val bufferSize = maxOf(minBuf, 8192)
                audioRecord = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )

                if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                    onEngineError("Unable to open microphone for offline wake word.")
                    return@launch
                }

                val pcmBytes = ByteArray(4096) // ~128ms @ 16kHz 16-bit mono
                var lastTriggerMs = 0L

                audioRecord.startRecording()

                while (currentCoroutineContext().isActive && running) {
                    val bytesRead = audioRecord.read(pcmBytes, 0, pcmBytes.size)
                    if (bytesRead <= 0) continue

                    // Emit live normalized RMS for orb/waveform feedback
                    val rms = computeRms16BitLe(pcmBytes, bytesRead)
                    val level = ((rms - 100.0) / 3400.0).toFloat().coerceIn(0f, 1f)
                    onAudioLevel(level)

                    val finalized = recognizer.acceptWaveForm(pcmBytes, bytesRead)
                    if (!finalized) continue
                    val text = extractJsonField(recognizer.result, "text")

                    if (text.isNotBlank() && matchesWakePhrase(text)) {
                        val now = System.currentTimeMillis()
                        if (now - lastTriggerMs > 2200L) {
                            lastTriggerMs = now
                            // Release mic hardware cleanly before caller starts command listening
                            running = false
                            onWakeWordDetected(text)
                            break
                        }
                    }
                }
            } catch (err: Throwable) {
                if (running) {
                    onEngineError(err.message ?: "Offline wake word engine error.")
                }
            } finally {
                running = false
                runCatching {
                    if (audioRecord?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        audioRecord.stop()
                    }
                }
                runCatching { audioRecord?.release() }
                runCatching { recognizer?.close() }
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

    fun release() {
        stop()
        runCatching { cachedModel?.close() }
        cachedModel = null
    }

    private fun buildGrammarJson(aliasesCsv: String): String {
        val basePhrases = mutableSetOf("hey jarvis")
        aliasesCsv
            .split(",")
            .map { it.lowercase().replace(Regex("[^a-z\\s]"), "").trim() }
            .filter { it.isNotEmpty() && it != "jarvis" }
            .forEach { basePhrases.add(it) }

        val arr = JSONArray()
        basePhrases.forEach { arr.put(it) }
        arr.put("[unk]")
        return arr.toString()
    }

    private fun matchesWakePhrase(text: String): Boolean {
        return WakeWordMatcher.match(text, wakeAliasesCsv).matched
    }

    private fun extractJsonField(json: String?, key: String): String {
        if (json.isNullOrBlank()) return ""
        return runCatching {
            JSONObject(json).optString(key, "").trim()
        }.getOrDefault("")
    }

    private fun computeRms16BitLe(data: ByteArray, length: Int): Double {
        val samples = length / 2
        if (samples <= 0) return 0.0
        var sumSq = 0.0
        var i = 0
        while (i + 1 < length) {
            val low = data[i].toInt() and 0xFF
            val high = data[i + 1].toInt()
            val sample = ((high shl 8) or low).toShort().toDouble()
            sumSq += sample * sample
            i += 2
        }
        return sqrt(sumSq / samples)
    }

    companion object {
        private const val SAMPLE_RATE = 16000
    }
}
