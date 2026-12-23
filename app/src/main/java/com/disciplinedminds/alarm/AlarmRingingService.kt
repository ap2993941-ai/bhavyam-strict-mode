package com.disciplinedminds.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.core.app.NotificationCompat
import com.disciplinedminds.MainActivity
import com.disciplinedminds.R
import java.util.Locale

/**
 * Foreground service that plays custom alarm ringtones with optional gradual volume fade-in,
 * vibration patterns, TTS voice readout, snooze, and optional "Start Focus After Alarm".
 */
class AlarmRingingService : Service(), TextToSpeech.OnInitListener {

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private val handler = Handler(Looper.getMainLooper())

    private var currentAlarmId = "alarm"
    private var currentLabel = "Focus Alarm"
    private var currentIsBreakEnd = false
    private var currentRingtoneUri: String? = null
    private var currentVibrationName = VibrationPattern.PULSE.name
    private var currentGradualFadeIn = true
    private var currentVoiceEnabled = false
    private var currentVoicePhrase = ""
    private var currentSnoozeEnabled = true
    private var currentSnoozeMinutes = 5
    private var currentStartFocusAfter = false
    private var currentFocusDuration = 60
    private var currentFocusStrict = true

    private var fadeStep = 0
    private val fadeRunnable = object : Runnable {
        override fun run() {
            fadeStep++
            val volume = (0.1f + fadeStep * 0.06f).coerceAtMost(1.0f)
            try {
                mediaPlayer?.setVolume(volume, volume)
            } catch (_: Exception) {
            }
            if (volume < 1.0f) {
                handler.postDelayed(this, 2_000L)
            }
        }
    }

    private val voiceRepeatRunnable = object : Runnable {
        override fun run() {
            speakIfReady()
            handler.postDelayed(this, 14_000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                currentAlarmId = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID) ?: "alarm"
                currentIsBreakEnd = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_BREAK_END, false)
                currentLabel = intent.getStringExtra(AlarmScheduler.EXTRA_LABEL) ?: "Focus Alarm"
                currentRingtoneUri = intent.getStringExtra(AlarmScheduler.EXTRA_RINGTONE_URI)
                currentVibrationName = intent.getStringExtra(AlarmScheduler.EXTRA_VIBRATION_PATTERN) ?: VibrationPattern.PULSE.name
                currentGradualFadeIn = intent.getBooleanExtra(AlarmScheduler.EXTRA_GRADUAL_FADE_IN, true)
                currentVoiceEnabled = intent.getBooleanExtra(AlarmScheduler.EXTRA_VOICE_ENABLED, false)
                currentVoicePhrase = intent.getStringExtra(AlarmScheduler.EXTRA_VOICE_PHRASE) ?: currentLabel
                currentSnoozeEnabled = intent.getBooleanExtra(AlarmScheduler.EXTRA_SNOOZE_ENABLED, !currentIsBreakEnd)
                currentSnoozeMinutes = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 5)
                currentStartFocusAfter = intent.getBooleanExtra(AlarmScheduler.EXTRA_START_FOCUS_AFTER, false)
                currentFocusDuration = intent.getIntExtra(AlarmScheduler.EXTRA_FOCUS_DURATION, 60)
                currentFocusStrict = intent.getBooleanExtra(AlarmScheduler.EXTRA_FOCUS_STRICT, true)

