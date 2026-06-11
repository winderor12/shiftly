package com.example.shiftly.viewmodel

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.shiftly.data.HebcalService
import com.example.shiftly.data.Shift
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.TimeZone

class ShiftViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("shiftly_prefs", Context.MODE_PRIVATE)
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(application)

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val shiftAdapter = moshi.adapter(Shift::class.java)
    private val historyAdapter = moshi.adapter<List<Shift>>(Types.newParameterizedType(List::class.java, Shift::class.java))

    private val _currentShift = mutableStateOf<Shift?>(null)
    val currentShift: State<Shift?> = _currentShift

    private val _shiftHistory = mutableStateListOf<Shift>()
    val shiftHistory: List<Shift> = _shiftHistory

    private val _selectedShiftIds = mutableStateListOf<String>()
    val selectedShiftIds: List<String> = _selectedShiftIds

    private val _hourlyRate = mutableStateOf(prefs.getFloat("hourly_rate", 25.0f).toDouble())
    val hourlyRate: State<Double> = _hourlyRate

    private val _weekendBonus = mutableStateOf(prefs.getFloat("weekend_bonus", 50.0f).toDouble())
    val weekendBonus: State<Double> = _weekendBonus

    private val _extraHoursBonus = mutableStateOf(prefs.getFloat("extra_hours_bonus", 25.0f).toDouble())
    val extraHoursBonus: State<Double> = _extraHoursBonus

    private val _shabbatMode = mutableStateOf(prefs.getInt("shabbat_mode", 0)) // 0: Off, 1: Auto, 2: Manual
    val shabbatMode: State<Int> = _shabbatMode

    private val _shabbatTimes = mutableStateOf<Pair<String, String>?>(null)
    val shabbatTimes: State<Pair<String, String>?> = _shabbatTimes

    private val _manualShabbatStart = mutableStateOf(prefs.getString("manual_shabbat_start", "18:00") ?: "18:00")
    val manualShabbatStart: State<String> = _manualShabbatStart

    private val _manualShabbatEnd = mutableStateOf(prefs.getString("manual_shabbat_end", "20:00") ?: "20:00")
    val manualShabbatEnd: State<String> = _manualShabbatEnd

    private var cachedShabbatStart: Instant? = null
    private var cachedShabbatEnd: Instant? = null

    private val _isShabbatNow = mutableStateOf(false)
    val isShabbatNow: State<Boolean> = _isShabbatNow

    private val _currencySymbol = mutableStateOf(prefs.getString("currency_symbol", "$") ?: "$")
    val currencySymbol: State<String> = _currencySymbol

    private val _elapsedTime = mutableStateOf("00:00:00")
    val elapsedTime: State<String> = _elapsedTime

    private val _isRefreshingLocation = mutableStateOf(false)
    val isRefreshingLocation: State<Boolean> = _isRefreshingLocation

    private val retrofit = Retrofit.Builder()
        .baseUrl("https://www.hebcal.com/")
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    private val hebcalService = retrofit.create(HebcalService::class.java)

    init {
        loadData()
        viewModelScope.launch {
            if (_shabbatMode.value == 1) {
                fetchShabbatTimes()
            }
            while (true) {
                updateTimer()
                updateShabbatStatus()
                if (_shabbatMode.value == 1 && shouldRefreshShabbatTimes()) {
                    fetchShabbatTimes()
                }
                delay(1000)
            }
        }
    }

    private fun shouldRefreshShabbatTimes(): Boolean {
        val lastFetch = prefs.getLong("last_shabbat_fetch", 0L)
        val today = LocalDate.now().toEpochDay()
        val lastFetchDay = Instant.ofEpochMilli(lastFetch).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        return today != lastFetchDay
    }

    private fun loadData() {
        val currentJson = prefs.getString("current_shift", null)
        if (currentJson != null) {
            _currentShift.value = try { shiftAdapter.fromJson(currentJson) } catch (e: Exception) { null }
        }

        val historyJson = prefs.getString("shift_history", null)
        if (historyJson != null) {
            try {
                historyAdapter.fromJson(historyJson)?.let {
                    _shiftHistory.clear()
                    _shiftHistory.addAll(it)
                }
            } catch (e: Exception) { }
        }

        val startTimeStr = prefs.getString("shabbat_start", null)
        val endTimeStr = prefs.getString("shabbat_end", null)
        if (startTimeStr != null && endTimeStr != null) {
            cachedShabbatStart = try { Instant.parse(startTimeStr) } catch (e: Exception) { null }
            cachedShabbatEnd = try { Instant.parse(endTimeStr) } catch (e: Exception) { null }
            
            val startText = prefs.getString("shabbat_start_text", null)
            val endText = prefs.getString("shabbat_end_text", null)
            if (startText != null && endText != null) {
                _shabbatTimes.value = Pair(startText, endText)
            }
        }
    }

    private fun saveData() {
        prefs.edit().apply {
            putString("current_shift", _currentShift.value?.let { shiftAdapter.toJson(it) })
            putString("shift_history", historyAdapter.toJson(_shiftHistory))
            putFloat("hourly_rate", _hourlyRate.value.toFloat())
            putFloat("weekend_bonus", _weekendBonus.value.toFloat())
            putFloat("extra_hours_bonus", _extraHoursBonus.value.toFloat())
            putInt("shabbat_mode", _shabbatMode.value)
            putString("manual_shabbat_start", _manualShabbatStart.value)
            putString("manual_shabbat_end", _manualShabbatEnd.value)
            putString("currency_symbol", _currencySymbol.value)
            putString("shabbat_start", cachedShabbatStart?.toString())
            putString("shabbat_end", cachedShabbatEnd?.toString())
            putString("shabbat_start_text", _shabbatTimes.value?.first)
            putString("shabbat_end_text", _shabbatTimes.value?.second)
            apply()
        }
    }

    fun setHourlyRate(rate: Double) { 
        _hourlyRate.value = rate 
        saveData()
    }
    fun setWeekendBonus(bonus: Double) { 
        _weekendBonus.value = bonus 
        saveData()
    }
    fun setExtraHoursBonus(bonus: Double) { 
        _extraHoursBonus.value = bonus 
        saveData()
    }
    fun setCurrency(symbol: String) { 
        _currencySymbol.value = symbol 
        saveData()
    }

    fun setShabbatMode(mode: Int) {
        _shabbatMode.value = mode
        saveData()
        if (mode == 1) {
            viewModelScope.launch {
                fetchShabbatTimes()
            }
        } else if (mode == 2) {
            updateManualShabbatInstants()
        } else {
            _shabbatTimes.value = null
            cachedShabbatStart = null
            cachedShabbatEnd = null
            _isShabbatNow.value = false
        }
    }

    fun setManualShabbatStart(time: String) {
        _manualShabbatStart.value = time
        saveData()
        if (_shabbatMode.value == 2) updateManualShabbatInstants()
    }

    fun setManualShabbatEnd(time: String) {
        _manualShabbatEnd.value = time
        saveData()
        if (_shabbatMode.value == 2) updateManualShabbatInstants()
    }

    private fun updateManualShabbatInstants() {
        try {
            val now = LocalDate.now()
            val friday = now.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.FRIDAY))
            val saturday = friday.plusDays(1)
            
            val startTime = LocalTime.parse(_manualShabbatStart.value)
            val endTime = LocalTime.parse(_manualShabbatEnd.value)
            
            val zoneId = ZoneId.systemDefault()
            cachedShabbatStart = friday.atTime(startTime).atZone(zoneId).toInstant()
            cachedShabbatEnd = saturday.atTime(endTime).atZone(zoneId).toInstant()
            
            _shabbatTimes.value = Pair(_manualShabbatStart.value, _manualShabbatEnd.value)
            updateShabbatStatus()
            saveData()
        } catch (e: Exception) { }
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchShabbatTimes() {
        if (_isRefreshingLocation.value) return
        _isRefreshingLocation.value = true
        try {
            val location = fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                CancellationTokenSource().token
            ).await()

            if (location != null) {
                val response = hebcalService.getShabbatTimes(
                    lat = location.latitude,
                    lon = location.longitude,
                    tzid = TimeZone.getDefault().id
                )
                val candleLighting = response.items.find { it.category == "candles" }
                val havdalah = response.items.find { it.category == "havdalah" }
                
                if (candleLighting != null && havdalah != null) {
                    val startODT = OffsetDateTime.parse(candleLighting.date)
                    val endODT = OffsetDateTime.parse(havdalah.date)
                    
                    cachedShabbatStart = startODT.toInstant()
                    cachedShabbatEnd = endODT.toInstant()

                    val formatter = DateTimeFormatter.ofPattern("HH:mm")
                    val startText = startODT.toLocalTime().format(formatter)
                    val endText = endODT.toLocalTime().format(formatter)
                    
                    _shabbatTimes.value = Pair(startText, endText)
                    prefs.edit().putLong("last_shabbat_fetch", System.currentTimeMillis()).apply()
                    updateShabbatStatus()
                    saveData()
                }
            }
        } catch (e: Exception) { 
        } finally {
            _isRefreshingLocation.value = false
        }
    }

    fun toggleShift() {
        val current = _currentShift.value
        if (current == null) {
            val isShabbat = if (_shabbatMode.value != 0) checkIfShabbatFast() else false
            _currentShift.value = Shift(
                startTime = System.currentTimeMillis(),
                hourlyRate = _hourlyRate.value,
                weekendBonusPercent = _weekendBonus.value,
                extraHoursBonusPercent = _extraHoursBonus.value,
                isShabbatBonusApplied = isShabbat,
                shabbatStart = cachedShabbatStart?.toEpochMilli(),
                shabbatEnd = cachedShabbatEnd?.toEpochMilli()
            )
        } else {
            val endedShift = current.copy(endTime = System.currentTimeMillis())
            _shiftHistory.add(endedShift)
            _currentShift.value = null
            _elapsedTime.value = "00:00:00"
        }
        saveData()
    }

    private fun updateShabbatStatus() {
        _isShabbatNow.value = checkIfShabbatFast()
    }

    private fun checkIfShabbatFast(): Boolean {
        val start = cachedShabbatStart
        val end = cachedShabbatEnd
        if (start != null && end != null) {
            val now = Instant.now()
            return now.isAfter(start) && now.isBefore(end)
        }
        return false
    }

    private fun updateTimer() {
        val shift = _currentShift.value
        if (shift != null) {
            val duration = shift.duration
            val hours = duration.toHours()
            val minutes = duration.toMinutesPart()
            val seconds = duration.toSecondsPart()
            _elapsedTime.value = String.format("%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            _elapsedTime.value = "00:00:00"
        }
    }

    fun toggleSelection(shiftId: String) {
        if (_selectedShiftIds.contains(shiftId)) {
            _selectedShiftIds.remove(shiftId)
        } else {
            _selectedShiftIds.add(shiftId)
        }
    }

    fun clearSelection() {
        _selectedShiftIds.clear()
    }

    fun deleteSelectedShifts() {
        _shiftHistory.removeAll { it.id in _selectedShiftIds }
        _selectedShiftIds.clear()
        saveData()
    }

    fun getTotalHours(shifts: List<Shift>): Double = shifts.sumOf { it.duration.toMinutes() / 60.0 }
    fun getTotalEarnings(shifts: List<Shift>): Double = shifts.sumOf { it.earnings }

    fun getFilteredShifts(filter: String): List<Shift> {
        val now = System.currentTimeMillis()
        val oneWeekAgo = now - (7 * 24 * 60 * 60 * 1000L)
        val oneMonthAgo = now - (30 * 24 * 60 * 60 * 1000L)
        val oneYearAgo = now - (365 * 24 * 60 * 60 * 1000L)

        return when (filter) {
            "Week" -> _shiftHistory.filter { it.startTime > oneWeekAgo }
            "Month" -> _shiftHistory.filter { it.startTime > oneMonthAgo }
            "Year" -> _shiftHistory.filter { it.startTime > oneYearAgo }
            else -> _shiftHistory.toList()
        }
    }
}
