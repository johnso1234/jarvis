package com.jarvis.assistant.commands

data class CommandResult(
    val spokenResponse: String,
    val displayResponse: String = spokenResponse,
    val category: String,
    val succeeded: Boolean = true,
    val shouldDismissQuickly: Boolean = false
)

sealed interface ParsedCommand {
    data class OpenApp(val appName: String) : ParsedCommand
    data class SearchInApp(val appName: String, val query: String) : ParsedCommand
    data class WebSearch(val query: String) : ParsedCommand
    data class CallContact(val query: String) : ParsedCommand
    data class PrepareText(val recipient: String, val message: String) : ParsedCommand
    data object RecordVideo : ParsedCommand
    data class Weather(val city: String?) : ParsedCommand
    data class SetTimer(val durationSeconds: Int, val label: String) : ParsedCommand
    data class SetAlarm(val hour24: Int, val minute: Int, val label: String) : ParsedCommand
    data object TakeScreenshot : ParsedCommand
    data class Flashlight(val turnOn: Boolean?) : ParsedCommand // null = toggle
    data class PlayMusic(val query: String?) : ParsedCommand
    data class MediaControl(val action: MediaAction) : ParsedCommand
    data class VolumeControl(val mode: VolumeMode, val percent: Int? = null) : ParsedCommand
    data class SystemNav(val action: NavAction) : ParsedCommand
    data object TimeQuery : ParsedCommand
    data object DateQuery : ParsedCommand
    data object BatteryQuery : ParsedCommand
    data object Dismiss : ParsedCommand
    data class Conversation(val prompt: String) : ParsedCommand
}

enum class MediaAction { PLAY_PAUSE, NEXT, PREVIOUS, STOP }
enum class VolumeMode { UP, DOWN, MUTE, SET_PERCENT }
enum class NavAction { HOME, BACK, RECENTS, NOTIFICATIONS, QUICK_SETTINGS, LOCK_SCREEN }
