package com.disciplinedminds.applist.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.disciplinedminds.MainActivity
import com.disciplinedminds.R
import com.disciplinedminds.distraction.DistractionPopupActivity
import com.disciplinedminds.focus.AppClassifier
import com.disciplinedminds.pref.PreferenceDataHelper
import com.disciplinedminds.timer.service.TimerService
import com.disciplinedminds.utils.MotivationalQuotes
import com.disciplinedminds.utils.StringUtils
import java.util.Timer
import java.util.TimerTask

/**
 * Monitors the active foreground app to enforce blocking during focus sessions
 * (while keeping Phone Calls & Device Settings silently accessible and pausing during breaks),
 * counts blocked attempts for Stats, and triggers the distraction budget popup for YouTube/video apps.
 */
class AppBlockService : Service() {

    private lateinit var notificationManager: NotificationManager
    private var builder: NotificationCompat.Builder? = null
    private val handler = Handler(Looper.getMainLooper())
    private var previousPackage = ""
    private var lastPopupPackage = ""
    private var lastPopupTimeMillis = 0L
    private var isServiceRunning = false
    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var checkActivityTimer: Timer? = null

    private val channelId = "bhavyam-focus-shield"
    private val channelName = "Focus Shield"
    private val notificationServiceId = 10124

    private val timerUpdateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when {
                intent?.getBooleanExtra("timer_started", false) == true ||
                    intent?.getBooleanExtra("break_transition", false) == true -> {
                    updateNotification()
                    forceRefreshBlockingState()
                }
                intent?.getBooleanExtra("timer_stopped", false) == true ||
                    intent?.getBooleanExtra("timer_completed", false) == true -> {
                    handler.post { removeOverlayIfPresent() }
                    updateNotification()
                    if (!PreferenceDataHelper.getInstance(applicationContext).isStudyMode()) {
                        stopMyService()
                    }
                }
                intent?.hasExtra("remaining_time") == true -> updateNotification()
            }
        }
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val filter = IntentFilter(TimerService.ACTION_TIMER_UPDATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(timerUpdateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(timerUpdateReceiver, filter)
        }
        startServiceWithNotification()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val locked = PreferenceDataHelper.getInstance(applicationContext).isStrictLocked()
        if (ACTION_STOP == action && !locked) {
            stopMyService()
            return START_NOT_STICKY
        }
        updateNotification()
        forceRefreshBlockingState()
        return START_STICKY
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(timerUpdateReceiver)
        } catch (_: Exception) {
        }
        stopMyService()
        super.onDestroy()
    }

    private fun startServiceWithNotification() {
        isServiceRunning = true
        val preferenceHelper = PreferenceDataHelper.getInstance(applicationContext)
        val contentPi = PendingIntent.getActivity(
            this,
            0,
            Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        createNotificationChannel()
        builder = NotificationCompat.Builder(this, channelId)
        if (!preferenceHelper.isStrictLocked()) {
            builder!!.addAction(R.drawable.ic_close, getString(R.string.stop), createStopPendingIntent())
        }
        val notification = builder!!
            .setContentTitle(getString(R.string.app_block_service_active))
            .setContentText(getString(R.string.monitoring_apps))
            .setSmallIcon(R.drawable.ic_lock)
            .setContentIntent(contentPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

        startForeground(notificationServiceId, notification)
        checkActivityState()
    }

    private fun createStopPendingIntent(): PendingIntent {
        val stopIntent = Intent(this, AppBlockService::class.java).apply { action = ACTION_STOP }
        return PendingIntent.getService(this, 0, stopIntent, PendingIntent.FLAG_IMMUTABLE)
    }

    private fun updateNotification() {
        val helper = PreferenceDataHelper.getInstance(applicationContext)
        val inBreak = helper.isInBreak()
        val isTimerActive = helper.isTimerBlockingEnabled() && helper.isTimerActive() && helper.getRemainingTimerTime() > 0

        val title = when {
            inBreak -> getString(R.string.focus_break_active)
            isTimerActive -> getString(R.string.focus_timer_active)
            else -> getString(R.string.non_essential_app_locked)
        }
        val text = when {
            inBreak -> "Break active — apps temporarily unlocked"
            isTimerActive -> getString(R.string.stay_focused)
            else -> getString(R.string.monitoring_apps)
        }

        val contentPi = PendingIntent.getActivity(
            this,
            0,
            Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        builder?.clearActions()
        if (!helper.isStrictLocked()) {
            builder?.addAction(R.drawable.ic_close, getString(R.string.stop), createStopPendingIntent())
        }
        val notification = builder!!
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_lock)
            .setContentIntent(contentPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
        notificationManager.notify(notificationServiceId, notification)
    }

    private fun forceRefreshBlockingState() {
        try {
            val helper = PreferenceDataHelper.getInstance(applicationContext)
            val currentPackage = StringUtils.getRecentApps(applicationContext)
            val isTimerBlockingActive = helper.isTimerBlockingEnabled() &&
                helper.isTimerActive() && helper.getRemainingTimerTime() > 0
            val shouldBlock = (helper.isStudyMode() || isTimerBlockingActive) && !helper.isInBreak()
            if (!shouldBlock) {
                handler.post { removeOverlayIfPresent() }
                return
            }
            if (currentPackage.isNotEmpty() && helper.isBlocked(currentPackage)) {
                handler.post { ensureOverlayVisible() }
            } else {
                handler.post { removeOverlayIfPresent() }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in forceRefreshBlockingState", e)
        }
    }

    private fun checkActivityState() {
        checkActivityTimer?.cancel()
        checkActivityTimer = Timer().apply {
            schedule(object : TimerTask() {
                override fun run() {
                    if (!isServiceRunning) {
                        cancel()
                        return
                    }
                    try {
                        val packageName = StringUtils.getRecentApps(applicationContext)
                        val helper = PreferenceDataHelper.getInstance(applicationContext)
                        val inBreak = helper.isInBreak()
                        val isTimerBlockingActive = helper.isTimerBlockingEnabled() &&
                            helper.isTimerActive() && helper.getRemainingTimerTime() > 0
                        val shouldBlockApps = (helper.isStudyMode() || isTimerBlockingActive) && !inBreak

                        if (packageName.isNotEmpty() && packageName != previousPackage) {
                            if (shouldBlockApps && helper.isBlocked(packageName)) {
                                helper.incrementBlockedAttempts()
                                handler.post { ensureOverlayVisible() }
                            } else if (
                                !helper.isSilentlyProtected(packageName) &&
                                AppClassifier.isDistractionPopupTarget(packageName) &&
                                !helper.hasActiveBudget(packageName)
                            ) {
                                maybeLaunchDistractionPopup(packageName)
                            }
                            previousPackage = packageName
                        }

                        val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                        val onCall = audio.mode == AudioManager.MODE_RINGTONE ||
                            audio.mode == AudioManager.MODE_IN_CALL ||
                            (packageName.isNotEmpty() && helper.isPhonePackage(packageName))
                        val onSettings = packageName.isNotEmpty() && helper.isSettingsPackage(packageName)

                        if (overlayView != null && (!shouldBlockApps || onCall || onSettings)) {
                            handler.post { removeOverlayIfPresent() }
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error in checkActivityState", e)
                    }
                }
            }, 0, 200)
        }
    }

    private fun maybeLaunchDistractionPopup(pkg: String) {
        val now = System.currentTimeMillis()
        if (pkg == lastPopupPackage && now - lastPopupTimeMillis < 4_000L) return
        lastPopupPackage = pkg
        lastPopupTimeMillis = now
        try {
            val intent = Intent(applicationContext, DistractionPopupActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(DistractionPopupActivity.EXTRA_PACKAGE_NAME, pkg)
            }
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun ensureOverlayVisible() {
        if (!Settings.canDrawOverlays(applicationContext)) {
            removeOverlayIfPresent()
            return
        }
        val helper = PreferenceDataHelper.getInstance(applicationContext)
        val currentPackage = StringUtils.getRecentApps(applicationContext)
        val isTimerBlockingActive = helper.isTimerBlockingEnabled() &&
            helper.isTimerActive() && helper.getRemainingTimerTime() > 0
        val shouldBlock = (helper.isStudyMode() || isTimerBlockingActive) && !helper.isInBreak()
        if (!shouldBlock || currentPackage.isEmpty() || !helper.isBlocked(currentPackage)) {
            removeOverlayIfPresent()
            return
        }

        if (overlayView != null) {
            overlayView?.findViewById<TextView>(R.id.tvMotivationalQuote)?.text = MotivationalQuotes.getRandomQuote()
            return
        }

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        val wrapper = FrameLayout(this)
        overlayView = LayoutInflater.from(applicationContext).inflate(R.layout.activity_block, wrapper)
        overlayView?.findViewById<TextView>(R.id.tvClose)?.setOnClickListener {
            navigateHome()
            removeOverlayIfPresent()
        }
        overlayView?.findViewById<TextView>(R.id.tvMotivationalQuote)?.text = MotivationalQuotes.getRandomQuote()

        try {
            windowManager?.addView(overlayView, params)
        } catch (e: Exception) {
            Log.e(TAG, "Unable to add overlay view", e)
            overlayView = null
            return
        }
        navigateHome()
    }

    private fun navigateHome() {
        try {
            startActivity(
                Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            )
        } catch (_: Exception) {
        }
    }

    private fun removeOverlayIfPresent() {
        overlayView?.let { view ->
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {
            }
        }
        overlayView = null
        windowManager = null
    }

    fun stopMyService() {
        removeOverlayIfPresent()
        stopForeground(STOP_FOREGROUND_REMOVE)
        isServiceRunning = false
        checkActivityTimer?.cancel()
        checkActivityTimer = null
        stopSelf()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_LOW).apply {
            lightColor = Color.parseColor("#0EA5E9")
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        notificationManager.createNotificationChannel(channel)
    }

    private companion object {
        private const val TAG = "AppBlockService"
        private const val ACTION_STOP = "playback.service.action.STOP"
    }
}
