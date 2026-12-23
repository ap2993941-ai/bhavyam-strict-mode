package com.disciplinedminds.ui.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.disciplinedminds.timer.service.TimerService
import java.text.SimpleDateFormat
import java.util.*

class ScheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != ACTION_START_TIMER && action != ACTION_STOP_TIMER) return

        // Alarms are one-shot, so queue the next occurrence
        ScheduleAlarms.rescheduleAll(context)

        when (action) {
            ACTION_START_TIMER -> {
                val startTime = intent.getStringExtra("start_time") ?: ""
                val endTime = intent.getStringExtra("end_time") ?: ""

                // Calculate duration in minutes
                val duration = calculateDuration(startTime, endTime)

                if (duration > 0) {
                    val timerIntent = Intent(context, TimerService::class.java).apply {
                        this.action = TimerService.ACTION_START_TIMER
                        putExtra(TimerService.EXTRA_TIMER_DURATION, duration)
                    }
                    try {
                        ContextCompat.startForegroundService(context, timerIntent)
                    } catch (e: IllegalStateException) {
                        e.printStackTrace() // background start not allowed
                    }
                }
            }
            ACTION_STOP_TIMER -> {
                val timerIntent = Intent(context, TimerService::class.java).apply {
                    this.action = TimerService.ACTION_STOP_TIMER
                }
                try {
                    context.startService(timerIntent)
                } catch (e: IllegalStateException) {
                    e.printStackTrace() // no session running
                }
            }
        }
    }

    companion object {
        const val ACTION_START_TIMER = "com.disciplinedminds.ACTION_START_SCHEDULED_TIMER"
        const val ACTION_STOP_TIMER = "com.disciplinedminds.ACTION_STOP_SCHEDULED_TIMER"

        internal fun calculateDuration(startTime: String, endTime: String): Int {
            try {
                val format = SimpleDateFormat("HH:mm", Locale.US)
                format.isLenient = false
                val start = format.parse(startTime)
                val end = format.parse(endTime)

                if (start != null && end != null) {
                    var diff = end.time - start.time

                    // If end time is before start time, it's the next day
                    if (diff < 0) {
                        diff += 24 * 60 * 60 * 1000
                    }

                    return (diff / (60 * 1000)).toInt()
                }
            } catch (_: Exception) {
                return 0
            }
            return 0
        }
    }
}
