package com.disciplinedminds.focus

/**
 * Persisted record of a completed focus session.
 */
data class FocusSessionRecord(
    val id: Long,
    val startTimeMillis: Long,
    val durationMinutes: Int,
    val wasStrict: Boolean,
    val scheduledBreaks: Int,
    val completedBreaks: Int
)

/**
 * Snapshot displayed in the Stats tab (no tree/plant gamification).
 */
data class FocusStatsSnapshot(
    val totalFocusMinutes: Int = 0,
    val todayFocusMinutes: Int = 0,
    val completedSessions: Int = 0,
    val scheduledBreaks: Int = 0,
    val completedBreaks: Int = 0,
    val blockedAttempts: Int = 0,
    val studyAppSwitches: Int = 0,
    val distractionBudgetMinutesUsed: Int = 0,
    val recentSessions: List<FocusSessionRecord> = emptyList()
) {
    val breakAdherencePercent: Int
        get() = if (scheduledBreaks <= 0) 100 else ((completedBreaks * 100) / scheduledBreaks).coerceIn(0, 100)
}
