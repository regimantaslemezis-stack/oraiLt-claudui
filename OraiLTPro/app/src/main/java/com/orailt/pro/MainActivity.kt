package com.orailt.pro

import android.Manifest
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.orailt.pro.data.model.City
import com.orailt.pro.ui.screens.CitiesScreen
import com.orailt.pro.ui.screens.HomeScreen
import com.orailt.pro.ui.screens.RadarScreen
import com.orailt.pro.ui.screens.SettingsScreen
import com.orailt.pro.ui.theme.OraiLTProTheme
import com.orailt.pro.viewmodel.WeatherViewModel
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var locationCallback: ((Double, Double, String) -> Unit)? = null
    private val locationPermission = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true) getDeviceLocation()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var darkTheme by remember {
                mutableStateOf(getSharedPreferences("orai_prefs", MODE_PRIVATE).getString("theme", "dark") != "light")
            }
            OraiLTProTheme(darkTheme = darkTheme) {
                OraiLTProApp(
                    onUseMyLocation = { callback ->
                        locationCallback = callback
                        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (fine || coarse) getDeviceLocation()
                        else locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    },
                    darkTheme = darkTheme,
                    onThemeChanged = { dark ->
                        darkTheme = dark
                        getSharedPreferences("orai_prefs", MODE_PRIVATE).edit().putString("theme", if (dark) "dark" else "light").apply()
                    }
                )
            }
        }
    }

    @Suppress("MissingPermission")
    private fun getDeviceLocation() {
        LocationServices.getFusedLocationProviderClient(this)
            .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
            .addOnSuccessListener { location ->
                if (location != null) {
                    val lat = location.latitude
                    val lon = location.longitude
                    Thread {
                        val placeName = try {
                            if (Geocoder.isPresent()) {
                                @Suppress("DEPRECATION")
                                Geocoder(this, Locale("lt", "LT")).getFromLocation(lat, lon, 1)
                                    ?.firstOrNull()?.let { address ->
                                        address.locality
                                            ?: address.subLocality
                                            ?: address.subAdminArea
                                            ?: address.adminArea
                                    }
                            } else null
                        } catch (_: Exception) { null }
                        runOnUiThread {
                            locationCallback?.invoke(lat, lon, placeName?.takeIf { it.isNotBlank() } ?: "Mano vieta")
                        }
                    }.start()
                }
            }
    }
}

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    data object Home : Screen("home", "Orai", Icons.Default.Home)
    data object Radar : Screen("radar", "Radaras", Icons.Default.Radar)
    data object Cities : Screen("cities", "Miestai", Icons.Default.LocationCity)
    data object Settings : Screen("settings", "Nustatymai", Icons.Default.Settings)
}

@Composable
fun OraiLTProApp(
    onUseMyLocation: (((Double, Double, String) -> Unit) -> Unit),
    darkTheme: Boolean,
    onThemeChanged: (Boolean) -> Unit,
    viewModel: WeatherViewModel = viewModel()
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsState()
    val selectedCity by viewModel.selectedCity.collectAsState()
    val cities by viewModel.cities.collectAsState()
    val items = listOf(Screen.Home, Screen.Radar, Screen.Cities, Screen.Settings)
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    Scaffold(bottomBar = {
        NavigationBar {
            items.forEach { screen ->
                NavigationBarItem(
                    icon = { Icon(screen.icon, contentDescription = screen.title) },
                    label = { Text(screen.title) },
                    selected = currentRoute == screen.route,
                    onClick = {
                        navController.navigate(screen.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    }) { innerPadding ->
        NavHost(navController, startDestination = Screen.Home.route, modifier = Modifier.padding(innerPadding)) {
            composable(Screen.Home.route) {
                HomeScreen(state = uiState, onRefresh = { viewModel.refresh() },
                    onUseMyLocation = { onUseMyLocation { lat, lon, placeName -> viewModel.loadWeatherAt(lat, lon, placeName) } },
                    backgroundCityName = uiState.cityName.ifBlank { selectedCity.name })
            }
            composable(Screen.Radar.route) { RadarScreen() }
            composable(Screen.Cities.route) {
                CitiesScreen(cities, selectedCity) { city ->
                    viewModel.loadWeatherForCity(city)
                    navController.navigate(Screen.Home.route) { popUpTo(Screen.Home.route) { inclusive = true } }
                }
            }
            composable(Screen.Settings.route) {
                SettingsScreen(darkTheme = darkTheme, onThemeChanged = onThemeChanged)
            }
        }
    }
}
