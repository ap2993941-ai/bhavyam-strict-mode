package com.disciplinedminds.ui.youtube

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.provider.Settings
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.disciplinedminds.pref.PreferenceDataHelper
import com.disciplinedminds.youtube.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.sqrt

class YouTubeProductivityViewModel(application: Application) : AndroidViewModel(application) {

    private val preferenceHelper = PreferenceDataHelper.getInstance(application)
    private val gamificationManager = YouTubeGamificationManager(application)

    companion object {
        private const val TAG = "YouTubeProductivityVM"

        fun provideFactory(application: Application): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(YouTubeProductivityViewModel::class.java)) {
                        return YouTubeProductivityViewModel(application) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class")
                }
            }
        }
    }

    private val _uiState = MutableStateFlow(YouTubeProductivityUiState())
    val uiState: StateFlow<YouTubeProductivityUiState> = _uiState.asStateFlow()

    private val broadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                YouTubeGamificationManager.ACTION_STATS_UPDATED -> {
                    refreshStats()
                }

                YouTubeGamificationManager.ACTION_LEVEL_UP -> {
                    val newLevel = intent.getIntExtra(YouTubeGamificationManager.EXTRA_NEW_LEVEL, 0)
                    showLevelUpNotification(newLevel)
                }

                YouTubeGamificationManager.ACTION_ACHIEVEMENT_UNLOCKED -> {
                    val title =
                        intent.getStringExtra(YouTubeGamificationManager.EXTRA_ACHIEVEMENT_TITLE)
                    val points =
                        intent.getIntExtra(YouTubeGamificationManager.EXTRA_ACHIEVEMENT_POINTS, 0)
                    showAchievementNotification(title, points)
                }
            }
        }
    }

    init {
        registerBroadcastReceivers()
        refreshStats()
    }

    private fun registerBroadcastReceivers() {
        val filter = IntentFilter().apply {
            addAction(YouTubeGamificationManager.ACTION_STATS_UPDATED)
            addAction(YouTubeGamificationManager.ACTION_LEVEL_UP)
            addAction(YouTubeGamificationManager.ACTION_ACHIEVEMENT_UNLOCKED)
        }
        LocalBroadcastManager.getInstance(getApplication())
            .registerReceiver(broadcastReceiver, filter)
    }

    fun refreshStats() {
        viewModelScope.launch {
            val isEnabled = preferenceHelper.isYouTubeMonitoringEnabled()
            val points = preferenceHelper.getYouTubePoints()
            val level = calculateLevel(points)
            val progress = calculateLevelProgress(points, level)
            val pointsToNext = calculatePointsToNextLevel(points, level)
            val streak = preferenceHelper.getYouTubeProductiveStreak()
            val longestStreak = preferenceHelper.getYouTubeLongestStreak()
            val todayStats = gamificationManager.getTodayStats()
            val recentHistory = gamificationManager.getWatchHistory()
            val unlockedAchievements = gamificationManager.getUnlockedAchievements()

            _uiState.update {
                it.copy(
                    isMonitoringEnabled = isEnabled,
                    points = points,
                    level = level,
                    levelProgress = progress,
                    pointsToNextLevel = pointsToNext,
                    productiveStreak = streak,
                    longestStreak = longestStreak,
                    todayStats = todayStats,
                    recentHistory = recentHistory,
                    unlockedAchievements = unlockedAchievements
                )
            }
        }
    }

    fun enableMonitoring() {
        viewModelScope.launch {
            // Always open accessibility settings
            // User needs to manually enable the service
            openAccessibilitySettings()
        }
    }

    fun checkAndEnableIfServiceRunning() {
        viewModelScope.launch {
            // Log debug info
            AccessibilityServiceChecker.logDebugInfo(getApplication())

            // Check if accessibility service is actually enabled
            val serviceEnabled = AccessibilityServiceChecker.isServiceEnabled(getApplication())

            Log.d(TAG, "Accessibility service check: $serviceEnabled")

            if (serviceEnabled) {
                // Service is running, enable monitoring
                Log.d(TAG, "Enabling YouTube monitoring")
                preferenceHelper.setYouTubeMonitoringEnabled(true)
            } else {
                // Service is not running, disable monitoring
                Log.d(TAG, "Disabling YouTube monitoring - service not running")
                preferenceHelper.setYouTubeMonitoringEnabled(false)
            }
            refreshStats()
        }
    }

    fun disableMonitoring() {
        preferenceHelper.setYouTubeMonitoringEnabled(false)
        refreshStats()
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        return AccessibilityServiceChecker.isServiceEnabled(getApplication())
    }

    private fun openAccessibilitySettings() {
        val context = getApplication<Application>()
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    }

    private fun calculateLevel(points: Int): Int {
        // Level = floor(sqrt(points / 100)) + 1
        return sqrt(points / 100.0).toInt() + 1
    }

    private fun calculateLevelProgress(points: Int, currentLevel: Int): Float {
        // Points needed for current level
        val pointsForCurrentLevel = (currentLevel - 1) * (currentLevel - 1) * 100
        // Points needed for next level
        val pointsForNextLevel = currentLevel * currentLevel * 100
        // Progress within current level
        val progressPoints = points - pointsForCurrentLevel
        val totalLevelPoints = pointsForNextLevel - pointsForCurrentLevel

        return if (totalLevelPoints > 0) {
            (progressPoints.toFloat() / totalLevelPoints).coerceIn(0f, 1f)
        } else {
            0f
        }
    }

    private fun calculatePointsToNextLevel(points: Int, currentLevel: Int): Int {
        val pointsForNextLevel = currentLevel * currentLevel * 100
        return (pointsForNextLevel - points).coerceAtLeast(0)
    }

    private fun showLevelUpNotification(newLevel: Int) {
        // This could trigger a toast or in-app notification
        // For now, just refresh stats
        refreshStats()
    }

    private fun showAchievementNotification(title: String?, points: Int) {
        // This could trigger a toast or in-app notification
        refreshStats()
    }

    override fun onCleared() {
        super.onCleared()
        LocalBroadcastManager.getInstance(getApplication()).unregisterReceiver(broadcastReceiver)
    }
}

data class YouTubeProductivityUiState(
    val isMonitoringEnabled: Boolean = false,
    val points: Int = 0,
    val level: Int = 1,
    val levelProgress: Float = 0f,
    val pointsToNextLevel: Int = 100,
    val productiveStreak: Int = 0,
    val longestStreak: Int = 0,
    val todayStats: DailyStats = DailyStats(""),
    val recentHistory: List<WatchSession> = emptyList(),
    val unlockedAchievements: List<String> = emptyList()
)
