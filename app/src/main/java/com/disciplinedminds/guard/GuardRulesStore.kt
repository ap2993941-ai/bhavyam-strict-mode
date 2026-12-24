package com.disciplinedminds.guard

import android.content.Context
import java.time.LocalDate

/**
 * Typed SharedPreferences store for ShortsGuard features:
 * - Short-video target toggles, daily usage (seconds), daily limits (minutes), and block counts
 * - Per-app daily limits and daily usage (matching the 5h/day weekly cap plan)
 * - Blocked website host list
 * - Split-screen & floating window blocking flags (ON by default)
 * - Clean-day coins, streak, milestones, daily redeems, and custom prizes
 */
class GuardRulesStore(context: Context) {

    private val prefs = context.getSharedPreferences("bhavyam_guard_v14", Context.MODE_PRIVATE)

    // Generic helpers (including missing time()/setTime() fixed from v14)
    fun num(key: String, default: Int = 0): Int = prefs.getInt(key, default)
    fun setNum(key: String, value: Int) = prefs.edit().putInt(key, value).apply()
    fun time(key: String, default: Long = 0L): Long = prefs.getLong(key, default)
    fun setTime(key: String, value: Long) = prefs.edit().putLong(key, value).apply()
    fun flag(key: String, default: Boolean = false): Boolean = prefs.getBoolean(key, default)
    fun setFlag(key: String, value: Boolean) = prefs.edit().putBoolean(key, value).apply()
    fun stringSet(key: String): Set<String> = prefs.getStringSet(key, emptySet())?.toSet() ?: emptySet()
    fun setStringSet(key: String, values: Set<String>) = prefs.edit().putStringSet(key, values).apply()

    // Weekly Smart Plan status
    fun isPlanned(): Boolean = flag("planned")
    fun setPlanned(planned: Boolean) = setFlag("planned", planned)

    // Split screen & floating window blocking (ON by default!)
    fun isSplitScreenBlocked(): Boolean = !flag("allowSplit", false)
    fun setSplitScreenBlocked(blocked: Boolean) = setFlag("allowSplit", !blocked)

    fun isFloatingWindowBlocked(): Boolean = !flag("allowFloat", false)
    fun setFloatingWindowBlocked(blocked: Boolean) = setFlag("allowFloat", !blocked)

    // Short-video targets
    private fun targetKey(prefix: String, t: ShortVideoTarget, date: LocalDate = LocalDate.now()) =
        "$prefix:${t.id}:$date"

    fun isTargetEnabled(t: ShortVideoTarget): Boolean = flag("on:${t.id}", true)
    fun setTargetEnabled(t: ShortVideoTarget, enabled: Boolean) = setFlag("on:${t.id}", enabled)

    fun targetLimitSeconds(t: ShortVideoTarget, date: LocalDate = LocalDate.now()): Int =
        num(targetKey("tlimit", t, date), 0)

    fun targetLimitMinutes(t: ShortVideoTarget, date: LocalDate = LocalDate.now()): Int =
        targetLimitSeconds(t, date) / 60

    fun setTargetLimitMinutes(t: ShortVideoTarget, minutes: Int, date: LocalDate = LocalDate.now()) =
        setNum(targetKey("tlimit", t, date), minutes.coerceIn(0, 720) * 60)

    fun targetUsedSeconds(t: ShortVideoTarget, date: LocalDate = LocalDate.now()): Int =
        num(targetKey("tused", t, date), 0)

    fun tickTarget(t: ShortVideoTarget, seconds: Int = 1, date: LocalDate = LocalDate.now()) =
        setNum(targetKey("tused", t, date), targetUsedSeconds(t, date) + seconds)

    fun targetBlocks(t: ShortVideoTarget, date: LocalDate = LocalDate.now()): Int =
        num(targetKey("tblocks", t, date), 0)

    fun addTargetBlock(t: ShortVideoTarget, date: LocalDate = LocalDate.now()) =
        setNum(targetKey("tblocks", t, date), targetBlocks(t, date) + 1)

    fun isTargetOver(t: ShortVideoTarget, date: LocalDate = LocalDate.now()): Boolean {
        val lim = targetLimitSeconds(t, date)
        return lim > 0 && targetUsedSeconds(t, date) >= lim
    }

    // Per-app daily limits (in minutes) and daily usage (in seconds)
    fun appLimitMinutes(pkg: String): Int = num("limit:$pkg", 0)
    fun setAppLimitMinutes(pkg: String, minutes: Int) {
        val clamped = minutes.coerceIn(0, WeeklyLimitPlanner.DAILY_CAP_MINUTES)
        setNum("limit:$pkg", clamped)
        val tracked = stringSet("limited_pkgs").toMutableSet()
        if (clamped > 0) tracked.add(pkg) else tracked.remove(pkg)
        setStringSet("limited_pkgs", tracked)
    }

