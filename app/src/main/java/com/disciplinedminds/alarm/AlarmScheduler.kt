package com.disciplinedminds.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.disciplinedminds.focus.BreakWindow
import com.disciplinedminds.pref.PreferenceDataHelper
import java.util.Calendar

/**
 * Exact alarm scheduler for user alarms, snoozes, and Strict Mode break transitions.
 */
object AlarmScheduler {

    const val ACTION_TRIGGER_ALARM = "com.bhavyam.studyfocus.ACTION_TRIGGER_ALARM"
    const val ACTION_TRIGGER_BREAK_START = "com.bhavyam.studyfocus.ACTION_TRIGGER_BREAK_START"
    const val ACTION_TRIGGER_BREAK_END = "com.bhavyam.studyfocus.ACTION_TRIGGER_BREAK_END"
    const val ACTION_TRIGGER_SESSION_END = "com.bhavyam.studyfocus.ACTION_TRIGGER_SESSION_END"

    const val EXTRA_ALARM_ID = "extra_alarm_id"
    const val EXTRA_IS_BREAK_END = "extra_is_break_end"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    const val EXTRA_BREAK_INDEX = "extra_break_index"
    const val EXTRA_LABEL = "extra_label"
    const val EXTRA_RINGTONE_URI = "extra_ringtone_uri"
    const val EXTRA_VIBRATION_PATTERN = "extra_vibration_pattern"
    const val EXTRA_GRADUAL_FADE_IN = "extra_gradual_fade_in"
    const val EXTRA_VOICE_ENABLED = "extra_voice_enabled"
    const val EXTRA_VOICE_PHRASE = "extra_voice_phrase"
    const val EXTRA_SNOOZE_ENABLED = "extra_snooze_enabled"
    const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    const val EXTRA_START_FOCUS_AFTER = "extra_start_focus_after"
    const val EXTRA_FOCUS_DURATION = "extra_focus_duration"
    const val EXTRA_FOCUS_STRICT = "extra_focus_strict"

    private const val MAX_TRACKED_BREAKS = 12

    fun rescheduleAllUserAlarms(context: Context) {
        val helper = PreferenceDataHelper.getInstance(context)
        helper.getAlarms().filter { it.isEnabled }.forEach { scheduleAlarm(context, it) }
    }

    fun scheduleAlarm(context: Context, alarm: FocusAlarm) {
        cancelAlarm(context, alarm.id)
        if (!alarm.isEnabled) return

        val triggerMillis = nextAlarmMillis(alarm)
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_ALARM
            putExtra(EXTRA_ALARM_ID, alarm.id)
            putExtra(EXTRA_LABEL, alarm.label)
            putExtra(EXTRA_RINGTONE_URI, alarm.ringtoneUri)
            putExtra(EXTRA_VIBRATION_PATTERN, alarm.vibrationPattern.name)
            putExtra(EXTRA_GRADUAL_FADE_IN, alarm.gradualFadeIn)
            putExtra(EXTRA_VOICE_ENABLED, alarm.voiceEnabled)
            putExtra(EXTRA_VOICE_PHRASE, alarm.voicePhrase)
            putExtra(EXTRA_SNOOZE_ENABLED, alarm.snoozeEnabled)
            putExtra(EXTRA_SNOOZE_MINUTES, alarm.snoozeMinutes)
            putExtra(EXTRA_START_FOCUS_AFTER, alarm.startFocusAfterAlarm)
            putExtra(EXTRA_FOCUS_DURATION, alarm.focusDurationMinutes)
            putExtra(EXTRA_FOCUS_STRICT, alarm.focusStrictMode)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            alarm.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setExact(context, triggerMillis, pi)
    }

