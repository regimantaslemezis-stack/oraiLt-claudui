package com.orailt.pro.data.repository

import com.orailt.pro.data.api.WeatherApi
import com.orailt.pro.data.model.*
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class WeatherRepository {

    suspend fun getWeather(lat: Double, lon: Double, cityName: String): WeatherUiState {
        val result = WeatherApi.fetchWeather(lat, lon)
        return result.fold(
            onSuccess = { response -> mapToUiState(response, cityName) },
            onFailure = { e ->
                WeatherUiState(
                    isLoading = false,
                    error = e.message ?: "Nepavyko gauti orų duomenų",
                    cityName = cityName
                )
            }
        )
    }

    private fun mapToUiState(response: OpenMeteoResponse, cityName: String): WeatherUiState {
        val current = response.current
        val daily = response.daily
        val hourly = response.hourly

        val now = LocalDateTime.now()
        val hourFormatter = DateTimeFormatter.ofPattern("HH:mm")
        val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

        val hourlyItems = mutableListOf<HourlyItem>()
        if (hourly != null) {
            val startIndex = hourly.time.indexOfFirst {
                try {
                    val t = LocalDateTime.parse(it)
                    t.isAfter(now.minusHours(1))
                } catch (_: Exception) {
                    false
                }
            }.coerceAtLeast(0)

            for (i in startIndex until minOf(startIndex + 24, hourly.time.size)) {
                val timeStr = try {
                    LocalDateTime.parse(hourly.time[i]).format(hourFormatter)
                } catch (_: Exception) {
                    hourly.time[i].takeLast(5)
                }
                hourlyItems.add(
                    HourlyItem(
                        time = timeStr,
                        temp = hourly.temperature.getOrElse(i) { 0.0 },
                        weatherCode = hourly.weatherCode.getOrElse(i) { 0 },
                        precipProb = hourly.precipProb.getOrElse(i) { 0 }
                    )
                )
            }
        }

        val dailyItems = mutableListOf<DailyItem>()
        if (daily != null) {
            for (i in daily.time.indices) {
                dailyItems.add(
                    DailyItem(
                        date = daily.time[i],
                        weatherCode = daily.weatherCode.getOrElse(i) { 0 },
                        tempMax = daily.tempMax.getOrElse(i) { 0.0 },
                        tempMin = daily.tempMin.getOrElse(i) { 0.0 }
                    )
                )
            }
        }

        val sunrise = daily?.sunrise?.firstOrNull()?.let {
            try {
                LocalDateTime.parse(it).format(hourFormatter)
            } catch (_: Exception) {
                it.takeLast(5)
            }
        }

        val sunset = daily?.sunset?.firstOrNull()?.let {
            try {
                LocalDateTime.parse(it).format(hourFormatter)
            } catch (_: Exception) {
                it.takeLast(5)
            }
        }

        return WeatherUiState(
            isLoading = false,
            error = null,
            cityName = cityName,
            currentTemp = current?.temperature,
            feelsLike = current?.feelsLike,
            weatherCode = current?.weatherCode,
            humidity = current?.humidity,
            windSpeed = current?.windSpeed,
            pressure = current?.pressure,
            isDay = current?.isDay == 1,
            sunrise = sunrise,
            sunset = sunset,
            uvIndex = daily?.uvIndex?.firstOrNull(),
            hourly = hourlyItems,
            daily = dailyItems
        )
    }
}
