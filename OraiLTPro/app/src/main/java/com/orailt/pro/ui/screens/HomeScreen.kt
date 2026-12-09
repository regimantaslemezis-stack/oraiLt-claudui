package com.orailt.pro.ui.screens

import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import com.orailt.pro.data.repository.CityImageRepository
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orailt.pro.data.model.WeatherUiState
import com.orailt.pro.data.model.weatherCodeToDescription
import com.orailt.pro.data.model.weatherCodeToEmoji

@Composable
fun HomeScreen(
    state: WeatherUiState,
    onRefresh: () -> Unit,
    onUseMyLocation: () -> Unit,
    backgroundCityName: String
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("orai_prefs", android.content.Context.MODE_PRIVATE) }
    val tempUnit = prefs.getString("temp_unit", "°C") ?: "°C"
    val windUnit = prefs.getString("wind_unit", "km/h") ?: "km/h"
    val pressureUnit = prefs.getString("pressure_unit", "hPa") ?: "hPa"
    fun temp(value: Double): Double = if (tempUnit == "°F") value * 9.0 / 5.0 + 32.0 else value
    fun wind(value: Double): Double = when (windUnit) { "m/s" -> value / 3.6; "mph" -> value / 1.609344; else -> value }
    fun pressure(value: Double): Double = if (pressureUnit == "mmHg") value * 0.750062 else value

    val imageLoader = remember(context) { CityImageRepository.imageLoader(context) }
    var cityImageUrl by remember(backgroundCityName) { mutableStateOf<String?>(null) }
    LaunchedEffect(backgroundCityName) {
        cityImageUrl = CityImageRepository.imageUrl(backgroundCityName)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // City photo hero: the same cached image is reused in the city picker.
        Box(
            modifier = Modifier.fillMaxWidth().height(250.dp)
                .clip(RoundedCornerShape(24.dp))
        ) {
            if (cityImageUrl != null) {
                AsyncImage(
                    model = cityImageUrl,
                    imageLoader = imageLoader,
                    contentDescription = "${backgroundCityName} miesto vaizdas",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                )
            } else {
                Box(Modifier.fillMaxSize().background(Color(0xFF34495E)))
            }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.48f)))
            Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(20.dp)
            ) {
                Text(state.cityName, style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold, color = Color.White)
                if (state.isLoading) {
                    Text("Gaunami orai…", color = Color.White)
                } else if (state.error != null) {
                    Text(state.error, color = Color.White)
                } else {
                    val emoji = weatherCodeToEmoji(state.weatherCode ?: 0, state.isDay)
                    val desc = weatherCodeToDescription(state.weatherCode ?: 0, state.isDay)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(emoji, fontSize = 48.sp)
                        Spacer(Modifier.width(14.dp))
                        Text(
                            "${state.currentTemp?.let { temp(it).toInt() } ?: "--"}$tempUnit",
                            fontSize = 56.sp, fontWeight = FontWeight.Light, color = Color.White
                        )
                    }
                    Text(desc, style = MaterialTheme.typography.titleMedium, color = Color.White)
                    if (state.feelsLike != null) {
                        Text("Jaučiasi kaip ${temp(state.feelsLike).toInt()}$tempUnit",
                            style = MaterialTheme.typography.bodyMedium, color = Color.White)
                    }
                }
            }
            Row(Modifier.align(Alignment.TopEnd)) {
                IconButton(onClick = onUseMyLocation) {
                    Icon(Icons.Default.MyLocation, contentDescription = "Mano vieta", tint = Color.White)
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Atnaujinti", tint = Color.White)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (state.isLoading) {
            Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (state.error != null) {
            Text(
                text = state.error,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(16.dp)
            )
        } else {
            // Details cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DetailCard(
                    icon = Icons.Default.Air,
                    label = "Vėjas",
                    value = "${state.windSpeed?.let { wind(it).let { n -> (n * 10).toInt() / 10.0 } } ?: "--"} $windUnit",
                    modifier = Modifier.weight(1f)
                )
                DetailCard(
                    icon = Icons.Default.WaterDrop,
                    label = "Drėgmė",
                    value = "${state.humidity ?: "--"}%",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DetailCard(
                    icon = Icons.Default.Compress,
                    label = "Slėgis",
                    value = "${state.pressure?.let { pressure(it).toInt() } ?: "--"} $pressureUnit",
                    modifier = Modifier.weight(1f)
                )
                DetailCard(
                    icon = Icons.Default.WbSunny,
                    label = "UV indeksas",
                    value = "${state.uvIndex?.toInt() ?: "--"}",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DetailCard(
                    icon = Icons.Default.WbSunny,
                    label = "Saulėtekis",
                    value = state.sunrise ?: "--",
                    modifier = Modifier.weight(1f)
                )
                DetailCard(
                    icon = Icons.Default.WbSunny,
                    label = "Saulėlydis",
                    value = state.sunset ?: "--",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Hourly
            Text(
                text = "Valandinė prognozė",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(state.hourly) { item ->
                    HourlyCard(item, ::temp, tempUnit)
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Daily preview
            Text(
                text = "7 dienų prognozė",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(12.dp))
            state.daily.take(7).forEach { day ->
                DailyRow(day, ::temp, tempUnit)
            }
        }
    }
}

@Composable
private fun DetailCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun HourlyCard(item: com.orailt.pro.data.model.HourlyItem, convertTemp: (Double) -> Double, tempUnit: String) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = item.time, style = MaterialTheme.typography.labelMedium)
            Text(text = weatherCodeToEmoji(item.weatherCode), fontSize = 24.sp)
            Text(text = "${convertTemp(item.temp).toInt()}$tempUnit", fontWeight = FontWeight.Bold)
            if (item.precipProb > 0) {
                Text(text = "${item.precipProb}%", style = MaterialTheme.typography.labelSmall, color = Color(0xFF4FC3F7))
            }
        }
    }
}

@Composable
private fun DailyRow(day: com.orailt.pro.data.model.DailyItem, convertTemp: (Double) -> Double, tempUnit: String) {
    val dayName = try {
        val date = java.time.LocalDate.parse(day.date)
        when (date.dayOfWeek.value) {
            1 -> "Pirmadienis"
            2 -> "Antradienis"
            3 -> "Trečiadienis"
            4 -> "Ketvirtadienis"
            5 -> "Penktadienis"
            6 -> "Šeštadienis"
            7 -> "Sekmadienis"
            else -> day.date
        }
    } catch (_: Exception) {
        day.date
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = dayName, modifier = Modifier.weight(1.2f), color = MaterialTheme.colorScheme.onBackground)
        Text(text = weatherCodeToEmoji(day.weatherCode), fontSize = 22.sp, modifier = Modifier.weight(0.5f))
        Text(
            text = "${convertTemp(day.tempMax).toInt()}$tempUnit / ${convertTemp(day.tempMin).toInt()}$tempUnit",
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
