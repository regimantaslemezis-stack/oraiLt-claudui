package com.orailt.pro.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import com.orailt.pro.data.model.City
import com.orailt.pro.data.repository.CityImageRepository

@Composable
fun CitiesScreen(cities: List<City>, selectedCity: City, onCitySelected: (City) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Miestai", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(cities, key = { it.name }) { city ->
                Card(
                    Modifier.fillMaxWidth().clickable { onCitySelected(city) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (city.name == selectedCity.name) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface
                    )
                ) {
                    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        CityPhoto(city)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(city.name, style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (city.name == selectedCity.name) FontWeight.Bold else FontWeight.Medium)
                            Text(if (city.name == selectedCity.name) "Pasirinktas miestas" else "Rodyti orus",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (city.name == selectedCity.name) Icon(Icons.Default.Star, contentDescription = "Pasirinktas", tint = MaterialTheme.colorScheme.primary)
                        else Icon(Icons.Outlined.StarOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun CityPhoto(city: City) {
    val context = LocalContext.current
    val imageLoader = remember(context) { CityImageRepository.imageLoader(context) }
    var url by remember(city.name) { mutableStateOf<String?>(null) }
    var finished by remember(city.name) { mutableStateOf(false) }
    var imageError by remember(city.name) { mutableStateOf<String?>(null) }

    LaunchedEffect(city.name) {
        url = CityImageRepository.imageUrl(city.name)
        if (url == null) imageError = "Nuotraukos nerasta"
        finished = true
    }

    Surface(Modifier.size(116.dp, 82.dp), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant) {
        if (url != null) {
            AsyncImage(
                model = url,
                imageLoader = imageLoader,
                contentDescription = "Miestas ${city.name}",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                onError = { state ->
                    imageError = state.result.throwable.message
                        ?.take(54) ?: state.result.throwable.javaClass.simpleName
                    url = null
                }
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (!finished) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.LocationCity, contentDescription = "Miesto nuotrauka nerasta",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
                    Text((imageError ?: "Foto klaida"), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error, maxLines = 2)
                }
            }
        }
    }
}
