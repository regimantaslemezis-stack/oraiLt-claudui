package com.orailt.pro

import android.Manifest
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Geocoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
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
import androidx.lifecycle.lifecycleScope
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import java.util.Locale

private data class AppUpdate(val versionName: String, val versionCode: Long, val apkUrl: String, val notes: String)

class MainActivity : ComponentActivity() {
    private var locationCallback: ((Double, Double, String) -> Unit)? = null
    private var pendingInstallUri: Uri? = null
    private var downloadId: Long = -1L
    private var updateState: ((String) -> Unit)? = null

    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
            val completedId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            if (completedId != downloadId) return
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            val uri = manager.getUriForDownloadedFile(completedId)
            if (uri == null) {
                updateState?.invoke("Nepavyko atsisiųsti atnaujinimo. Bandyk dar kartą.")
                return
            }
            pendingInstallUri = uri
            openInstaller()
        }
    }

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
            var updateMessage by remember { mutableStateOf<String?>(null) }
            SideEffect { updateState = { message -> updateMessage = message } }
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
                    },
                    updateMessage = updateMessage,
                    onDismissUpdate = { updateMessage = null },
                    onInstallUpdate = { updateMessage = null; checkForUpdateAndDownload() }
                )
            }
        }
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(downloadReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(downloadReceiver, filter)
        checkForUpdate()
    }

    override fun onResume() {
        super.onResume()
        if (pendingInstallUri != null && packageManager.canRequestPackageInstalls()) openInstaller()
    }

    override fun onDestroy() {
        try { unregisterReceiver(downloadReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }

    private fun checkForUpdate() {
        lifecycleScope.launch {
            val update = withContext(Dispatchers.IO) {
                try {
                    val url = URL("https://raw.githubusercontent.com/regimantaslemezis-stack/OraiLT-Pro-Releases/main/version.json?ts=${System.currentTimeMillis()}")
                    val json = JSONObject(url.openConnection().apply {
                        connectTimeout = 10000
                        readTimeout = 10000
                        setRequestProperty("Cache-Control", "no-cache")
                    }.getInputStream().bufferedReader().use { it.readText() })
                    AppUpdate(
                        json.getString("versionName"),
                        json.getLong("versionCode"),
                        json.getString("apkUrl"),
                        json.optString("notes", "Yra nauja programėlės versija.")
                    )
                } catch (_: Exception) { null }
            }
            val installed = if (Build.VERSION.SDK_INT >= 28) packageManager.getPackageInfo(packageName, 0).longVersionCode else packageManager.getPackageInfo(packageName, 0).versionCode.toLong()
            if (update != null && update.versionCode > installed) {
                updateState?.invoke("Yra nauja versija ${update.versionName}. ${update.notes}")
                latestUpdate = update
            }
        }
    }

    private var latestUpdate: AppUpdate? = null

    private fun checkForUpdateAndDownload() {
        val update = latestUpdate
        if (update == null) {
            updateState?.invoke("Naujinimo informacija dar nepasiekiama. Paleisk programėlę iš naujo.")
            return
        }
        try {
            val request = DownloadManager.Request(Uri.parse(update.apkUrl))
                .setTitle("Orai LT Pro ${update.versionName}")
                .setDescription("Atsisiunčiamas programėlės atnaujinimas")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, "OraiLT-Pro-update.apk")
            downloadId = (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
        } catch (_: Exception) {
            updateState?.invoke("Nepavyko pradėti atnaujinimo atsisiuntimo.")
        }
    }

    private fun openInstaller() {
        val uri = pendingInstallUri ?: return
        if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            updateState?.invoke("Leisk Orai LT Pro diegti atnaujinimus. Grįžus į programėlę diegimas bus atidarytas.")
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            return
        }
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
        startActivity(installIntent)
        pendingInstallUri = null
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
                                        address.locality ?: address.subLocality ?: address.subAdminArea ?: address.adminArea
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
    updateMessage: String?,
    onDismissUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    viewModel: WeatherViewModel = viewModel()
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsState()
    val selectedCity by viewModel.selectedCity.collectAsState()
    val cities by viewModel.cities.collectAsState()
    val items = listOf(Screen.Home, Screen.Radar, Screen.Cities, Screen.Settings)
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    if (updateMessage != null) {
        AlertDialog(
            onDismissRequest = onDismissUpdate,
            title = { Text("Programėlės atnaujinimas") },
            text = { Text(updateMessage) },
            confirmButton = {
                TextButton(onClick = onInstallUpdate) { Text("Atsisiųsti ir įdiegti") }
            },
            dismissButton = {
                TextButton(onClick = onDismissUpdate) { Text("Vėliau") }
            }
        )
    }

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
