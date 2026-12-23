package com.disciplinedminds.utils

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ApplicationInfo
import com.disciplinedminds.applist.AppInfo
import com.disciplinedminds.focus.AppClassifier
import com.disciplinedminds.pref.PreferenceDataHelper
import java.util.Collections

/**
 * Utility helpers for listing selectable installed applications.
 * Phone/dialer packages and Device Settings are silently omitted so they
 * remain always accessible and never appear as block toggles.
 */
object AppUtils {

    @SuppressLint("QueryPermissionsNeeded")
    fun getInstalledApplications(context: Context): List<AppInfo> {
        val packageManager = context.packageManager ?: return Collections.emptyList()
        val helper = PreferenceDataHelper.getInstance(context)
        val applications = packageManager.getInstalledApplications(0)
        val installedApplications = ArrayList<AppInfo>(applications.size)
        for (applicationInfo in applications) {
            val pkg = applicationInfo.packageName
            if (helper.isSilentlyProtected(pkg)) continue
            val launchIntent = packageManager.getLaunchIntentForPackage(pkg) ?: continue
            val applicationName = packageManager.getApplicationLabel(applicationInfo).toString()
            val applicationIcon = packageManager.getApplicationIcon(applicationInfo)
            val isSocialOrGame = AppClassifier.isSocial(pkg, applicationName) ||
                AppClassifier.isGame(pkg, applicationName)
            val appInfo = AppInfo().apply {
                this.applicationName = applicationName
                this.applicationIcon = applicationIcon
                this.applicationPackage = pkg
                // Default: social & game apps blocked, everything else allowed until user toggles
                this.isOpen = !isSocialOrGame
            }
            installedApplications.add(appInfo)
        }
        return installedApplications
    }

    fun isSystemApplication(applicationInfo: ApplicationInfo): Boolean {
        return (applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
    }
}
