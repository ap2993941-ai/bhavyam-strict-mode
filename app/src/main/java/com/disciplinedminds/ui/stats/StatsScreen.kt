package com.disciplinedminds.ui.stats

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.disciplinedminds.focus.BreakScheduleCalculator
import com.disciplinedminds.focus.FocusSessionRecord
import com.disciplinedminds.focus.FocusStatsSnapshot
import com.disciplinedminds.guard.GuardRewards
import com.disciplinedminds.guard.ShortVideoTarget
import com.disciplinedminds.guard.TargetStatus
import com.disciplinedminds.reels.Bucket
import com.disciplinedminds.reels.ReelsSnapshot
import com.disciplinedminds.ui.theme.SkyBackground
import com.disciplinedminds.ui.theme.SkyBorder
import com.disciplinedminds.ui.theme.SkyChipBg
import com.disciplinedminds.ui.theme.SkyPrimary
import com.disciplinedminds.ui.theme.SkyPrimaryDeep
import com.disciplinedminds.ui.theme.SkySuccessBg
import com.disciplinedminds.ui.theme.SkySuccessText
import com.disciplinedminds.ui.theme.SkyTextPrimary
import com.disciplinedminds.ui.theme.SkyTextSecondary
import com.disciplinedminds.ui.theme.SkyWarningBg
import com.disciplinedminds.ui.theme.SkyWarningText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pastel sky-blue Stats tab (exact existing UI style & 4-tab layout).
 * Integrates:
 * - Weekly 5h/day (300 min/day, 35h/week) smart limit plan + per-app daily limits dialog
 * - Split-screen & floating window blocking toggles
 * - Short-video targets (YT Videos/Shorts, Snapchat Spotlight, FB Reels, TikTok, Moj, Josh)
 * - Blocked websites + Private DNS tip
 * - Clean-day coins, streak milestones, +5m redeem, and custom rewards
 * - Existing Reels & Daily Limits (18+ Shield) + Focus Stats & session history
 */
