package com.example.system

import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class WeatherSnapshot(
    val tempC: Float,
    val status: String,
    val source: String,
)

object WeatherService {

    suspend fun fetchLiveWeather(lat: Double, lon: Double): WeatherSnapshot? = withContext(Dispatchers.IO) {
        runCatching {
            val urlStr = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,weather_code",
                lat,
                lon,
            )
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                requestMethod = "GET"
            }
            try {
                if (conn.responseCode !in 200..299) return@withContext null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val current = JSONObject(body).optJSONObject("current") ?: return@withContext null
                if (!current.has("temperature_2m")) return@withContext null
                val temp = current.getDouble("temperature_2m").toFloat()
                val code = current.optInt("weather_code", 0)
                WeatherSnapshot(
                    tempC = temp,
                    status = classifyWeather(temp, code),
                    source = "OPEN-METEO",
                )
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    fun classifyWeather(tempC: Float, wmoCode: Int? = null): String {
        if (wmoCode != null) {
            when (wmoCode) {
                in 51..67, in 80..82, in 95..99 -> return "LLUVIA"
                45, 48 -> return "NIEBLA"
            }
        }
        return when {
            tempC >= 28f -> "CALOR"
            tempC >= 18f -> "TEMPLADO"
            else -> "FRESCO"
        }
    }
}
