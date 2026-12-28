package com.autolauncher.core.weather

import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import com.autolauncher.core.log.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

data class WeatherData(
    val tempC: Int,
    val label: String,
    val code: Int,
    val updatedAtMs: Long,
) {
    val formattedTemp: String get() = "${tempC}°"
}

/**
 * Простой провайдер погоды без API-ключа (Open-Meteo).
 * Обновляет данные на Dispatchers.IO не чаще раза в 20 минут.
 */
object WeatherProvider {
    private const val TAG = "WeatherProvider"
    private const val CACHE_TTL_MS = 20L * 60L * 1000L
    // Фоллбэк-координаты, если геолокация ещё не получена.
    private const val DEFAULT_LAT = 43.1155
    private const val DEFAULT_LON = 131.8855

    private val _state = MutableStateFlow<WeatherData?>(null)
    val state: StateFlow<WeatherData?> = _state.asStateFlow()

    @Volatile
    private var lastAttemptMs = 0L

    suspend fun refreshIfNeeded(context: Context, force: Boolean = false) {
        val now = System.currentTimeMillis()
        val cached = _state.value
        if (!force && cached != null && (now - cached.updatedAtMs) < CACHE_TTL_MS) return
        if (!force && (now - lastAttemptMs) < 60_000L) return
        lastAttemptMs = now

        val coords = readLastKnownCoords(context) ?: (DEFAULT_LAT to DEFAULT_LON)
        withContext(Dispatchers.IO) {
            runCatching {
                val url = URL(
                    "https://api.open-meteo.com/v1/forecast" +
                        "?latitude=${coords.first}&longitude=${coords.second}" +
                        "&current=temperature_2m,weather_code&timezone=auto",
                )
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    requestMethod = "GET"
                }
                try {
                    if (conn.responseCode == 200) {
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        val current = JSONObject(body).getJSONObject("current")
                        val temp = current.getDouble("temperature_2m").roundToInt()
                        val code = current.optInt("weather_code", 0)
                        _state.value = WeatherData(
                            tempC = temp,
                            label = labelForCode(code),
                            code = code,
                            updatedAtMs = System.currentTimeMillis(),
                        )
                    }
                } finally {
                    conn.disconnect()
                }
            }.onFailure {
                AppLog.w(TAG, "Weather fetch failed: ${it.message}")
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun readLastKnownCoords(context: Context): Pair<Double, Double>? = runCatching {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val loc = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
            LocationManager.GPS_PROVIDER,
        ).firstNotNullOfOrNull { p ->
            runCatching { lm.getLastKnownLocation(p) }.getOrNull()
        } ?: return null
        loc.latitude to loc.longitude
    }.getOrNull()

    private fun labelForCode(code: Int): String = when (code) {
        0 -> "Ясно"
        1, 2 -> "Малооблачно"
        3 -> "Пасмурно"
        45, 48 -> "Туман"
        51, 53, 55, 56, 57 -> "Морось"
        61, 63, 65, 66, 67, 80, 81, 82 -> "Дождь"
        71, 73, 75, 77, 85, 86 -> "Снег"
        95, 96, 99 -> "Гроза"
        else -> "Облачно"
    }
}
