package com.disciplinedminds.guard

import java.time.LocalDate

/**
 * Daily clean-day coin & streak rewards:
 * - Completing a seen day without hitting any limit awards +100 + min(streak, 30) * 5 coins.
 * - Milestones: 1d, 7d, 30d, 100d.
 * - Redeem +5 min bonus (200 coins, max 2x/day).
 * - Custom personal rewards (500 coins).
 */
object GuardRewards {

    const val REDEEM_COST_COINS = 200
    const val REDEEM_MAX_PER_DAY = 2
    const val REDEEM_BONUS_MINUTES = 5
    const val PRIZE_COST_COINS = 500

    fun markLimitHit(rules: GuardRulesStore, today: LocalDate = LocalDate.now()) {
        rules.setFlag("hit:$today", true)
    }

    fun evaluateDaily(rules: GuardRulesStore, today: LocalDate = LocalDate.now()) {
        rules.setFlag("seen:$today", true)
        if (rules.flag("paid:$today")) return
        rules.setFlag("paid:$today", true)

        val yesterday = today.minusDays(1)
        if (rules.flag("seen:$yesterday") && !rules.flag("hit:$yesterday")) {
            val newStreak = rules.num("streak") + 1
            rules.setNum("streak", newStreak)
            rules.setNum("clean", rules.num("clean") + 1)
            val bonus = computeDailyRewardCoins(newStreak)
            rules.setNum("coins", rules.num("coins") + bonus)
        } else if (rules.flag("seen:$yesterday")) {
            rules.setNum("streak", 0)
        }
    }

    fun computeDailyRewardCoins(streakDays: Int): Int =
        100 + minOf(streakDays.coerceAtLeast(1), 30) * 5
}
