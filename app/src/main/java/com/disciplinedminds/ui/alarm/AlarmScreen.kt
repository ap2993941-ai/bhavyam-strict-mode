package com.disciplinedminds.ui.alarm

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.disciplinedminds.alarm.BreakAlarmSettings
import com.disciplinedminds.alarm.FocusAlarm
import com.disciplinedminds.alarm.VibrationPattern
import com.disciplinedminds.ui.theme.SkyBackground
import com.disciplinedminds.ui.theme.SkyBorder
import com.disciplinedminds.ui.theme.SkyChipBg
import com.disciplinedminds.ui.theme.SkyDangerText
import com.disciplinedminds.ui.theme.SkyPrimary
import com.disciplinedminds.ui.theme.SkyPrimaryDeep
import com.disciplinedminds.ui.theme.SkySuccessBg
import com.disciplinedminds.ui.theme.SkySuccessText
import com.disciplinedminds.ui.theme.SkyTextPrimary
import com.disciplinedminds.ui.theme.SkyTextSecondary
import java.util.UUID

/**
 * Dedicated full-featured Alarm tab matching the light sky-blue pastel design.
 * Supports: repeat days, snooze controls, custom ringtone from device audio,
 * vibration patterns, gradual volume fade-in, optional TTS voice readout,
 * "Start Focus After Alarm", and Break-End Alarm settings.
 */
@Composable
fun AlarmScreen(
    alarms: List<FocusAlarm>,
    breakSettings: BreakAlarmSettings,
    onSaveAlarm: (FocusAlarm) -> Unit,
    onToggleAlarm: (String, Boolean) -> Unit,
    onDeleteAlarm: (String) -> Unit,
    onUpdateBreakSettings: (BreakAlarmSettings) -> Unit
) {
    var editingAlarm by remember { mutableStateOf<FocusAlarm?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showBreakSettingsDialog by remember { mutableStateOf(false) }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Alarms",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = SkyTextPrimary
                    )
                    Text(
                        text = "Morning alarms & break-end alerts",
                        fontSize = 13.sp,
                        color = SkyTextSecondary
                    )
                }
                Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = SkyPrimary)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        // Break-End Alarm Settings Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SkyBorder, RoundedCornerShape(22.dp))
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { showBreakSettingsDialog = true },
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                shadowElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(SkySuccessBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Coffee, contentDescription = null, tint = SkySuccessText)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Break-End Alarm",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = SkyTextPrimary
                        )
                        Text(
                            text = "${breakSettings.ringtoneTitle} · ${breakSettings.vibrationPattern.label}" +
                                if (breakSettings.voiceEnabled) " · Voice ON" else "",
                            fontSize = 12.sp,
                            color = SkyTextSecondary
                        )
                    }
                    Surface(color = SkyChipBg, shape = RoundedCornerShape(50)) {
                        Text(
                            text = "Edit",
                            color = SkyPrimaryDeep,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        if (alarms.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SkyBorder, RoundedCornerShape(22.dp)),
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = SkyPrimary,
                            modifier = Modifier.size(42.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No alarms yet",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = SkyTextPrimary
                        )
                        Text(
                            text = "Tap + Add to create a morning or focus alarm.",
                            fontSize = 13.sp,
                            color = SkyTextSecondary
                        )
                    }
                }
            }
        } else {
            items(alarms, key = { it.id }) { alarm ->
                AlarmCard(
                    alarm = alarm,
                    onToggle = { enabled -> onToggleAlarm(alarm.id, enabled) },
                    onEdit = { editingAlarm = alarm },
                    onDelete = { onDeleteAlarm(alarm.id) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showCreateDialog || editingAlarm != null) {
        AlarmEditorDialog(
            initial = editingAlarm,
            onDismiss = {
                showCreateDialog = false
                editingAlarm = null
            },
            onSave = { saved ->
                onSaveAlarm(saved)
                showCreateDialog = false
                editingAlarm = null
            }
        )
    }

    if (showBreakSettingsDialog) {
        BreakAlarmSettingsDialog(
            initial = breakSettings,
            onDismiss = { showBreakSettingsDialog = false },
            onSave = { updated ->
                onUpdateBreakSettings(updated)
                showBreakSettingsDialog = false
            }
        )
    }
}

@Composable
private fun AlarmCard(
    alarm: FocusAlarm,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (alarm.isEnabled) SkyPrimary.copy(alpha = 0.4f) else SkyBorder, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = alarm.formattedTime,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (alarm.isEnabled) SkyTextPrimary else SkyTextSecondary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = alarm.amPm,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SkyPrimaryDeep,
                        modifier = Modifier.padding(bottom = 5.dp)
                    )
                }
                Switch(
                    checked = alarm.isEnabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = SkyPrimary,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color(0xFFE2E8F0)
                    )
                )
            }
            Text(
                text = alarm.label,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = SkyTextPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                dayLetters.forEachIndexed { idx, letter ->
                    val active = (idx + 1) in alarm.repeatDays
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(if (active) SkyPrimary else SkyChipBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = letter,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) Color.White else SkyTextSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete alarm", tint = SkyDangerText, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                InfoTag(alarm.ringtoneTitle)
                InfoTag(alarm.vibrationPattern.label)
                if (alarm.snoozeEnabled) InfoTag("Snooze ${alarm.snoozeMinutes}m")
                if (alarm.gradualFadeIn) InfoTag("Fade-in")
                if (alarm.voiceEnabled) InfoTag("Voice")
                if (alarm.startFocusAfterAlarm) InfoTag("Focus ${alarm.focusDurationMinutes}m")
            }
        }
    }
}