    fun cancelAlarm(context: Context, alarmId: String) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_ALARM
        }
        val pi = PendingIntent.getBroadcast(
            context,
            alarmId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        manager.cancel(pi)
    }

    fun scheduleSnooze(
        context: Context,
        alarmId: String,
        label: String,
        snoozeMinutes: Int,
        ringtoneUri: String?,
        vibrationPatternName: String,
        gradualFadeIn: Boolean,
        voiceEnabled: Boolean,
        voicePhrase: String,
        startFocusAfter: Boolean,
        focusDuration: Int,
        focusStrict: Boolean
    ) {
        val triggerMillis = System.currentTimeMillis() + snoozeMinutes.coerceIn(1, 60) * 60_000L
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_ALARM
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_IS_SNOOZE, true)
            putExtra(EXTRA_LABEL, label)
            putExtra(EXTRA_RINGTONE_URI, ringtoneUri)
            putExtra(EXTRA_VIBRATION_PATTERN, vibrationPatternName)
            putExtra(EXTRA_GRADUAL_FADE_IN, gradualFadeIn)
            putExtra(EXTRA_VOICE_ENABLED, voiceEnabled)
            putExtra(EXTRA_VOICE_PHRASE, voicePhrase)
            putExtra(EXTRA_SNOOZE_ENABLED, true)
            putExtra(EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            putExtra(EXTRA_START_FOCUS_AFTER, startFocusAfter)
            putExtra(EXTRA_FOCUS_DURATION, focusDuration)
            putExtra(EXTRA_FOCUS_STRICT, focusStrict)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            "snooze_$alarmId".hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setExact(context, triggerMillis, pi)
    }

    fun scheduleBreakAndSessionAlarms(
        context: Context,
        windows: List<BreakWindow>,
        sessionEndMillis: Long,
        settings: BreakAlarmSettings
    ) {
        cancelBreakAndSessionAlarms(context)
        val now = System.currentTimeMillis()
        windows.forEach { w ->
            if (w.startMillis > now) {
                val startIntent = Intent(context, AlarmReceiver::class.java).apply {
                    action = ACTION_TRIGGER_BREAK_START
                    putExtra(EXTRA_BREAK_INDEX, w.index)
                }
                setExact(
                    context,
                    w.startMillis,
                    PendingIntent.getBroadcast(
                        context,
                        "break_start_${w.index}".hashCode(),
                        startIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
            }
            if (w.endMillis > now) {
                val endIntent = Intent(context, AlarmReceiver::class.java).apply {
                    action = ACTION_TRIGGER_BREAK_END
                    putExtra(EXTRA_IS_BREAK_END, true)
                    putExtra(EXTRA_BREAK_INDEX, w.index)
                    putExtra(EXTRA_LABEL, "Break Over — Back to Focus")
                    putExtra(EXTRA_RINGTONE_URI, settings.ringtoneUri)
                    putExtra(EXTRA_VIBRATION_PATTERN, settings.vibrationPattern.name)
                    putExtra(EXTRA_GRADUAL_FADE_IN, settings.gradualFadeIn)
                    putExtra(EXTRA_VOICE_ENABLED, settings.voiceEnabled)
                    putExtra(EXTRA_VOICE_PHRASE, settings.voicePhrase)
                    putExtra(EXTRA_SNOOZE_ENABLED, false)
                }
                setExact(
                    context,
                    w.endMillis,
                    PendingIntent.getBroadcast(
                        context,
                        "break_end_${w.index}".hashCode(),
                        endIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
            }
        }
        if (sessionEndMillis > now) {
            val endSessionIntent = Intent(context, AlarmReceiver::class.java).apply {
                action = ACTION_TRIGGER_SESSION_END
            }
            setExact(
                context,
                sessionEndMillis,
                PendingIntent.getBroadcast(
                    context,
                    "session_end_alarm".hashCode(),
                    endSessionIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        }
    }

    fun cancelBreakAndSessionAlarms(context: Context) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        for (index in 0 until MAX_TRACKED_BREAKS) {
            val sIntent = Intent(context, AlarmReceiver::class.java).apply { action = ACTION_TRIGGER_BREAK_START }
            manager.cancel(
                PendingIntent.getBroadcast(
                    context,
                    "break_start_$index".hashCode(),
                    sIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            val eIntent = Intent(context, AlarmReceiver::class.java).apply { action = ACTION_TRIGGER_BREAK_END }
            manager.cancel(
                PendingIntent.getBroadcast(
                    context,
                    "break_end_$index".hashCode(),
                    eIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        }
        val sessionIntent = Intent(context, AlarmReceiver::class.java).apply { action = ACTION_TRIGGER_SESSION_END }
        manager.cancel(
            PendingIntent.getBroadcast(
                context,
                "session_end_alarm".hashCode(),
                sessionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
    }

    internal fun nextAlarmMillis(alarm: FocusAlarm, nowMillis: Long = System.currentTimeMillis()): Long {
        val base = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, alarm.hour.coerceIn(0, 23))
            set(Calendar.MINUTE, alarm.minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (alarm.repeatDays.isEmpty()) {
            if (base.timeInMillis <= nowMillis + 5_000L) {
                base.add(Calendar.DAY_OF_YEAR, 1)
            }
            return base.timeInMillis
        }

        var earliest = Long.MAX_VALUE
        alarm.repeatDays.filter { it in 1..7 }.forEach { day ->
            val candidate = base.clone() as Calendar
            val targetCalDay = if (day == 7) Calendar.SUNDAY else day + 1
            var delta = (targetCalDay - candidate.get(Calendar.DAY_OF_WEEK) + 7) % 7
            if (delta == 0 && candidate.timeInMillis <= nowMillis + 5_000L) delta = 7
            candidate.add(Calendar.DAY_OF_YEAR, delta)
            if (candidate.timeInMillis < earliest) {
                earliest = candidate.timeInMillis
            }
        }
        return if (earliest == Long.MAX_VALUE) {
            base.add(Calendar.DAY_OF_YEAR, 1)
            base.timeInMillis
        } else {
            earliest
        }
    }

    private fun setExact(context: Context, triggerMillis: Long, operation: PendingIntent) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, operation)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, operation)
            }
        } catch (_: SecurityException) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, operation)
        }
    }
}
