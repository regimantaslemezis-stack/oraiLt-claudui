package com.orailt.pro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orailt.pro.data.model.City
import com.orailt.pro.data.model.LithuanianCities
import com.orailt.pro.data.model.WeatherUiState
import com.orailt.pro.data.repository.WeatherRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WeatherViewModel : ViewModel() {
    private val repository = WeatherRepository()
    private val _uiState = MutableStateFlow(WeatherUiState(isLoading = true))
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()
    private val _selectedCity = MutableStateFlow(LithuanianCities.list.first())
    val selectedCity: StateFlow<City> = _selectedCity.asStateFlow()
    private val _cities = MutableStateFlow(LithuanianCities.list)
    val cities: StateFlow<List<City>> = _cities.asStateFlow()
    private var currentLatitude = _selectedCity.value.latitude
    private var currentLongitude = _selectedCity.value.longitude

    init { loadWeatherForCity(_selectedCity.value) }

    fun loadWeatherForCity(city: City) {
        _selectedCity.value = city
        currentLatitude = city.latitude
        currentLongitude = city.longitude
        loadWeatherAt(city.latitude, city.longitude, city.name)
    }

    fun loadWeatherAt(latitude: Double, longitude: Double, label: String) {
        currentLatitude = latitude
        currentLongitude = longitude
        _uiState.value = _uiState.value.copy(isLoading = true, error = null, cityName = label)
        viewModelScope.launch {
            _uiState.value = repository.getWeather(latitude, longitude, label)
        }
    }

    fun refresh() = loadWeatherAt(currentLatitude, currentLongitude, _uiState.value.cityName)
}
