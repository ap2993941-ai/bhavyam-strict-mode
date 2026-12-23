package com.disciplinedminds.focus

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import com.disciplinedminds.pref.PreferenceDataHelper

/**
 * Manages Do Not Disturb (interruption filter) during Strict Mode so notifications
 * are silenced except incoming calls, and cleanly restores the previous filter when
 * a break starts or the session ends.
 */
object NotificationController {

    private const val TAG = "NotificationController"

    fun hasPolicyAccess(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    fun enterStrictFocus(context: Context) {
        val helper = PreferenceDataHelper.getInstance(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (!nm.isNotificationPolicyAccessGranted) return
        try {
            if (helper.getSavedInterruptionFilter() == -1) {
                helper.setSavedInterruptionFilter(nm.currentInterruptionFilter)
            }
            // Allow only priority interruptions (calls) and alarms
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val policy = NotificationManager.Policy(
                    NotificationManager.Policy.PRIORITY_CATEGORY_CALLS or
                        NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS or
                        NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS,
                    NotificationManager.Policy.PRIORITY_SENDERS_ANY,
                    NotificationManager.Policy.PRIORITY_SENDERS_ANY
                )
                nm.notificationPolicy = policy
            }
            Log.d(TAG, "Strict Mode DND enabled (calls & alarms allowed)")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to apply DND filter", e)
        }
    }

    fun pauseForBreak(context: Context) {
        restorePreviousFilter(context, clearSaved = false)
    }

    fun restorePreviousFilter(context: Context, clearSaved: Boolean = true) {
        val helper = PreferenceDataHelper.getInstance(context)
        val saved = helper.getSavedInterruptionFilter()
        if (saved == -1) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (!nm.isNotificationPolicyAccessGranted) {
            if (clearSaved) helper.setSavedInterruptionFilter(-1)
            return
        }
        try {
            nm.setInterruptionFilter(saved)
            Log.d(TAG, "Restored previous DND filter: $saved")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to restore DND filter", e)
        } finally {
            if (clearSaved) helper.setSavedInterruptionFilter(-1)
        }
    }
}
