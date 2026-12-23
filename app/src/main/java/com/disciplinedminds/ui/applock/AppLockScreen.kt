package com.disciplinedminds.ui.applock

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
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

/**
 * Exact light sky-blue / pastel "Apps to Block" screen:
 * - "Apps to Block" header + "X blocked" pill + "Auto-saved" label
 * - Pinned "Study Apps" horizontal strip
 * - Rounded white Search bar
 * - "Select Social" / "Select Games" / "All" / "Clear" chips
 * - Rounded white app cards with right-side selection toggle Switches ONLY
 * - Zero Lock/Unlock buttons, zero Phone Call row/toggle anywhere
 */
@Composable
fun AppLockScreen(
    state: AppLockUiState,
    onSearchChange: (String) -> Unit,
    onToggleBlocked: (String, Boolean) -> Unit,
    onToggleStudyPin: (String) -> Unit,
    onSelectSocial: () -> Unit,
    onSelectGames: () -> Unit,
    onSelectAll: () -> Unit,
    onClearAll: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SkyBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        // Header: "Apps to Block" + "X blocked" pill + "Auto-saved" label
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Apps to Block",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = SkyTextPrimary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Surface(
                        color = SkyPrimary,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "${state.blockedCount} blocked",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = SkySuccessText,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Auto-saved",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SkySuccessText
                    )
                }
            }

            if (state.isStrictLocked) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = SkyWarningBg,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = SkyWarningText,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Strict Mode active — blocked apps stay selected until timer ends.",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = SkyWarningText
                        )
                    }
                }
            }

            // Pinned Study Apps strip (never accidentally blocked)
            if (state.studyApps.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.School,
                        contentDescription = null,
                        tint = SkySuccessText,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Study Apps (protected)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SkySuccessText
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.studyApps, key = { "study_${it.packageName}" }) { app ->
                        PinnedStudyChip(app = app, onUnpin = { onToggleStudyPin(app.packageName) })
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Rounded white Search Bar
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text(
                        text = "Search apps...",
                        color = SkyTextSecondary,
                        fontSize = 14.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = SkyTextSecondary
                    )
                },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = SkyTextSecondary
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = SkyPrimary,
                    unfocusedBorderColor = SkyBorder,
                    focusedTextColor = SkyTextPrimary,
                    unfocusedTextColor = SkyTextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Bulk chips: "Select Social", "Select Games", "All", "Clear"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickChip(label = "Select Social", onClick = onSelectSocial)
                QuickChip(label = "Select Games", onClick = onSelectGames)
                QuickChip(label = "All", onClick = onSelectAll)
                QuickChip(
                    label = "Clear",
                    onClick = onClearAll,
                    enabled = !state.isStrictLocked,
                    isNeutral = true
                )
            }
        }

        if (state.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = SkyPrimary)
            }
        } else if (state.apps.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No matching apps found",
                    color = SkyTextSecondary,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp, top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.apps, key = { it.packageName }) { item ->
                    PastelAppToggleCard(
                        item = item,
                        strictLocked = state.isStrictLocked,
                        onToggleBlocked = { checked -> onToggleBlocked(item.packageName, checked) },
                        onToggleStudyPin = { onToggleStudyPin(item.packageName) }
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickChip(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isNeutral: Boolean = false
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, SkyBorder, RoundedCornerShape(50))
            .clickable(enabled = enabled, onClick = onClick),
        color = when {
            !enabled -> Color(0xFFF1F5F9)
            isNeutral -> Color.White
            else -> SkyChipBg
        },
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = when {
                !enabled -> SkyTextSecondary.copy(alpha = 0.5f)
                isNeutral -> SkyTextSecondary
                else -> SkyPrimaryDeep
            },
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun PinnedStudyChip(
    app: AppSelectionItem,
    onUnpin: () -> Unit
) {
    Surface(
        color = SkySuccessBg,
        shape = RoundedCornerShape(50),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onUnpin)
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val bitmap = remember(app.packageName, app.icon) {
                app.icon?.toBitmap(48, 48)?.asImageBitmap()
            }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = app.appName,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = app.appName,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = SkySuccessText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Unpin study app",
                tint = SkySuccessText,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
private fun PastelAppToggleCard(
    item: AppSelectionItem,
    strictLocked: Boolean,
    onToggleBlocked: (Boolean) -> Unit,
    onToggleStudyPin: () -> Unit
) {
    val switchEnabled = !item.isStudyPinned && !(strictLocked && item.isBlocked)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (item.isBlocked) SkyPrimary.copy(alpha = 0.45f) else SkyBorder,
                shape = RoundedCornerShape(20.dp)
            ),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val imageBitmap = remember(item.packageName, item.icon) {
                item.icon?.toBitmap(width = 72, height = 72, config = null)?.asImageBitmap()
            }
            if (imageBitmap != null) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = item.appName,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SkyChipBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.appName.firstOrNull()?.uppercase() ?: "?",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = SkyPrimaryDeep
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.appName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SkyTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = if (item.isStudyPinned) SkySuccessBg else SkyChipBg,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (item.isStudyPinned) "Study · Allowed" else if (item.isBlocked) "Blocked" else item.category.label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (item.isStudyPinned) SkySuccessText else if (item.isBlocked) SkyPrimaryDeep else SkyTextSecondary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    // Subtle pin icon to mark/unmark as Study App
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = if (item.isStudyPinned) "Unpin Study App" else "Pin as Study App",
                        tint = if (item.isStudyPinned) SkySuccessText else SkyTextSecondary.copy(alpha = 0.45f),
                        modifier = Modifier
                            .size(16.dp)
                            .clickable(enabled = !(strictLocked && item.isBlocked)) { onToggleStudyPin() }
                    )
                }
            }

            // Right-side selection toggle switch ONLY (Selected = Blocked, Unselected = Allowed)
            Switch(
                checked = item.isBlocked,
                onCheckedChange = onToggleBlocked,
                enabled = switchEnabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = SkyPrimary,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = Color(0xFFE2E8F0),
                    disabledCheckedThumbColor = Color.White,
                    disabledCheckedTrackColor = SkyPrimary.copy(alpha = 0.45f)
                )
            )
        }
    }
}
