package com.disciplinedminds.timer.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.disciplinedminds.applist.service.AppBlockService
import com.disciplinedminds.pref.PreferenceDataHelper
import com.disciplinedminds.timer.service.TimerService
import com.disciplinedminds.ui.schedule.ScheduleAlarms

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val helper = PreferenceDataHelper.getInstance(context)
            ScheduleAlarms.rescheduleAll(context)
            if (helper.isTimerActive()) {
                val remainingTime = helper.getRemainingTimerTime()
                if (remainingTime > 0) {
                    // No action = resume the saved session, lock included
                    try {
                        context.startForegroundService(Intent(context, TimerService::class.java))
                    } catch (_: IllegalStateException) {
                    }
                    try {
                        context.startForegroundService(Intent(context, AppBlockService::class.java))
                    } catch (_: IllegalStateException) {
                    }
                } else {
                    helper.setTimerActive(false)
                    helper.setTimerBlockingEnabled(false)
                    helper.setStrictSession(false)
                }
            } else {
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
}
