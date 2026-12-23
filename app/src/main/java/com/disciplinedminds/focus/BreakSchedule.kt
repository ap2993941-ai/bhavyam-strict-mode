package com.disciplinedminds.focus

/**
 * Represents a scheduled automatic break window during a 3h-10h Strict Mode session.
 */
data class BreakWindow(
    val index: Int,
    val startMillis: Long,
    val endMillis: Long,
    val durationMinutes: Int
)

/**
 * Pure Kotlin calculator for automatic Strict Mode break schedules.
 *
 * Rules:
 * - Sessions under 3 hours (< 180 min): NO automatic breaks.
 * - 3-hour session (180 min): 2 breaks -> [5m, 5m].
 * - 5-hour session (300 min): 4 breaks -> [15m, 10m, 5m, 5m].
 * - 3h-10h sessions (180..600 min): tiered pattern with longer first/second breaks
 *   and shorter later breaks, distributed evenly across the session.
 */
object BreakScheduleCalculator {

    const val MIN_SESSION_MINUTES = 1
    const val MAX_SESSION_MINUTES = 600 // 10 hours
    const val AUTO_BREAK_THRESHOLD_MINUTES = 180 // 3 hours

    /**
     * Returns break durations in minutes using the tiered pattern for 3h-10h sessions.
     */
    fun getBreakDurationsMinutes(totalMinutes: Int): List<Int> {
        if (totalMinutes < AUTO_BREAK_THRESHOLD_MINUTES) return emptyList()
        val clamped = totalMinutes.coerceAtMost(MAX_SESSION_MINUTES)
        return when {
            clamped < 240 -> listOf(5, 5) // 3h - <4h: 2 breaks (5m, 5m)
            clamped < 300 -> listOf(10, 5, 5) // 4h - <5h: 3 breaks
            clamped < 360 -> listOf(15, 10, 5, 5) // 5h - <6h: 4 breaks (15m, 10m, 5m, 5m)
            clamped < 420 -> listOf(15, 10, 10, 5, 5) // 6h - <7h: 5 breaks
            clamped < 480 -> listOf(15, 10, 10, 5, 5, 5) // 7h - <8h: 6 breaks
            clamped < 540 -> listOf(20, 15, 10, 5, 5, 5, 5) // 8h - <9h: 7 breaks
            clamped < 600 -> listOf(20, 15, 10, 10, 5, 5, 5, 5) // 9h - <10h: 8 breaks
            else -> listOf(20, 15, 10, 10, 5, 5, 5, 5, 5) // 10h: 9 breaks
        }
    }

    /**
     * Builds evenly distributed, non-overlapping break windows inside the session.
     * Strict Mode pauses during [startMillis, endMillis) and auto-resumes at endMillis.
     */
    fun buildWindows(
        sessionStartMillis: Long,
        totalMinutes: Int,
        isStrictMode: Boolean
    ): List<BreakWindow> {
        if (!isStrictMode) return emptyList()
        val durations = getBreakDurationsMinutes(totalMinutes)
        if (durations.isEmpty()) return emptyList()

        val totalMillis = totalMinutes * 60_000L
        val sessionEndMillis = sessionStartMillis + totalMillis
        val totalBreakMillis = durations.sum() * 60_000L
        val focusPoolMillis = (totalMillis - totalBreakMillis).coerceAtLeast(0L)
        val focusSegmentMillis = focusPoolMillis / (durations.size + 1)

        val windows = mutableListOf<BreakWindow>()
        var cursor = sessionStartMillis
        durations.forEachIndexed { index, breakMinutes ->
            cursor += focusSegmentMillis
            val breakDurationMillis = breakMinutes * 60_000L
            val start = cursor
            val end = (start + breakDurationMillis).coerceAtMost(sessionEndMillis - 1_000L)
            if (end > start) {
                windows.add(
                    BreakWindow(
                        index = index,
                        startMillis = start,
                        endMillis = end,
                        durationMinutes = breakMinutes
                    )
                )
            }
            cursor = end
        }
        return windows
    }

    fun activeBreakAt(windows: List<BreakWindow>, nowMillis: Long): BreakWindow? =
        windows.firstOrNull { nowMillis >= it.startMillis && nowMillis < it.endMillis }

    fun nextBreakAfter(windows: List<BreakWindow>, nowMillis: Long): BreakWindow? =
        windows.firstOrNull { it.startMillis > nowMillis }

    fun completedBreaksCount(windows: List<BreakWindow>, nowMillis: Long): Int =
        windows.count { nowMillis >= it.endMillis }

    fun formatSummary(totalMinutes: Int): String {
        val durations = getBreakDurationsMinutes(totalMinutes)
        if (durations.isEmpty()) return "No automatic breaks under 3 hours"
        val breakdown = durations.joinToString(", ") { "${it}m" }
        return "${durations.size} auto breaks: $breakdown"
    }

    fun formatDuration(totalMinutes: Int): String {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }
}
