package com.disciplinedminds.youtube

import android.content.Context
import android.provider.Settings
import android.util.Log

/**
 * Utility to check and debug accessibility service status
 */
object AccessibilityServiceChecker {

    private const val TAG = "AccessibilityChecker"

    /**
     * Check if YouTube monitoring accessibility service is enabled
     * Returns true if enabled, false otherwise
     */
    fun isServiceEnabled(context: Context): Boolean {
        val enabledServices = getEnabledAccessibilityServices(context)
        val packageName = context.packageName

        // Possible component name formats
        val possibleNames = listOf(
            "$packageName/.youtube.YouTubeMonitorService",
            "$packageName/com.disciplinedminds.youtube.YouTubeMonitorService"
        )

        Log.d(TAG, "Checking accessibility service status:")
        Log.d(TAG, "Package name: $packageName")
        Log.d(TAG, "Enabled services: $enabledServices")
        Log.d(TAG, "Looking for: $possibleNames")

        val isEnabled = possibleNames.any { name ->
            enabledServices.contains(name)
        }

        Log.d(TAG, "Service enabled: $isEnabled")

        return isEnabled
    }

    /**
     * Get the string of all enabled accessibility services
     */
    private fun getEnabledAccessibilityServices(context: Context): String {
        return Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: ""
    }

    /**
     * Get a list of all enabled accessibility service component names
     */
    fun getEnabledServicesList(context: Context): List<String> {
        val servicesString = getEnabledAccessibilityServices(context)
        return if (servicesString.isNotEmpty()) {
            servicesString.split(":").filter { it.isNotEmpty() }
        } else {
            emptyList()
        }
    }

    /**
     * Log detailed information about accessibility services for debugging
     */
    fun logDebugInfo(context: Context) {
        Log.d(TAG, "=== Accessibility Service Debug Info ===")
        Log.d(TAG, "Package name: ${context.packageName}")
        Log.d(TAG, "Enabled services raw: ${getEnabledAccessibilityServices(context)}")

        val services = getEnabledServicesList(context)
        Log.d(TAG, "Enabled services count: ${services.size}")
        services.forEachIndexed { index, service ->
            Log.d(TAG, "  [$index] $service")
        }

        Log.d(TAG, "Is YouTube Monitor enabled: ${isServiceEnabled(context)}")
        Log.d(TAG, "========================================")
    }
}
