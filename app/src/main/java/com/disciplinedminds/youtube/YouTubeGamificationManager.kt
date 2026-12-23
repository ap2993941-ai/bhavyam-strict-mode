package com.disciplinedminds.youtube

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.disciplinedminds.pref.PreferenceDataHelper
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Manages gamification features for YouTube monitoring
 * Tracks streaks, points, achievements, and provides rewards
 */
class YouTubeGamificationManager(private val context: Context) {

    private val preferenceHelper = PreferenceDataHelper.getInstance(context)
    private val gson = Gson()

    /**
     * Called when user starts watching a video
     */
    fun onVideoStarted(analysis: ProductivityAnalysis) {
        when (analysis.category) {
            ProductivityCategory.HIGHLY_PRODUCTIVE,
            ProductivityCategory.MODERATELY_PRODUCTIVE -> {
                // Reward productive content
                addPoints(5)
                updateProductiveStreak()
            }
            ProductivityCategory.HIGHLY_DISTRACTING,
            ProductivityCategory.MILDLY_DISTRACTING -> {
                // Break streak if watching distracting content
                breakProductiveStreak()
            }
            else -> {
                // Neutral content doesn't affect streak
            }
        }
        
        broadcastStatsUpdate()
    }

    /**
     * Records a complete watch session
     */
    fun recordWatchSession(
        videoTitle: String,
        channelName: String,
        durationMinutes: Double,
        productivityScore: Double,
        category: ProductivityCategory
    ) {
        // Only record sessions longer than 1 minute
        if (durationMinutes < 1.0) return
        
        val session = WatchSession(
            videoTitle = videoTitle,
            channelName = channelName,
            durationMinutes = durationMinutes,
            productivityScore = productivityScore,
            category = category,
            timestamp = System.currentTimeMillis()
        )
        
        // Add to history
        addToHistory(session)
        
        // Calculate and award points
        val pointsEarned = calculatePoints(durationMinutes, productivityScore)
        if (pointsEarned > 0) {
            addPoints(pointsEarned)
        } else {
            removePoints(Math.abs(pointsEarned))
        }
        
        // Update statistics
        updateDailyStats(session)
        
        // Check for achievements
        checkAchievements()
        
        Log.d(TAG, "Recorded session: $videoTitle ($durationMinutes min) - ${pointsEarned} points")
        
        broadcastStatsUpdate()
    }
    
    private fun calculatePoints(durationMinutes: Double, productivityScore: Double): Int {
        // Base points calculation
        // Productive content: positive points
        // Unproductive content: negative points
        
        val baseMultiplier = when {
            productivityScore >= 70 -> 3.0 // Highly productive
            productivityScore >= 50 -> 1.5 // Moderately productive
            productivityScore >= 30 -> 0.0 // Neutral - no points
            productivityScore >= 15 -> -1.0 // Mildly distracting
            else -> -2.0 // Highly distracting
        }
        
        // Cap duration for point calculation (max 60 mins per video)
        val cappedDuration = durationMinutes.coerceAtMost(60.0)
        
        val points = (cappedDuration * baseMultiplier).toInt()
        return points.coerceIn(-100, 200) // Reasonable bounds
    }
    
    private fun addPoints(points: Int) {
        val currentPoints = preferenceHelper.getYouTubePoints()
        val newPoints = (currentPoints + points).coerceAtLeast(0)
        preferenceHelper.setYouTubePoints(newPoints)
        
        // Check level up
        checkLevelUp(currentPoints, newPoints)
    }
    
    private fun removePoints(points: Int) {
        val currentPoints = preferenceHelper.getYouTubePoints()
        val newPoints = (currentPoints - points).coerceAtLeast(0)
        preferenceHelper.setYouTubePoints(newPoints)
    }
    
    private fun checkLevelUp(oldPoints: Int, newPoints: Int) {
        val oldLevel = calculateLevel(oldPoints)
        val newLevel = calculateLevel(newPoints)
        
        if (newLevel > oldLevel) {
            onLevelUp(newLevel)
        }
    }
    
    private fun calculateLevel(points: Int): Int {
        // Level formula: Level = sqrt(points / 100)
        return (kotlin.math.sqrt(points / 100.0)).toInt() + 1
    }
    
    private fun onLevelUp(newLevel: Int) {
        // Broadcast level up achievement
        val intent = Intent(ACTION_LEVEL_UP).apply {
            putExtra(EXTRA_NEW_LEVEL, newLevel)
        }
        LocalBroadcastManager.getInstance(context).sendBroadcast(intent)
        
        Log.d(TAG, "Level up! New level: $newLevel")
    }
    
