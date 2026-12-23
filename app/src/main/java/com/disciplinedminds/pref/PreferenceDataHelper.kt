package com.disciplinedminds.pref

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.telecom.TelecomManager
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Wrapper over SharedPreferences used by services and view models.
 */
class PreferenceDataHelper private constructor(context: Context) {

    private val appContext = context.applicationContext

    private val sharedPreferenceHelper = SharedPreferenceHelper.getInstance(context)

    companion object {
        private const val APP_LIST = "app_list"
        private const val IS_STUDY_MODE = "is_study_mode"
        private const val IS_FOCUSED_STUDY_SESSION = "is_focused_study_session"
        private const val IS_START_IN_BACKGROUND = "is_start_in_background"
        private const val STUDY_TIME = "study_time"
        private const val MEDITATION_TYPE = "meditation_type"
        private const val OBJECT_GAZING_TYPE = "object_gazing_type"
        private const val TIMER_DURATION = "timer_duration"
        private const val TIMER_START_TIME = "timer_start_time"
        private const val IS_TIMER_ACTIVE = "is_timer_active"
        private const val IS_TIMER_BLOCKING_ENABLED = "is_timer_blocking_enabled"
        private const val IS_DARK_THEME = "is_dark_theme"

        // YouTube monitoring
        private const val YOUTUBE_MONITORING_ENABLED = "youtube_monitoring_enabled"
        private const val YOUTUBE_POINTS = "youtube_points"
        private const val YOUTUBE_PRODUCTIVE_STREAK = "youtube_productive_streak"
        private const val YOUTUBE_LONGEST_STREAK = "youtube_longest_streak"
        private const val YOUTUBE_LAST_STREAK_DATE = "youtube_last_streak_date"
        private const val YOUTUBE_WATCH_HISTORY = "youtube_watch_history"
        private const val YOUTUBE_DAILY_STATS = "youtube_daily_stats"
        private const val YOUTUBE_ACHIEVEMENTS = "youtube_achievements"

        @Volatile
        private var instance: PreferenceDataHelper? = null

        fun getInstance(context: Context): PreferenceDataHelper = instance ?: synchronized(this) {
            instance ?: PreferenceDataHelper(context.applicationContext).also { instance = it }
        }
    }

    @Volatile
    private var cachedAppList: HashMap<String, Boolean>? = null

    @Volatile
    private var appListLoaded = false

    private val settingsPackageName: String? by lazy {
        try {
            Intent(Settings.ACTION_SETTINGS).resolveActivity(appContext.packageManager)?.packageName
        } catch (_: Exception) {
            null
        }
    }

    fun setAppList(dict: HashMap<String, Boolean>) {
        val copy = HashMap(dict)
        cachedAppList = copy
        appListLoaded = true
        val dictString = Gson().toJson(copy)
        sharedPreferenceHelper.setString(APP_LIST, dictString)
    }

    fun getAppList(): HashMap<String, Boolean>? {
        if (!appListLoaded) {
            synchronized(this) {
                if (!appListLoaded) {
                    val json = sharedPreferenceHelper.getString(APP_LIST)
                    cachedAppList = if (json.isNullOrBlank()) {
                        null
                    } else {
                        try {
                            val type = object : TypeToken<HashMap<String, Boolean>>() {}.type
                            Gson().fromJson(json, type)
                        } catch (_: Exception) {
                            null
                        }
                    }
                    appListLoaded = true
                }
            }
        }
        return cachedAppList?.let { HashMap(it) }
    }

    fun isStudyMode(): Boolean = sharedPreferenceHelper.getBoolean(IS_STUDY_MODE)

    fun setStudyMode(isStudyMode: Boolean) {
        sharedPreferenceHelper.setBoolean(IS_STUDY_MODE, isStudyMode)
    }

    fun isFocusedStudySession(): Boolean = sharedPreferenceHelper.getBoolean(IS_FOCUSED_STUDY_SESSION)

    fun setFocusedStudySession(value: Boolean) {
        sharedPreferenceHelper.setBoolean(IS_FOCUSED_STUDY_SESSION, value)
    }

    fun isStartInBackground(): Boolean = sharedPreferenceHelper.getBoolean(IS_START_IN_BACKGROUND)

    fun setStartInBackground(value: Boolean) {
        sharedPreferenceHelper.setBoolean(IS_START_IN_BACKGROUND, value)
    }

    fun setStudyTime(studyTime: Int) {
        sharedPreferenceHelper.setInt(STUDY_TIME, studyTime)
    }

    fun getStudyTime(): Int = sharedPreferenceHelper.getInt(STUDY_TIME)

    fun setMeditationType(type: String) {
        sharedPreferenceHelper.setString(MEDITATION_TYPE, type)
    }

    fun getMeditationType(): String? = sharedPreferenceHelper.getString(MEDITATION_TYPE)

    fun setObjectGazingType(type: String) {
        sharedPreferenceHelper.setString(OBJECT_GAZING_TYPE, type)
    }

    fun getObjectGazingType(): String? = sharedPreferenceHelper.getString(OBJECT_GAZING_TYPE)

    fun firstTimeAskingPermission(permission: String, isFirstTime: Boolean) {
        sharedPreferenceHelper.setBoolean(permission, isFirstTime)
    }

    fun isFirstTimeAskingPermission(permission: String): Boolean = sharedPreferenceHelper.getBoolean(permission, true)

    fun setTimerDuration(durationMinutes: Int) {
        sharedPreferenceHelper.setInt(TIMER_DURATION, durationMinutes)
    }

    fun getTimerDuration(): Int = sharedPreferenceHelper.getInt(TIMER_DURATION, 30)

