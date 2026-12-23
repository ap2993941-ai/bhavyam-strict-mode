package com.disciplinedminds.alarm

enum class VibrationPattern(val label: String, val timings: LongArray) {
    NONE("None", longArrayOf()),
    GENTLE("Gentle", longArrayOf(0, 300, 700, 300, 1200)),
    PULSE("Pulse", longArrayOf(0, 500, 300, 500, 300)),
    HEARTBEAT("Heartbeat", longArrayOf(0, 200, 150, 200, 700)),
    URGENT("Urgent", longArrayOf(0, 800, 200, 800, 200))
}

data class FocusAlarm(
    val id: String,
    val label: String = "Wake up & Focus",
    val hour: Int = 6,
    val minute: Int = 30,
    val repeatDays: List<Int> = listOf(1, 2, 3, 4, 5), // 1=Mon .. 7=Sun
    val isEnabled: Boolean = true,
    val snoozeEnabled: Boolean = true,
    val snoozeMinutes: Int = 5,
    val ringtoneUri: String? = null,
    val ringtoneTitle: String = "Default Alarm",
    val vibrationPattern: VibrationPattern = VibrationPattern.PULSE,
    val gradualFadeIn: Boolean = true,
    val voiceEnabled: Boolean = false,
    val voicePhrase: String = "Time to wake up and start your focus session.",
    val startFocusAfterAlarm: Boolean = false,
    val focusDurationMinutes: Int = 60,
    val focusStrictMode: Boolean = true
) {
    val formattedTime: String
        get() {
            val hour12 = when (hour) {
                0 -> 12
                in 1..12 -> hour
                else -> hour - 12
            }
            return String.format(java.util.Locale.US, "%d:%02d", hour12, minute)
        }

    val amPm: String
        get() = if (hour < 12) "AM" else "PM"
}

data class BreakAlarmSettings(
    val ringtoneUri: String? = null,
    val ringtoneTitle: String = "Default Alarm",
    val vibrationPattern: VibrationPattern = VibrationPattern.PULSE,
    val gradualFadeIn: Boolean = true,
    val voiceEnabled: Boolean = true,
    val voicePhrase: String = "Your break is over. Returning to strict focus mode."
)
