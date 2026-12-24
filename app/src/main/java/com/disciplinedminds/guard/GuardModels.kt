package com.disciplinedminds.guard

/**
 * Short-video / distraction target monitored by the unified Accessibility Service.
 * When [viewId] is null, the entire app is treated as short-video content.
 * When [viewId] starts with "tab:", it checks for a selected visible tab matching that text.
 */
data class ShortVideoTarget(
    val id: String,
    val name: String,
    val pkg: String,
    val viewId: String?,
    val isVideo: Boolean = false
)

val GUARD_TARGETS: List<ShortVideoTarget> = listOf(
    ShortVideoTarget("yt_video", "YouTube Videos", "com.google.android.youtube", "watch_player", isVideo = true),
    ShortVideoTarget("yt_shorts", "YouTube Shorts", "com.google.android.youtube", "reel_recycler"),
    ShortVideoTarget("snap_spotlight", "Snapchat Spotlight", "com.snapchat.android", "spotlight_container"),
    ShortVideoTarget("fb_reels", "Facebook Reels", "com.facebook.katana", "tab:Reels"),
    ShortVideoTarget("tiktok", "TikTok", "com.zhiliaoapp.musically", null),
    ShortVideoTarget("moj", "Moj", "in.mohalla.video", null),
    ShortVideoTarget("josh", "Josh", "com.eterno.shortvideos", null)
)

data class TargetStatus(
    val target: ShortVideoTarget,
    val enabled: Boolean,
    val usedMinutes: Int,
    val limitMinutes: Int,
    val blocksToday: Int
)

data class GuardRewardsSnapshot(
    val coins: Int = 0,
    val streakDays: Int = 0,
    val cleanDays: Int = 0,
    val redeemsToday: Int = 0,
    val prizes: List<String> = emptyList()
)

data class WeeklyPlanSnapshot(
    val isPlanned: Boolean = false,
    val dailyCapMinutes: Int = WeeklyLimitPlanner.DAILY_CAP_MINUTES,
    val weeklyCapMinutes: Int = WeeklyLimitPlanner.WEEKLY_CAP_MINUTES,
    val todayUsedMinutes: Int = 0,
    val weekUsedMinutes: Int = 0,
    val appLimits: Map<String, Int> = emptyMap()
) {
    val todayRemainingMinutes: Int
        get() = (dailyCapMinutes - todayUsedMinutes).coerceAtLeast(0)

    val weekRemainingMinutes: Int
        get() = (weeklyCapMinutes - weekUsedMinutes).coerceAtLeast(0)
}
