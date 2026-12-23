package com.disciplinedminds.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.disciplinedminds.focus.NotificationController
import com.disciplinedminds.pref.PreferenceDataHelper
import com.disciplinedminds.timer.service.TimerService

/**
 * Receives exact alarm broadcasts for user alarms, break starts/ends, and session end.
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val helper = PreferenceDataHelper.getInstance(context)

        when (action) {
            AlarmScheduler.ACTION_TRIGGER_ALARM -> {
                val alarmId = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID) ?: return
                val isSnooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_SNOOZE, false)

                // Reschedule repeating alarm (or disable one-shot)
                if (!isSnooze) {
                    val alarms = helper.getAlarms().toMutableList()
                    val idx = alarms.indexOfFirst { it.id == alarmId }
                    if (idx != -1) {
                        val alarm = alarms[idx]
                        if (alarm.repeatDays.isEmpty()) {
                            alarms[idx] = alarm.copy(isEnabled = false)
                            helper.saveAlarms(alarms)
                        } else if (alarm.isEnabled) {
                            AlarmScheduler.scheduleAlarm(context, alarm)
                        }
                    }
                }

                startRingingService(context, intent, isBreakEnd = false)
            }

            AlarmScheduler.ACTION_TRIGGER_BREAK_START -> {
                if (helper.isStrictLocked()) {
                    NotificationController.pauseForBreak(context)
                    notifyTimerUpdate(context)
                }
            }

            AlarmScheduler.ACTION_TRIGGER_BREAK_END -> {
                if (helper.isStrictLocked()) {
                    NotificationController.enterStrictFocus(context)
                    notifyTimerUpdate(context)
                }
                startRingingService(context, intent, isBreakEnd = true)
            }

            AlarmScheduler.ACTION_TRIGGER_SESSION_END -> {
                NotificationController.restorePreviousFilter(context)
                try {
                    ContextCompat.startForegroundService(
                        context,
                        Intent(context, TimerService::class.java).apply {
                            this.action = TimerService.ACTION_COMPLETE_SESSION
                        }
                    )
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun startRingingService(context: Context, source: Intent, isBreakEnd: Boolean) {
        val svcIntent = Intent(context, AlarmRingingService::class.java).apply {
            action = AlarmRingingService.ACTION_START
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, source.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID) ?: "break")
            putExtra(AlarmScheduler.EXTRA_IS_BREAK_END, isBreakEnd)
            putExtra(
                AlarmScheduler.EXTRA_LABEL,
                source.getStringExtra(AlarmScheduler.EXTRA_LABEL)
                    ?: if (isBreakEnd) "Break Over — Back to Focus" else "Focus Alarm"
            )
            putExtra(AlarmScheduler.EXTRA_RINGTONE_URI, source.getStringExtra(AlarmScheduler.EXTRA_RINGTONE_URI))
            putExtra(
                AlarmScheduler.EXTRA_VIBRATION_PATTERN,
                source.getStringExtra(AlarmScheduler.EXTRA_VIBRATION_PATTERN) ?: VibrationPattern.PULSE.name
            )
            putExtra(
                AlarmScheduler.EXTRA_GRADUAL_FADE_IN,
                source.getBooleanExtra(AlarmScheduler.EXTRA_GRADUAL_FADE_IN, true)
            )
            putExtra(
                AlarmScheduler.EXTRA_VOICE_ENABLED,
                source.getBooleanExtra(AlarmScheduler.EXTRA_VOICE_ENABLED, isBreakEnd)
            )
            putExtra(
                AlarmScheduler.EXTRA_VOICE_PHRASE,
                source.getStringExtra(AlarmScheduler.EXTRA_VOICE_PHRASE)
                    ?: if (isBreakEnd) "Your break is over. Returning to strict focus mode." else "Time to start your focus session."
            )
            putExtra(
                AlarmScheduler.EXTRA_SNOOZE_ENABLED,
                source.getBooleanExtra(AlarmScheduler.EXTRA_SNOOZE_ENABLED, !isBreakEnd)
            )
            putExtra(
                AlarmScheduler.EXTRA_SNOOZE_MINUTES,
                source.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 5)
            )
            putExtra(
                AlarmScheduler.EXTRA_START_FOCUS_AFTER,
                source.getBooleanExtra(AlarmScheduler.EXTRA_START_FOCUS_AFTER, false)
            )
            putExtra(
                AlarmScheduler.EXTRA_FOCUS_DURATION,
                source.getIntExtra(AlarmScheduler.EXTRA_FOCUS_DURATION, 60)
            )
            putExtra(
                AlarmScheduler.EXTRA_FOCUS_STRICT,
                source.getBooleanExtra(AlarmScheduler.EXTRA_FOCUS_STRICT, true)
            )
        }
        try {
            ContextCompat.startForegroundService(context, svcIntent)
        } catch (_: Exception) {
        }
    }

    private fun notifyTimerUpdate(context: Context) {
        val intent = Intent(TimerService.ACTION_TIMER_UPDATE).apply {
            putExtra("break_transition", true)
            setPackage(context.packageName)
        }
        context.sendBroadcast(intent)
    }
}
