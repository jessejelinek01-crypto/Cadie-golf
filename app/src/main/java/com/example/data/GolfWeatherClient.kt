package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class LiveWeatherReading(
    val windMph: Int,
    val windDegrees: Int,
    val temperatureF: Int
)

class GolfWeatherClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchCurrentWind(latitude: Double, longitude: Double): Result<LiveWeatherReading> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url =
                    "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude&current=wind_speed_10m,wind_direction_10m,temperature_2m&wind_speed_unit=mph&temperature_unit=fahrenheit"
                val request = Request.Builder().url(url).build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("Weather service returned HTTP ${response.code}")
                    }
                    val body = response.body?.string() ?: error("Empty weather response")
                    val root = json.parseToJsonElement(body).jsonObject
                    val current = root["current"]?.jsonObject ?: error("Missing current weather block")
                    val windMph = current["wind_speed_10m"]?.jsonPrimitive?.doubleOrNull?.roundToInt() ?: 0
                    val windDeg = current["wind_direction_10m"]?.jsonPrimitive?.intOrNull ?: 0
                    val tempF = current["temperature_2m"]?.jsonPrimitive?.doubleOrNull?.roundToInt() ?: 70
                    LiveWeatherReading(windMph = windMph, windDegrees = windDeg, temperatureF = tempF)
                }
            }
        }
}