    fun setTimerStartTime(startTime: Long) {
        sharedPreferenceHelper.setLong(TIMER_START_TIME, startTime)
    }

    fun getTimerStartTime(): Long = sharedPreferenceHelper.getLong(TIMER_START_TIME, 0L)

    fun setTimerActive(isActive: Boolean) {
        sharedPreferenceHelper.setBoolean(IS_TIMER_ACTIVE, isActive)
    }

    fun isTimerActive(): Boolean = sharedPreferenceHelper.getBoolean(IS_TIMER_ACTIVE)

    fun setTimerBlockingEnabled(enabled: Boolean) {
        sharedPreferenceHelper.setBoolean(IS_TIMER_BLOCKING_ENABLED, enabled)
    }

    fun isTimerBlockingEnabled(): Boolean = sharedPreferenceHelper.getBoolean(IS_TIMER_BLOCKING_ENABLED)

    fun getRemainingTimerTime(): Long {
        if (!isTimerActive()) return 0L
        val startTime = getTimerStartTime()
        val duration = getTimerDuration() * 60 * 1000L
        val elapsed = System.currentTimeMillis() - startTime
        return if (elapsed >= duration) 0L else duration - elapsed
    }

    // Strict mode: the switch (preference) and the lock on the running session
    fun isStrictModeEnabled(): Boolean = sharedPreferenceHelper.getBoolean("strict_mode")

    fun setStrictModeEnabled(enabled: Boolean) = sharedPreferenceHelper.setBoolean("strict_mode", enabled)

    fun setStrictSession(locked: Boolean) = sharedPreferenceHelper.setBoolean("strict_session", locked)

    fun isStrictLocked(): Boolean =
        sharedPreferenceHelper.getBoolean("strict_session") && getRemainingTimerTime() > 0

    fun isPhonePackage(pkg: String): Boolean {
        if (pkg.isBlank()) return false
        val defaultDialer = try {
            val telecom = appContext.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            telecom?.defaultDialerPackage
        } catch (_: Exception) {
            null
        }
        return pkg == defaultDialer || pkg in setOf(
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.incallui",
            "com.samsung.android.incallui",
            "com.google.android.dialer"
        )
    }

    fun isBlocked(pkg: String): Boolean {
        if (pkg.isBlank() || pkg == appContext.packageName) return false
        if (isStrictLocked()) {
            if (isPhonePackage(pkg)) return false
            // Block the ways to turn the blocker off, revoke permissions, or uninstall it
            if (pkg == settingsPackageName ||
                pkg == "com.android.settings" ||
                pkg == "com.android.vending" ||
                pkg.endsWith(".packageinstaller") ||
                pkg.endsWith(".permissioncontroller")
            ) return true
        }
        return cachedAppList?.takeIf { appListLoaded }?.get(pkg) ?: (getAppList()?.get(pkg) == true)
    }

    fun setDarkThemeEnabled(enabled: Boolean) {
        sharedPreferenceHelper.setBoolean(IS_DARK_THEME, enabled)
    }

    fun isDarkThemeEnabled(): Boolean = sharedPreferenceHelper.getBoolean(IS_DARK_THEME, false)

    // YouTube monitoring preferences
    fun setYouTubeMonitoringEnabled(enabled: Boolean) {
        sharedPreferenceHelper.setBoolean(YOUTUBE_MONITORING_ENABLED, enabled)
    }

    fun isYouTubeMonitoringEnabled(): Boolean =
        sharedPreferenceHelper.getBoolean(YOUTUBE_MONITORING_ENABLED, false)

    fun setYouTubePoints(points: Int) {
        sharedPreferenceHelper.setInt(YOUTUBE_POINTS, points)
    }

    fun getYouTubePoints(): Int = sharedPreferenceHelper.getInt(YOUTUBE_POINTS, 0)

    fun setYouTubeProductiveStreak(streak: Int) {
        sharedPreferenceHelper.setInt(YOUTUBE_PRODUCTIVE_STREAK, streak)
    }

    fun getYouTubeProductiveStreak(): Int =
        sharedPreferenceHelper.getInt(YOUTUBE_PRODUCTIVE_STREAK, 0)

    fun setYouTubeLongestStreak(streak: Int) {
        sharedPreferenceHelper.setInt(YOUTUBE_LONGEST_STREAK, streak)
    }

    fun getYouTubeLongestStreak(): Int = sharedPreferenceHelper.getInt(YOUTUBE_LONGEST_STREAK, 0)

    fun setYouTubeLastStreakDate(date: String) {
        sharedPreferenceHelper.setString(YOUTUBE_LAST_STREAK_DATE, date)
    }

    fun getYouTubeLastStreakDate(): String? =
        sharedPreferenceHelper.getString(YOUTUBE_LAST_STREAK_DATE)

    fun setYouTubeWatchHistory(json: String) {
        sharedPreferenceHelper.setString(YOUTUBE_WATCH_HISTORY, json)
    }

    fun getYouTubeWatchHistory(): String? = sharedPreferenceHelper.getString(YOUTUBE_WATCH_HISTORY)

    fun setYouTubeDailyStats(json: String) {
        sharedPreferenceHelper.setString(YOUTUBE_DAILY_STATS, json)
    }

    fun getYouTubeDailyStats(): String? = sharedPreferenceHelper.getString(YOUTUBE_DAILY_STATS)

    fun setYouTubeAchievements(json: String) {
        sharedPreferenceHelper.setString(YOUTUBE_ACHIEVEMENTS, json)
    }

    fun getYouTubeAchievements(): String? = sharedPreferenceHelper.getString(YOUTUBE_ACHIEVEMENTS)
}
