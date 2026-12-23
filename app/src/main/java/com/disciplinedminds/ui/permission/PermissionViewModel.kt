package com.disciplinedminds.ui.permission

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.disciplinedminds.focus.NotificationController
import com.disciplinedminds.utils.StringUtils
import com.disciplinedminds.youtube.AccessibilityServiceChecker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class PermissionStep(
    val stepNumber: Int,
    val title: String,
    val description: String,
    val actionLabel: String
) {
    NOTIFICATIONS(
        stepNumber = 1,
        title = "Notifications & Silence Control",
        description = "Allow notifications for focus timer and alarms, plus notification access so Strict Mode can silence distractions automatically.",
        actionLabel = "Allow Notifications"
    ),
    USAGE_ACCESS(
        stepNumber = 2,
        title = "Usage Access",
        description = "Detects which app is currently open so blocked apps stay paused during your focus session.",
        actionLabel = "Enable Usage Access"
    ),
    ACCESSIBILITY(
        stepNumber = 3,
        title = "Accessibility Service",
        description = "Enables the distraction time-budget popup and 1-tap Study Apps switcher when you open YouTube or video apps.",
        actionLabel = "Enable Accessibility"
    ),
    OVERLAY(
        stepNumber = 4,
        title = "Display Over Other Apps",
        description = "Shows the calm sky-blue focus reminder overlay whenever a blocked app is opened.",
        actionLabel = "Allow Overlay"
    ),
    BATTERY(
        stepNumber = 5,
        title = "Battery Optimization",
        description = "Keeps long 3h–10h Strict Mode sessions, break-end alarms, and morning alarms running reliably.",
        actionLabel = "Allow Unrestricted Battery"
    )
}

class PermissionViewModel(application: Application) : AndroidViewModel(application) {

    private val _permissionState = MutableStateFlow(PermissionState())
    val permissionState: StateFlow<PermissionState> = _permissionState

    init {
        refreshPermissions()
    }

    fun refreshPermissions() {
        val context = getApplication<Application>()
        val hasPostNotifications = StringUtils.isNotificationPermissionGranted(context)
        val hasNotificationListener = StringUtils.isNotificationServiceEnabled(context)
        val hasDndPolicy = NotificationController.hasPolicyAccess(context)
        val hasUsageAccess = StringUtils.isAccessGranted(context)
        val hasAccessibility = AccessibilityServiceChecker.isServiceEnabled(context)
        val hasOverlay = Settings.canDrawOverlays(context)
        val hasBattery = StringUtils.isBatteryOptimizationIgnored(context)

        val current = _permissionState.value
        val next = current.copy(
            hasPostNotifications = hasPostNotifications,
            hasNotificationListener = hasNotificationListener,
            hasDndPolicy = hasDndPolicy,
            hasUsageAccess = hasUsageAccess,
            hasAccessibility = hasAccessibility,
            hasOverlay = hasOverlay,
            hasBatteryOptimization = hasBattery
        )

        // Auto-advance whenever the current step becomes satisfied (onResume auto-advance)
        val resolvedStep = computeAutoAdvanceStep(next)
        _permissionState.value = next.copy(currentStep = resolvedStep)
    }

    fun skipCurrentOptionalStep() {
        val current = _permissionState.value
        val step = current.currentStep ?: return
        val nextSkipped = current.skippedSteps + step
        val updated = current.copy(skippedSteps = nextSkipped)
        _permissionState.value = updated.copy(currentStep = computeAutoAdvanceStep(updated))
    }

    private fun computeAutoAdvanceStep(state: PermissionState): PermissionStep? {
        return PermissionStep.entries.firstOrNull { step ->
            !state.isStepComplete(step) && step !in state.skippedSteps
        }
    }

    companion object {
        fun provideFactory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(PermissionViewModel::class.java)) {
                        @Suppress("UNCHECKED_CAST")
                        return PermissionViewModel(application) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class")
                }
            }
    }
}

data class PermissionState(
    val hasPostNotifications: Boolean = false,
    val hasNotificationListener: Boolean = false,
    val hasDndPolicy: Boolean = false,
    val hasUsageAccess: Boolean = false,
    val hasAccessibility: Boolean = false,
    val hasOverlay: Boolean = false,
    val hasBatteryOptimization: Boolean = false,
    val skippedSteps: Set<PermissionStep> = emptySet(),
    val currentStep: PermissionStep? = PermissionStep.NOTIFICATIONS
) {
    fun isStepComplete(step: PermissionStep): Boolean = when (step) {
        PermissionStep.NOTIFICATIONS -> hasPostNotifications && hasNotificationListener
        PermissionStep.USAGE_ACCESS -> hasUsageAccess
        PermissionStep.ACCESSIBILITY -> hasAccessibility
        PermissionStep.OVERLAY -> hasOverlay
        PermissionStep.BATTERY -> hasBatteryOptimization
    }

    val completedCount: Int
        get() = PermissionStep.entries.count { isStepComplete(it) || it in skippedSteps }

    val allRequiredGranted: Boolean
        get() = currentStep == null && hasUsageAccess && hasOverlay
}
