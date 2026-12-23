package com.disciplinedminds.applist.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.disciplinedminds.pref.PreferenceDataHelper

/**
 * Silences notifications during active focus sessions:
 * - Strict Mode (outside breaks): silences ALL notifications EXCEPT incoming calls & our own service alerts.
 * - Non-strict timer: silences notifications from blocked apps only.
 */
class NotificationService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        try {
            val helper = PreferenceDataHelper.getInstance(applicationContext)
            val pkg = sbn.packageName ?: return
            if (pkg == applicationContext.packageName) return

            // Always allow incoming call notifications silently
            val isCall = sbn.notification.category == Notification.CATEGORY_CALL || helper.isPhonePackage(pkg)
            if (isCall) return

            val strictActiveAndNotBreak = helper.isStrictLocked() && !helper.isInBreak()
            if (strictActiveAndNotBreak) {
                cancelNotification(sbn.key)
                return
            }

            val isStudyMode = helper.isStudyMode()
            val isTimerBlockingActive = helper.isTimerBlockingEnabled() &&
                helper.isTimerActive() && helper.getRemainingTimerTime() > 0 && !helper.isInBreak()
            val shouldBlock = isStudyMode || isTimerBlockingActive

            if (shouldBlock && helper.isBlocked(pkg)) {
                cancelNotification(sbn.key)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in onNotificationPosted", e)
        }
    }

    private companion object {
        private const val TAG = "NotificationService"
    }
}
