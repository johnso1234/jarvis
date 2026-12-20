package com.jarvis.assistant.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AssistantPhase {
    IDLE,
    WAKE_LISTENING,
    COMMAND_LISTENING,
    THINKING,
    SPEAKING,
    RESPONDED,
    ERROR
}

data class InteractionRecord(
    val id: Long = System.nanoTime(),
    val userQuery: String,
    val jarvisReply: String,
    val category: String,
    val succeeded: Boolean,
    val timestamp: String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
)

data class JarvisRuntimeState(
    val isServiceRunning: Boolean = false,
    val isOverlayVisible: Boolean = false,
    val phase: AssistantPhase = AssistantPhase.IDLE,
    val liveTranscript: String = "",
    val jarvisMessage: String = "",
    val audioLevel: Float = 0f, // Normalized 0f..1f for waveform rendering
    val isFlashlightOn: Boolean = false,
    val isAccessibilityConnected: Boolean = false,
    val wakeEngineLabel: String = "VAD Standby",
    val wakeDetectionsToday: Int = 0,
    val lastError: String? = null,
    val history: List<InteractionRecord> = emptyList()
)

object JarvisState {
    private val _state = MutableStateFlow(JarvisRuntimeState())
    val state: StateFlow<JarvisRuntimeState> = _state.asStateFlow()

    fun setServiceRunning(running: Boolean) {
        _state.update {
            it.copy(
                isServiceRunning = running,
                phase = if (running) AssistantPhase.WAKE_LISTENING else AssistantPhase.IDLE,
                lastError = if (running) null else it.lastError
            )
        }
    }

    fun setOverlayVisible(visible: Boolean) {
        _state.update { it.copy(isOverlayVisible = visible) }
    }

    fun setPhase(phase: AssistantPhase, message: String? = null) {
        _state.update {
            it.copy(
                phase = phase,
                jarvisMessage = message ?: it.jarvisMessage,
                lastError = if (phase != AssistantPhase.ERROR) null else it.lastError
            )
        }
    }

    fun setTranscript(text: String) {
        _state.update { it.copy(liveTranscript = text) }
    }

    fun setMessage(text: String) {
        _state.update { it.copy(jarvisMessage = text) }
    }

    fun setAudioLevel(level: Float) {
        _state.update { it.copy(audioLevel = level.coerceIn(0f, 1f)) }
    }

    fun setFlashlightOn(on: Boolean) {
        _state.update { it.copy(isFlashlightOn = on) }
    }

    fun setAccessibilityConnected(connected: Boolean) {
        _state.update { it.copy(isAccessibilityConnected = connected) }
    }

    fun setWakeEngineLabel(label: String) {
        _state.update { it.copy(wakeEngineLabel = label) }
    }

    fun incrementWakeCount() {
        _state.update { it.copy(wakeDetectionsToday = it.wakeDetectionsToday + 1) }
    }

    fun setError(error: String) {
        _state.update {
            it.copy(
                phase = AssistantPhase.ERROR,
                jarvisMessage = error,
                lastError = error
            )
        }
    }

    fun addHistory(record: InteractionRecord) {
        _state.update {
            it.copy(history = (listOf(record) + it.history).take(40))
        }
    }

    fun clearHistory() {
        _state.update { it.copy(history = emptyList()) }
    }
}
