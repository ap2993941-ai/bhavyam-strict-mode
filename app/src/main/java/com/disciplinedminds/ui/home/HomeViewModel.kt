package com.disciplinedminds.ui.home

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.disciplinedminds.applist.service.AppBlockService
import com.disciplinedminds.focus.BreakScheduleCalculator
import com.disciplinedminds.focus.BreakWindow
import com.disciplinedminds.pref.PreferenceDataHelper
import com.disciplinedminds.timer.service.TimerService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Locale

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val preferenceDataHelper = PreferenceDataHelper.getInstance(application)

    private val _selectedHours = MutableStateFlow(1)
    val selectedHours: StateFlow<Int> = _selectedHours

    private val _selectedMinutes = MutableStateFlow(0)
    val selectedMinutes: StateFlow<Int> = _selectedMinutes

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState

    private var tickerJob: Job? = null

    init {
        val saved = preferenceDataHelper.getTimerDuration()
            .coerceIn(BreakScheduleCalculator.MIN_SESSION_MINUTES, BreakScheduleCalculator.MAX_SESSION_MINUTES)
        _selectedHours.value = saved / 60
        _selectedMinutes.value = saved % 60
        refreshState()
    }

    fun refreshState() {
        updateUiState()
    }

    fun setCustomDuration(hours: Int, minutes: Int) {
        val h = hours.coerceIn(0, 10)
        val m = if (h == 10) 0 else minutes.coerceIn(0, 59)
        val total = (h * 60 + m).coerceIn(
            BreakScheduleCalculator.MIN_SESSION_MINUTES,
            BreakScheduleCalculator.MAX_SESSION_MINUTES
        )
        _selectedHours.value = total / 60
        _selectedMinutes.value = total % 60
        preferenceDataHelper.setTimerDuration(total)
        updateUiState()
    }

    fun applyPresetMinutes(totalMinutes: Int) {
        val clamped = totalMinutes.coerceIn(
            BreakScheduleCalculator.MIN_SESSION_MINUTES,
            BreakScheduleCalculator.MAX_SESSION_MINUTES
        )
        setCustomDuration(clamped / 60, clamped % 60)
    }

    fun startFocusTimer(overrideDurationMinutes: Int? = null, overrideStrict: Boolean? = null) {
        if (preferenceDataHelper.isStrictLocked()) {
            refreshState()
            return
        }
        val context = getApplication<Application>()
        val durationMinutes = (overrideDurationMinutes ?: (_selectedHours.value * 60 + _selectedMinutes.value))
            .coerceIn(BreakScheduleCalculator.MIN_SESSION_MINUTES, BreakScheduleCalculator.MAX_SESSION_MINUTES)
        val useStrict = overrideStrict ?: preferenceDataHelper.isStrictModeEnabled()

        val intent = Intent(context, TimerService::class.java).apply {
            action = TimerService.ACTION_START_TIMER
            putExtra(TimerService.EXTRA_TIMER_DURATION, durationMinutes)
            putExtra(TimerService.EXTRA_STRICT_MODE, useStrict)
        }
        try {
            ContextCompat.startForegroundService(context, intent)
        } catch (_: Exception) {
        }

        val startMillis = System.currentTimeMillis()
        val optimisticBreaks = BreakScheduleCalculator.buildWindows(startMillis, durationMinutes, useStrict)
        _uiState.value = _uiState.value.copy(
            isTimerActive = true,
            remainingTimeMillis = durationMinutes * 60_000L,
            totalDurationMinutes = durationMinutes,
            isStrictMode = useStrict,
            isStrictLocked = useStrict,
            activeBreak = null,
            nextBreak = optimisticBreaks.firstOrNull(),
            breakWindows = optimisticBreaks
        )
        startTicker()
        ensureAppBlockServiceRunning()
        viewModelScope.launch {
            delay(350)
            refreshState()
        }
    }

    fun stopNonStrictTimer() {
        if (preferenceDataHelper.isStrictLocked()) {
            refreshState()
            return
        }
        val context = getApplication<Application>()
        try {
            context.startService(
                Intent(context, TimerService::class.java).apply {
                    action = TimerService.ACTION_STOP_TIMER
                }
            )
        } catch (_: Exception) {
        }
        viewModelScope.launch {
            delay(200)
            refreshState()
        }
    }

    fun setStrictMode(enabled: Boolean) {
        if (preferenceDataHelper.isStrictLocked()) return
        preferenceDataHelper.setStrictModeEnabled(enabled)
        updateUiState()
    }

    private fun ensureAppBlockServiceRunning() {
        val context = getApplication<Application>()
        try {
            ContextCompat.startForegroundService(context, Intent(context, AppBlockService::class.java))
        } catch (_: Exception) {
        }
    }

    private fun updateUiState() {
        val now = System.currentTimeMillis()
        val remainingTime = preferenceDataHelper.getRemainingTimerTime(now)
        val isTimerActive = preferenceDataHelper.isTimerActive() && remainingTime > 0L
        val isStrictLocked = preferenceDataHelper.isStrictLocked(now)
        val appList = preferenceDataHelper.getAppList()
        val blockedCount = appList?.values?.count { it } ?: 0
        val studyCount = preferenceDataHelper.getStudyApps().size
        val selectedTotal = (_selectedHours.value * 60 + _selectedMinutes.value)
            .coerceIn(BreakScheduleCalculator.MIN_SESSION_MINUTES, BreakScheduleCalculator.MAX_SESSION_MINUTES)
        val activeTotal = if (isTimerActive) preferenceDataHelper.getTimerDuration() else selectedTotal
        val breakWindows = if (isTimerActive) preferenceDataHelper.getBreakWindows() else emptyList()
        val activeBreak = if (isTimerActive) BreakScheduleCalculator.activeBreakAt(breakWindows, now) else null
        val nextBreak = if (isTimerActive) BreakScheduleCalculator.nextBreakAfter(breakWindows, now) else null

        _uiState.value = HomeUiState(
            isTimerActive = isTimerActive,
            remainingTimeMillis = remainingTime,
            totalDurationMinutes = activeTotal,
            selectedTotalMinutes = selectedTotal,
            isStrictMode = preferenceDataHelper.isStrictModeEnabled(),
            isStrictLocked = isStrictLocked,
            blockedAppsCount = blockedCount,
            studyAppsCount = studyCount,
            breakWindows = breakWindows,
            activeBreak = activeBreak,
            nextBreak = nextBreak,
            nowMillis = now
        )

        if (isTimerActive) startTicker() else stopTicker()
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                val now = System.currentTimeMillis()
                val remaining = preferenceDataHelper.getRemainingTimerTime(now)
                val active = preferenceDataHelper.isTimerActive() && remaining > 0L
                val windows = if (active) preferenceDataHelper.getBreakWindows() else emptyList()
                _uiState.value = _uiState.value.copy(
                    isTimerActive = active,
                    remainingTimeMillis = remaining,
                    isStrictLocked = preferenceDataHelper.isStrictLocked(now),
                    breakWindows = windows,
                    activeBreak = if (active) BreakScheduleCalculator.activeBreakAt(windows, now) else null,
                    nextBreak = if (active) BreakScheduleCalculator.nextBreakAfter(windows, now) else null,
                    nowMillis = now
                )
                if (!active) {
                    stopTicker()
                    break
                }
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    fun handleTimerBroadcast() {
        refreshState()
    }

    companion object {
        fun provideFactory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(HomeViewModel::class.java)) {
                        @Suppress("UNCHECKED_CAST")
                        return HomeViewModel(application) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class")
                }
            }
    }
}