    private fun updateProductiveStreak() {
        val today = getTodayDateString()
        val lastStreakDate = preferenceHelper.getYouTubeLastStreakDate()
        val currentStreak = preferenceHelper.getYouTubeProductiveStreak()
        
        if (lastStreakDate != today) {
            // Check if it's consecutive day
            val yesterday = getYesterdayDateString()
            val newStreak = if (lastStreakDate == yesterday) {
                currentStreak + 1
            } else {
                1 // Start new streak
            }
            
            preferenceHelper.setYouTubeProductiveStreak(newStreak)
            preferenceHelper.setYouTubeLastStreakDate(today)
            
            // Update longest streak if needed
            val longestStreak = preferenceHelper.getYouTubeLongestStreak()
            if (newStreak > longestStreak) {
                preferenceHelper.setYouTubeLongestStreak(newStreak)
            }
            
            Log.d(TAG, "Productive streak: $newStreak days")
        }
    }
    
    private fun breakProductiveStreak() {
        val currentStreak = preferenceHelper.getYouTubeProductiveStreak()
        if (currentStreak > 0) {
            preferenceHelper.setYouTubeProductiveStreak(0)
            Log.d(TAG, "Productive streak broken")
        }
    }
    
    private fun addToHistory(session: WatchSession) {
        val history = getWatchHistory().toMutableList()
        history.add(0, session) // Add to beginning
        
        // Keep only last 100 sessions
        val trimmedHistory = history.take(100)
        
        val json = gson.toJson(trimmedHistory)
        preferenceHelper.setYouTubeWatchHistory(json)
    }
    
    fun getWatchHistory(): List<WatchSession> {
        val json = preferenceHelper.getYouTubeWatchHistory()
        if (json.isNullOrBlank()) return emptyList()
        
        return try {
            val type = object : TypeToken<List<WatchSession>>() {}.type
            gson.fromJson(json, type)
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing watch history", e)
            emptyList()
        }
    }
    
    private fun updateDailyStats(session: WatchSession) {
        val today = getTodayDateString()
        val stats = getDailyStats()
        
        val todayStats = stats.getOrPut(today) { DailyStats(today) }
        
        when (session.category) {
            ProductivityCategory.HIGHLY_PRODUCTIVE,
            ProductivityCategory.MODERATELY_PRODUCTIVE -> {
                todayStats.productiveMinutes += session.durationMinutes
                todayStats.productiveVideos++
            }
            ProductivityCategory.HIGHLY_DISTRACTING,
            ProductivityCategory.MILDLY_DISTRACTING -> {
                todayStats.distractingMinutes += session.durationMinutes
                todayStats.distractingVideos++
            }
            else -> {
                todayStats.neutralMinutes += session.durationMinutes
                todayStats.neutralVideos++
            }
        }
        
        todayStats.totalMinutes += session.durationMinutes
        todayStats.totalVideos++
        
        saveDailyStats(stats)
    }
    
    private fun getDailyStats(): MutableMap<String, DailyStats> {
        val json = preferenceHelper.getYouTubeDailyStats()
        if (json.isNullOrBlank()) return mutableMapOf()
        
        return try {
            val type = object : TypeToken<MutableMap<String, DailyStats>>() {}.type
            gson.fromJson(json, type)
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing daily stats", e)
            mutableMapOf()
        }
    }
    
    fun getTodayStats(): DailyStats {
        val today = getTodayDateString()
        return getDailyStats()[today] ?: DailyStats(today)
    }
    
    private fun saveDailyStats(stats: Map<String, DailyStats>) {
        // Keep only last 30 days
        val sortedDates = stats.keys.sortedDescending().take(30)
        val trimmedStats = sortedDates.associateWith { stats[it]!! }
        
        val json = gson.toJson(trimmedStats)
        preferenceHelper.setYouTubeDailyStats(json)
    }
    
    private fun checkAchievements() {
        val points = preferenceHelper.getYouTubePoints()
        val streak = preferenceHelper.getYouTubeProductiveStreak()
        val todayStats = getTodayStats()
        
        val unlockedAchievements = getUnlockedAchievements().toMutableList()
        
        // Check each achievement
        Achievement.values().forEach { achievement ->
            if (!unlockedAchievements.contains(achievement.id) && 
                achievement.isUnlocked(points, streak, todayStats)) {
                unlockedAchievements.add(achievement.id)
                onAchievementUnlocked(achievement)
            }
        }
        
        saveUnlockedAchievements(unlockedAchievements)
    }
    
    private fun onAchievementUnlocked(achievement: Achievement) {
        val intent = Intent(ACTION_ACHIEVEMENT_UNLOCKED).apply {
            putExtra(EXTRA_ACHIEVEMENT_ID, achievement.id)
            putExtra(EXTRA_ACHIEVEMENT_TITLE, achievement.title)
            putExtra(EXTRA_ACHIEVEMENT_DESCRIPTION, achievement.description)
            putExtra(EXTRA_ACHIEVEMENT_POINTS, achievement.pointReward)
        }
        LocalBroadcastManager.getInstance(context).sendBroadcast(intent)
        
        // Add bonus points
        addPoints(achievement.pointReward)
        
        Log.d(TAG, "Achievement unlocked: ${achievement.title}")
    }
    
