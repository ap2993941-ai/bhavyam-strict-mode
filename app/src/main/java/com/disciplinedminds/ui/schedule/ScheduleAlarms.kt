package com.disciplinedminds.ui.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.Calendar

/** Schedule alarms, usable from the ViewModel and from receivers. */
object ScheduleAlarms {

    fun rescheduleAll(context: Context) {
        val json = context.getSharedPreferences("schedules", Context.MODE_PRIVATE)
            .getString("schedule_list", null) ?: return
        val schedules: List<Schedule> = try {
            val type = object : TypeToken<List<Schedule>>() {}.type
            Gson().fromJson<List<Schedule>>(json, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
        schedules.filter { it.isEnabled }.forEach { schedule(context, it) }
    }

    fun schedule(context: Context, schedule: Schedule) {
        schedule.daysOfWeek.forEach { day ->
            val startTime = nextOccurrence(schedule.startTime, day) ?: return@forEach
            val endTime = nextOccurrence(schedule.endTime, day) ?: return@forEach
            val start = intent(context, ScheduleReceiver.ACTION_START_TIMER).apply {
                putExtra("schedule_id", schedule.id)
                putExtra("schedule_name", schedule.name)
                putExtra("start_time", schedule.startTime)
                putExtra("end_time", schedule.endTime)
            }
            set(context, startTime,
                pending(context, "${schedule.id}_${day}_start", start))
            set(context, endTime,
                pending(context, "${schedule.id}_${day}_end",
                    intent(context, ScheduleReceiver.ACTION_STOP_TIMER)))
        }
    }

    fun cancel(context: Context, scheduleId: String) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        for (day in 1..7) {
            // The action must match the one used to schedule, or cancel does nothing
            manager.cancel(pending(context, "${scheduleId}_${day}_start",
                intent(context, ScheduleReceiver.ACTION_START_TIMER)))
            manager.cancel(pending(context, "${scheduleId}_${day}_end",
                intent(context, ScheduleReceiver.ACTION_STOP_TIMER)))
        }
    }

    private fun intent(context: Context, action: String) =
        Intent(context, ScheduleReceiver::class.java).setAction(action)

    private fun pending(context: Context, key: String, intent: Intent) =
        PendingIntent.getBroadcast(
            context, key.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun set(context: Context, time: Calendar, operation: PendingIntent) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time.timeInMillis, operation)
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time.timeInMillis, operation)
        }
    }

    /** dayOfWeek: 1 = Monday ... 7 = Sunday */
    internal fun nextOccurrence(time: String, dayOfWeek: Int, nowMillis: Long = System.currentTimeMillis()): Calendar? {
        if (dayOfWeek !in 1..7) return null
        val parts = time.split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull()?.takeIf { it in 0..23 } ?: return null
        val minute = parts[1].toIntOrNull()?.takeIf { it in 0..59 } ?: return null
        val calendar = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val target = if (dayOfWeek == 7) Calendar.SUNDAY else dayOfWeek + 1
        var days = (target - calendar.get(Calendar.DAY_OF_WEEK) + 7) % 7
        if (days == 0 && calendar.timeInMillis <= nowMillis + 5_000L) days = 7
        calendar.add(Calendar.DAY_OF_YEAR, days)
        return calendar
    }
}
