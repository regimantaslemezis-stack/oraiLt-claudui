# Orai LT Pro – Android

Native Android weather app (Kotlin + Jetpack Compose), Lithuanian interface.

## Implemented
- Current conditions, feels-like temperature, humidity, wind, pressure and UV.
- Hourly forecast and 7-day forecast from Open-Meteo.
- Lithuanian city list and manual city selection.
- Device location via Android location permission.
- Live precipitation radar using RainViewer tiles over OpenStreetMap.
- Light/dark theme and persistent temperature, wind and pressure unit preferences.
- Manual refresh.

## Build
Requirements: Android Studio Ladybug or newer, JDK 17, Android SDK 35.

Open `artifacts/OraiLTPro` in Android Studio and run the app, or build from the repository root:

```bash
gradle -p artifacts/OraiLTPro --no-daemon assembleDebug
```

The debug APK is written to `artifacts/OraiLTPro/app/build/outputs/apk/debug/app-debug.apk`.

A GitHub Actions workflow also builds the debug APK on Android project changes and uploads it as the `OraiLT-debug-apk` artifact (14-day retention).

## Release signing
The automated build currently creates a debug-signed APK for device testing. Before publishing a release APK that can be updated seamlessly, create and securely store a permanent release keystore, configure signing secrets in GitHub Actions, and keep the same application ID (`com.orailt.pro`) and signing key for every release.

## Data sources
- Weather: Open-Meteo
- Precipitation radar: RainViewer
- Map tiles: OpenStreetMap contributors