    fun getUnlockedAchievements(): List<String> {
        val json = preferenceHelper.getYouTubeAchievements()
        if (json.isNullOrBlank()) return emptyList()
        
        return try {
            val type = object : TypeToken<List<String>>() {}.type
            gson.fromJson(json, type)
        } catch (e: Exception) {
            emptyList()
        }
    }
    
    private fun saveUnlockedAchievements(achievements: List<String>) {
        val json = gson.toJson(achievements)
        preferenceHelper.setYouTubeAchievements(json)
    }
    
    private fun broadcastStatsUpdate() {
        val intent = Intent(ACTION_STATS_UPDATED)
        LocalBroadcastManager.getInstance(context).sendBroadcast(intent)
    }
    
    private fun getTodayDateString(): String {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return format.format(Date())
    }
    
    private fun getYesterdayDateString(): String {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val yesterday = Date(System.currentTimeMillis() - 24 * 60 * 60 * 1000)
        return format.format(yesterday)
    }
    
    companion object {
        private const val TAG = "YouTubeGamification"
        
        const val ACTION_STATS_UPDATED = "com.disciplinedminds.YOUTUBE_STATS_UPDATED"
        const val ACTION_LEVEL_UP = "com.disciplinedminds.YOUTUBE_LEVEL_UP"
        const val ACTION_ACHIEVEMENT_UNLOCKED = "com.disciplinedminds.YOUTUBE_ACHIEVEMENT_UNLOCKED"
        
        const val EXTRA_NEW_LEVEL = "new_level"
        const val EXTRA_ACHIEVEMENT_ID = "achievement_id"
        const val EXTRA_ACHIEVEMENT_TITLE = "achievement_title"
        const val EXTRA_ACHIEVEMENT_DESCRIPTION = "achievement_description"
        const val EXTRA_ACHIEVEMENT_POINTS = "achievement_points"
    }
}

/**
 * Represents a watch session
 */
data class WatchSession(
    val videoTitle: String,
    val channelName: String,
    val durationMinutes: Double,
    val productivityScore: Double,
    val category: ProductivityCategory,
    val timestamp: Long
)

/**
 * Daily statistics
 */
data class DailyStats(
    val date: String,
    var totalMinutes: Double = 0.0,
    var productiveMinutes: Double = 0.0,
    var distractingMinutes: Double = 0.0,
    var neutralMinutes: Double = 0.0,
    var totalVideos: Int = 0,
    var productiveVideos: Int = 0,
    var distractingVideos: Int = 0,
    var neutralVideos: Int = 0
) {
    val productivityPercentage: Double
        get() = if (totalMinutes > 0) (productiveMinutes / totalMinutes) * 100.0 else 0.0
}

/**
 * Achievement definitions
 */
enum class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val pointReward: Int,
    val unlockCondition: (points: Int, streak: Int, todayStats: DailyStats) -> Boolean
) {
    FIRST_PRODUCTIVE_VIDEO(
        "first_productive",
        "Knowledge Seeker",
        "Watch your first productive video",
        50,
        { points, _, _ -> points >= 5 }
    ),
    PRODUCTIVE_STREAK_3(
        "streak_3",
        "Consistency Builder",
        "Maintain 3-day productive streak",
        100,
        { _, streak, _ -> streak >= 3 }
    ),
    PRODUCTIVE_STREAK_7(
        "streak_7",
        "Week Warrior",
        "Maintain 7-day productive streak",
        250,
        { _, streak, _ -> streak >= 7 }
    ),
    PRODUCTIVE_STREAK_30(
        "streak_30",
        "Monthly Master",
        "Maintain 30-day productive streak",
        1000,
        { _, streak, _ -> streak >= 30 }
    ),
    POINTS_100(
        "points_100",
        "Hundred Club",
        "Earn 100 productivity points",
        100,
        { points, _, _ -> points >= 100 }
    ),
    POINTS_500(
        "points_500",
        "Elite Learner",
        "Earn 500 productivity points",
        200,
        { points, _, _ -> points >= 500 }
    ),
    POINTS_1000(
        "points_1000",
        "Knowledge Champion",
        "Earn 1000 productivity points",
        500,
        { points, _, _ -> points >= 1000 }
    ),
    PRODUCTIVE_DAY(
        "productive_day",
        "Productive Day",
        "Watch only productive content for a day",
        150,
        { _, _, stats -> stats.totalVideos >= 3 && stats.distractingVideos == 0 }
    ),
    MARATHON_LEARNER(
        "marathon",
        "Marathon Learner",
        "Watch 2+ hours of productive content in a day",
        200,
        { _, _, stats -> stats.productiveMinutes >= 120 }
    ),
    DISTRACTION_FREE(
        "distraction_free",
        "Distraction-Free Zone",
        "Avoid distracting content for 7 days",
        300,
        { _, streak, _ -> streak >= 7 }
    );
    
    fun isUnlocked(points: Int, streak: Int, todayStats: DailyStats): Boolean {
        return unlockCondition(points, streak, todayStats)
    }
}
