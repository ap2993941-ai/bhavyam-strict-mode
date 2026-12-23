package com.disciplinedminds.youtube

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.disciplinedminds.distraction.DistractionPopupActivity
import com.disciplinedminds.focus.AppClassifier
import com.disciplinedminds.pref.PreferenceDataHelper

/**
 * Lightweight Accessibility Service that detects when YouTube or a distraction video app
 * is opened without an active time budget, and opens the duration budget + Study Apps switcher popup.
 * (No tree/plant UI or gamification.)
 */
class YouTubeMonitorService : AccessibilityService() {

    private lateinit var preferenceHelper: PreferenceDataHelper
    private var lastPopupPackage = ""
    private var lastPopupTimeMillis = 0L

    override fun onCreate() {
        super.onCreate()
        preferenceHelper = PreferenceDataHelper.getInstance(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || preferenceHelper.isSilentlyProtected(pkg)) return
        if (!AppClassifier.isDistractionPopupTarget(pkg)) return

        // If strictly blocked right now, AppBlockService handles the block overlay
        val isBlockingNow = (preferenceHelper.isStudyMode() ||
            (preferenceHelper.isTimerBlockingEnabled() &&
                preferenceHelper.isTimerActive() &&
                preferenceHelper.getRemainingTimerTime() > 0)) && !preferenceHelper.isInBreak()
        if (isBlockingNow && preferenceHelper.isBlocked(pkg)) return

        // If user already picked a budget that hasn't expired, let them watch
        if (preferenceHelper.hasActiveBudget(pkg)) return

        val now = System.currentTimeMillis()
        if (pkg == lastPopupPackage && now - lastPopupTimeMillis < 4_000L) return
        lastPopupPackage = pkg
        lastPopupTimeMillis = now

        try {
            val intent = Intent(this, DistractionPopupActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(DistractionPopupActivity.EXTRA_PACKAGE_NAME, pkg)
            }
            startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Unable to launch distraction popup", e)
        }
    }

    override fun onInterrupt() {}

    companion object {
        private const val TAG = "YouTubeMonitorService"
    }
}
