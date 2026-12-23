package com.disciplinedminds.alarm

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.disciplinedminds.ui.theme.DisciplinedMindsTheme
import com.disciplinedminds.ui.theme.SkyBackground
import com.disciplinedminds.ui.theme.SkyBorder
import com.disciplinedminds.ui.theme.SkyPrimary
import com.disciplinedminds.ui.theme.SkyPrimaryDeep
import com.disciplinedminds.ui.theme.SkySurfaceVariant
import com.disciplinedminds.ui.theme.SkyTextPrimary
import com.disciplinedminds.ui.theme.SkyTextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlarmRingingActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setShowWhenLocked(true)
        setTurnScreenOn(true)

        val label = intent.getStringExtra(AlarmScheduler.EXTRA_LABEL) ?: "Focus Alarm"
        val isBreakEnd = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_BREAK_END, false)
        val snoozeEnabled = intent.getBooleanExtra(AlarmScheduler.EXTRA_SNOOZE_ENABLED, !isBreakEnd)
        val snoozeMinutes = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 5)
        val startFocusAfter = intent.getBooleanExtra(AlarmScheduler.EXTRA_START_FOCUS_AFTER, false)
        val focusDuration = intent.getIntExtra(AlarmScheduler.EXTRA_FOCUS_DURATION, 60)

        setContent {
            DisciplinedMindsTheme {
                var currentTime by remember { mutableStateOf(formatNow()) }
                LaunchedEffect(Unit) {
                    while (true) {
                        currentTime = formatNow()
                        delay(1000)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(SkyBackground)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SkyBorder, RoundedCornerShape(28.dp)),
                        shape = RoundedCornerShape(28.dp),
                        color = Color.White,
                        shadowElevation = 4.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(SkySurfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Alarm,
                                    contentDescription = null,
                                    tint = SkyPrimaryDeep,
                                    modifier = Modifier.size(38.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                text = if (isBreakEnd) "BREAK OVER" else "ALARM",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SkyPrimaryDeep,
                                letterSpacing = 1.5.sp
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = currentTime,
                                fontSize = 48.sp,
                                fontWeight = FontWeight.Bold,
                                color = SkyTextPrimary
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = label,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SkyTextPrimary,
                                textAlign = TextAlign.Center
                            )

                            if (isBreakEnd) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Strict Focus mode has automatically resumed.",
                                    fontSize = 14.sp,
                                    color = SkyTextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            } else if (startFocusAfter) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Dismissing will start your ${focusDuration}m focus session.",
                                    fontSize = 14.sp,
                                    color = SkyPrimaryDeep,
                                    textAlign = TextAlign.Center
                                )
                            }

                            Spacer(modifier = Modifier.height(28.dp))

                            Button(
                                onClick = { sendServiceAction(AlarmRingingService.ACTION_DISMISS) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = SkyPrimary)
                            ) {
                                if (startFocusAfter && !isBreakEnd) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                }
                                Text(
                                    text = if (startFocusAfter && !isBreakEnd) "Dismiss & Start Focus" else "Dismiss",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (snoozeEnabled && !isBreakEnd) {
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(
                                    onClick = { sendServiceAction(AlarmRingingService.ACTION_SNOOZE) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Text(
                                        text = "Snooze $snoozeMinutes min",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SkyPrimaryDeep
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun sendServiceAction(action: String) {
        startService(Intent(this, AlarmRingingService::class.java).apply { this.action = action })
        finish()
    }

    private fun formatNow(): String = SimpleDateFormat("h:mm a", Locale.US).format(Date())
}
