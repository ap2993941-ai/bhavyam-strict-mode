// SPDX-License-Identifier: GPL-3.0-or-later
package com.disciplinedminds.reels

import android.app.usage.UsageStatsManager
import android.content.Context
import java.time.LocalDate

enum class Bucket(val label: String, val fallbackMinutes: Int) {
    INSTA("Instagram", 20),
    YOUTUBE("YouTube (non-study)", 20),
    SHORTS("Shorts + FB Reels", 10)
}

data class ReelsSnapshot(
    val points: Int = 0,
    val streakDays: Int = 0,
    val studyMinutesToday: Int = 0,
    val instaUsedMinutes: Int = 0,
    val instaLimitMinutes: Int = Bucket.INSTA.fallbackMinutes,
    val youtubeUsedMinutes: Int = 0,
    val youtubeLimitMinutes: Int = Bucket.YOUTUBE.fallbackMinutes,
    val shortsUsedMinutes: Int = 0,
    val shortsLimitMinutes: Int = Bucket.SHORTS.fallbackMinutes
)

/**
 * Persists daily usage buckets, midnight rewards/streak reset, study minutes,
 * and one-time automatic daily limits derived from the last 7 days of usage.
 */
class ReelsLimitStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("reels_limits", Context.MODE_PRIVATE)

    fun limitMinutes(b: Bucket): Int = prefs.getInt("limit_${b.name}", b.fallbackMinutes)

    fun setLimitMinutes(b: Bucket, minutes: Int) {
        prefs.edit()
            .putInt("limit_${b.name}", minutes.coerceIn(5, 120))
            .putBoolean("auto", true)
            .apply()
    }

    fun usedSeconds(b: Bucket): Int = prefs.getInt("used_${b.name}", 0)

    fun isOver(b: Bucket): Boolean = usedSeconds(b) >= limitMinutes(b) * 60

    val points: Int get() = prefs.getInt("points", 0)
    val streak: Int get() = prefs.getInt("streak", 0)
    val studyMinutes: Int get() = prefs.getInt("study", 0) / 60

    fun add(b: Bucket, seconds: Int) {
        prefs.edit().putInt("used_${b.name}", usedSeconds(b) + seconds).apply()
    }

    fun addStudy(seconds: Int) {
        val prevTotal = prefs.getInt("study", 0)
        val total = prevTotal + seconds
        val earned = total / 600 - prevTotal / 600 // 5 points per 10 study minutes
        val editor = prefs.edit().putInt("study", total)
        if (earned > 0) {
            editor.putInt("points", points + earned * 5)
        }
        editor.apply()
    }

    /** New day after 12 am: award +20 points & increment streak if clean, then reset usage. */
    fun rollDay(today: String = LocalDate.now().toString()) {
        val last = prefs.getString("day", null)
        if (last == today) return
        val editor = prefs.edit().putString("day", today).putInt("study", 0)
        if (last != null) {
            val clean = Bucket.entries.none { isOver(it) }
            editor.putInt("streak", if (clean) streak + 1 else 0)
            if (clean) editor.putInt("points", points + 20)
        }
        Bucket.entries.forEach { editor.putInt("used_${it.name}", 0) }
        editor.apply()
    }

    /** Sets limits once from the last 7 days: half of the daily average (10..25 min). */
    fun autoSetLimits() {
        if (prefs.getBoolean("auto", false)) return
        val manager = context.getSystemService(UsageStatsManager::class.java) ?: return
        val now = System.currentTimeMillis()
        val stats = try {
            manager.queryAndAggregateUsageStats(now - 7 * 86_400_000L, now)
        } catch (_: Exception) {
            return
        }
        if (stats.isEmpty()) return // Usage Access not granted yet
        fun half(pkg: String): Int =
            ((stats[pkg]?.totalTimeInForeground ?: 0L) / 7 / 60_000 / 2).toInt().coerceIn(10, 25)
        prefs.edit()
            .putInt("limit_INSTA", half("com.instagram.android"))
            .putInt("limit_YOUTUBE", half("com.google.android.youtube"))
            .putInt("limit_SHORTS", 10)
            .putBoolean("auto", true)
            .apply()
    }

    fun snapshot(): ReelsSnapshot {
        rollDay()
        return ReelsSnapshot(
            points = points,
            streakDays = streak,
            studyMinutesToday = studyMinutes,
            instaUsedMinutes = usedSeconds(Bucket.INSTA) / 60,
            instaLimitMinutes = limitMinutes(Bucket.INSTA),
            youtubeUsedMinutes = usedSeconds(Bucket.YOUTUBE) / 60,
            youtubeLimitMinutes = limitMinutes(Bucket.YOUTUBE),
            shortsUsedMinutes = usedSeconds(Bucket.SHORTS) / 60,
            shortsLimitMinutes = limitMinutes(Bucket.SHORTS)
        )
    }

    companion object {
        fun calculateEarnedStudyPoints(previousTotalSeconds: Int, addedSeconds: Int): Int {
            val total = previousTotalSeconds + addedSeconds
            return ((total / 600) - (previousTotalSeconds / 600)).coerceAtLeast(0) * 5
        }
    }
}
