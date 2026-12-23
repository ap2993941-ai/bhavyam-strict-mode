package com.disciplinedminds.pref

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.telecom.TelecomManager
import com.disciplinedminds.alarm.BreakAlarmSettings
import com.disciplinedminds.alarm.FocusAlarm
import com.disciplinedminds.focus.BreakScheduleCalculator
import com.disciplinedminds.focus.BreakWindow
import com.disciplinedminds.focus.FocusSessionRecord
import com.disciplinedminds.focus.FocusStatsSnapshot
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Centralized SharedPreferences helper used by UI ViewModels and background services.
 */
class PreferenceDataHelper private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val sharedPreferenceHelper = SharedPreferenceHelper.getInstance(context)
    private val gson = Gson()

    companion object {
        private const val APP_LIST = "app_list"
        private const val STUDY_APPS = "study_apps"
        private const val IS_STUDY_MODE = "is_study_mode"
        private const val TIMER_DURATION = "timer_duration"
        private const val TIMER_START_TIME = "timer_start_time"
        private const val IS_TIMER_ACTIVE = "is_timer_active"
        private const val IS_TIMER_BLOCKING_ENABLED = "is_timer_blocking_enabled"
        private const val STRICT_MODE = "strict_mode"
        private const val STRICT_SESSION = "strict_session"
        private const val BREAK_WINDOWS = "break_windows"
        private const val LAST_COMPLETED_BREAK_COUNT = "last_completed_break_count"
        private const val SAVED_INTERRUPTION_FILTER = "saved_interruption_filter"
        private const val DISTRACTION_BUDGETS = "distraction_budgets"

        // Stats
        private const val STATS_TOTAL_FOCUS_MINUTES = "stats_total_focus_minutes"
        private const val STATS_COMPLETED_SESSIONS = "stats_completed_sessions"
        private const val STATS_SCHEDULED_BREAKS = "stats_scheduled_breaks"
        private const val STATS_COMPLETED_BREAKS = "stats_completed_breaks"
        private const val STATS_BLOCKED_ATTEMPTS = "stats_blocked_attempts"
        private const val STATS_STUDY_SWITCHES = "stats_study_switches"
        private const val STATS_DISTRACTION_MINUTES = "stats_distraction_minutes"
        private const val STATS_RECENT_SESSIONS = "stats_recent_sessions"

        // Alarms
        private const val FOCUS_ALARMS = "focus_alarms"
        private const val BREAK_ALARM_SETTINGS = "break_alarm_settings"

        // Legacy YouTube keys kept for compatibility
        private const val YOUTUBE_MONITORING_ENABLED = "youtube_monitoring_enabled"
        private const val YOUTUBE_POINTS = "youtube_points"
        private const val YOUTUBE_PRODUCTIVE_STREAK = "youtube_productive_streak"
        private const val YOUTUBE_LONGEST_STREAK = "youtube_longest_streak"
        private const val YOUTUBE_LAST_STREAK_DATE = "youtube_last_streak_date"
        private const val YOUTUBE_WATCH_HISTORY = "youtube_watch_history"
        private const val YOUTUBE_DAILY_STATS = "youtube_daily_stats"
        private const val YOUTUBE_ACHIEVEMENTS = "youtube_achievements"

        private val STATIC_PHONE_PACKAGES = setOf(
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.incallui",
            "com.samsung.android.incallui",
            "com.samsung.android.dialer",
            "com.google.android.dialer",
            "com.android.dialer",
            "com.miui.telephony",
            "com.oneplus.dialer",
            "com.oppo.dialer",
            "com.coloros.dialer",
            "com.vivo.dialer",
            "com.huawei.contacts"
        )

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

    @Volatile
    private var cachedStudyApps: Set<String>? = null

    private val settingsPackageName: String? by lazy {
        try {
            Intent(Settings.ACTION_SETTINGS).resolveActivity(appContext.packageManager)?.packageName
        } catch (_: Exception) {
            null
        }
    }

    // -------------------------------------------------------------------------
    // Blocked Apps & Pinned Study Apps
    // -------------------------------------------------------------------------

    fun setAppList(dict: HashMap<String, Boolean>) {
        val sanitized = HashMap<String, Boolean>()
        dict.forEach { (pkg, blocked) ->
            if (!isSilentlyProtected(pkg)) {
                sanitized[pkg] = blocked
            }
        }
        cachedAppList = sanitized
        appListLoaded = true
        sharedPreferenceHelper.setString(APP_LIST, gson.toJson(sanitized))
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
                            gson.fromJson<HashMap<String, Boolean>>(json, type)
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

    fun getStudyApps(): Set<String> {
        cachedStudyApps?.let { return it }
        val json = sharedPreferenceHelper.getString(STUDY_APPS)
        val parsed = if (json.isNullOrBlank()) {
            emptySet()
        } else {
            try {
                val type = object : TypeToken<Set<String>>() {}.type
                gson.fromJson<Set<String>>(json, type) ?: emptySet()
            } catch (_: Exception) {
                emptySet()
            }
        }
        cachedStudyApps = parsed
        return parsed
    }

    fun setStudyApps(packages: Set<String>) {
        val cleaned = packages.filterNot { isSilentlyProtected(it) }.toSet()
        cachedStudyApps = cleaned
        sharedPreferenceHelper.setString(STUDY_APPS, gson.toJson(cleaned))
        // Ensure pinned study apps are never left blocked
        val currentMap = getAppList()
        if (currentMap != null) {
            var changed = false
            cleaned.forEach { pkg ->
                if (currentMap[pkg] == true) {
                    currentMap[pkg] = false
                    changed = true
                }
            }
            if (changed) setAppList(currentMap)
        }
    }

    fun isStudyAppsInitialized(): Boolean = sharedPreferenceHelper.containsKey(STUDY_APPS)

    // -------------------------------------------------------------------------
    // Silent Whitelists (Phone Calls & Device Settings always allowed)
    // -------------------------------------------------------------------------

    fun isPhonePackage(pkg: String): Boolean {
        if (pkg.isBlank()) return false
        val defaultDialer = try {
            val telecom = appContext.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            telecom?.defaultDialerPackage
        } catch (_: Exception) {
            null
        }
        val lower = pkg.lowercase()
        return pkg == defaultDialer ||
            lower in STATIC_PHONE_PACKAGES ||
            lower.contains(".incallui") ||
            lower.endsWith(".dialer")
    }

    fun isSettingsPackage(pkg: String): Boolean {
        if (pkg.isBlank()) return false
        return pkg == settingsPackageName || pkg == "com.android.settings"
    }

    fun isSilentlyProtected(pkg: String): Boolean {
        if (pkg.isBlank()) return true
        return pkg == appContext.packageName ||
            isPhonePackage(pkg) ||
            isSettingsPackage(pkg) ||
            pkg == "com.android.systemui"
    }

    // -------------------------------------------------------------------------
    // Focus Timer & Strict Mode
    // -------------------------------------------------------------------------

    fun isStudyMode(): Boolean = sharedPreferenceHelper.getBoolean(IS_STUDY_MODE)

    fun setStudyMode(isStudyMode: Boolean) {
        sharedPreferenceHelper.setBoolean(IS_STUDY_MODE, isStudyMode)
    }

    fun setTimerDuration(durationMinutes: Int) {
        val clamped = durationMinutes.coerceIn(
            BreakScheduleCalculator.MIN_SESSION_MINUTES,
            BreakScheduleCalculator.MAX_SESSION_MINUTES
        )
        sharedPreferenceHelper.setInt(TIMER_DURATION, clamped)
    }

    fun getTimerDuration(): Int = sharedPreferenceHelper.getInt(TIMER_DURATION, 60)
        .coerceIn(
            BreakScheduleCalculator.MIN_SESSION_MINUTES,
            BreakScheduleCalculator.MAX_SESSION_MINUTES
        )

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

    fun getRemainingTimerTime(nowMillis: Long = System.currentTimeMillis()): Long {
        if (!isTimerActive()) return 0L
        val startTime = getTimerStartTime()
        val duration = getTimerDuration() * 60_000L
        val elapsed = nowMillis - startTime
        return if (elapsed >= duration) 0L else duration - elapsed
    }

    fun isStrictModeEnabled(): Boolean = sharedPreferenceHelper.getBoolean(STRICT_MODE, true)

    fun setStrictModeEnabled(enabled: Boolean) = sharedPreferenceHelper.setBoolean(STRICT_MODE, enabled)

    fun setStrictSession(locked: Boolean) = sharedPreferenceHelper.setBoolean(STRICT_SESSION, locked)

    fun isStrictLocked(nowMillis: Long = System.currentTimeMillis()): Boolean =
        sharedPreferenceHelper.getBoolean(STRICT_SESSION) && getRemainingTimerTime(nowMillis) > 0L

    // -------------------------------------------------------------------------
    // Automatic Break Windows (3h - 10h Strict Sessions)
    // -------------------------------------------------------------------------

    fun setBreakWindows(windows: List<BreakWindow>) {
        sharedPreferenceHelper.setString(BREAK_WINDOWS, gson.toJson(windows))
        sharedPreferenceHelper.setInt(LAST_COMPLETED_BREAK_COUNT, 0)
    }

    fun getBreakWindows(): List<BreakWindow> {
        val json = sharedPreferenceHelper.getString(BREAK_WINDOWS)
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val type = object : TypeToken<List<BreakWindow>>() {}.type
            gson.fromJson<List<BreakWindow>>(json, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clearBreakWindows() {
        sharedPreferenceHelper.removeKey(BREAK_WINDOWS)
        sharedPreferenceHelper.setInt(LAST_COMPLETED_BREAK_COUNT, 0)
    }

    fun getActiveBreak(nowMillis: Long = System.currentTimeMillis()): BreakWindow? {
        if (!isStrictLocked(nowMillis)) return null
        return BreakScheduleCalculator.activeBreakAt(getBreakWindows(), nowMillis)
    }

    fun isInBreak(nowMillis: Long = System.currentTimeMillis()): Boolean =
        getActiveBreak(nowMillis) != null

    fun getNextBreak(nowMillis: Long = System.currentTimeMillis()): BreakWindow? {
        if (!isStrictLocked(nowMillis)) return null
        return BreakScheduleCalculator.nextBreakAfter(getBreakWindows(), nowMillis)
    }

    fun getLastCompletedBreakCount(): Int = sharedPreferenceHelper.getInt(LAST_COMPLETED_BREAK_COUNT, 0)

    fun setLastCompletedBreakCount(count: Int) {
        sharedPreferenceHelper.setInt(LAST_COMPLETED_BREAK_COUNT, count)
    }

    // -------------------------------------------------------------------------
    // Blocking Check
    // -------------------------------------------------------------------------

    fun isBlocked(pkg: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        // Silent whitelist: Phone Calls, Device Settings, SystemUI, and self are ALWAYS allowed
        if (isSilentlyProtected(pkg)) return false

        // Pause Strict Mode blocking cleanly during scheduled break windows
        if (isStrictLocked(nowMillis) && isInBreak(nowMillis)) return false

        // Anti-bypass during active Strict Mode (Play Store, package installer, permission controller)
        if (isStrictLocked(nowMillis)) {
            if (pkg == "com.android.vending" ||
                pkg.endsWith(".packageinstaller") ||
                pkg.endsWith(".permissioncontroller")
            ) return true
        }

        // Never block pinned study apps
        if (pkg in getStudyApps()) return false

        return cachedAppList?.takeIf { appListLoaded }?.get(pkg) ?: (getAppList()?.get(pkg) == true)
    }

    // -------------------------------------------------------------------------
    // DND Interruption Filter Restore
    // -------------------------------------------------------------------------

    fun getSavedInterruptionFilter(): Int =
        sharedPreferenceHelper.getInt(SAVED_INTERRUPTION_FILTER, -1)

    fun setSavedInterruptionFilter(filter: Int) {
        sharedPreferenceHelper.setInt(SAVED_INTERRUPTION_FILTER, filter)
    }

    // -------------------------------------------------------------------------
    // Distraction Budget (YouTube / Video Popup)
    // -------------------------------------------------------------------------

    fun getDistractionBudgets(): MutableMap<String, Long> {
        val json = sharedPreferenceHelper.getString(DISTRACTION_BUDGETS)
        if (json.isNullOrBlank()) return mutableMapOf()
        return try {
            val type = object : TypeToken<MutableMap<String, Long>>() {}.type
            gson.fromJson<MutableMap<String, Long>>(json, type) ?: mutableMapOf()
        } catch (_: Exception) {
            mutableMapOf()
        }
    }

    fun hasActiveBudget(pkg: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val expiry = getDistractionBudgets()[pkg] ?: return false
        return expiry > nowMillis
    }

    fun getRemainingBudgetMillis(pkg: String, nowMillis: Long = System.currentTimeMillis()): Long {
        val expiry = getDistractionBudgets()[pkg] ?: return 0L
        return (expiry - nowMillis).coerceAtLeast(0L)
    }

    fun grantDistractionBudget(pkg: String, minutes: Int) {
        val clamped = minutes.coerceIn(1, 180)
        val budgets = getDistractionBudgets()
        budgets[pkg] = System.currentTimeMillis() + clamped * 60_000L
        sharedPreferenceHelper.setString(DISTRACTION_BUDGETS, gson.toJson(budgets))
        addDistractionBudgetMinutes(clamped)
    }

    // -------------------------------------------------------------------------
    // Focus Stats
    // -------------------------------------------------------------------------

    fun recordCompletedSession(
        startTimeMillis: Long,
        durationMinutes: Int,
        wasStrict: Boolean,
        scheduledBreaks: Int,
        completedBreaks: Int
    ) {
        sharedPreferenceHelper.setInt(
            STATS_TOTAL_FOCUS_MINUTES,
            sharedPreferenceHelper.getInt(STATS_TOTAL_FOCUS_MINUTES, 0) + durationMinutes
        )
        sharedPreferenceHelper.setInt(
            STATS_COMPLETED_SESSIONS,
            sharedPreferenceHelper.getInt(STATS_COMPLETED_SESSIONS, 0) + 1
        )
        sharedPreferenceHelper.setInt(
            STATS_SCHEDULED_BREAKS,
            sharedPreferenceHelper.getInt(STATS_SCHEDULED_BREAKS, 0) + scheduledBreaks
        )
        sharedPreferenceHelper.setInt(
            STATS_COMPLETED_BREAKS,
            sharedPreferenceHelper.getInt(STATS_COMPLETED_BREAKS, 0) + completedBreaks
        )
        val recent = getRecentSessions().toMutableList()
        recent.add(
            0,
            FocusSessionRecord(
                id = System.currentTimeMillis(),
                startTimeMillis = startTimeMillis,
                durationMinutes = durationMinutes,
                wasStrict = wasStrict,
                scheduledBreaks = scheduledBreaks,
                completedBreaks = completedBreaks
            )
        )
        sharedPreferenceHelper.setString(STATS_RECENT_SESSIONS, gson.toJson(recent.take(30)))
    }

    fun incrementBlockedAttempts() {
        sharedPreferenceHelper.setInt(
            STATS_BLOCKED_ATTEMPTS,
            sharedPreferenceHelper.getInt(STATS_BLOCKED_ATTEMPTS, 0) + 1
        )
    }

    fun incrementStudyAppSwitches() {
        sharedPreferenceHelper.setInt(
            STATS_STUDY_SWITCHES,
            sharedPreferenceHelper.getInt(STATS_STUDY_SWITCHES, 0) + 1
        )
    }

    private fun addDistractionBudgetMinutes(minutes: Int) {
        sharedPreferenceHelper.setInt(
            STATS_DISTRACTION_MINUTES,
            sharedPreferenceHelper.getInt(STATS_DISTRACTION_MINUTES, 0) + minutes
        )
    }

    fun getRecentSessions(): List<FocusSessionRecord> {
        val json = sharedPreferenceHelper.getString(STATS_RECENT_SESSIONS)
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val type = object : TypeToken<List<FocusSessionRecord>>() {}.type
            gson.fromJson<List<FocusSessionRecord>>(json, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getStatsSnapshot(): FocusStatsSnapshot {
        val todayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayKey = todayFormat.format(Date())
        val recent = getRecentSessions()
        val todayMinutes = recent
            .filter { todayFormat.format(Date(it.startTimeMillis)) == todayKey }
            .sumOf { it.durationMinutes }

        return FocusStatsSnapshot(
            totalFocusMinutes = sharedPreferenceHelper.getInt(STATS_TOTAL_FOCUS_MINUTES, 0),
            todayFocusMinutes = todayMinutes,
            completedSessions = sharedPreferenceHelper.getInt(STATS_COMPLETED_SESSIONS, 0),
            scheduledBreaks = sharedPreferenceHelper.getInt(STATS_SCHEDULED_BREAKS, 0),
            completedBreaks = sharedPreferenceHelper.getInt(STATS_COMPLETED_BREAKS, 0),
            blockedAttempts = sharedPreferenceHelper.getInt(STATS_BLOCKED_ATTEMPTS, 0),
            studyAppSwitches = sharedPreferenceHelper.getInt(STATS_STUDY_SWITCHES, 0),
            distractionBudgetMinutesUsed = sharedPreferenceHelper.getInt(STATS_DISTRACTION_MINUTES, 0),
            recentSessions = recent
        )
    }

    // -------------------------------------------------------------------------
    // Alarms & Break-End Alarm Settings
    // -------------------------------------------------------------------------

    fun getAlarms(): List<FocusAlarm> {
        val json = sharedPreferenceHelper.getString(FOCUS_ALARMS)
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val type = object : TypeToken<List<FocusAlarm>>() {}.type
            gson.fromJson<List<FocusAlarm>>(json, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveAlarms(alarms: List<FocusAlarm>) {
        sharedPreferenceHelper.setString(FOCUS_ALARMS, gson.toJson(alarms))
    }

    fun getBreakAlarmSettings(): BreakAlarmSettings {
        val json = sharedPreferenceHelper.getString(BREAK_ALARM_SETTINGS)
        if (json.isNullOrBlank()) return BreakAlarmSettings()
        return try {
            gson.fromJson(json, BreakAlarmSettings::class.java) ?: BreakAlarmSettings()
        } catch (_: Exception) {
            BreakAlarmSettings()
        }
    }

    fun saveBreakAlarmSettings(settings: BreakAlarmSettings) {
        sharedPreferenceHelper.setString(BREAK_ALARM_SETTINGS, gson.toJson(settings))
    }

    // -------------------------------------------------------------------------
    // Legacy compatibility (no UI exposure)
    // -------------------------------------------------------------------------

    fun setDarkThemeEnabled(enabled: Boolean) {
        // Light sky-blue pastel theme is enforced across the app.
    }

    fun isDarkThemeEnabled(): Boolean = false

    fun setYouTubeMonitoringEnabled(enabled: Boolean) {
        sharedPreferenceHelper.setBoolean(YOUTUBE_MONITORING_ENABLED, enabled)
    }

    fun isYouTubeMonitoringEnabled(): Boolean =
        sharedPreferenceHelper.getBoolean(YOUTUBE_MONITORING_ENABLED, true)

    fun setYouTubePoints(points: Int) = sharedPreferenceHelper.setInt(YOUTUBE_POINTS, points)
    fun getYouTubePoints(): Int = sharedPreferenceHelper.getInt(YOUTUBE_POINTS, 0)
    fun setYouTubeProductiveStreak(streak: Int) = sharedPreferenceHelper.setInt(YOUTUBE_PRODUCTIVE_STREAK, streak)
    fun getYouTubeProductiveStreak(): Int = sharedPreferenceHelper.getInt(YOUTUBE_PRODUCTIVE_STREAK, 0)
    fun setYouTubeLongestStreak(streak: Int) = sharedPreferenceHelper.setInt(YOUTUBE_LONGEST_STREAK, streak)
    fun getYouTubeLongestStreak(): Int = sharedPreferenceHelper.getInt(YOUTUBE_LONGEST_STREAK, 0)
    fun setYouTubeLastStreakDate(date: String) = sharedPreferenceHelper.setString(YOUTUBE_LAST_STREAK_DATE, date)
    fun getYouTubeLastStreakDate(): String? = sharedPreferenceHelper.getString(YOUTUBE_LAST_STREAK_DATE)
    fun setYouTubeWatchHistory(json: String) = sharedPreferenceHelper.setString(YOUTUBE_WATCH_HISTORY, json)
    fun getYouTubeWatchHistory(): String? = sharedPreferenceHelper.getString(YOUTUBE_WATCH_HISTORY)
    fun setYouTubeDailyStats(json: String) = sharedPreferenceHelper.setString(YOUTUBE_DAILY_STATS, json)
    fun getYouTubeDailyStats(): String? = sharedPreferenceHelper.getString(YOUTUBE_DAILY_STATS)
    fun setYouTubeAchievements(json: String) = sharedPreferenceHelper.setString(YOUTUBE_ACHIEVEMENTS, json)
    fun getYouTubeAchievements(): String? = sharedPreferenceHelper.getString(YOUTUBE_ACHIEVEMENTS)
}
