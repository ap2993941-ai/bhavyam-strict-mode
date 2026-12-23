package com.disciplinedminds.timer.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.disciplinedminds.alarm.AlarmScheduler
import com.disciplinedminds.applist.service.AppBlockService
import com.disciplinedminds.focus.NotificationController
import com.disciplinedminds.pref.PreferenceDataHelper
import com.disciplinedminds.timer.service.TimerService
import com.disciplinedminds.ui.schedule.ScheduleAlarms

/**
 * Restores active Strict Mode sessions, break alarms, user alarms, and schedules
 * after device reboot or app update.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return

        val helper = PreferenceDataHelper.getInstance(context)
        ScheduleAlarms.rescheduleAll(context)
        AlarmScheduler.rescheduleAllUserAlarms(context)

        if (helper.isTimerActive()) {
            val remainingTime = helper.getRemainingTimerTime()
            if (remainingTime > 0) {
                val endMillis = helper.getTimerStartTime() + helper.getTimerDuration() * 60_000L
                AlarmScheduler.scheduleBreakAndSessionAlarms(
                    context = context,
                    windows = helper.getBreakWindows(),
                    sessionEndMillis = endMillis,
                    settings = helper.getBreakAlarmSettings()
                )
                try {
                    context.startForegroundService(Intent(context, TimerService::class.java))
                } catch (_: IllegalStateException) {
                }
                try {
                    context.startForegroundService(Intent(context, AppBlockService::class.java))
                } catch (_: IllegalStateException) {
                }
            } else {
                NotificationController.restorePreviousFilter(context)
                AlarmScheduler.cancelBreakAndSessionAlarms(context)
                helper.setTimerActive(false)
                helper.setTimerBlockingEnabled(false)
                helper.setStrictSession(false)
                helper.clearBreakWindows()
            }
        } else {
            NotificationController.restorePreviousFilter(context)
            helper.setStrictSession(false)
        }

        if (helper.isStudyMode()) {
            try {
                context.startForegroundService(Intent(context, AppBlockService::class.java))
            } catch (_: IllegalStateException) {
            }
        }
    }
}
