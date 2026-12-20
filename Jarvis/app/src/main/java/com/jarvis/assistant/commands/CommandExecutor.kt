package com.jarvis.assistant.commands

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.MediaStore
import android.view.KeyEvent
import com.jarvis.assistant.core.JarvisPermissions
import com.jarvis.assistant.core.JarvisSettings
import com.jarvis.assistant.core.JarvisState
import com.jarvis.assistant.service.JarvisAccessibilityService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CommandExecutor(private val context: Context) {

    private val appLauncher = AppLauncher(context)
    private val contactsResolver = ContactsResolver(context)
    private val weatherClient = WeatherClient(context)

    fun warmAppCache() {
        appLauncher.warmInstalledAppsCache()
    }

    suspend fun execute(command: ParsedCommand, settings: JarvisSettings): CommandResult {
        return when (command) {
            is ParsedCommand.OpenApp -> {
                if (!settings.enableAppControl) {
                    return CommandResult("App control is disabled in Settings, ${settings.userTitle}.", category = "App", succeeded = false)
                }
                val app = withContext(Dispatchers.IO) { appLauncher.openApp(command.appName) }
                if (app != null) {
                    val line = JarvisPersonality.openingApp(app.label)
                    CommandResult(
                        spokenResponse = "",
                        displayResponse = line,
                        category = "App",
                        succeeded = true,
                        shouldDismissQuickly = true
                    )
                } else {
                    CommandResult(
                        "I couldn't find an app called ${command.appName}.",
                        category = "App",
                        succeeded = false
                    )
                }
            }

            is ParsedCommand.SearchInApp -> {
                if (!settings.enableAppControl) {
                    return CommandResult("App control is disabled in Settings.", category = "Search", succeeded = false)
                }
                val (ok, message) = withContext(Dispatchers.IO) {
                    appLauncher.searchInApp(command.appName, command.query)
                }
                CommandResult(message, message, category = "Search", succeeded = ok, shouldDismissQuickly = ok)
            }

            is ParsedCommand.WebSearch -> {
                val (ok, message) = appLauncher.searchWeb(command.query)
                CommandResult(message, message, category = "Search", succeeded = ok, shouldDismissQuickly = ok)
            }

            is ParsedCommand.CallContact -> {
                if (!settings.enableCalls) {
                    return CommandResult("Calling is disabled in Settings.", category = "Call", succeeded = false)
                }
                executeCall(command.query, settings)
            }

            is ParsedCommand.PrepareText -> executePrepareText(command.recipient, command.message)

            is ParsedCommand.RecordVideo -> executeRecordVideo()

            is ParsedCommand.Weather -> {
                if (!settings.enableWeather) {
                    return CommandResult("Weather updates are disabled in Settings.", category = "Weather", succeeded = false)
                }
                val result = weatherClient.getWeather(command.city, settings.weatherCityFallback)
                result.fold(
                    onSuccess = { CommandResult(it, it, category = "Weather", succeeded = true) },
                    onFailure = {
                        CommandResult(
                            "I couldn't reach the weather service just now. Check your connection.",
                            category = "Weather",
                            succeeded = false
                        )
                    }
                )
            }

            is ParsedCommand.SetTimer -> executeTimer(command.durationSeconds, command.label)

            is ParsedCommand.SetAlarm -> executeAlarm(command.hour24, command.minute, command.label)

            is ParsedCommand.TakeScreenshot -> {
                if (!settings.enableSystemControls) {
                    return CommandResult("System controls are disabled in Settings.", category = "System", succeeded = false)
                }
                val ok = JarvisAccessibilityService.takeScreenshot()
                if (ok) {
                    CommandResult("Capturing screenshot…", category = "System", succeeded = true, shouldDismissQuickly = true)
                } else {
                    CommandResult(
                        "Enable Jarvis System Control in Accessibility settings so I can take screenshots.",
                        category = "System",
                        succeeded = false
                    )
                }
            }

            is ParsedCommand.Flashlight -> {
                if (!settings.enableSystemControls) {
                    return CommandResult("System controls are disabled in Settings.", category = "System", succeeded = false)
                }
                executeFlashlight(command.turnOn)
            }

            is ParsedCommand.PlayMusic -> executePlayMusic(command.query)

            is ParsedCommand.MediaControl -> executeMediaControl(command.action)

            is ParsedCommand.VolumeControl -> executeVolume(command.mode, command.percent)

            is ParsedCommand.SystemNav -> {
                if (!settings.enableSystemControls) {
                    return CommandResult("System controls are disabled in Settings.", category = "System", succeeded = false)
                }
                executeNav(command.action)
            }

            is ParsedCommand.TimeQuery -> {
                val time = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
                CommandResult("It's $time, ${settings.userTitle}.", category = "Info", succeeded = true)
            }

            is ParsedCommand.DateQuery -> {
                val date = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(Date())
                CommandResult("Today is $date.", category = "Info", succeeded = true)
            }

            is ParsedCommand.BatteryQuery -> {
                val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
                val pct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
                val reply = if (pct in 0..100) {
                    val remark = when {
                        pct <= 15 -> " Might want a charger shortly."
                        pct >= 90 -> " Plenty of power to spare."
                        else -> ""
                    }
                    "Battery is at $pct percent.$remark"
                } else {
                    "I couldn't read the battery level right now."
                }
                CommandResult(reply, category = "System", succeeded = pct >= 0)
            }

            is ParsedCommand.Dismiss -> CommandResult(
                JarvisPersonality.dismissLine(settings.userTitle),
                category = "System",
                succeeded = true,
                shouldDismissQuickly = true
            )

            is ParsedCommand.Conversation -> {
                val answer = JarvisPersonality.answerConversation(command.prompt, settings)
                CommandResult(answer.text, answer.text, category = "Chat", succeeded = answer.succeeded)
            }
        }
    }

    private suspend fun executeCall(query: String, settings: JarvisSettings): CommandResult {
        val contact = withContext(Dispatchers.IO) { contactsResolver.resolve(query) }
        if (contact == null) {
            val message = if (!JarvisPermissions.hasContacts(context)) {
                "Please grant Contacts permission so I can look up $query."
            } else {
                "I couldn't find $query in your contacts."
            }
            return CommandResult(message, category = "Call", succeeded = false)
        }

        val uri = Uri.parse("tel:${Uri.encode(contact.phoneNumber)}")
        val canDirectCall = JarvisPermissions.hasPhoneCall(context) && !settings.confirmBeforeCalling
        val intent = Intent(if (canDirectCall) Intent.ACTION_CALL else Intent.ACTION_DIAL, uri)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        val ok = runCatching { context.startActivity(intent); true }.getOrDefault(false)
        return if (ok) {
            val line = if (canDirectCall) {
                JarvisPersonality.calling(contact.displayName)
            } else {
                "Opening dialer for ${contact.displayName}…"
            }
            CommandResult(line, line, category = "Call", succeeded = true, shouldDismissQuickly = true)
        } else {
            CommandResult("I couldn't place a call to ${contact.displayName}.", category = "Call", succeeded = false)
        }
    }

    private suspend fun executePrepareText(recipient: String, message: String): CommandResult {
        val contact = withContext(Dispatchers.IO) { contactsResolver.resolve(recipient) }
        if (contact == null) {
            val detail = if (!JarvisPermissions.hasContacts(context)) {
                "Grant Contacts permission so I can look up $recipient."
            } else {
                "I couldn't find $recipient in your contacts."
            }
            return CommandResult(detail, category = "Message", succeeded = false)
        }

        val intent = Intent(
            Intent.ACTION_SENDTO,
            Uri.parse("smsto:${Uri.encode(contact.phoneNumber)}")
        ).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching { context.startActivity(intent); true }.getOrDefault(false)
        return if (opened) {
            CommandResult(
                "Opening a message to ${contact.displayName}. Review it and tap Send when you're ready.",
                category = "Message",
                succeeded = true,
                shouldDismissQuickly = true
            )
        } else {
            CommandResult("I couldn't open a messaging app for ${contact.displayName}.", category = "Message", succeeded = false)
        }
    }

    private fun executeRecordVideo(): CommandResult {
        val intent = Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val opened = runCatching { context.startActivity(intent); true }.getOrDefault(false)
        return if (opened) {
            CommandResult(
                "Opening the camera in video mode. Tap Record when you're ready.",
                category = "Camera",
                succeeded = true,
                shouldDismissQuickly = true
            )
        } else {
            CommandResult("I couldn't open a camera app in video mode.", category = "Camera", succeeded = false)
        }
    }

    private fun executeTimer(durationSeconds: Int, label: String): CommandResult {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, durationSeconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ok = runCatching { context.startActivity(intent); true }.getOrDefault(false)
        val formatted = formatDuration(durationSeconds)
        return if (ok) {
            CommandResult("Setting a timer for $formatted…", category = "Timer", succeeded = true, shouldDismissQuickly = true)
        } else {
            CommandResult("No clock app handled that timer request.", category = "Timer", succeeded = false)
        }
    }

    private fun executeAlarm(hour: Int, minute: Int, label: String): CommandResult {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ok = runCatching { context.startActivity(intent); true }.getOrDefault(false)
        val displayTime = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
        return if (ok) {
            CommandResult("Alarm set for $displayTime.", category = "Alarm", succeeded = true, shouldDismissQuickly = true)
        } else {
            CommandResult("I couldn't set an alarm with your clock app.", category = "Alarm", succeeded = false)
        }
    }

    private fun executeFlashlight(turnOn: Boolean?): CommandResult {
        val camManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return CommandResult("Camera service is unavailable.", category = "System", succeeded = false)

        val flashCamId = runCatching {
            camManager.cameraIdList.firstOrNull { id ->
                camManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull() ?: return CommandResult("This device doesn't have a usable flashlight.", category = "System", succeeded = false)

        val target = turnOn ?: !JarvisState.state.value.isFlashlightOn
        val ok = runCatching {
            camManager.setTorchMode(flashCamId, target)
            true
        }.getOrDefault(false)

        return if (ok) {
            JarvisState.setFlashlightOn(target)
            val reply = if (target) "Flashlight on." else "Flashlight off."
            CommandResult(reply, category = "System", succeeded = true, shouldDismissQuickly = true)
        } else {
            CommandResult("I couldn't toggle the flashlight right now.", category = "System", succeeded = false)
        }
    }

    private fun executePlayMusic(query: String?): CommandResult {
        val intent = if (!query.isNullOrBlank()) {
            Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                putExtra(android.app.SearchManager.QUERY, query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_MUSIC)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        val ok = runCatching { context.startActivity(intent); true }.getOrDefault(false)
        if (!ok && query.isNullOrBlank()) {
            // Fallback to Spotify or YouTube Music via AppLauncher
            val fallback = appLauncher.openApp("spotify") ?: appLauncher.openApp("music")
            if (fallback != null) {
                return CommandResult("Playing music on ${fallback.label}…", category = "Music", succeeded = true, shouldDismissQuickly = true)
            }
        }
        if (query.isNullOrBlank()) {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
            return CommandResult("Playing music…", category = "Music", succeeded = true, shouldDismissQuickly = true)
        }
        return if (ok) {
            CommandResult("Playing $query…", category = "Music", succeeded = true, shouldDismissQuickly = true)
        } else {
            appLauncher.searchInApp("spotify", query).let { (s, msg) ->
                CommandResult(msg, category = "Music", succeeded = s, shouldDismissQuickly = s)
            }
        }
    }

    private fun executeMediaControl(action: MediaAction): CommandResult {
        val key = when (action) {
            MediaAction.PLAY_PAUSE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            MediaAction.NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
            MediaAction.PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            MediaAction.STOP -> KeyEvent.KEYCODE_MEDIA_STOP
        }
        dispatchMediaKey(key)
        val reply = when (action) {
            MediaAction.PLAY_PAUSE -> "Done."
            MediaAction.NEXT -> "Skipping to the next track."
            MediaAction.PREVIOUS -> "Going back a track."
            MediaAction.STOP -> "Stopping playback."
        }
        return CommandResult(reply, category = "Music", succeeded = true, shouldDismissQuickly = true)
    }

    private fun dispatchMediaKey(keyCode: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    private fun executeVolume(mode: VolumeMode, percent: Int?): CommandResult {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return CommandResult("Audio manager is unavailable.", category = "System", succeeded = false)
        return when (mode) {
            VolumeMode.UP -> {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                CommandResult("Turning volume up.", category = "System", succeeded = true, shouldDismissQuickly = true)
            }
            VolumeMode.DOWN -> {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                CommandResult("Turning volume down.", category = "System", succeeded = true, shouldDismissQuickly = true)
            }
            VolumeMode.MUTE -> {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                CommandResult("Audio muted.", category = "System", succeeded = true, shouldDismissQuickly = true)
            }
            VolumeMode.SET_PERCENT -> {
                val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                val target = ((percent ?: 50) / 100f * max).toInt().coerceIn(0, max)
                am.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
                CommandResult("Volume set to ${percent ?: 50} percent.", category = "System", succeeded = true, shouldDismissQuickly = true)
            }
        }
    }

    private fun executeNav(action: NavAction): CommandResult {
        val ok = when (action) {
            NavAction.HOME -> JarvisAccessibilityService.goHome()
            NavAction.BACK -> JarvisAccessibilityService.goBack()
            NavAction.RECENTS -> JarvisAccessibilityService.openRecents()
            NavAction.NOTIFICATIONS -> JarvisAccessibilityService.openNotifications()
            NavAction.QUICK_SETTINGS -> JarvisAccessibilityService.openQuickSettings()
            NavAction.LOCK_SCREEN -> JarvisAccessibilityService.lockScreen()
        }
        return if (ok) {
            CommandResult("Done.", category = "System", succeeded = true, shouldDismissQuickly = true)
        } else {
            CommandResult(
                "Enable Jarvis System Control in Accessibility settings for that action.",
                category = "System",
                succeeded = false
            )
        }
    }

    private fun formatDuration(totalSeconds: Int): String {
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return buildList {
            if (hours > 0) add("$hours ${if (hours == 1) "hour" else "hours"}")
            if (minutes > 0) add("$minutes ${if (minutes == 1) "minute" else "minutes"}")
            if (seconds > 0) add("$seconds ${if (seconds == 1) "second" else "seconds"}")
        }.joinToString(" ")
    }
}
