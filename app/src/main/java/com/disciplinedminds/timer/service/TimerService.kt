package com.disciplinedminds.timer.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.disciplinedminds.MainActivity
import com.disciplinedminds.R
import com.disciplinedminds.alarm.AlarmScheduler
import com.disciplinedminds.focus.BreakScheduleCalculator
import com.disciplinedminds.focus.NotificationController
import com.disciplinedminds.pref.PreferenceDataHelper
import java.util.Locale
import java.util.Timer
import java.util.TimerTask
import kotlin.math.max

/**
 * Foreground service driving focus countdown sessions, Strict Mode enforcement,
 * automatic 3h-10h break windows, break-end exact alarms, DND restoration, and session stats.
 *
 * Note: "+15 min" extension is intentionally removed. Strict Mode sessions have NO cancel/pause bypass.
 */
class TimerService : Service() {

    private lateinit var notificationManager: NotificationManager
    private val handler = Handler(Looper.getMainLooper())
    private var timer: Timer? = null
    private lateinit var preferenceDataHelper: PreferenceDataHelper
    private var lastWasInBreak = false

    private val channelId = "timer-service-channel"
    private val channelName = "Focus Session"
    private val notificationId = 10125

    override fun onCreate() {
        super.onCreate()
        preferenceDataHelper = PreferenceDataHelper.getInstance(applicationContext)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            null -> {
                if (preferenceDataHelper.getRemainingTimerTime() > 0) {
                    lastWasInBreak = preferenceDataHelper.isInBreak()
                    startForegroundNotification()
                    if (preferenceDataHelper.isStrictLocked() && !lastWasInBreak) {
                        NotificationController.enterStrictFocus(this)
                    }
                    startTimerCountdown()
                } else {
                    if (preferenceDataHelper.isTimerActive()) {
                        timerExpired()
                    } else {
                        stopSelf()
                    }
                }
            }
            ACTION_START_TIMER -> {
                val duration = intent.getIntExtra(EXTRA_TIMER_DURATION, 60)
                    .coerceIn(
                        BreakScheduleCalculator.MIN_SESSION_MINUTES,
                        BreakScheduleCalculator.MAX_SESSION_MINUTES
                    )
                val useStrict = intent.getBooleanExtra(
                    EXTRA_STRICT_MODE,
                    preferenceDataHelper.isStrictModeEnabled()
                )
                startTimer(duration, useStrict)
            }
            ACTION_STOP_TIMER -> stopTimer()
            ACTION_COMPLETE_SESSION -> timerExpired()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startTimer(durationMinutes: Int, useStrict: Boolean) {
        // Strict Mode cannot be replaced or bypassed while active
        if (preferenceDataHelper.isStrictLocked()) {
            startForegroundNotification()
            startTimerCountdown()
            return
        }

        val startTime = System.currentTimeMillis()
        val endTime = startTime + durationMinutes * 60_000L
        preferenceDataHelper.setTimerDuration(durationMinutes)
        preferenceDataHelper.setTimerStartTime(startTime)
        preferenceDataHelper.setTimerActive(true)
        preferenceDataHelper.setTimerBlockingEnabled(true)
        preferenceDataHelper.setStrictModeEnabled(useStrict)
        preferenceDataHelper.setStrictSession(useStrict)

        val breakWindows = BreakScheduleCalculator.buildWindows(
            sessionStartMillis = startTime,
            totalMinutes = durationMinutes,
            isStrictMode = useStrict
        )
        preferenceDataHelper.setBreakWindows(breakWindows)
        lastWasInBreak = false

        // Schedule break transitions, break-end alarms, and session-end backup alarm
        AlarmScheduler.scheduleBreakAndSessionAlarms(
            context = this,
            windows = breakWindows,
            sessionEndMillis = endTime,
            settings = preferenceDataHelper.getBreakAlarmSettings()
        )

        if (useStrict) {
            NotificationController.enterStrictFocus(this)
        }

        try {
            startForegroundService(Intent(this, com.disciplinedminds.applist.service.AppBlockService::class.java))
        } catch (_: Exception) {
        }

        broadcastUpdate("timer_started")
        startForegroundNotification()
        startTimerCountdown()
    }

    private fun stopTimer() {
        // Strict Mode sessions have NO cancel/pause bypass until timer ends
        if (preferenceDataHelper.isStrictLocked()) return
        timer?.cancel()
        timer = null
        AlarmScheduler.cancelBreakAndSessionAlarms(this)
        NotificationController.restorePreviousFilter(this)
        com.disciplinedminds.reels.BreakGate.clear(this)
        preferenceDataHelper.setTimerActive(false)
        preferenceDataHelper.setTimerBlockingEnabled(false)
        preferenceDataHelper.setStrictSession(false)
        preferenceDataHelper.clearBreakWindows()
        lastWasInBreak = false
        broadcastUpdate("timer_stopped")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startTimerCountdown() {
        timer?.cancel()
        timer = Timer()
        timer?.schedule(object : TimerTask() {
            override fun run() {
                val now = System.currentTimeMillis()
                val remainingTime = preferenceDataHelper.getRemainingTimerTime(now)
                if (remainingTime <= 0) {
                    handler.post { timerExpired() }
                    cancel()
                    return
                }

                // Track automatic break transitions for 3h-10h Strict sessions
                val activeBreak = preferenceDataHelper.getActiveBreak(now)
                val inBreak = activeBreak != null
                if (inBreak != lastWasInBreak) {
                    lastWasInBreak = inBreak
                    if (inBreak && activeBreak != null) {
                        NotificationController.pauseForBreak(this@TimerService)
                        com.disciplinedminds.reels.BreakGate.pauseUntil(this@TimerService, activeBreak.endMillis)
                    } else {
                        com.disciplinedminds.reels.BreakGate.clear(this@TimerService)
                        val completed = BreakScheduleCalculator.completedBreaksCount(
                            preferenceDataHelper.getBreakWindows(),
                            now
                        )
                        preferenceDataHelper.setLastCompletedBreakCount(completed)
                        if (preferenceDataHelper.isStrictLocked(now)) {
                            NotificationController.enterStrictFocus(this@TimerService)
                        }
                    }
                    handler.post { broadcastUpdate("break_transition") }
                }

                handler.post {
                    updateNotification()
                    broadcastUpdate("remaining_time", remainingTime)
                }
            }
        }, 0, 1000)
    }

    private fun timerExpired() {
        if (!preferenceDataHelper.isTimerActive() && preferenceDataHelper.getRemainingTimerTime() <= 0L) {
            NotificationController.restorePreviousFilter(this)
            com.disciplinedminds.reels.BreakGate.clear(this)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        timer?.cancel()
        timer = null

        val wasStrict = preferenceDataHelper.isStrictLocked(preferenceDataHelper.getTimerStartTime() + 1_000L) ||
            preferenceDataHelper.isStrictModeEnabled()
        val startTime = preferenceDataHelper.getTimerStartTime()
        val duration = preferenceDataHelper.getTimerDuration()
        val breakWindows = preferenceDataHelper.getBreakWindows()
        val scheduledBreaks = breakWindows.size
        val completedBreaks = if (scheduledBreaks > 0) scheduledBreaks else 0

        preferenceDataHelper.recordCompletedSession(
            startTimeMillis = startTime,
            durationMinutes = duration,
            wasStrict = wasStrict,
            scheduledBreaks = scheduledBreaks,
            completedBreaks = completedBreaks
        )

        AlarmScheduler.cancelBreakAndSessionAlarms(this)
        NotificationController.restorePreviousFilter(this)
        com.disciplinedminds.reels.BreakGate.clear(this)
        preferenceDataHelper.setTimerActive(false)
        preferenceDataHelper.setTimerBlockingEnabled(false)
        preferenceDataHelper.setStrictSession(false)
        preferenceDataHelper.clearBreakWindows()
        lastWasInBreak = false

        notificationManager.notify(notificationId + 1, createCompletionNotification())
        broadcastUpdate("timer_completed")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun broadcastUpdate(event: String, remaining: Long? = null) {
        val intent = Intent(ACTION_TIMER_UPDATE).apply {
            when (event) {
                "timer_started" -> putExtra("timer_started", true)
                "timer_stopped" -> putExtra("timer_stopped", true)
                "timer_completed" -> putExtra("timer_completed", true)
                "break_transition" -> putExtra("break_transition", true)
                "remaining_time" -> putExtra("remaining_time", remaining ?: 0L)
            }
            setPackage(packageName)
        }
        sendBroadcast(intent)
    }

    private fun startForegroundNotification() {
        startForeground(notificationId, createTimerNotification())
    }

    private fun updateNotification() {
        notificationManager.notify(notificationId, createTimerNotification())
    }

    private fun createTimerNotification(): Notification {
        val now = System.currentTimeMillis()
        val activeBreak = preferenceDataHelper.getActiveBreak(now)
        val remainingTime = if (activeBreak != null) {
            (activeBreak.endMillis - now).coerceAtLeast(0L)
        } else {
            preferenceDataHelper.getRemainingTimerTime(now)
        }
        val totalSeconds = max(0L, remainingTime / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        val timeText = if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }

        val contentIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            this,
            0,
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, channelId)
            .setContentTitle(
                if (activeBreak != null) getString(R.string.focus_break_active)
                else getString(R.string.focus_timer_running)
            )
            .setContentText(
                if (activeBreak != null) getString(R.string.focus_break_message, timeText)
                else getString(R.string.time_remaining_format, timeText)
            )
            .setSmallIcon(R.drawable.ic_timer)
            .setContentIntent(contentPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)

        // Only allow Stop action for non-strict sessions; NO +15 min action anywhere
        if (!preferenceDataHelper.isStrictLocked(now)) {
            val stopIntent = Intent(this, TimerService::class.java).apply { action = ACTION_STOP_TIMER }
            val stopPi = PendingIntent.getService(this, 1, stopIntent, PendingIntent.FLAG_IMMUTABLE)
            builder.addAction(R.drawable.ic_close, getString(R.string.stop), stopPi)
        }
        return builder.build()
    }

    private fun createCompletionNotification(): Notification {
        val contentIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            this,
            0,
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle(getString(R.string.focus_session_complete_title))
            .setContentText(getString(R.string.focus_session_complete_message))
            .setSmallIcon(R.drawable.ic_check_circle)
            .setContentIntent(contentPi)
            .setAutoCancel(true)
            .build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_LOW).apply {
            lightColor = Color.parseColor("#0EA5E9")
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        notificationManager.createNotificationChannel(channel)
    }

    companion object {
        const val ACTION_TIMER_UPDATE = "com.disciplined.minds.TIMER_UPDATE"
        const val ACTION_START_TIMER = "com.disciplined.minds.timer.START_TIMER"
        const val ACTION_STOP_TIMER = "com.disciplined.minds.timer.STOP_TIMER"
        const val ACTION_COMPLETE_SESSION = "com.disciplined.minds.timer.COMPLETE_SESSION"
        const val EXTRA_TIMER_DURATION = "timer_duration"
        const val EXTRA_STRICT_MODE = "extra_strict_mode"
    }
}
