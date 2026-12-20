package com.jarvis.assistant.commands

import java.util.Locale

object CommandParser {

    private val wakePrefixRegex = Regex(
        "^(?:(?:hey|hi|ok|okay|yo)\\s+)?jarvis[,\\s]*",
        RegexOption.IGNORE_CASE
    )

    fun stripWakeWord(raw: String): String =
        raw.trim().replace(wakePrefixRegex, "").trim()

    fun parse(rawInput: String): ParsedCommand {
        val cleaned = stripWakeWord(rawInput)
            .replace(Regex("[?!.]+$"), "")
            .trim()
        if (cleaned.isEmpty()) return ParsedCommand.Conversation("")

        val lower = cleaned.lowercase(Locale.US)

        // Dismiss / Stop listening
        if (lower in setOf("never mind", "nevermind", "cancel", "dismiss", "close", "stop listening", "nothing")) {
            return ParsedCommand.Dismiss
        }

        // Open <app> and search for <query>
        Regex("^(?:open|launch|start)\\s+(.+?)\\s+(?:and\\s+)?(?:search|look\\s+up|find)(?:\\s+for)?\\s+(.+)$", RegexOption.IGNORE_CASE)
            .find(cleaned)?.let { match ->
                val app = match.groupValues[1].trim()
                val query = match.groupValues[2].trim()
                if (app.isNotEmpty() && query.isNotEmpty()) {
                    return ParsedCommand.SearchInApp(app, query)
                }
            }

        // Search <app> for <query> / Search for <query> on <app>
        Regex("^search\\s+(youtube|chrome|google|spotify|maps|play\\s+store|amazon|reddit|instagram|tiktok)\\s+(?:for\\s+)?(.+)$", RegexOption.IGNORE_CASE)
            .find(cleaned)?.let { match ->
                return ParsedCommand.SearchInApp(
                    appName = match.groupValues[1].trim(),
                    query = match.groupValues[2].trim()
                )
            }
        Regex("^(?:search|look\\s+up|find)(?:\\s+for)?\\s+(.+?)\\s+(?:on|in)\\s+(youtube|chrome|google|spotify|maps|play\\s+store|amazon|reddit|instagram|tiktok)$", RegexOption.IGNORE_CASE)
            .find(cleaned)?.let { match ->
                return ParsedCommand.SearchInApp(
                    appName = match.groupValues[2].trim(),
                    query = match.groupValues[1].trim()
                )
            }

        // General web search
        Regex("^(?:google|search(?:\\s+the\\s+web)?(?:\\s+for)?|look\\s+up)\\s+(.+)$", RegexOption.IGNORE_CASE)
            .find(cleaned)?.let { match ->
                val query = match.groupValues[1].trim()
                if (query.isNotEmpty()) return ParsedCommand.WebSearch(query)
            }

        // Prepare a text message for the user to review and send.
        Regex(
            "^(?:text|message|send\\s+(?:a\\s+)?text\\s+to|send\\s+(?:a\\s+)?message\\s+to)\\s+(.+?)\\s+(?:saying|that\\s+says|with\\s+(?:the\\s+)?message)\\s+(.+)$",
            RegexOption.IGNORE_CASE
        ).find(cleaned)?.let { match ->
            val recipient = match.groupValues[1].trim()
            val message = match.groupValues[2].trim()
            if (recipient.isNotEmpty() && message.isNotEmpty()) {
                return ParsedCommand.PrepareText(recipient, message)
            }
        }

        if (lower in setOf(
                "record video", "record a video", "take video", "take a video",
                "open video camera", "start video", "start video recording", "start recording video"
            )
        ) {
            return ParsedCommand.RecordVideo
        }

        // Calls
        Regex("^(?:call|phone|dial|ring)(?:\\s+up)?\\s+(.+)$", RegexOption.IGNORE_CASE)
            .find(cleaned)?.let { match ->
                val target = match.groupValues[1]
                    .replace(Regex("^my\\s+", RegexOption.IGNORE_CASE), "")
                    .trim()
                if (target.isNotEmpty()) return ParsedCommand.CallContact(target)
            }

        // Screenshot
        if (lower.contains("screenshot") || lower.contains("screen shot") || lower.contains("capture screen")) {
            return ParsedCommand.TakeScreenshot
        }

        // Flashlight / Torch
        if (lower.contains("flashlight") || lower.contains("torch")) {
            return when {
                lower.contains("turn off") || lower.contains("disable") || lower.contains("switch off") || lower.endsWith(" off") ->
                    ParsedCommand.Flashlight(false)
                lower.contains("turn on") || lower.contains("enable") || lower.contains("switch on") || lower.endsWith(" on") ->
                    ParsedCommand.Flashlight(true)
                else -> ParsedCommand.Flashlight(null)
            }
        }

        // Timer
        if (lower.contains("timer")) {
            parseTimerSeconds(lower)?.let { seconds ->
                val label = Regex("timer\\s+(?:called|named|for\\s+label)\\s+(.+)$", RegexOption.IGNORE_CASE)
                    .find(cleaned)?.groupValues?.get(1)?.trim()
                    .orEmpty()
                    .ifEmpty { "Jarvis Timer" }
                return ParsedCommand.SetTimer(seconds, label)
            }
        }

        // Alarm
        if (lower.contains("alarm")) {
            parseAlarmTime(lower)?.let { (hour, minute) ->
                return ParsedCommand.SetAlarm(hour, minute, "Jarvis Alarm")
            }
        }

        // Weather
        if (lower.contains("weather") || lower.contains("temperature") || lower.contains("forecast") ||
            lower.contains("rain today") || lower.contains("is it cold") || lower.contains("is it hot")
        ) {
            val city = Regex("(?:in|at|for)\\s+([a-zA-Z\\s]+)$", RegexOption.IGNORE_CASE)
                .find(cleaned)
                ?.groupValues?.get(1)
                ?.replace(Regex("\\b(today|now|right now|tomorrow|outside)\\b", RegexOption.IGNORE_CASE), "")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            return ParsedCommand.Weather(city)
        }

        // Media controls
        when {
            lower in setOf("pause music", "pause", "pause song", "stop music", "resume music", "resume") ->
                return ParsedCommand.MediaControl(
                    if (lower.contains("stop")) MediaAction.STOP else MediaAction.PLAY_PAUSE
                )
            lower.contains("next song") || lower.contains("next track") || lower == "skip song" || lower == "skip" ->
                return ParsedCommand.MediaControl(MediaAction.NEXT)
            lower.contains("previous song") || lower.contains("previous track") || lower.contains("last song") ->
                return ParsedCommand.MediaControl(MediaAction.PREVIOUS)
        }

        // Play music
        Regex("^play\\s+(?:some\\s+)?(?:music|songs?|tracks?)?\\s*(.*)$", RegexOption.IGNORE_CASE)
            .find(cleaned)?.let { match ->
                if (lower.startsWith("play ")) {
                    val rest = match.groupValues[1]
                        .replace(Regex("^(?:on\\s+spotify|please)$", RegexOption.IGNORE_CASE), "")
                        .trim()
                        .takeIf { it.isNotEmpty() }
                    return ParsedCommand.PlayMusic(rest)
                }
            }

        // Volume controls
        if (lower.contains("volume") || lower == "mute" || lower == "unmute") {
            Regex("volume\\s+(?:to\\s+)?(\\d{1,3})\\s*%?").find(lower)?.let {
                val pct = it.groupValues[1].toIntOrNull()?.coerceIn(0, 100) ?: 50
                return ParsedCommand.VolumeControl(VolumeMode.SET_PERCENT, pct)
            }
            return when {
                lower.contains("mute") && !lower.contains("unmute") -> ParsedCommand.VolumeControl(VolumeMode.MUTE)
                lower.contains("up") || lower.contains("louder") || lower.contains("increase") || lower.contains("raise") ->
                    ParsedCommand.VolumeControl(VolumeMode.UP)
                lower.contains("down") || lower.contains("quieter") || lower.contains("lower") || lower.contains("decrease") ->
                    ParsedCommand.VolumeControl(VolumeMode.DOWN)
                else -> ParsedCommand.VolumeControl(VolumeMode.UP)
            }
        }

        // System navigation
        when {
            lower in setOf("go home", "home screen", "go to home screen") ->
                return ParsedCommand.SystemNav(NavAction.HOME)
            lower in setOf("go back", "back") ->
                return ParsedCommand.SystemNav(NavAction.BACK)
            lower.contains("recents") || lower.contains("recent apps") || lower.contains("app switcher") ->
                return ParsedCommand.SystemNav(NavAction.RECENTS)
            lower.contains("open notifications") || lower.contains("show notifications") || lower.contains("pull down notifications") ->
                return ParsedCommand.SystemNav(NavAction.NOTIFICATIONS)
            lower.contains("quick settings") || lower.contains("control center") ->
                return ParsedCommand.SystemNav(NavAction.QUICK_SETTINGS)
            lower in setOf("lock screen", "lock the phone", "lock phone", "sleep screen") ->
                return ParsedCommand.SystemNav(NavAction.LOCK_SCREEN)
        }

        // Open app
        Regex("^(?:open|launch|start|run)\\s+(.+)$", RegexOption.IGNORE_CASE)
            .find(cleaned)?.let { match ->
                val app = match.groupValues[1]
                    .replace(Regex("^the\\s+", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("\\s+app$", RegexOption.IGNORE_CASE), "")
                    .trim()
                if (app.isNotEmpty()) return ParsedCommand.OpenApp(app)
            }

        // Time / Date / Battery quick queries
        if (lower.contains("what time") || lower.contains("what's the time") || lower == "time") {
            return ParsedCommand.TimeQuery
        }
        if (lower.contains("what date") || lower.contains("what's the date") || lower.contains("what day is it") || lower.contains("today's date")) {
            return ParsedCommand.DateQuery
        }
        if (lower.contains("battery") || lower.contains("charge level") || lower.contains("how much charge")) {
            return ParsedCommand.BatteryQuery
        }

        // General question / conversation
        return ParsedCommand.Conversation(cleaned)
    }

    private fun parseTimerSeconds(lower: String): Int? {
        var total = 0
        Regex("(\\d+)\\s*(?:hour|hours|hr|hrs)").find(lower)?.let {
            total += (it.groupValues[1].toIntOrNull() ?: 0) * 3600
        }
        Regex("(\\d+)\\s*(?:minute|minutes|min|mins)").find(lower)?.let {
            total += (it.groupValues[1].toIntOrNull() ?: 0) * 60
        }
        Regex("(\\d+)\\s*(?:second|seconds|sec|secs)").find(lower)?.let {
            total += (it.groupValues[1].toIntOrNull() ?: 0)
        }
        if (total == 0 && lower.contains("half an hour")) total = 1800
        if (total == 0 && lower.contains("a minute")) total = 60
        return total.takeIf { it > 0 }
    }

    private fun parseAlarmTime(lower: String): Pair<Int, Int>? {
        val match = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(a\\.?m\\.?|p\\.?m\\.?)?").find(lower) ?: return null
        var hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        val meridiem = match.groupValues[3].replace(".", "").lowercase(Locale.US)

        if (meridiem == "pm" && hour in 1..11) hour += 12
        if (meridiem == "am" && hour == 12) hour = 0
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour to minute
    }
}
