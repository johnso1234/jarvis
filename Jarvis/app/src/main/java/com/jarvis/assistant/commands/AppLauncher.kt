package com.jarvis.assistant.commands

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import java.util.Locale

data class InstalledApp(
    val label: String,
    val packageName: String
)

class AppLauncher(private val context: Context) {
    @Volatile
    private var installedAppsCache: List<InstalledApp>? = null

    private val aliases = mapOf(
        "yt" to "youtube",
        "you tube" to "youtube",
        "insta" to "instagram",
        "ig" to "instagram",
        "wa" to "whatsapp",
        "whats app" to "whatsapp",
        "fb" to "facebook",
        "x" to "twitter",
        "play store" to "google play store",
        "settings" to "settings",
        "camera" to "camera",
        "maps" to "google maps",
        "mail" to "gmail",
        "browser" to "chrome"
    )

    fun listInstalledApps(): List<InstalledApp> {
        installedAppsCache?.let { return it }
        return synchronized(this) {
            installedAppsCache ?: queryInstalledApps().also { installedAppsCache = it }
        }
    }

    private fun queryInstalledApps(): List<InstalledApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolved.map { info ->
            InstalledApp(
                label = info.loadLabel(pm).toString().trim(),
                packageName = info.activityInfo.packageName
            )
        }.distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.US) }
    }

    fun warmInstalledAppsCache() {
        listInstalledApps()
    }

    fun findApp(query: String): InstalledApp? {
        val normalized = normalize(aliases[query.lowercase(Locale.US).trim()] ?: query)
        if (normalized.isEmpty()) return null
        val apps = listInstalledApps()

        // 1. Exact label match
        apps.firstOrNull { normalize(it.label) == normalized }?.let { return it }

        // 2. Starts with match
        apps.firstOrNull { normalize(it.label).startsWith(normalized) }?.let { return it }

        // 3. Label contains query
        apps.firstOrNull { normalize(it.label).contains(normalized) }?.let { return it }

        // 4. Package name contains query (helps when OEM labels differ)
        apps.firstOrNull { it.packageName.lowercase(Locale.US).contains(normalized) }?.let { return it }

        return null
    }

    fun openApp(appName: String): InstalledApp? {
        val app = findApp(appName) ?: return null
        val launchIntent = context.packageManager.getLaunchIntentForPackage(app.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            ?: return null
        val started = runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
        return if (started) app else null
    }

    fun searchInApp(appName: String, query: String): Pair<Boolean, String> {
        val lower = appName.lowercase(Locale.US).trim()
        val encoded = Uri.encode(query)

        val intent: Intent = when {
            lower.contains("youtube") || lower == "yt" -> {
                val ytIntent = Intent(Intent.ACTION_SEARCH).apply {
                    setPackage("com.google.android.youtube")
                    putExtra("query", query)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                if (canHandle(ytIntent)) ytIntent else Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/results?search_query=$encoded")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            lower.contains("spotify") -> {
                val spotifyIntent = Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:$encoded"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (canHandle(spotifyIntent)) spotifyIntent else Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://open.spotify.com/search/$encoded")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            lower.contains("map") -> {
                Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            lower.contains("play store") || lower == "playstore" -> {
                Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=$encoded"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            lower.contains("chrome") || lower.contains("browser") -> {
                val chromeIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/search?q=$encoded")
                ).apply {
                    setPackage("com.android.chrome")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (canHandle(chromeIntent)) chromeIntent else Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/search?q=$encoded")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            lower.contains("google") -> {
                val gSearch = Intent(Intent.ACTION_WEB_SEARCH).apply {
                    putExtra(SearchManager.QUERY, query)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (canHandle(gSearch)) gSearch else Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/search?q=$encoded")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            lower.contains("amazon") -> {
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.amazon.com/s?k=$encoded"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            lower.contains("reddit") -> {
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.reddit.com/search/?q=$encoded"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            else -> {
                val app = findApp(appName)
                val appSearch = if (app != null) {
                    Intent(Intent.ACTION_SEARCH).apply {
                        setPackage(app.packageName)
                        putExtra(SearchManager.QUERY, query)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                } else null

                if (appSearch != null && canHandle(appSearch)) {
                    appSearch
                } else {
                    return searchWeb(query)
                }
            }
        }

        val ok = runCatching { context.startActivity(intent); true }.getOrDefault(false)
        val prettyApp = appName.replaceFirstChar { it.uppercase() }
        return ok to if (ok) {
            "Searching $prettyApp for “$query”."
        } else {
            "I couldn't launch search in $prettyApp."
        }
    }

    fun searchWeb(query: String): Pair<Boolean, String> {
        val encoded = Uri.encode(query)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val ok = runCatching { context.startActivity(intent); true }.getOrDefault(false)
        return ok to if (ok) "Searching Google for “$query”." else "I couldn't open a browser for that search."
    }

    private fun canHandle(intent: Intent): Boolean =
        intent.resolveActivity(context.packageManager) != null

    private fun normalize(value: String): String =
        value.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
}