@Composable
fun StatsScreen(
    stats: FocusStatsSnapshot,
    reels: ReelsSnapshot = ReelsSnapshot(),
    guard: GuardUiState = GuardUiState(),
    onUpdateReelsLimit: (Bucket, Int) -> Unit = { _, _ -> },
    onApplyWeeklyPlan: () -> Unit = {},
    onToggleSplitBlock: (Boolean) -> Unit = {},
    onToggleFloatBlock: (Boolean) -> Unit = {},
    onToggleTarget: (ShortVideoTarget, Boolean) -> Unit = { _, _ -> },
    onUpdateTargetLimit: (ShortVideoTarget, Int) -> Unit = { _, _ -> },
    onAddBlockedSite: (String) -> Boolean = { false },
    onRemoveBlockedSite: (String) -> Unit = {},
    onAddPrize: (String) -> Boolean = { false },
    onClaimPrize: (String) -> Boolean = { false },
    onRedeemBonus: (ShortVideoTarget) -> Boolean = { false },
    selectableApps: () -> List<Pair<String, String>> = { emptyList() },
    getAppLimit: (String) -> Int = { 0 },
    getAppUsed: (String) -> Int = { 0 },
    onSetAppLimit: (String, Int) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    var showLimitsDialog by remember { mutableStateOf(false) }
    var showAppLimitsDialog by remember { mutableStateOf(false) }
    var siteInput by remember { mutableStateOf("") }
    var prizeInput by remember { mutableStateOf("") }
    var editingTarget by remember { mutableStateOf<TargetStatus?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SkyBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Focus Stats",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = SkyTextPrimary
            )
            Text(
                text = "Today: ${stats.todayFocusMinutes} min focused",
                fontSize = 13.sp,
                color = SkyTextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        // Primary 2x2 metric grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricCard(
                    icon = Icons.Rounded.Timer,
                    label = "Total Focus",
                    value = "${stats.totalFocusMinutes}m",
                    subtitle = BreakScheduleCalculator.formatDuration(stats.totalFocusMinutes),
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    icon = Icons.Rounded.CheckCircle,
                    label = "Completed",
                    value = "${stats.completedSessions}",
                    subtitle = "sessions",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricCard(
                    icon = Icons.Rounded.Block,
                    label = "Blocked Attempts",
                    value = "${stats.blockedAttempts}",
                    subtitle = "distractions caught",
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    icon = Icons.Rounded.School,
                    label = "Study Switches",
                    value = "${stats.studyAppSwitches}",
                    subtitle = "vs ${stats.distractionBudgetMinutesUsed}m budget",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Weekly 5h/day Smart Limit Plan + Split/Floating Window Guard
        item {
            val plan = guard.weeklyPlan
            val dayProgress = (plan.todayUsedMinutes.toFloat() / plan.dailyCapMinutes.toFloat()).coerceIn(0f, 1f)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SkyBorder, RoundedCornerShape(22.dp)),
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                shadowElevation = 1.dp
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Weekly Plan (5h/day)",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = SkyTextPrimary
                            )
                            Text(
                                text = "7-day total: ${BreakScheduleCalculator.formatDuration(plan.weekUsedMinutes)} / 35h",
                                fontSize = 12.sp,
                                color = SkyTextSecondary
                            )
                        }
                        Surface(color = SkyChipBg, shape = RoundedCornerShape(50)) {
                            Text(
                                text = "${plan.todayUsedMinutes} / ${plan.dailyCapMinutes}m",
                                color = SkyPrimaryDeep,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { dayProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        color = if (plan.todayUsedMinutes >= plan.dailyCapMinutes) SkyWarningText else SkyPrimary,
                        trackColor = SkyChipBg
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onApplyWeeklyPlan()
                                Toast.makeText(context, "Weekly 5h/day smart limits applied", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SkyPrimary)
                        ) {
                            Text("Apply 5h Plan", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { showAppLimitsDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("App Limits", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SkyPrimaryDeep)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    PastelSwitchRow("Split screen block", guard.splitScreenBlocked, onToggleSplitBlock)
                    PastelSwitchRow("Floating window block", guard.floatingWindowBlocked, onToggleFloatBlock)
                }
            }
        }

        // Reels, Shorts, YouTube Study & 18+ Shield Card
        item {
            ReelsLimitsCard(
                reels = reels,
                onEditLimits = { showLimitsDialog = true }
            )
        }

        // Expanded Short-Video Targets (only installed apps shown)
        if (guard.installedTargets.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SkyBorder, RoundedCornerShape(22.dp)),
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White,
                    shadowElevation = 1.dp
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Short-Video Guards",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = SkyTextPrimary
                        )
                        guard.installedTargets.forEach { ts ->
                            val isOver = ts.limitMinutes > 0 && ts.usedMinutes >= ts.limitMinutes
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SkyBackground)
                                    .clickable { editingTarget = ts }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ts.target.name,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SkyTextPrimary
                                    )
                                    Text(
                                        text = "${ts.usedMinutes}m used" +
                                            (if (ts.limitMinutes > 0) " / ${ts.limitMinutes}m" else " · tap to set limit") +
                                            " · ${ts.blocksToday} blocks",
                                        fontSize = 11.sp,
                                        color = if (isOver) SkyWarningText else SkyTextSecondary
                                    )
                                }
                                Switch(
                                    checked = ts.enabled,
                                    enabled = !isOver || !ts.enabled,
                                    onCheckedChange = { onToggleTarget(ts.target, it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = SkyPrimary,
                                        uncheckedThumbColor = Color.White,
                                        uncheckedTrackColor = Color(0xFFE2E8F0)
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Blocked Websites Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SkyBorder, RoundedCornerShape(22.dp)),
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                shadowElevation = 1.dp
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Language, contentDescription = null, tint = SkyPrimaryDeep, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Blocked Websites",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = SkyTextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Private DNS tip: family.cloudflare-dns.com",
                        fontSize = 11.sp,
                        color = SkyTextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = siteInput,
                            onValueChange = { siteInput = it },
                            placeholder = { Text("example.com", fontSize = 13.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (onAddBlockedSite(siteInput)) siteInput = ""
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SkyPrimary)
                        ) {
                            Text("Add", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                    if (guard.blockedSites.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            guard.blockedSites.forEach { site ->
                                Surface(
                                    color = SkyChipBg,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { onRemoveBlockedSite(site) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(site, fontSize = 12.sp, color = SkyPrimaryDeep, fontWeight = FontWeight.Medium)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = SkyPrimaryDeep, modifier = Modifier.size(13.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Rewards & Coins Card (clean pastel, no tree/plant UI)
        item {
            val rw = guard.rewards
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SkyBorder, RoundedCornerShape(22.dp)),
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                shadowElevation = 1.dp
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Rewards",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = SkyTextPrimary
                    )
                    Text(
                        text = "Stay within limits all day to earn 100+ coins",
                        fontSize = 11.sp,
                        color = SkyTextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReelsMiniStat("Coins", "${rw.coins}", modifier = Modifier.weight(1f))
                        ReelsMiniStat("Streak", "${rw.streakDays}d", modifier = Modifier.weight(1f))
                        ReelsMiniStat("Clean", "${rw.cleanDays}d", modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf(1 to "1d", 7 to "7d", 30 to "30d", 100 to "100d").forEach { (req, lbl) ->
                            val unlocked = rw.cleanDays >= req
                            Surface(
                                color = if (unlocked) SkySuccessBg else SkyBackground,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (unlocked) "✓ $lbl" else lbl,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (unlocked) SkySuccessText else SkyTextSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    val redeemable = guard.installedTargets.firstOrNull { it.limitMinutes > 0 }
                    if (redeemable != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                val ok = onRedeemBonus(redeemable.target)
                                Toast.makeText(
                                    context,
                                    if (ok) "+5 min added to ${redeemable.target.name}" else "Need 200 coins (max 2/day)",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = "+5 min ${redeemable.target.name} (${GuardRewards.REDEEM_COST_COINS} coins)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SkyPrimaryDeep
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = prizeInput,
                            onValueChange = { prizeInput = it },
                            placeholder = { Text("Add reward (e.g. Movie night)", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (onAddPrize(prizeInput)) prizeInput = ""
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SkyPrimary)
                        ) {
                            Text("Add", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                    rw.prizes.forEach { prize ->
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                val ok = onClaimPrize(prize)
                                Toast.makeText(
                                    context,
                                    if (ok) "Enjoy: $prize" else "Need ${GuardRewards.PRIZE_COST_COINS} coins",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Claim: $prize (${GuardRewards.PRIZE_COST_COINS} coins)", fontSize = 12.sp, color = SkyPrimaryDeep)
                        }
                    }
                }
            }
        }

        // Break Adherence Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SkyBorder, RoundedCornerShape(22.dp)),
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                shadowElevation = 1.dp
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(SkySuccessBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Coffee,
                                    contentDescription = null,
                                    tint = SkySuccessText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Break Adherence",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SkyTextPrimary
                                )
                                Text(
                                    text = if (stats.scheduledBreaks == 0) {
                                        "Auto breaks apply to 3h–10h Strict sessions"
                                    } else {
                                        "${stats.completedBreaks} of ${stats.scheduledBreaks} breaks completed"
                                    },
                                    fontSize = 12.sp,
                                    color = SkyTextSecondary
                                )
                            }
                        }
                        Surface(color = SkySuccessBg, shape = RoundedCornerShape(50)) {
                            Text(
                                text = "${stats.breakAdherencePercent}%",
                                color = SkySuccessText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { stats.breakAdherencePercent / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        color = SkySuccessText,
                        trackColor = SkySuccessBg
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Recent Sessions",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = SkyTextPrimary
            )
        }

        if (stats.recentSessions.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SkyBorder, RoundedCornerShape(20.dp)),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White
                ) {
                    Text(
                        text = "Complete your first focus session to see history here.",
                        fontSize = 13.sp,
                        color = SkyTextSecondary,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(stats.recentSessions, key = { it.id }) { session ->
                SessionHistoryRow(session)
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showLimitsDialog) {
        ReelsLimitsDialog(
            reels = reels,
            onDismiss = { showLimitsDialog = false },
            onSave = { insta, yt, shorts ->
                onUpdateReelsLimit(Bucket.INSTA, insta)
                onUpdateReelsLimit(Bucket.YOUTUBE, yt)
                onUpdateReelsLimit(Bucket.SHORTS, shorts)
                showLimitsDialog = false
            }
        )
    }

    editingTarget?.let { ts ->
        TargetLimitDialog(
            status = ts,
            onDismiss = { editingTarget = null },
            onSave = { mins ->
                onUpdateTargetLimit(ts.target, mins)
                editingTarget = null
            }
        )
    }

    if (showAppLimitsDialog) {
        PerAppLimitsDialog(
            apps = selectableApps(),
            getLimit = getAppLimit,
            getUsed = getAppUsed,
            onSetLimit = onSetAppLimit,
            onDismiss = { showAppLimitsDialog = false }
        )
    }
}

@Composable
private fun PastelSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = SkyTextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = SkyPrimary,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFFE2E8F0)
            )
        )
    }
}

@Composable
private fun TargetLimitDialog(
    status: TargetStatus,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    val options = if (status.target.isVideo) listOf(15, 30, 45, 60, 90, 120, 0)
    else listOf(10, 15, 20, 30, 45, 0)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = { Text("${status.target.name} Limit", fontWeight = FontWeight.Bold, color = SkyTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { mins ->
                    OutlinedButton(
                        onClick = { onSave(mins) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = if (mins == 0) "No daily limit" else "$mins min / day",
                            color = SkyPrimaryDeep,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = SkyTextSecondary) }
        }
    )
}

@Composable
private fun PerAppLimitsDialog(
    apps: List<Pair<String, String>>,
    getLimit: (String) -> Int,
    getUsed: (String) -> Int,
    onSetLimit: (String, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedApp by remember { mutableStateOf<Pair<String, String>?>(null) }

    if (selectedApp != null) {
        val (name, pkg) = selectedApp!!
        val options = listOf(15, 30, 45, 60, 100, 140, 300, 0)
        AlertDialog(
            onDismissRequest = { selectedApp = null },
            containerColor = Color.White,
            shape = RoundedCornerShape(24.dp),
            title = { Text(name, fontWeight = FontWeight.Bold, color = SkyTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    options.forEach { mins ->
                        OutlinedButton(
                            onClick = {
                                onSetLimit(pkg, mins)
                                selectedApp = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = when (mins) {
                                    0 -> "Remove limit"
                                    300 -> "5 hours (daily cap)"
                                    else -> "$mins min daily"
                                },
                                color = SkyPrimaryDeep
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { selectedApp = null }) { Text("Back", color = SkyTextSecondary) }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Per-App Daily Limits", fontWeight = FontWeight.Bold, color = SkyTextPrimary) },
        text = {
            LazyColumn(
                modifier = Modifier.height(340.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(apps, key = { it.second }) { (name, pkg) ->
                    val lim = getLimit(pkg)
                    val used = getUsed(pkg)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedApp = name to pkg },
                        color = SkyBackground,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(name, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = SkyTextPrimary, modifier = Modifier.weight(1f))
                            Text(
                                text = if (lim > 0) "${used}/${lim}m" else "Off",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (lim > 0) SkyPrimaryDeep else SkyTextSecondary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = SkyPrimaryDeep, fontWeight = FontWeight.Bold) }
        }
    )
}

@Composable
private fun ReelsLimitsCard(
    reels: ReelsSnapshot,
    onEditLimits: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SkyBorder, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Reels & Daily Limits",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = SkyTextPrimary
                    )
                    Text(
                        text = "Resets automatically at 12:00 AM",
                        fontSize = 11.sp,
                        color = SkyTextSecondary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = SkySuccessBg, shape = RoundedCornerShape(50)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = SkySuccessText,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "18+ Shield",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SkySuccessText
                            )
                        }
                    }
                    TextButton(onClick = onEditLimits) {
                        Text("Edit", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SkyPrimaryDeep)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReelsMiniStat("Points", "${reels.points}", modifier = Modifier.weight(1f))
                ReelsMiniStat("Streak", "${reels.streakDays}d", modifier = Modifier.weight(1f))
                ReelsMiniStat("YT Study", "${reels.studyMinutesToday}m", modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(14.dp))

            DailyLimitRow(
                label = Bucket.INSTA.label,
                usedMin = reels.instaUsedMinutes,
                limitMin = reels.instaLimitMinutes
            )
            Spacer(modifier = Modifier.height(10.dp))
            DailyLimitRow(
                label = Bucket.YOUTUBE.label,
                usedMin = reels.youtubeUsedMinutes,
                limitMin = reels.youtubeLimitMinutes
            )
            Spacer(modifier = Modifier.height(10.dp))
            DailyLimitRow(
                label = Bucket.SHORTS.label,
                usedMin = reels.shortsUsedMinutes,
                limitMin = reels.shortsLimitMinutes
            )
        }
    }
}

@Composable
private fun ReelsMiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = SkyChipBg,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = SkyPrimaryDeep
            )
            Text(
                text = label,
                fontSize = 11.sp,
                color = SkyTextSecondary
            )
        }
    }
}

@Composable
private fun DailyLimitRow(label: String, usedMin: Int, limitMin: Int) {
    val isOver = usedMin >= limitMin
    val progress = if (limitMin > 0) (usedMin.toFloat() / limitMin.toFloat()).coerceIn(0f, 1f) else 1f
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SkyTextPrimary
                )
                if (isOver) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Limit reached",
                        tint = SkyWarningText,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Text(
                text = "$usedMin / $limitMin min",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isOver) SkyWarningText else SkyTextSecondary
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(8.dp)),
            color = if (isOver) SkyWarningText else SkyPrimary,
            trackColor = if (isOver) SkyWarningBg else SkyChipBg
        )
    }
}

@Composable
private fun ReelsLimitsDialog(
    reels: ReelsSnapshot,
    onDismiss: () -> Unit,
    onSave: (insta: Int, yt: Int, shorts: Int) -> Unit
) {
    var insta by remember { mutableIntStateOf(reels.instaLimitMinutes) }
    var yt by remember { mutableIntStateOf(reels.youtubeLimitMinutes) }
    var shorts by remember { mutableIntStateOf(reels.shortsLimitMinutes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text("Edit Daily Limits", fontWeight = FontWeight.Bold, color = SkyTextPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LimitStepperRow(Bucket.INSTA.label, insta) { insta = it }
                LimitStepperRow(Bucket.YOUTUBE.label, yt) { yt = it }
                LimitStepperRow(Bucket.SHORTS.label, shorts) { shorts = it }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(insta, yt, shorts) },
                colors = ButtonDefaults.buttonColors(containerColor = SkyPrimary),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = SkyTextSecondary)
            }
        }
    )
}

@Composable
private fun LimitStepperRow(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SkyBackground)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = SkyTextPrimary,
            modifier = Modifier.weight(1f)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { if (value > 5) onChange(value - 5) },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Less", tint = SkyPrimaryDeep, modifier = Modifier.size(16.dp))
            }
            Text(
                text = "${value}m",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = SkyTextPrimary
            )
            IconButton(
                onClick = { if (value < 120) onChange(value + 5) },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "More", tint = SkyPrimaryDeep, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun MetricCard(
    icon: ImageVector,
    label: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.border(1.dp, SkyBorder, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(SkyChipBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = SkyPrimaryDeep,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = SkyTextPrimary
            )
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = SkyTextPrimary
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = SkyTextSecondary
            )
        }
    }
}

@Composable
private fun SessionHistoryRow(session: FocusSessionRecord) {
    val dateText = SimpleDateFormat("MMM d · h:mm a", Locale.US).format(Date(session.startTimeMillis))
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SkyBorder, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        color = Color.White
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(SkyChipBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = SkyPrimaryDeep, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = BreakScheduleCalculator.formatDuration(session.durationMinutes),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = SkyTextPrimary
                )
                Text(
                    text = dateText,
                    fontSize = 12.sp,
                    color = SkyTextSecondary
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Surface(
                    color = if (session.wasStrict) SkyPrimary else SkyChipBg,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = if (session.wasStrict) "Strict" else "Focus",
                        color = if (session.wasStrict) Color.White else SkyPrimaryDeep,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                if (session.scheduledBreaks > 0) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${session.completedBreaks}/${session.scheduledBreaks} breaks",
                        fontSize = 11.sp,
                        color = SkySuccessText,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}