                startForeground(NOTIFICATION_ID, buildNotification())
                launchFullScreenActivity()
                startRingtone()
                startVibration()
                if (currentVoiceEnabled) {
                    tts = TextToSpeech(this, this)
                }
            }

            ACTION_DISMISS -> {
                val launchFocus = currentStartFocusAfter && !currentIsBreakEnd
                val duration = currentFocusDuration
                val strict = currentFocusStrict
                stopAll()
                if (launchFocus) {
                    val mainIntent = Intent(this, MainActivity::class.java).apply {
                        this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(EXTRA_LAUNCH_FOCUS_DURATION, duration)
                        putExtra(EXTRA_LAUNCH_FOCUS_STRICT, strict)
                    }
                    startActivity(mainIntent)
                }
                stopSelf()
            }

            ACTION_SNOOZE -> {
                if (currentSnoozeEnabled && !currentIsBreakEnd) {
                    AlarmScheduler.scheduleSnooze(
                        context = this,
                        alarmId = currentAlarmId,
                        label = currentLabel,
                        snoozeMinutes = currentSnoozeMinutes,
                        ringtoneUri = currentRingtoneUri,
                        vibrationPatternName = currentVibrationName,
                        gradualFadeIn = currentGradualFadeIn,
                        voiceEnabled = currentVoiceEnabled,
                        voicePhrase = currentVoicePhrase,
                        startFocusAfter = currentStartFocusAfter,
                        focusDuration = currentFocusDuration,
                        focusStrict = currentFocusStrict
                    )
                }
                stopAll()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.getDefault()
            ttsReady = true
            handler.postDelayed(voiceRepeatRunnable, 1_500L)
        }
    }

    private fun speakIfReady() {
        if (!ttsReady || !currentVoiceEnabled) return
        try {
            val text = currentVoicePhrase.ifBlank { currentLabel }
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "alarm_voice")
        } catch (_: Exception) {
        }
    }

    private fun startRingtone() {
        stopMedia()
        val uri: Uri = currentRingtoneUri
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return

        try {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(applicationContext, uri)
                isLooping = true
                val initialVol = if (currentGradualFadeIn) 0.1f else 1.0f
                setVolume(initialVol, initialVol)
                prepare()
                start()
            }
            if (currentGradualFadeIn) {
                fadeStep = 0
                handler.postDelayed(fadeRunnable, 2_000L)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Custom ringtone failed, falling back to default alarm", e)
            try {
                val fallback = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                if (fallback != null && fallback != uri) {
                    mediaPlayer = MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ALARM)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        )
                        setDataSource(applicationContext, fallback)
                        isLooping = true
                        prepare()
                        start()
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun startVibration() {
        val pattern = runCatching { VibrationPattern.valueOf(currentVibrationName) }
            .getOrDefault(VibrationPattern.PULSE)
        if (pattern == VibrationPattern.NONE || pattern.timings.isEmpty()) return

        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        try {
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern.timings, 0))
        } catch (_: Exception) {
        }
    }

    private fun buildNotification(): Notification {
        val fullScreenIntent = Intent(this, AlarmRingingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(AlarmScheduler.EXTRA_LABEL, currentLabel)
            putExtra(AlarmScheduler.EXTRA_IS_BREAK_END, currentIsBreakEnd)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_ENABLED, currentSnoozeEnabled)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, currentSnoozeMinutes)
            putExtra(AlarmScheduler.EXTRA_START_FOCUS_AFTER, currentStartFocusAfter)
            putExtra(AlarmScheduler.EXTRA_FOCUS_DURATION, currentFocusDuration)
        }
        val fullScreenPi = PendingIntent.getActivity(
            this,
            0,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissPi = PendingIntent.getService(
            this,
            1,
            Intent(this, AlarmRingingService::class.java).apply { action = ACTION_DISMISS },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_schedule)
            .setContentTitle(if (currentIsBreakEnd) getString(R.string.alarm_break_over_title) else currentLabel)
            .setContentText(
                if (currentIsBreakEnd) getString(R.string.alarm_break_over_body)
                else if (currentStartFocusAfter) "Dismiss to start ${currentFocusDuration}m focus session"
                else "Tap to dismiss alarm"
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setFullScreenIntent(fullScreenPi, true)
            .setContentIntent(fullScreenPi)
            .addAction(R.drawable.ic_close, getString(R.string.alarm_dismiss), dismissPi)

        if (currentSnoozeEnabled && !currentIsBreakEnd) {
            val snoozePi = PendingIntent.getService(
                this,
                2,
                Intent(this, AlarmRingingService::class.java).apply { action = ACTION_SNOOZE },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(R.drawable.ic_timer, getString(R.string.alarm_snooze), snoozePi)
        }
        return builder.build()
    }

    private fun launchFullScreenActivity() {
        try {
            val intent = Intent(this, AlarmRingingActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(AlarmScheduler.EXTRA_LABEL, currentLabel)
                putExtra(AlarmScheduler.EXTRA_IS_BREAK_END, currentIsBreakEnd)
                putExtra(AlarmScheduler.EXTRA_SNOOZE_ENABLED, currentSnoozeEnabled)
                putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, currentSnoozeMinutes)
                putExtra(AlarmScheduler.EXTRA_START_FOCUS_AFTER, currentStartFocusAfter)
                putExtra(AlarmScheduler.EXTRA_FOCUS_DURATION, currentFocusDuration)
            }
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun stopMedia() {
        handler.removeCallbacks(fadeRunnable)
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    private fun stopAll() {
        handler.removeCallbacks(voiceRepeatRunnable)
        stopMedia()
        try {
            vibrator?.cancel()
        } catch (_: Exception) {
        }
        vibrator = null
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        ttsReady = false
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        stopAll()
        super.onDestroy()
    }

    private fun createChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.alarm_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(channel)
    }

    companion object {
        private const val TAG = "AlarmRingingService"
        private const val CHANNEL_ID = "bhavyam_alarm_channel"
        private const val NOTIFICATION_ID = 20401

        const val ACTION_START = "com.bhavyam.studyfocus.ALARM_START"
        const val ACTION_DISMISS = "com.bhavyam.studyfocus.ALARM_DISMISS"
        const val ACTION_SNOOZE = "com.bhavyam.studyfocus.ALARM_SNOOZE"

        const val EXTRA_LAUNCH_FOCUS_DURATION = "extra_launch_focus_duration"
        const val EXTRA_LAUNCH_FOCUS_STRICT = "extra_launch_focus_strict"
    }
}
