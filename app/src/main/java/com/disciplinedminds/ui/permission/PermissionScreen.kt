package com.disciplinedminds.ui.permission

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.disciplinedminds.ui.theme.SkyBackground
import com.disciplinedminds.ui.theme.SkyBorder
import com.disciplinedminds.ui.theme.SkyChipBg
import com.disciplinedminds.ui.theme.SkyPrimary
import com.disciplinedminds.ui.theme.SkyPrimaryDeep
import com.disciplinedminds.ui.theme.SkySuccessBg
import com.disciplinedminds.ui.theme.SkySuccessText
import com.disciplinedminds.ui.theme.SkyTextPrimary
import com.disciplinedminds.ui.theme.SkyTextSecondary

/**
 * Sequential 1-by-1 permission wizard:
 * 1. Notifications -> 2. Usage Access -> 3. Accessibility -> 4. Overlay -> 5. Battery.
 * Auto-advances automatically onResume as soon as each permission is granted.
 */
@Composable
fun PermissionScreen(
    state: PermissionState,
    onRequestPostNotifications: () -> Unit,
    onRequestNotificationListener: () -> Unit,
    onRequestDndAccess: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    onSkipOptional: () -> Unit,
    onContinue: () -> Unit
) {
    val activeStep = state.currentStep

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SkyBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Quick Setup",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = SkyTextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "100% free · Offline · No login required",
                fontSize = 13.sp,
                color = SkyPrimaryDeep,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(18.dp))

            val progress = (state.completedCount.toFloat() / PermissionStep.entries.size.toFloat()).coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(8.dp)),
                color = SkyPrimary,
                trackColor = SkyChipBg
            )
            Spacer(modifier = Modifier.height(10.dp))

            // 5 step dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PermissionStep.entries.forEach { step ->
                    val done = state.isStepComplete(step)
                    val current = step == activeStep
                    Box(
                        modifier = Modifier
                            .size(if (current) 28.dp else 24.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    done -> SkySuccessBg
                                    current -> SkyPrimary
                                    else -> SkyChipBg
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (done) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = SkySuccessText,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Text(
                                text = step.stepNumber.toString(),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (current) Color.White else SkyTextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Main pastel step card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, SkyBorder, RoundedCornerShape(28.dp)),
            shape = RoundedCornerShape(28.dp),
            color = Color.White,
            shadowElevation = 3.dp
        ) {
            if (activeStep == null) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(SkySuccessBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = SkySuccessText,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "All set!",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = SkyTextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "You're ready to start focused sessions with smart auto-breaks and alarms.",
                        fontSize = 14.sp,
                        color = SkyTextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Button(
                        onClick = onContinue,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SkyPrimary)
                    ) {
                        Text("Open BHAVYAM Focus", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
            } else {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        color = SkyChipBg,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "Step ${activeStep.stepNumber} of ${PermissionStep.entries.size}",
                            color = SkyPrimaryDeep,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(SkyChipBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = stepIcon(activeStep),
                            contentDescription = null,
                            tint = SkyPrimaryDeep,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = activeStep.title,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        color = SkyTextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = activeStep.description,
                        fontSize = 14.sp,
                        color = SkyTextSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp
                    )
                    Spacer(modifier = Modifier.height(22.dp))

                    if (activeStep == PermissionStep.NOTIFICATIONS) {
                        Button(
                            onClick = {
                                if (!state.hasPostNotifications) onRequestPostNotifications()
                                else onRequestNotificationListener()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SkyPrimary)
                        ) {
                            Text(
                                text = when {
                                    !state.hasPostNotifications -> "1. Allow Notification Permission"
                                    !state.hasNotificationListener -> "2. Enable Notification Access"
                                    else -> "Done"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        if (!state.hasDndPolicy) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = onRequestDndAccess,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    text = "Optional: Enable DND Policy Access",
                                    color = SkyPrimaryDeep,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        StatusChecklistRow("Post Notifications", state.hasPostNotifications)
                        StatusChecklistRow("Notification Access", state.hasNotificationListener)
                        StatusChecklistRow("DND Policy (optional)", state.hasDndPolicy)
                    } else {
                        Button(
                            onClick = {
                                when (activeStep) {
                                    PermissionStep.USAGE_ACCESS -> onRequestUsageAccess()
                                    PermissionStep.ACCESSIBILITY -> onRequestAccessibility()
                                    PermissionStep.OVERLAY -> onRequestOverlayPermission()
                                    PermissionStep.BATTERY -> onRequestBatteryOptimization()
                                    else -> Unit
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SkyPrimary)
                        ) {
                            Text(
                                text = activeStep.actionLabel,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }

                    // Allow skipping optional steps (Notifications listener, Accessibility, Battery)
                    val isOptional = activeStep == PermissionStep.NOTIFICATIONS ||
                        activeStep == PermissionStep.ACCESSIBILITY ||
                        activeStep == PermissionStep.BATTERY
                    if (isOptional) {
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(onClick = onSkipOptional) {
                            Text("Skip for now", color = SkyTextSecondary, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        Text(
            text = "Advances automatically when you return after granting access.",
            fontSize = 12.sp,
            color = SkyTextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun StatusChecklistRow(label: String, granted: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = if (granted) SkySuccessText else SkyBorder,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            color = if (granted) SkySuccessText else SkyTextSecondary,
            fontWeight = if (granted) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

private fun stepIcon(step: PermissionStep): ImageVector = when (step) {
    PermissionStep.NOTIFICATIONS -> Icons.Rounded.Notifications
    PermissionStep.USAGE_ACCESS -> Icons.Rounded.QueryStats
    PermissionStep.ACCESSIBILITY -> Icons.Rounded.AccessibilityNew
    PermissionStep.OVERLAY -> Icons.Rounded.Layers
    PermissionStep.BATTERY -> Icons.Rounded.BatteryChargingFull
}