    fun getLimitedPackages(): Set<String> = stringSet("limited_pkgs")

    fun appUsedSeconds(pkg: String, date: LocalDate = LocalDate.now()): Int =
        num("app:$pkg:$date", 0)

    fun tickApp(pkg: String, seconds: Int = 1, date: LocalDate = LocalDate.now()) {
        setNum("app:$pkg:$date", appUsedSeconds(pkg, date) + seconds)
        // Also track total guarded daily usage for the 5h/day (35h/week) cap!
        val dayKey = "day_total:$date"
        setNum(dayKey, num(dayKey, 0) + seconds)
    }

    fun todayTotalGuardedSeconds(date: LocalDate = LocalDate.now()): Int =
        num("day_total:$date", 0)

    fun weekTotalGuardedMinutes(today: LocalDate = LocalDate.now()): Int {
        var totalSec = 0
        for (i in 0 until 7) {
            totalSec += num("day_total:${today.minusDays(i.toLong())}", 0)
        }
        return totalSec / 60
    }

    fun isOverWeeklyDailyCap(date: LocalDate = LocalDate.now()): Boolean =
        todayTotalGuardedSeconds(date) >= WeeklyLimitPlanner.DAILY_CAP_MINUTES * 60

    fun appBlockReason(pkg: String, date: LocalDate = LocalDate.now()): String? {
        if (isOverWeeklyDailyCap(date) && appLimitMinutes(pkg) > 0) {
            return "Daily 5-hour plan limit reached"
        }
        val lim = appLimitMinutes(pkg)
        if (lim > 0 && appUsedSeconds(pkg, date) >= lim * 60) {
            return "Daily limit over ($lim min)"
        }
        return null
    }

    // Blocked websites
    fun getBlockedSites(): Set<String> = stringSet("sites")

    fun addBlockedSite(raw: String): Boolean {
        val host = normalizeHost(raw)
        if ('.' !in host || host.length < 4) return false
        setStringSet("sites", getBlockedSites() + host)
        return true
    }

    fun removeBlockedSite(host: String) {
        setStringSet("sites", getBlockedSites() - host)
    }

    fun isSiteBlocked(rawUrl: String): Boolean {
        val host = normalizeHost(rawUrl)
        if (host.isBlank()) return false
        return getBlockedSites().any { host == it || host.endsWith(".$it") }
    }

    // Rewards & Custom Prizes
    fun rewardsSnapshot(today: LocalDate = LocalDate.now()): GuardRewardsSnapshot =
        GuardRewardsSnapshot(
            coins = num("coins"),
            streakDays = num("streak"),
            cleanDays = num("clean"),
            redeemsToday = num("redeem:$today"),
            prizes = stringSet("prizes").sorted()
        )

    fun addPrize(raw: String): Boolean {
        val clean = raw.trim()
        if (clean.isEmpty()) return false
        setStringSet("prizes", stringSet("prizes") + clean)
        return true
    }

    fun claimPrize(name: String): Boolean {
        val coins = num("coins")
        if (coins < GuardRewards.PRIZE_COST_COINS) return false
        setNum("coins", coins - GuardRewards.PRIZE_COST_COINS)
        return true
    }

    fun redeemBonusMinutes(target: ShortVideoTarget, today: LocalDate = LocalDate.now()): Boolean {
        val coins = num("coins")
        val redeems = num("redeem:$today")
        if (coins < GuardRewards.REDEEM_COST_COINS || redeems >= GuardRewards.REDEEM_MAX_PER_DAY) {
            return false
        }
        if (targetLimitMinutes(target, today) <= 0) return false
        setTargetLimitMinutes(target, targetLimitMinutes(target, today) + GuardRewards.REDEEM_BONUS_MINUTES, today)
        setNum("coins", coins - GuardRewards.REDEEM_COST_COINS)
        setNum("redeem:$today", redeems + 1)
        return true
    }

    fun weeklyPlanSnapshot(): WeeklyPlanSnapshot {
        val limits = getLimitedPackages().associateWith { appLimitMinutes(it) }
        return WeeklyPlanSnapshot(
            isPlanned = isPlanned(),
            dailyCapMinutes = WeeklyLimitPlanner.DAILY_CAP_MINUTES,
            weeklyCapMinutes = WeeklyLimitPlanner.WEEKLY_CAP_MINUTES,
            todayUsedMinutes = todayTotalGuardedSeconds() / 60,
            weekUsedMinutes = weekTotalGuardedMinutes(),
            appLimits = limits
        )
    }

    companion object {
        fun normalizeHost(raw: String): String =
            raw.trim().lowercase()
                .substringAfter("://")
                .substringBefore("/")
                .substringBefore("?")
                .removePrefix("www.")
    }
}