data class HomeUiState(
    val isTimerActive: Boolean = false,
    val remainingTimeMillis: Long = 0L,
    val totalDurationMinutes: Int = 60,
    val selectedTotalMinutes: Int = 60,
    val isStrictMode: Boolean = true,
    val isStrictLocked: Boolean = false,
    val blockedAppsCount: Int = 0,
    val studyAppsCount: Int = 0,
    val breakWindows: List<BreakWindow> = emptyList(),
    val activeBreak: BreakWindow? = null,
    val nextBreak: BreakWindow? = null,
    val nowMillis: Long = 0L
) {
    val timerDisplay: String
        get() {
            val targetMillis = if (activeBreak != null) {
                (activeBreak.endMillis - nowMillis).coerceAtLeast(0L)
            } else if (isTimerActive) {
                remainingTimeMillis
            } else {
                selectedTotalMinutes * 60_000L
            }
            val totalSeconds = (targetMillis / 1000L).coerceAtLeast(0L)
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return if (hours > 0) {
                String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(Locale.US, "%02d:%02d", minutes, seconds)
            }
        }

    val nextBreakCountdownLabel: String?
        get() {
            val nb = nextBreak ?: return null
            val mins = ((nb.startMillis - nowMillis) / 60_000L).coerceAtLeast(0L)
            val h = mins / 60L
            val m = mins % 60L
            val inText = if (h > 0) "${h}h ${m}m" else "${m}m"
            return "Next break: ${nb.durationMinutes}m in $inText"
        }

    val progress: Float
        get() {
            if (!isTimerActive || totalDurationMinutes <= 0) return 0f
            val totalMillis = totalDurationMinutes * 60_000f
            return (remainingTimeMillis.toFloat() / totalMillis).coerceIn(0f, 1f)
        }
}
