package com.disciplinedminds.ui.schedule

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.disciplinedminds.pref.PreferenceDataHelper
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

class ScheduleViewModel(application: Application) : AndroidViewModel(application) {

    private val preferenceHelper = PreferenceDataHelper.getInstance(application)
    
    private val _schedules = MutableStateFlow<List<Schedule>>(emptyList())
    val schedules: StateFlow<List<Schedule>> = _schedules

    init {
        loadSchedules()
    }

    private fun loadSchedules() {
        viewModelScope.launch {
            val schedulesList = getSchedulesFromPrefs()
            _schedules.value = schedulesList
        }
    }

    fun addSchedule(schedule: Schedule) {
        viewModelScope.launch {
            val currentSchedules = _schedules.value.toMutableList()
            currentSchedules.add(schedule)
            saveSchedules(currentSchedules)
            _schedules.value = currentSchedules
            
            if (schedule.isEnabled) {
                scheduleAlarms(schedule)
            }
        }
    }

    fun updateSchedule(schedule: Schedule) {
        viewModelScope.launch {
            val currentSchedules = _schedules.value.toMutableList()
            val index = currentSchedules.indexOfFirst { it.id == schedule.id }
            if (index != -1) {
                currentSchedules[index] = schedule
                saveSchedules(currentSchedules)
                _schedules.value = currentSchedules
                
                // Cancel old alarms and schedule new ones
                cancelScheduleAlarms(schedule.id)
                if (schedule.isEnabled) {
                    scheduleAlarms(schedule)
                }
            }
        }
    }

    fun deleteSchedule(scheduleId: String) {
        viewModelScope.launch {
            val currentSchedules = _schedules.value.toMutableList()
            currentSchedules.removeAll { it.id == scheduleId }
            saveSchedules(currentSchedules)
            _schedules.value = currentSchedules
            
            cancelScheduleAlarms(scheduleId)
        }
    }

    fun toggleSchedule(scheduleId: String) {
        viewModelScope.launch {
            val currentSchedules = _schedules.value.toMutableList()
            val index = currentSchedules.indexOfFirst { it.id == scheduleId }
            if (index != -1) {
                val schedule = currentSchedules[index]
                val updatedSchedule = schedule.copy(isEnabled = !schedule.isEnabled)
                currentSchedules[index] = updatedSchedule
                saveSchedules(currentSchedules)
                _schedules.value = currentSchedules
                
                if (updatedSchedule.isEnabled) {
                    scheduleAlarms(updatedSchedule)
                } else {
                    cancelScheduleAlarms(scheduleId)
                }
            }
        }
    }

    private fun scheduleAlarms(schedule: Schedule) =
        ScheduleAlarms.schedule(getApplication(), schedule)

    private fun cancelScheduleAlarms(scheduleId: String) =
        ScheduleAlarms.cancel(getApplication(), scheduleId)

    private fun saveSchedules(schedules: List<Schedule>) {
        val gson = Gson()
        val json = gson.toJson(schedules)
        val context = getApplication<Application>()
        val sharedPrefs = context.getSharedPreferences("schedules", Context.MODE_PRIVATE)
        sharedPrefs.edit().putString("schedule_list", json).apply()
    }

    private fun getSchedulesFromPrefs(): List<Schedule> {
        val context = getApplication<Application>()
        val sharedPrefs = context.getSharedPreferences("schedules", Context.MODE_PRIVATE)
        val json = sharedPrefs.getString("schedule_list", null) ?: return emptyList()
        val type = object : TypeToken<List<Schedule>>() {}.type
        return Gson().fromJson(json, type)
    }

    companion object {
        fun provideFactory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(ScheduleViewModel::class.java)) {
                        @Suppress("UNCHECKED_CAST")
                        return ScheduleViewModel(application) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class")
                }
            }
    }
}
