package com.disciplinedminds

import com.disciplinedminds.guard.GuardRewards
import com.disciplinedminds.guard.GuardRulesStore
import com.disciplinedminds.guard.WeeklyLimitPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklyGuardTest {

    @Test
    fun weeklyPlanner_capsCombinedTotalAtFiveHoursPerDay() {
        val heavyUsage = mapOf(
            "com.google.android.youtube" to 240,
            "com.instagram.android" to 180,
            "com.facebook.katana" to 120,
            "com.snapchat.android" to 90
        )
        val limits = WeeklyLimitPlanner.computeDailyLimits(heavyUsage)
        assertTrue(limits.values.sum() <= WeeklyLimitPlanner.DAILY_CAP_MINUTES)
        assertEquals(WeeklyLimitPlanner.DAILY_CAP_MINUTES, limits.values.sum())
        assertTrue(limits.values.all { it >= WeeklyLimitPlanner.MIN_APP_LIMIT_MINUTES })
    }

    @Test
    fun weeklyPlanner_keepsUnderCapUsageAtSeventyPercent() {
        val lightUsage = mapOf(
            "com.google.android.youtube" to 100,
            "com.instagram.android" to 50
        )
        val limits = WeeklyLimitPlanner.computeDailyLimits(lightUsage)
        assertEquals(70, limits["com.google.android.youtube"])
        assertEquals(35, limits["com.instagram.android"])
    }

    @Test
    fun weeklyPlanner_defaultsWhenNoUsageStatsAvailable() {
        val limits = WeeklyLimitPlanner.computeDailyLimits(emptyMap())
        assertTrue(limits.values.sum() <= WeeklyLimitPlanner.DAILY_CAP_MINUTES)
        assertTrue(limits.isNotEmpty())
    }

    @Test
    fun normalizeHost_stripsSchemeWwwAndPath() {
        assertEquals("example.com", GuardRulesStore.normalizeHost("https://www.Example.com/watch?v=123"))
        assertEquals("reddit.com", GuardRulesStore.normalizeHost("http://reddit.com/r/all"))
    }

    @Test
    fun dailyRewardCoins_scalesWithStreakCappedAtThirtyDays() {
        assertEquals(105, GuardRewards.computeDailyRewardCoins(1))
        assertEquals(135, GuardRewards.computeDailyRewardCoins(7))
        assertEquals(250, GuardRewards.computeDailyRewardCoins(30))
        assertEquals(250, GuardRewards.computeDailyRewardCoins(100))
    }
}
