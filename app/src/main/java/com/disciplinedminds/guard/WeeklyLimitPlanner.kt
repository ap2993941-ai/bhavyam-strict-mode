package com.disciplinedminds.guard

import android.app.usage.UsageStatsManager
import android.content.Context
import kotlin.math.roundToInt

/**
 * Computes the weekly smart limit plan matched to a 5-hour-per-day (300 min/day, 35h/week) cap.
 *
 * Pure scaling logic is isolated here so it can be unit-tested without Android framework classes.
 */
object WeeklyLimitPlanner {

    const val DAILY_CAP_MINUTES = 300 // 5 hours per day
    const val WEEKLY_CAP_MINUTES = DAILY_CAP_MINUTES * 7 // 35 hours per week
    const val MIN_APP_LIMIT_MINUTES = 15

    val DEFAULT_MONITORED_PACKAGES = listOf(
        "com.google.android.youtube",
        "com.instagram.android",
        "com.facebook.katana",
        "com.snapchat.android"
    )

    val DEFAULT_LIMITS_NO_USAGE = mapOf(
        "com.google.android.youtube" to 90,
        "com.instagram.android" to 60,
        "com.facebook.katana" to 45,
        "com.snapchat.android" to 45
    )

    /**
     * Given each package's 7-day average daily foreground usage (in minutes),
     * computes per-app daily limits targeting 70% of the 7-day average while
     * guaranteeing the combined daily total NEVER exceeds [DAILY_CAP_MINUTES] (300 min = 5h/day).
     */
    fun computeDailyLimits(
        avgDailyMinutesByPkg: Map<String, Int>,
        dailyCapMinutes: Int = DAILY_CAP_MINUTES
    ): Map<String, Int> {
        if (avgDailyMinutesByPkg.isEmpty()) return DEFAULT_LIMITS_NO_USAGE

        val hasAnyUsage = avgDailyMinutesByPkg.values.any { it > 0 }
        if (!hasAnyUsage) return DEFAULT_LIMITS_NO_USAGE

        // Step 1: Start from 70% of each app's 7-day average, clamped to [15, dailyCap]
        val raw = avgDailyMinutesByPkg.mapValues { (_, avg) ->
            ((avg * 7) / 10).coerceIn(MIN_APP_LIMIT_MINUTES, dailyCapMinutes)
        }.toMutableMap()

        // Step 2: If sum exceeds 5h/day cap, scale proportionally down so sum <= dailyCapMinutes
        val total = raw.values.sum()
        if (total > dailyCapMinutes) {
            val scale = dailyCapMinutes.toDouble() / total.toDouble()
            raw.keys.toList().forEach { pkg ->
                val scaled = (raw.getValue(pkg) * scale).roundToInt().coerceAtLeast(MIN_APP_LIMIT_MINUTES)
                raw[pkg] = scaled
            }
            // Trim rounding overflow from the largest entry
            var overflow = raw.values.sum() - dailyCapMinutes
            while (overflow > 0) {
                val largest = raw.entries.maxByOrNull { it.value } ?: break
                if (largest.value <= MIN_APP_LIMIT_MINUTES) break
                val dec = minOf(overflow, largest.value - MIN_APP_LIMIT_MINUTES)
                raw[largest.key] = largest.value - dec
                overflow -= dec
            }
        }
        return raw
    }

    /**
     * Reads last 7 days of UsageStatsManager data and applies the 5h/day weekly limit plan.
     */
    fun applyWeeklyPlan(context: Context, extraPackages: Set<String> = emptySet()): Map<String, Int> {
        val rules = GuardRulesStore(context)
        val now = System.currentTimeMillis()
        val usageMap = try {
            val manager = context.getSystemService(UsageStatsManager::class.java)
            manager?.queryAndAggregateUsageStats(now - 7 * 86_400_000L, now) ?: emptyMap()
        } catch (_: Exception) {
            emptyMap()
        }

        val packages = (DEFAULT_MONITORED_PACKAGES + extraPackages).distinct()
        val avgByPkg = packages.associateWith { pkg ->
            val totalMs = usageMap[pkg]?.totalTimeInForeground ?: 0L
            (totalMs / 60_000L / 7L).toInt().coerceAtLeast(0)
        }

        val planned = computeDailyLimits(avgByPkg, DAILY_CAP_MINUTES)
        planned.forEach { (pkg, mins) ->
            rules.setAppLimitMinutes(pkg, mins)
        }

        // Sync YouTube short-video targets proportionally (Shorts capped at 30m max)
        val ytLimit = planned["com.google.android.youtube"] ?: 90
        GUARD_TARGETS.filter { it.pkg == "com.google.android.youtube" }.forEach { target ->
            val targetMinutes = if (target.isVideo) ytLimit else minOf(ytLimit, 30)
            rules.setTargetLimitMinutes(target, targetMinutes)
        }
        rules.setPlanned(true)
        return planned
    }
}
