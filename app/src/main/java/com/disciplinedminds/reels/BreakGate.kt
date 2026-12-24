// SPDX-License-Identifier: GPL-3.0-or-later
package com.disciplinedminds.reels

import android.content.Context

/**
 * Pause gate used by TimerService during 3h-10h Strict Mode breaks.
 * Reels/Instagram/YouTube daily-limit blocking pauses until [endEpochMillis]
 * and automatically resumes afterward. 18+ blocking is never paused.
 */
object BreakGate {
    private fun prefs(context: Context) =
        context.getSharedPreferences("reels_break_gate", Context.MODE_PRIVATE)

    fun pauseUntil(context: Context, endEpochMillis: Long) {
        prefs(context).edit().putLong("until", endEpochMillis).apply()
    }

    fun clear(context: Context) {
        prefs(context).edit().putLong("until", 0L).apply()
    }

    fun isPaused(context: Context, nowMillis: Long = System.currentTimeMillis()): Boolean =
        nowMillis < prefs(context).getLong("until", 0L)
}
