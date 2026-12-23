package com.disciplinedminds.ui.alarm

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.disciplinedminds.alarm.AlarmScheduler
import com.disciplinedminds.alarm.BreakAlarmSettings
import com.disciplinedminds.alarm.FocusAlarm
import com.disciplinedminds.pref.PreferenceDataHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class AlarmViewModel(application: Application) : AndroidViewModel(application) {

    private val helper = PreferenceDataHelper.getInstance(application)

    private val _alarms = MutableStateFlow<List<FocusAlarm>>(emptyList())
    val alarms: StateFlow<List<FocusAlarm>> = _alarms

    private val _breakAlarmSettings = MutableStateFlow(BreakAlarmSettings())
    val breakAlarmSettings: StateFlow<BreakAlarmSettings> = _breakAlarmSettings

    init {
        refresh()
    }

    fun refresh() {
        _alarms.value = helper.getAlarms()
        _breakAlarmSettings.value = helper.getBreakAlarmSettings()
    }

    fun saveAlarm(alarm: FocusAlarm) {
        val current = _alarms.value.toMutableList()
        val index = current.indexOfFirst { it.id == alarm.id }
        if (index != -1) {
            current[index] = alarm
        } else {
            current.add(alarm)
        }
        helper.saveAlarms(current)
        _alarms.value = current
        if (alarm.isEnabled) {
            AlarmScheduler.scheduleAlarm(getApplication(), alarm)
        } else {
            AlarmScheduler.cancelAlarm(getApplication(), alarm.id)
        }
    }

    fun toggleAlarm(alarmId: String, enabled: Boolean) {
        val current = _alarms.value.toMutableList()
        val index = current.indexOfFirst { it.id == alarmId }
        if (index == -1) return
        val updated = current[index].copy(isEnabled = enabled)
        current[index] = updated
        helper.saveAlarms(current)
        _alarms.value = current
        if (enabled) {
            AlarmScheduler.scheduleAlarm(getApplication(), updated)
        } else {
            AlarmScheduler.cancelAlarm(getApplication(), updated.id)
        }
    }

    fun deleteAlarm(alarmId: String) {
        AlarmScheduler.cancelAlarm(getApplication(), alarmId)
        val updated = _alarms.value.filterNot { it.id == alarmId }
        helper.saveAlarms(updated)
        _alarms.value = updated
    }

    fun updateBreakAlarmSettings(settings: BreakAlarmSettings) {
        helper.saveBreakAlarmSettings(settings)
        _breakAlarmSettings.value = settings
    }

    companion object {
        fun provideFactory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(AlarmViewModel::class.java)) {
                        @Suppress("UNCHECKED_CAST")
                        return AlarmViewModel(application) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class")
                }
            }
    }
}
