package com.orailt.pro.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class OpenMeteoResponse(
    val latitude: Double,
    val longitude: Double,
    val timezone: String? = null,
    @SerialName("current") val current: CurrentWeather? = null,
    @SerialName("hourly") val hourly: HourlyWeather? = null,
    @SerialName("daily") val daily: DailyWeather? = null
)

@Serializable
data class CurrentWeather(
    @SerialName("time") val time: String? = null,
    @SerialName("temperature_2m") val temperature: Double? = null,
    @SerialName("relative_humidity_2m") val humidity: Int? = null,
    @SerialName("apparent_temperature") val feelsLike: Double? = null,
    @SerialName("weather_code") val weatherCode: Int? = null,
    @SerialName("wind_speed_10m") val windSpeed: Double? = null,
    @SerialName("wind_direction_10m") val windDirection: Int? = null,
    @SerialName("surface_pressure") val pressure: Double? = null,
    @SerialName("is_day") val isDay: Int? = null
)

@Serializable
data class HourlyWeather(
    val time: List<String> = emptyList(),
    @SerialName("temperature_2m") val temperature: List<Double> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int> = emptyList(),
    @SerialName("precipitation_probability") val precipProb: List<Int> = emptyList()
)

@Serializable
data class DailyWeather(
    val time: List<String> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int> = emptyList(),
    @SerialName("temperature_2m_max") val tempMax: List<Double> = emptyList(),
    @SerialName("temperature_2m_min") val tempMin: List<Double> = emptyList(),
    @SerialName("sunrise") val sunrise: List<String> = emptyList(),
    @SerialName("sunset") val sunset: List<String> = emptyList(),
    @SerialName("uv_index_max") val uvIndex: List<Double> = emptyList(),
    @SerialName("precipitation_sum") val precipSum: List<Double> = emptyList()
)

data class City(
    val name: String,
    val latitude: Double,
    val longitude: Double
)

data class WeatherUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val cityName: String = "Vilnius",
    val currentTemp: Double? = null,
    val feelsLike: Double? = null,
    val weatherCode: Int? = null,
    val humidity: Int? = null,
    val windSpeed: Double? = null,
    val pressure: Double? = null,
    val isDay: Boolean = true,
    val sunrise: String? = null,
    val sunset: String? = null,
    val uvIndex: Double? = null,
    val hourly: List<HourlyItem> = emptyList(),
    val daily: List<DailyItem> = emptyList()
)

data class HourlyItem(
    val time: String,
    val temp: Double,
    val weatherCode: Int,
    val precipProb: Int
)

data class DailyItem(
    val date: String,
    val weatherCode: Int,
    val tempMax: Double,
    val tempMin: Double
)

object LithuanianCities {
    val list = listOf(
        City("Vilnius", 54.6872, 25.2797),
        City("Kaunas", 54.8985, 23.9036),
        City("Klaipėda", 55.7033, 21.1443),
        City("Šiauliai", 55.9349, 23.3137),
        City("Panevėžys", 55.7374, 24.3703),
        City("Alytus", 54.3963, 24.0459),
        City("Palanga", 55.9175, 21.0686),
        City("Marijampolė", 54.5590, 23.3500),
        City("Mažeikiai", 56.3094, 22.3361),
        City("Jonava", 55.0722, 24.2794)
    )
}

fun weatherCodeToDescription(code: Int, isDay: Boolean = true): String {
    return when (code) {
        0 -> if (isDay) "Giedra" else "Giedra naktis"
        1, 2 -> "Daugiausia giedra"
        3 -> "Debesuota"
        45, 48 -> "Rūkas"
        51, 53, 55 -> "Dulksna"
        56, 57 -> "Šąlanti dulksna"
        61, 63, 65 -> "Lietus"
        66, 67 -> "Šąlantis lietus"
        71, 73, 75 -> "Sniegas"
        77 -> "Sniego grūdai"
        80, 81, 82 -> "Liūtys"
        85, 86 -> "Sniego liūtys"
        95 -> "Perkūnija"
        96, 99 -> "Perkūnija su kruša"
        else -> "Nežinoma"
    }
}

fun weatherCodeToEmoji(code: Int, isDay: Boolean = true): String {
    return when (code) {
        0 -> if (isDay) "☀️" else "🌙"
        1, 2 -> if (isDay) "🌤" else "☁️"
        3 -> "☁️"
        45, 48 -> "🌫"
        51, 53, 55, 56, 57 -> "🌦"
        61, 63, 65, 66, 67 -> "🌧"
        71, 73, 75, 77 -> "❄️"
        80, 81, 82 -> "🌧"
        85, 86 -> "🌨"
        95, 96, 99 -> "⛈"
        else -> "🌡"
    }
}
