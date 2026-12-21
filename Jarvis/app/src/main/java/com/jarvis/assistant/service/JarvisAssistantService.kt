package com.jarvis.assistant.service

import android.app.AlarmManager
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.jarvis.assistant.JarvisApplication
import com.jarvis.assistant.R
import com.jarvis.assistant.commands.CommandExecutor
import com.jarvis.assistant.commands.CommandParser
import com.jarvis.assistant.commands.ParsedCommand
import com.jarvis.assistant.commands.JarvisPersonality
import com.jarvis.assistant.core.AssistantPhase
import com.jarvis.assistant.core.InteractionRecord
import com.jarvis.assistant.core.JarvisPermissions
import com.jarvis.assistant.core.JarvisSettings
import com.jarvis.assistant.core.JarvisState
import com.jarvis.assistant.core.WakeWordMode
import com.jarvis.assistant.overlay.FloatingOverlayController
import com.jarvis.assistant.ui.MainActivity
import com.jarvis.assistant.voice.JarvisVoiceSpeaker
import com.jarvis.assistant.voice.OfflineWakeWordEngine
import com.jarvis.assistant.voice.SpeechCommandListener
import com.jarvis.assistant.voice.VoskModelManager
import com.jarvis.assistant.voice.WakeWordDetector
import com.jarvis.assistant.voice.WakeWordMatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class JarvisAssistantService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var speaker: JarvisVoiceSpeaker? = null
    private lateinit var speechListener: SpeechCommandListener
    private lateinit var commandExecutor: CommandExecutor
    private lateinit var overlayController: FloatingOverlayController
    private lateinit var wakeDetector: WakeWordDetector
    private lateinit var offlineWakeEngine: OfflineWakeWordEngine

    @Volatile
    private var usingOfflineEngine = false

    @Volatile
    private var userStoppedManually = false

    @Volatile
    private var currentSettings: JarvisSettings = JarvisSettings()

    @Volatile
    private var isInActiveSession = false

    @Volatile
    private var isWakeChecking = false

    private var settingsJob: Job? = null
    private var resumeWakeJob: Job? = null
    private var commandWakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        speechListener = SpeechCommandListener(this)
        commandExecutor = CommandExecutor(this)
        serviceScope.launch(Dispatchers.IO) {
            commandExecutor.warmAppCache()
        }
        overlayController = FloatingOverlayController(
            context = this,
            onTapListen = { startActiveCommandSession(skipGreeting = true) },
            onSubmitText = { text -> executeText(this, text) },
            onDismissed = { onOverlayDismissed() }
        )
        wakeDetector = WakeWordDetector(
            scope = serviceScope,
            onVoiceActivityDetected = { onVadTriggered() },
            onAudioLevel = { level ->
                if (!isInActiveSession) {
                    JarvisState.setAudioLevel(level * 0.6f)
                }
            }
        )
        offlineWakeEngine = OfflineWakeWordEngine(
            context = this,
            scope = serviceScope,
            onWakeWordDetected = { phrase ->
                serviceScope.launch {
                    if (!isInActiveSession && currentSettings.wakeWordEnabled) {
                        val match = WakeWordMatcher.match(phrase, currentSettings.customWakeAliases)
                        onWakeWordConfirmed(match.inlineCommand)
                    }
                }
            },
            onAudioLevel = { level ->
                if (!isInActiveSession) {
                    JarvisState.setAudioLevel(level * 0.6f)
                }
            },
            onEngineError = { err ->
                serviceScope.launch {
                    // Fall back cleanly to VAD + SpeechRecognizer if offline model errors
                    if (usingOfflineEngine && currentSettings.wakeWordEnabled && !isInActiveSession) {
                        usingOfflineEngine = false
                        JarvisState.setWakeEngineLabel("VAD Fallback ($err)")
                        ensureWakeLoopRunning()
                    }
                }
            }
        )

        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        commandWakeLock = pm?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "Jarvis::CommandSession"
        )

        val app = application as JarvisApplication
        settingsJob = serviceScope.launch {
            app.preferences.settingsFlow.collectLatest { settings ->
                currentSettings = settings
                wakeDetector.configure(settings.wakeWordSensitivity, settings.wakeWordMode)
                offlineWakeEngine.configure(settings.customWakeAliases)
                speaker?.applySettings(
                    settings.selectedVoiceName,
                    settings.speechRate,
                    settings.speechPitch
                )
                if (settings.instantWakeGreeting && settings.speechFeedbackEnabled) {
                    getSpeaker()
                } else {
                    releaseSpeaker()
                }
                overlayController.updateAppearance(
                    settings.floatingBarStyle,
                    settings.glowIntensity,
                    settings.themeStyle,
                    settings.glassOpacity,
                    settings.expandedChatHeightFraction
                )
                if (JarvisState.state.value.isServiceRunning && !isInActiveSession && !isWakeChecking) {
                    if (settings.wakeWordEnabled) {
                        ensureWakeLoopRunning()
                    } else {
                        stopAllWakeEngines()
                        JarvisState.setPhase(AssistantPhase.IDLE, "Wake word paused")
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START

        if (action == ACTION_STOP) {
            userStoppedManually = true
            stopServiceGracefully()
            return START_NOT_STICKY
        }

        userStoppedManually = false

        if (!promoteToForeground()) {
            JarvisState.setError("Grant Microphone permission to run Jarvis in the background.")
            stopSelf()
            return START_NOT_STICKY
        }

        JarvisState.setServiceRunning(true)

        when (action) {
            ACTION_START -> {
                if (currentSettings.wakeWordEnabled) {
                    ensureWakeLoopRunning()
                }
            }

            ACTION_RELOAD_WAKE_ENGINE -> {
                stopAllWakeEngines()
                if (currentSettings.wakeWordEnabled && !isInActiveSession) {
                    ensureWakeLoopRunning()
                }
            }

            ACTION_TRIGGER_LISTEN -> {
                startActiveCommandSession(skipGreeting = true)
            }

            ACTION_EXECUTE_TEXT -> {
                val text = intent?.getStringExtra(EXTRA_COMMAND_TEXT).orEmpty().trim()
                if (text.isNotEmpty()) {
                    executeTextCommand(text)
                }
            }

            ACTION_PREVIEW_BAR -> {
                showStylePreview()
            }

            ACTION_SPEAK_SAMPLE -> {
                val sample = "At your service, ${currentSettings.userTitle.ifBlank { "sir" }}. All systems are online and standing by."
                speakAndRelease(sample)
            }
        }

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // Keep "Hey Jarvis" wake word alive even when user swipes the app from Recents
        if (!userStoppedManually && currentSettings.wakeWordEnabled && JarvisPermissions.hasMicrophone(this)) {
            val restartIntent = Intent(applicationContext, JarvisAssistantService::class.java)
                .setAction(ACTION_START)
            val pending = PendingIntent.getForegroundService(
                applicationContext,
                99,
                restartIntent,
                PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
            )
            val alarm = getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            alarm?.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + 1200L,
                pending
            )
        }
    }

    override fun onDestroy() {
        settingsJob?.cancel()
        resumeWakeJob?.cancel()
        offlineWakeEngine.release()
        wakeDetector.stop()
        speechListener.destroy()
        releaseSpeaker()
        overlayController.destroy()
        releaseWakeLock()
        JarvisState.setServiceRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun promoteToForeground(): Boolean {
        if (!JarvisPermissions.hasMicrophone(this)) {
            return false
        }
        val notification = buildNotification()
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        }.getOrDefault(false)
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val summonIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, JarvisAssistantService::class.java).setAction(ACTION_TRIGGER_LISTEN),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, JarvisAssistantService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val engineTag = if (VoskModelManager.isModelInstalled(this)) "Offline DSP" else "VAD"
        val statusText = if (currentSettings.wakeWordEnabled) {
            "Listening for “Hey Jarvis” ($engineTag)"
        } else {
            "Ready — tap Summon to speak"
        }

        return NotificationCompat.Builder(this, JarvisApplication.CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_jarvis_notif)
            .setContentTitle("Jarvis is online")
            .setContentText(statusText)
            .setColor(ContextCompat.getColor(this, R.color.jarvis_purple))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent)
            .addAction(R.drawable.ic_jarvis_notif, "Summon", summonIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    private fun stopAllWakeEngines() {
        offlineWakeEngine.stop()
        wakeDetector.stop()
        usingOfflineEngine = false
    }

    private fun ensureWakeLoopRunning() {
        if (!currentSettings.wakeWordEnabled || isInActiveSession || isWakeChecking) return
        if (!JarvisPermissions.hasMicrophone(this)) return
        resumeWakeJob?.cancel()
        resumeWakeJob = serviceScope.launch {
            delay(200L)
            if (isInActiveSession || isWakeChecking || !currentSettings.wakeWordEnabled) return@launch

            JarvisState.setPhase(AssistantPhase.WAKE_LISTENING, "")

            if (currentSettings.wakeWordMode == WakeWordMode.HIGH_RESPONSIVENESS &&
                offlineWakeEngine.isAvailable()
            ) {
                wakeDetector.stop()
                offlineWakeEngine.configure(
                    currentSettings.customWakeAliases
                )
                val started = offlineWakeEngine.start()
                if (started) {
                    usingOfflineEngine = true
                    JarvisState.setWakeEngineLabel("Offline DSP (Vosk)")
                    return@launch
                }
            }

            // Fallback when offline Vosk model isn't downloaded yet
            usingOfflineEngine = false
            offlineWakeEngine.release()
            JarvisState.setWakeEngineLabel("Low-memory VAD")
            wakeDetector.configure(currentSettings.wakeWordSensitivity, currentSettings.wakeWordMode)
            wakeDetector.start()
        }
    }

    private fun onVadTriggered() {
        serviceScope.launch {
            if (isInActiveSession || isWakeChecking || !currentSettings.wakeWordEnabled) return@launch
            isWakeChecking = true
            wakeDetector.stop()
            // Wait briefly so AudioRecord cleanly releases microphone hardware
            delay(140L)

            if (isInActiveSession || !currentSettings.wakeWordEnabled) {
                isWakeChecking = false
                return@launch
            }

            speechListener.startListening(
                preferOffline = true,
                maxSilenceMs = 1350L,
                onPartial = { partial ->
                    val check = WakeWordMatcher.match(partial, currentSettings.customWakeAliases)
                    if (check.matched && check.inlineCommand.isBlank()) {
                        JarvisState.setTranscript(partial)
                    }
                },
                onRms = { level -> JarvisState.setAudioLevel(level * 0.5f) },
                onResult = { transcript ->
                    isWakeChecking = false
                    val match = WakeWordMatcher.match(transcript, currentSettings.customWakeAliases)
                    if (match.matched) {
                        onWakeWordConfirmed(match.inlineCommand)
                    } else {
                        ensureWakeLoopRunning()
                    }
                },
                onError = { _, _ ->
                    isWakeChecking = false
                    if (!isInActiveSession) {
                        ensureWakeLoopRunning()
                    }
                }
            )
        }
    }

    private fun onWakeWordConfirmed(inlineCommand: String) {
        JarvisState.incrementWakeCount()
        triggerHaptic()
        acquireWakeLock()

        if (inlineCommand.length >= 2) {
            isInActiveSession = true
            overlayController.show()
            JarvisState.setTranscript(inlineCommand)
            processUserCommand(inlineCommand)
        } else {
            startActiveCommandSession(skipGreeting = false)
        }
    }

    private fun startActiveCommandSession(skipGreeting: Boolean) {
        serviceScope.launch {
            resumeWakeJob?.cancel()
            isWakeChecking = false
            isInActiveSession = true
            stopAllWakeEngines()
            speechListener.cancel()
            speaker?.stop()
            acquireWakeLock()

            JarvisState.setTranscript("")
            // Pop floating overlay directly over whatever app is open — never launches MainActivity
            overlayController.show()

            if (!skipGreeting && currentSettings.speechFeedbackEnabled) {
                val greeting = JarvisPersonality.wakeGreeting(currentSettings.userTitle)
                JarvisState.setPhase(AssistantPhase.SPEAKING, greeting)
                speakAndRelease(greeting) {
                    listenForCommand()
                }
            } else {
                triggerHaptic()
                delay(140L)
                listenForCommand()
            }
        }
    }

    private fun listenForCommand() {
        if (!isInActiveSession) return
        JarvisState.setPhase(AssistantPhase.COMMAND_LISTENING, "Listening…")
        JarvisState.setTranscript("")

        speechListener.startListening(
            preferOffline = false,
            maxSilenceMs = 2300L,
            onPartial = { partial ->
                JarvisState.setTranscript(partial)
            },
            onRms = { level ->
                JarvisState.setAudioLevel(level)
            },
            onResult = { transcript ->
                val cleaned = CommandParser.stripWakeWord(transcript).ifBlank { transcript }
                JarvisState.setTranscript(cleaned)
                processUserCommand(cleaned)
            },
            onError = { code, message ->
                if (code == SpeechRecognizer.ERROR_NO_MATCH || code == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    val reply = JarvisPersonality.dismissLine(currentSettings.userTitle)
                    JarvisState.setPhase(AssistantPhase.RESPONDED, reply)
                    overlayController.scheduleAutoDismiss(2400L)
                } else {
                    JarvisState.setError(message)
                    overlayController.scheduleAutoDismiss(3200L)
                }
                isInActiveSession = false
                releaseWakeLock()
            }
        )
    }

    private fun executeTextCommand(text: String) {
        serviceScope.launch {
            resumeWakeJob?.cancel()
            isWakeChecking = false
            isInActiveSession = true
            stopAllWakeEngines()
            speechListener.cancel()
            speaker?.stop()
            acquireWakeLock()

            JarvisState.setTranscript(text)
            overlayController.show()
            processUserCommand(text)
        }
    }

    private fun processUserCommand(rawText: String) {
        serviceScope.launch {
            val parsed = CommandParser.parse(rawText)
            JarvisState.setPhase(
                AssistantPhase.THINKING,
                if (parsed is ParsedCommand.OpenApp) {
                    "Opening ${parsed.appName}…"
                } else {
                    "Thinking…"
                }
            )
            val result = withContext(Dispatchers.IO) {
                commandExecutor.execute(parsed, currentSettings)
            }

            JarvisState.addHistory(
                InteractionRecord(
                    userQuery = rawText,
                    jarvisReply = result.displayResponse,
                    category = result.category,
                    succeeded = result.succeeded
                )
            )

            val dismissMs = if (result.shouldDismissQuickly) {
                2600L
            } else {
                currentSettings.barDismissTimeoutSec * 1000L
            }

            if (currentSettings.speechFeedbackEnabled && result.spokenResponse.isNotBlank()) {
                JarvisState.setPhase(AssistantPhase.SPEAKING, result.displayResponse)
                speakAndRelease(result.spokenResponse) {
                    JarvisState.setPhase(AssistantPhase.RESPONDED, result.displayResponse)
                    overlayController.scheduleAutoDismiss(dismissMs)
                    isInActiveSession = false
                    releaseWakeLock()
                }
            } else {
                JarvisState.setPhase(AssistantPhase.RESPONDED, result.displayResponse)
                overlayController.scheduleAutoDismiss(dismissMs)
                isInActiveSession = false
                releaseWakeLock()
            }
        }
    }

    private fun showStylePreview() {
        overlayController.updateAppearance(
            currentSettings.floatingBarStyle,
            currentSettings.glowIntensity,
            currentSettings.themeStyle,
            currentSettings.glassOpacity,
            currentSettings.expandedChatHeightFraction
        )
        JarvisState.setTranscript("Hey Jarvis, what's the weather?")
        JarvisState.setPhase(
            AssistantPhase.SPEAKING,
            "All systems online, ${currentSettings.userTitle.ifBlank { "sir" }}. Looking sharp down here."
        )
        JarvisState.setAudioLevel(0.65f)
        overlayController.show()
        overlayController.scheduleAutoDismiss(4200L)
    }

    private fun speakAndRelease(text: String, onDone: () -> Unit = {}) {
        getSpeaker().speak(text, onDone)
    }

    private fun getSpeaker(): JarvisVoiceSpeaker {
        speaker?.let { return it }
        return JarvisVoiceSpeaker(this).also { created ->
            created.applySettings(
                currentSettings.selectedVoiceName,
                currentSettings.speechRate,
                currentSettings.speechPitch
            )
            speaker = created
        }
    }

    private fun releaseSpeaker() {
        speaker?.shutdown()
        speaker = null
    }

    private fun onOverlayDismissed() {
        isInActiveSession = false
        speechListener.cancel()
        if (!currentSettings.instantWakeGreeting || !currentSettings.speechFeedbackEnabled) {
            releaseSpeaker()
        }
        JarvisState.setAudioLevel(0f)
        releaseWakeLock()
        ensureWakeLoopRunning()
    }

    private fun stopServiceGracefully() {
        resumeWakeJob?.cancel()
        stopAllWakeEngines()
        speechListener.cancel()
        releaseSpeaker()
        overlayController.hide()
        isInActiveSession = false
        isWakeChecking = false
        releaseWakeLock()
        JarvisState.setServiceRunning(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun acquireWakeLock() {
        runCatching {
            if (commandWakeLock?.isHeld == false) {
                commandWakeLock?.acquire(20_000L)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (commandWakeLock?.isHeld == true) {
                commandWakeLock?.release()
            }
        }
    }

    private fun triggerHaptic() {
        if (!currentSettings.hapticFeedbackEnabled) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(38L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                v?.vibrate(VibrationEffect.createOneShot(38L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    companion object {
        private const val NOTIFICATION_ID = 7001

        const val ACTION_START = "com.jarvis.assistant.action.START"
        const val ACTION_STOP = "com.jarvis.assistant.action.STOP"
        const val ACTION_TRIGGER_LISTEN = "com.jarvis.assistant.action.TRIGGER_LISTEN"
        const val ACTION_EXECUTE_TEXT = "com.jarvis.assistant.action.EXECUTE_TEXT"
        const val ACTION_PREVIEW_BAR = "com.jarvis.assistant.action.PREVIEW_BAR"
        const val ACTION_SPEAK_SAMPLE = "com.jarvis.assistant.action.SPEAK_SAMPLE"
        const val ACTION_RELOAD_WAKE_ENGINE = "com.jarvis.assistant.action.RELOAD_WAKE_ENGINE"
        const val EXTRA_COMMAND_TEXT = "extra_command_text"

        fun start(context: Context) {
            val intent = Intent(context, JarvisAssistantService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun reloadWakeEngine(context: Context) {
            val intent = Intent(context, JarvisAssistantService::class.java)
                .setAction(ACTION_RELOAD_WAKE_ENGINE)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, JarvisAssistantService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }

        fun triggerListen(context: Context) {
            val intent = Intent(context, JarvisAssistantService::class.java)
                .setAction(ACTION_TRIGGER_LISTEN)
            ContextCompat.startForegroundService(context, intent)
        }

        fun executeText(context: Context, text: String) {
            val intent = Intent(context, JarvisAssistantService::class.java)
                .setAction(ACTION_EXECUTE_TEXT)
                .putExtra(EXTRA_COMMAND_TEXT, text)
            ContextCompat.startForegroundService(context, intent)
        }

        fun previewBar(context: Context) {
            val intent = Intent(context, JarvisAssistantService::class.java)
                .setAction(ACTION_PREVIEW_BAR)
            ContextCompat.startForegroundService(context, intent)
        }

        fun speakSample(context: Context) {
            val intent = Intent(context, JarvisAssistantService::class.java)
                .setAction(ACTION_SPEAK_SAMPLE)
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
