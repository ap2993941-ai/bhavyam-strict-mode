package com.disciplinedminds.ui.stats

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.disciplinedminds.focus.FocusStatsSnapshot
import com.disciplinedminds.guard.GUARD_TARGETS
import com.disciplinedminds.guard.GuardRewards
import com.disciplinedminds.guard.GuardRewardsSnapshot
import com.disciplinedminds.guard.GuardRulesStore
import com.disciplinedminds.guard.ShortVideoTarget
import com.disciplinedminds.guard.TargetStatus
import com.disciplinedminds.guard.WeeklyLimitPlanner
import com.disciplinedminds.guard.WeeklyPlanSnapshot
import com.disciplinedminds.pref.PreferenceDataHelper
import com.disciplinedminds.reels.Bucket
import com.disciplinedminds.reels.ReelsLimitStore
import com.disciplinedminds.reels.ReelsSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class GuardUiState(
    val weeklyPlan: WeeklyPlanSnapshot = WeeklyPlanSnapshot(),
    val splitScreenBlocked: Boolean = true,
    val floatingWindowBlocked: Boolean = true,
    val installedTargets: List<TargetStatus> = emptyList(),
    val blockedSites: List<String> = emptyList(),
    val rewards: GuardRewardsSnapshot = GuardRewardsSnapshot(),
    val feedbackMessage: String? = null
)

class StatsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application
    private val preferenceHelper = PreferenceDataHelper.getInstance(application)
    private val reelsStore = ReelsLimitStore(application)
    private val guardRules = GuardRulesStore(application)

    private val _stats = MutableStateFlow(FocusStatsSnapshot())
    val stats: StateFlow<FocusStatsSnapshot> = _stats

    private val _reels = MutableStateFlow(ReelsSnapshot())
    val reels: StateFlow<ReelsSnapshot> = _reels

    private val _guard = MutableStateFlow(GuardUiState())
    val guard: StateFlow<GuardUiState> = _guard

    init {
        refresh()
    }

    fun refresh() {
        GuardRewards.evaluateDaily(guardRules)
        _stats.value = preferenceHelper.getStatsSnapshot()
        _reels.value = reelsStore.snapshot()

        val pm = app.packageManager
        val installed = GUARD_TARGETS
            .filter { pm.getLaunchIntentForPackage(it.pkg) != null }
            .map { t ->
                TargetStatus(
                    target = t,
                    enabled = guardRules.isTargetEnabled(t),
                    usedMinutes = guardRules.targetUsedSeconds(t) / 60,
                    limitMinutes = guardRules.targetLimitMinutes(t),
                    blocksToday = guardRules.targetBlocks(t)
                )
            }

        _guard.value = GuardUiState(
            weeklyPlan = guardRules.weeklyPlanSnapshot(),
            splitScreenBlocked = guardRules.isSplitScreenBlocked(),
            floatingWindowBlocked = guardRules.isFloatingWindowBlocked(),
            installedTargets = installed,
            blockedSites = guardRules.getBlockedSites().sorted(),
            rewards = guardRules.rewardsSnapshot()
        )
    }

    fun updateReelsLimit(bucket: Bucket, minutes: Int) {
        reelsStore.setLimitMinutes(bucket, minutes)
        _reels.value = reelsStore.snapshot()
    }

    fun applyWeekly5hPlan() {
        WeeklyLimitPlanner.applyWeeklyPlan(app, guardRules.getLimitedPackages())
        refresh()
    }

    fun setSplitScreenBlocked(blocked: Boolean) {
        guardRules.setSplitScreenBlocked(blocked)
        refresh()
    }

    fun setFloatingWindowBlocked(blocked: Boolean) {
        guardRules.setFloatingWindowBlocked(blocked)
        refresh()
    }

    fun setTargetEnabled(target: ShortVideoTarget, enabled: Boolean) {
        if (!enabled && guardRules.isTargetOver(target)) return
        guardRules.setTargetEnabled(target, enabled)
        refresh()
    }

    fun setTargetLimitMinutes(target: ShortVideoTarget, minutes: Int) {
        guardRules.setTargetLimitMinutes(target, minutes)
        refresh()
    }

    fun setAppLimitMinutes(pkg: String, minutes: Int) {
        if (preferenceHelper.isSilentlyProtected(pkg)) return
        guardRules.setAppLimitMinutes(pkg, minutes)
        refresh()
    }

    fun getAppLimitMinutes(pkg: String): Int = guardRules.appLimitMinutes(pkg)
    fun getAppUsedMinutes(pkg: String): Int = guardRules.appUsedSeconds(pkg) / 60

    fun getSelectableApps(): List<Pair<String, String>> {
        val pm = app.packageManager
        val main = android.content.Intent(android.content.Intent.ACTION_MAIN)
            .addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(main, 0)
            .map { it.loadLabel(pm).toString() to it.activityInfo.packageName }
            .filter { (_, pkg) -> !preferenceHelper.isSilentlyProtected(pkg) }
            .distinctBy { it.second }
            .sortedBy { it.first.lowercase() }
    }

    fun addBlockedSite(raw: String): Boolean {
        val ok = guardRules.addBlockedSite(raw)
        if (ok) refresh()
        return ok
    }

    fun removeBlockedSite(host: String) {
        guardRules.removeBlockedSite(host)
        refresh()
    }

    fun addPrize(name: String): Boolean {
        val ok = guardRules.addPrize(name)
        if (ok) refresh()
        return ok
    }

    fun claimPrize(name: String): Boolean {
        val ok = guardRules.claimPrize(name)
        refresh()
        return ok
    }

    fun redeemBonusFiveMinutes(target: ShortVideoTarget): Boolean {
        val ok = guardRules.redeemBonusMinutes(target)
        refresh()
        return ok
    }

    companion object {
        fun provideFactory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(StatsViewModel::class.java)) {
                        @Suppress("UNCHECKED_CAST")
                        return StatsViewModel(application) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class")
                }
            }
    }
}