@Composable
private fun InfoTag(text: String) {
    Surface(color = SkyChipBg, shape = RoundedCornerShape(8.dp)) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = SkyPrimaryDeep,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun AlarmEditorDialog(
    initial: FocusAlarm?,
    onDismiss: () -> Unit,
    onSave: (FocusAlarm) -> Unit
) {
    val context = LocalContext.current
    var label by remember { mutableStateOf(initial?.label ?: "Wake up & Focus") }
    var hour by remember { mutableIntStateOf(initial?.hour ?: 6) }
    var minute by remember { mutableIntStateOf(initial?.minute ?: 30) }
    var repeatDays by remember { mutableStateOf(initial?.repeatDays?.toSet() ?: setOf(1, 2, 3, 4, 5)) }
    var snoozeEnabled by remember { mutableStateOf(initial?.snoozeEnabled ?: true) }
    var snoozeMinutes by remember { mutableIntStateOf(initial?.snoozeMinutes ?: 5) }
    var ringtoneUri by remember { mutableStateOf(initial?.ringtoneUri) }
    var ringtoneTitle by remember { mutableStateOf(initial?.ringtoneTitle ?: "Default Alarm") }
    var vibration by remember { mutableStateOf(initial?.vibrationPattern ?: VibrationPattern.PULSE) }
    var gradualFadeIn by remember { mutableStateOf(initial?.gradualFadeIn ?: true) }
    var voiceEnabled by remember { mutableStateOf(initial?.voiceEnabled ?: false) }
    var voicePhrase by remember { mutableStateOf(initial?.voicePhrase ?: "Time to wake up and start your focus session.") }
    var startFocusAfter by remember { mutableStateOf(initial?.startFocusAfterAlarm ?: false) }
    var focusDuration by remember { mutableIntStateOf(initial?.focusDurationMinutes ?: 60) }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            ringtoneUri = uri.toString()
            ringtoneTitle = resolveDisplayName(context, uri)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = if (initial == null) "New Alarm" else "Edit Alarm",
                fontWeight = FontWeight.Bold,
                color = SkyTextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Time stepper
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CompactStepper("Hour (0–23)", hour, { hour = (hour + 23) % 24 }, { hour = (hour + 1) % 24 }, Modifier.weight(1f))
                    CompactStepper("Minute", minute, { minute = (minute + 59) % 60 }, { minute = (minute + 1) % 60 }, Modifier.weight(1f))
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Repeat days
                Text("Repeat Days", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SkyTextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { idx, letter ->
                        val day = idx + 1
                        val selected = day in repeatDays
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (selected) SkyPrimary else SkyChipBg)
                                .clickable {
                                    repeatDays = if (selected) repeatDays - day else repeatDays + day
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = letter,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else SkyPrimaryDeep
                            )
                        }
                    }
                }

                // Custom ringtone picker from device audio
                OutlinedButton(
                    onClick = { audioPicker.launch(arrayOf("audio/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = SkyPrimaryDeep, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ringtone: $ringtoneTitle", color = SkyPrimaryDeep, fontSize = 13.sp, maxLines = 1)
                }

                // Vibration pattern selector
                Text("Vibration", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SkyTextSecondary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VibrationPattern.entries.forEach { p ->
                        val selected = vibration == p
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { vibration = p },
                            color = if (selected) SkyPrimary else SkyChipBg,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = p.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) Color.White else SkyPrimaryDeep,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                ToggleRow("Gradual volume fade-in", gradualFadeIn) { gradualFadeIn = it }
                ToggleRow("Snooze", snoozeEnabled) { snoozeEnabled = it }
                if (snoozeEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15).forEach { mins ->
                            val sel = snoozeMinutes == mins
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { snoozeMinutes = mins },
                                color = if (sel) SkyPrimary else SkyChipBg,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "${mins}m",
                                    color = if (sel) Color.White else SkyPrimaryDeep,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                ToggleRow("Voice readout (TTS)", voiceEnabled) { voiceEnabled = it }
                if (voiceEnabled) {
                    OutlinedTextField(
                        value = voicePhrase,
                        onValueChange = { voicePhrase = it },
                        label = { Text("Spoken message") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                ToggleRow("Start Focus After Alarm", startFocusAfter) { startFocusAfter = it }
                if (startFocusAfter) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(30 to "30m", 60 to "1h", 120 to "2h", 180 to "3h", 300 to "5h").forEach { (mins, text) ->
                            val sel = focusDuration == mins
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { focusDuration = mins },
                                color = if (sel) SkyPrimary else SkyChipBg,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = text,
                                    color = if (sel) Color.White else SkyPrimaryDeep,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        FocusAlarm(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            label = label.ifBlank { "Focus Alarm" },
                            hour = hour,
                            minute = minute,
                            repeatDays = repeatDays.sorted(),
                            isEnabled = true,
                            snoozeEnabled = snoozeEnabled,
                            snoozeMinutes = snoozeMinutes,
                            ringtoneUri = ringtoneUri,
                            ringtoneTitle = ringtoneTitle,
                            vibrationPattern = vibration,
                            gradualFadeIn = gradualFadeIn,
                            voiceEnabled = voiceEnabled,
                            voicePhrase = voicePhrase,
                            startFocusAfterAlarm = startFocusAfter,
                            focusDurationMinutes = focusDuration,
                            focusStrictMode = true
                        )
                    )
                },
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
private fun BreakAlarmSettingsDialog(
    initial: BreakAlarmSettings,
    onDismiss: () -> Unit,
    onSave: (BreakAlarmSettings) -> Unit
) {
    val context = LocalContext.current
    var ringtoneUri by remember { mutableStateOf(initial.ringtoneUri) }
    var ringtoneTitle by remember { mutableStateOf(initial.ringtoneTitle) }
    var vibration by remember { mutableStateOf(initial.vibrationPattern) }
    var fadeIn by remember { mutableStateOf(initial.gradualFadeIn) }
    var voiceEnabled by remember { mutableStateOf(initial.voiceEnabled) }
    var voicePhrase by remember { mutableStateOf(initial.voicePhrase) }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            ringtoneUri = uri.toString()
            ringtoneTitle = resolveDisplayName(context, uri)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text("Break-End Alarm", fontWeight = FontWeight.Bold, color = SkyTextPrimary)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Rings automatically the instant any 3h–10h Strict Mode break ends.",
                    fontSize = 13.sp,
                    color = SkyTextSecondary
                )
                OutlinedButton(
                    onClick = { audioPicker.launch(arrayOf("audio/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = SkyPrimaryDeep, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ringtone: $ringtoneTitle", color = SkyPrimaryDeep, fontSize = 13.sp, maxLines = 1)
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VibrationPattern.entries.forEach { p ->
                        val selected = vibration == p
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { vibration = p },
                            color = if (selected) SkyPrimary else SkyChipBg,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = p.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) Color.White else SkyPrimaryDeep,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                ToggleRow("Gradual volume fade-in", fadeIn) { fadeIn = it }
                ToggleRow("Voice readout (TTS)", voiceEnabled) { voiceEnabled = it }
                if (voiceEnabled) {
                    OutlinedTextField(
                        value = voicePhrase,
                        onValueChange = { voicePhrase = it },
                        label = { Text("Break-end voice prompt") },
                        leadingIcon = { Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        BreakAlarmSettings(
                            ringtoneUri = ringtoneUri,
                            ringtoneTitle = ringtoneTitle,
                            vibrationPattern = vibration,
                            gradualFadeIn = fadeIn,
                            voiceEnabled = voiceEnabled,
                            voicePhrase = voicePhrase
                        )
                    )
                },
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
private fun CompactStepper(
    label: String,
    value: Int,
    onDec: () -> Unit,
    onInc: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.border(1.dp, SkyBorder, RoundedCornerShape(14.dp)),
        color = SkyBackground,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, fontSize = 11.sp, color = SkyTextSecondary)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = onDec, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Remove, contentDescription = null, tint = SkyPrimaryDeep, modifier = Modifier.size(16.dp))
                }
                Text(
                    text = value.toString().padStart(2, '0'),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = SkyTextPrimary
                )
                IconButton(onClick = onInc, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = SkyPrimaryDeep, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 14.sp, color = SkyTextPrimary, fontWeight = FontWeight.Medium)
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

private fun resolveDisplayName(context: android.content.Context, uri: Uri): String {
    return try {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && idx >= 0) cursor.getString(idx) else null
        } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Custom Audio"
    } catch (_: Exception) {
        "Custom Audio"
    }
}
