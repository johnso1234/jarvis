package com.jarvis.assistant.commands

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.LocationManager
import android.os.Build
import com.jarvis.assistant.core.JarvisPermissions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Fetches live weather using Open-Meteo (free, no API key required).
 */
class WeatherClient(private val context: Context) {

    suspend fun getWeather(cityOverride: String?, fallbackCity: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (lat, lon, displayLocation) = resolveLocation(cityOverride, fallbackCity)
                val urlStr =
                    "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                        "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m" +
                        "&temperature_unit=celsius&wind_speed_unit=kmh"
                val json = httpGetJson(urlStr)
                val current = json.getJSONObject("current")
                val temp = current.getDouble("temperature_2m").roundToInt()
                val feelsLike = current.getDouble("apparent_temperature").roundToInt()
                val humidity = current.getInt("relative_humidity_2m")
                val wind = current.getDouble("wind_speed_10m").roundToInt()
                val code = current.getInt("weather_code")
                val condition = weatherCodeDescription(code)

                "Currently in $displayLocation it's $temp°C and $condition, feels like $feelsLike°C. " +
                    "Humidity is $humidity% with winds around $wind km/h."
            }
        }

    @SuppressLint("MissingPermission")
    private fun resolveLocation(cityOverride: String?, fallbackCity: String): Triple<Double, Double, String> {
        if (!cityOverride.isNullOrBlank()) {
            return geocodeCity(cityOverride)
        }

        if (JarvisPermissions.hasLocation(context)) {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val loc = runCatching {
                lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                    ?: lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    ?: lm?.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
            }.getOrNull()

            if (loc != null) {
                val cityName = runCatching {
                    @Suppress("DEPRECATION")
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        Geocoder(context, Locale.getDefault())
                            .getFromLocation(loc.latitude, loc.longitude, 1)
                            ?.firstOrNull()?.locality
                    } else {
                        null
                    }
                }.getOrNull() ?: "your area"
                return Triple(loc.latitude, loc.longitude, cityName)
            }
        }

        return geocodeCity(fallbackCity.ifBlank { "London" })
    }

    private fun geocodeCity(city: String): Triple<Double, Double, String> {
        val encoded = URLEncoder.encode(city, "UTF-8")
        val json = httpGetJson(
            "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json"
        )
        val results = json.optJSONArray("results")
            ?: throw IllegalStateException("I couldn't find weather data for $city.")
        if (results.length() == 0) {
            throw IllegalStateException("I couldn't find a location named $city.")
        }
        val first = results.getJSONObject(0)
        val lat = first.getDouble("latitude")
        val lon = first.getDouble("longitude")
        val name = first.optString("name", city)
        return Triple(lat, lon, name)
    }

    private fun httpGetJson(urlString: String): JSONObject {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6000
            readTimeout = 6000
        }
        return try {
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val body = stream.bufferedReader().use { it.readText() }
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("Weather service returned HTTP ${conn.responseCode}.")
            }
            JSONObject(body)
        } finally {
            conn.disconnect()
        }
    }

    private fun weatherCodeDescription(code: Int): String = when (code) {
        0 -> "clear sky"
        1 -> "mainly clear"
        2 -> "partly cloudy"
        3 -> "overcast"
        45, 48 -> "foggy"
        51, 53, 55 -> "drizzling"
        61, 63, 65 -> "raining"
        66, 67 -> "freezing rain"
        71, 73, 75 -> "snowing"
        77 -> "snow grains"
        80, 81, 82 -> "rain showers"
        85, 86 -> "snow showers"
        95 -> "thunderstorms"
        96, 99 -> "thunderstorms with hail"
        else -> "moderate conditions"
    }
}
