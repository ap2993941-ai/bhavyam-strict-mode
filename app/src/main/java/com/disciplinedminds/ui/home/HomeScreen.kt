package com.disciplinedminds.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.disciplinedminds.focus.BreakScheduleCalculator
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

private val PresetOptions = listOf(
    25 to "25m",
    45 to "45m",
    60 to "1h",
    120 to "2h",
    180 to "3h",
    300 to "5h",
    480 to "8h",
    600 to "10h"
)

/**
 * Pastel sky-blue Home screen with:
 * - Custom time picker up to 10 hours + quick presets
 * - NO "+15 min" button
 * - NO "My Tree" or plant gamification
 * - NO Emergency Mode / NO cancel/pause bypass during Strict Mode
 * - Automatic break schedule preview for 3h-10h Strict sessions
 */
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    selectedHours: Int,
    selectedMinutes: Int,
    onDurationChange: (Int, Int) -> Unit,
    onPresetSelected: (Int) -> Unit,
    onStartTimer: () -> Unit,
    onStopNonStrictTimer: () -> Unit,
    onStrictModeChange: (Boolean) -> Unit,
    onManageApps: () -> Unit
) {
    var showConfirmDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SkyBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header row matching pastel aesthetic
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "BHAVYAM Focus",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = SkyTextPrimary
                )
                Text(
                    text = when {
                        uiState.activeBreak != null -> "Break in progress"
                        uiState.isStrictLocked -> "Strict Mode active"
                        uiState.isTimerActive -> "Focus session active"
                        else -> "Stay calm, stay focused"
                    },
                    fontSize = 13.sp,
                    color = SkyTextSecondary
                )
            }
            Surface(
                color = when {
                    uiState.activeBreak != null -> SkySuccessBg
                    uiState.isTimerActive -> SkyChipBg
                    else -> Color.White
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.border(1.dp, SkyBorder, RoundedCornerShape(50))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (uiState.activeBreak != null) Icons.Rounded.Coffee else Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (uiState.activeBreak != null) SkySuccessText else SkyPrimaryDeep,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            uiState.activeBreak != null -> "Break"
                            uiState.isStrictLocked -> "Strict"
                            uiState.isTimerActive -> "Active"
                            else -> "Ready"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (uiState.activeBreak != null) SkySuccessText else SkyPrimaryDeep
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Main circular timer card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, SkyBorder, RoundedCornerShape(28.dp)),
            shape = RoundedCornerShape(28.dp),
            color = Color.White,
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PastelCircularTimer(
                    timeText = uiState.timerDisplay,
                    progress = if (uiState.isTimerActive) uiState.progress else 1f,
                    isActive = uiState.isTimerActive,
                    isBreak = uiState.activeBreak != null,
                    subLabel = when {
                        uiState.activeBreak != null -> "Break ends in"
                        uiState.isTimerActive -> "remaining"
                        else -> BreakScheduleCalculator.formatDuration(uiState.selectedTotalMinutes)
                    }
                )

                if (uiState.isTimerActive && uiState.activeBreak != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        color = SkySuccessBg,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Strict Mode paused for your ${uiState.activeBreak.durationMinutes}m break. Alarm rings when break ends.",
                            fontSize = 12.sp,
                            color = SkySuccessText,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                } else if (uiState.isTimerActive && uiState.nextBreakCountdownLabel != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        color = SkyChipBg,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = uiState.nextBreakCountdownLabel!!,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SkyPrimaryDeep,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                if (!uiState.isTimerActive) {
                    // Quick Presets
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PresetOptions.forEach { (minutes, label) ->
                            val selected = uiState.selectedTotalMinutes == minutes
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onPresetSelected(minutes) },
                                color = if (selected) SkyPrimary else SkyChipBg,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) Color.White else SkyPrimaryDeep,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Custom Hours & Minutes Picker (up to 10 hours)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DurationStepper(
                            label = "Hours",
                            value = selectedHours,
                            unit = "h",
                            onDecrement = { onDurationChange((selectedHours - 1).coerceAtLeast(0), selectedMinutes) },
                            onIncrement = { onDurationChange((selectedHours + 1).coerceAtMost(10), selectedMinutes) },
                            modifier = Modifier.weight(1f)
                        )
                        DurationStepper(
                            label = "Minutes",
                            value = selectedMinutes,
                            unit = "m",
                            onDecrement = {
                                val nextMin = if (selectedMinutes >= 5) selectedMinutes - 5 else 0
                                onDurationChange(selectedHours, nextMin)
                            },
                            onIncrement = {
                                if (selectedHours < 10) {
                                    val nextMin = (selectedMinutes + 5).coerceAtMost(55)
                                    onDurationChange(selectedHours, nextMin)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Strict Mode toggle card
                    Surface(
                        color = SkyBackground,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SkyBorder, RoundedCornerShape(18.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Strict Mode",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = SkyTextPrimary
                                )
                                Text(
                                    text = "Silences notifications & locks blocked apps until session ends.",
                                    fontSize = 12.sp,
                                    color = SkyTextSecondary
                                )
                            }
                            Switch(
                                checked = uiState.isStrictMode,
                                onCheckedChange = onStrictModeChange,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = SkyPrimary,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = SkyBorder
                                )
                            )
                        }
                    }

                    // Auto Break Preview (only for Strict Mode 3h-10h)
                    if (uiState.isStrictMode) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val hasBreaks = uiState.selectedTotalMinutes >= BreakScheduleCalculator.AUTO_BREAK_THRESHOLD_MINUTES
                        Surface(
                            color = if (hasBreaks) SkySuccessBg.copy(alpha = 0.75f) else SkyChipBg.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Coffee,
                                    contentDescription = null,
                                    tint = if (hasBreaks) SkySuccessText else SkyPrimaryDeep,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = BreakScheduleCalculator.formatSummary(uiState.selectedTotalMinutes),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (hasBreaks) SkySuccessText else SkyPrimaryDeep
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = { showConfirmDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SkyPrimary)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Start Focus",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else if (uiState.isStrictLocked) {
                    // NO cancel, NO pause, NO +15 min button while Strict Mode is active
                    Surface(
                        color = SkyWarningBg.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = SkyWarningText,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Strict Mode locked until timer completes",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SkyWarningText
                            )
                        }
                    }
                    if (uiState.breakWindows.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Scheduled breaks: ${uiState.breakWindows.joinToString(", ") { "${it.durationMinutes}m" }}",
                            fontSize = 12.sp,
                            color = SkyTextSecondary
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onStopNonStrictTimer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = "End Session",
                            fontWeight = FontWeight.Bold,
                            color = SkyPrimaryDeep
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Compact Apps summary card linking directly to Apps to Block
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, SkyBorder, RoundedCornerShape(22.dp))
                .clip(RoundedCornerShape(22.dp))
                .clickable(onClick = onManageApps),
            shape = RoundedCornerShape(22.dp),
            color = Color.White,
            shadowElevation = 1.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(SkyChipBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = null,
                        tint = SkyPrimaryDeep
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Apps to Block",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = SkyTextPrimary
                    )
                    Text(
                        text = "${uiState.blockedAppsCount} blocked · ${uiState.studyAppsCount} study apps pinned",
                        fontSize = 12.sp,
                        color = SkyTextSecondary
                    )
                }
                Surface(
                    color = SkyChipBg,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "Manage",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SkyPrimaryDeep,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showConfirmDialog) {
        val durationLabel = BreakScheduleCalculator.formatDuration(uiState.selectedTotalMinutes)
        val breaksSummary = if (uiState.isStrictMode) {
            BreakScheduleCalculator.formatSummary(uiState.selectedTotalMinutes)
        } else null

        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Start $durationLabel Focus?",
                    fontWeight = FontWeight.Bold,
                    color = SkyTextPrimary
                )
            },
            text = {
                Text(
                    text = buildString {
                        append("Selected apps will stay blocked for $durationLabel.")
                        if (uiState.isStrictMode) {
                            append("\n\nStrict Mode: No cancel or pause until the timer ends, and notifications are silenced.")
                            if (breaksSummary != null) {
                                append("\n\n$breaksSummary")
                            }
                        }
                    },
                    color = SkyTextSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        onStartTimer()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SkyPrimary)
                ) {
                    Text("Start", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) {
                    Text("Cancel", color = SkyTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun PastelCircularTimer(
    timeText: String,
    progress: Float,
    isActive: Boolean,
    isBreak: Boolean,
    subLabel: String
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 600),
        label = "timerProgress"
    )
    val ringColor = if (isBreak) SkySuccessText else SkyPrimary
    val trackColor = if (isBreak) SkySuccessBg else SkyChipBg

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(216.dp)
    ) {
        Canvas(modifier = Modifier.size(216.dp)) {
            val strokeWidth = 16.dp.toPx()
            val radius = (size.minDimension - strokeWidth) / 2
            val center = Offset(size.width / 2, size.height / 2)
            drawCircle(
                color = trackColor,
                radius = radius,
                center = center,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            if (animatedProgress > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    topLeft = Offset(strokeWidth / 2, strokeWidth / 2),
                    size = Size(size.width - strokeWidth, size.height - strokeWidth)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = timeText,
                fontSize = if (timeText.length > 5) 36.sp else 44.sp,
                fontWeight = FontWeight.Bold,
                color = if (isBreak) SkySuccessText else SkyTextPrimary
            )
            Text(
                text = subLabel,
                fontSize = 13.sp,
                color = if (isBreak) SkySuccessText else SkyTextSecondary,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

@Composable
private fun DurationStepper(
    label: String,
    value: Int,
    unit: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.border(1.dp, SkyBorder, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = SkyBackground
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                color = SkyTextSecondary,
                fontWeight = FontWeight.Medium
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = onDecrement, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label", tint = SkyPrimaryDeep, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = "$value$unit",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = SkyTextPrimary
                )
                IconButton(onClick = onIncrement, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase $label", tint = SkyPrimaryDeep, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
