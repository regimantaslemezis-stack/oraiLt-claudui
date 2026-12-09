package com.orailt.pro.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(darkTheme: Boolean, onThemeChanged: (Boolean) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("orai_prefs", android.content.Context.MODE_PRIVATE) }
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "nežinoma"
    }
    var tempUnit by remember { mutableStateOf(prefs.getString("temp_unit", "°C") ?: "°C") }
    var windUnit by remember { mutableStateOf(prefs.getString("wind_unit", "km/h") ?: "km/h") }
    var pressureUnit by remember { mutableStateOf(prefs.getString("pressure_unit", "hPa") ?: "hPa") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Nustatymai", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))
        SettingRow(Icons.Default.Thermostat, "Temperatūra", tempUnit) {
            tempUnit = if (tempUnit == "°C") "°F" else "°C"
            prefs.edit().putString("temp_unit", tempUnit).apply()
        }
        SettingRow(Icons.Default.Speed, "Vėjo greitis", windUnit) {
            windUnit = when (windUnit) { "km/h" -> "m/s"; "m/s" -> "mph"; else -> "km/h" }
            prefs.edit().putString("wind_unit", windUnit).apply()
        }
        SettingRow(Icons.Default.Compress, "Oro slėgis", pressureUnit) {
            pressureUnit = if (pressureUnit == "hPa") "mmHg" else "hPa"
            prefs.edit().putString("pressure_unit", pressureUnit).apply()
        }
        SettingRow(Icons.Default.DarkMode, "Tamsus režimas", if (darkTheme) "Įjungtas" else "Išjungtas") {
            onThemeChanged(!darkTheme)
        }
        Spacer(Modifier.height(28.dp))
        HorizontalDivider()
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Info, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Apie programėlę", style = MaterialTheme.typography.titleMedium)
                Text("Orai LT Pro · $versionName", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Duomenys: Open-Meteo · Radaras: RainViewer", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SettingRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: String, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(14.dp))
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(value, color = MaterialTheme.colorScheme.primary)
        }
    }
}
