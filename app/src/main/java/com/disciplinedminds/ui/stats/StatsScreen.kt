package com.disciplinedminds.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Coffee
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.disciplinedminds.focus.BreakScheduleCalculator
import com.disciplinedminds.focus.FocusSessionRecord
import com.disciplinedminds.focus.FocusStatsSnapshot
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
 * Pastel sky-blue Stats tab (exact existing layout) + Reels & Daily Limits card
 * (18+ shield status, Instagram / YouTube non-study / Shorts + FB Reels daily limits,
 * study minutes, points, and daily streak).
 */
@Composable
fun StatsScreen(
    stats: FocusStatsSnapshot,
    reels: ReelsSnapshot = ReelsSnapshot(),
    onUpdateReelsLimit: (Bucket, Int) -> Unit = { _, _ -> }
) {
    var showLimitsDialog by remember { mutableStateOf(false) }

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

        // Reels, Shorts, YouTube Study & 18+ Shield Card (matching existing pastel style)
        item {
            ReelsLimitsCard(
                reels = reels,
                onEditLimits = { showLimitsDialog = true }
            )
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

        // Study App Switches vs Distraction Budget bar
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
                    Text(
                        text = "Study Switches vs Budget Used",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = SkyTextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "${stats.studyAppSwitches}",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = SkySuccessText
                            )
                            Text(
                                text = "1-tap Study switches",
                                fontSize = 12.sp,
                                color = SkyTextSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${stats.distractionBudgetMinutesUsed} min",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = SkyPrimaryDeep
                            )
                            Text(
                                text = "Budget granted",
                                fontSize = 12.sp,
                                color = SkyTextSecondary
                            )
                        }
                    }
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

            // Points, streak, and YouTube study minutes strip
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
