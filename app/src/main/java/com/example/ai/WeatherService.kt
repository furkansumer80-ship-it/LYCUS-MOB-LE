package com.example.ai

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

data class WeatherReport(
    val city: String,
    val temperatureC: Double,
    val windSpeedKmh: Double,
    val conditionTr: String
)

private interface OpenMeteoApi {
    @GET("v1/forecast")
    suspend fun getForecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,weather_code,wind_speed_10m"
    ): OpenMeteoResponse
}

private data class OpenMeteoResponse(
    val current: CurrentWeather?
)

private data class CurrentWeather(
    val temperature_2m: Double?,
    val weather_code: Int?,
    val wind_speed_10m: Double?
)

class WeatherService {
    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val api: OpenMeteoApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.open-meteo.com/")
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoApi::class.java)
    }

    private val cityCoords = mapOf(
        "istanbul" to (41.0082 to 28.9784),
        "ankara" to (39.9334 to 32.8597),
        "izmir" to (38.4237 to 27.1428),
        "bursa" to (40.1885 to 29.0610),
        "antalya" to (36.8969 to 30.7133),
        "adana" to (37.0000 to 35.3213),
        "konya" to (37.8746 to 32.4932),
        "trabzon" to (41.0027 to 39.7168),
        "london" to (51.5074 to -0.1278)
    )

    suspend fun getWeather(cityName: String): Result<WeatherReport> = withContext(Dispatchers.IO) {
        try {
            val normCity = WakeWordMatcher.normalize(cityName)
            val coords = cityCoords[normCity] ?: cityCoords.getValue("istanbul")
            val response = api.getForecast(coords.first, coords.second)
            val current = response.current ?: return@withContext Result.failure(
                IllegalStateException("Hava durumu verisi alınamadı.")
            )
            Result.success(
                WeatherReport(
                    city = cityName,
                    temperatureC = current.temperature_2m ?: 0.0,
                    windSpeedKmh = current.wind_speed_10m ?: 0.0,
                    conditionTr = decodeWeatherCode(current.weather_code ?: 0)
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun decodeWeatherCode(code: Int): String = when (code) {
        0 -> "açık ve güneşli"
        1, 2 -> "az bulutlu"
        3 -> "kapalı ve bulutlu"
        45, 48 -> "sisli"
        51, 53, 55, 61, 63, 65 -> "yağmurlu"
        71, 73, 75 -> "kar yağışlı"
        80, 81, 82 -> "sağanak yağışlı"
        95, 96, 99 -> "gök gürültülü fırtınalı"
        else -> "parçalı bulutlu"
    }
}
