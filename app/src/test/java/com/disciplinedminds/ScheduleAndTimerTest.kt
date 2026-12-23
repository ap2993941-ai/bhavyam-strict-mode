package com.disciplinedminds

import com.disciplinedminds.alarm.AlarmScheduler
import com.disciplinedminds.alarm.FocusAlarm
import com.disciplinedminds.focus.AppCategory
import com.disciplinedminds.focus.AppClassifier
import com.disciplinedminds.focus.BreakScheduleCalculator
import com.disciplinedminds.ui.home.HomeUiState
import com.disciplinedminds.ui.schedule.ScheduleAlarms
import com.disciplinedminds.ui.schedule.ScheduleReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ScheduleAndTimerTest {

    // --- Break Schedule Rules ---

    @Test
    fun breaks_underThreeHours_haveNoAutoBreaks() {
        assertTrue(BreakScheduleCalculator.getBreakDurationsMinutes(25).isEmpty())
        assertTrue(BreakScheduleCalculator.getBreakDurationsMinutes(60).isEmpty())
        assertTrue(BreakScheduleCalculator.getBreakDurationsMinutes(179).isEmpty())
        assertTrue(BreakScheduleCalculator.buildWindows(1000L, 179, isStrictMode = true).isEmpty())
    }

    @Test
    fun breaks_threeHourSession_hasTwoFiveMinuteBreaks() {
        assertEquals(listOf(5, 5), BreakScheduleCalculator.getBreakDurationsMinutes(180))
        val windows = BreakScheduleCalculator.buildWindows(0L, 180, isStrictMode = true)
        assertEquals(2, windows.size)
        assertEquals(5, windows[0].durationMinutes)
        assertEquals(5, windows[1].durationMinutes)
        assertTrue(windows[0].endMillis < windows[1].startMillis)
        assertTrue(windows[1].endMillis < 180 * 60_000L)
    }

    @Test
    fun breaks_fiveHourSession_hasTieredFourBreaks() {
        assertEquals(listOf(15, 10, 5, 5), BreakScheduleCalculator.getBreakDurationsMinutes(300))
        val windows = BreakScheduleCalculator.buildWindows(0L, 300, isStrictMode = true)
        assertEquals(4, windows.size)
        assertEquals(listOf(15, 10, 5, 5), windows.map { it.durationMinutes })
    }

    @Test
    fun breaks_nonStrictSession_hasNoAutoBreaks() {
        assertTrue(BreakScheduleCalculator.buildWindows(0L, 300, isStrictMode = false).isEmpty())
    }

    @Test
    fun breaks_tenHourSession_scalesAndNeverOverlaps() {
        val durations = BreakScheduleCalculator.getBreakDurationsMinutes(600)
        assertEquals(9, durations.size)
        assertTrue(durations.first() >= durations.last())
        val windows = BreakScheduleCalculator.buildWindows(0L, 600, isStrictMode = true)
        for (i in 0 until windows.size - 1) {
            assertTrue(windows[i].endMillis < windows[i + 1].startMillis)
        }
        assertTrue(windows.last().endMillis < 600 * 60_000L)
    }

    @Test
    fun breaks_activeAndNextLookup() {
        val windows = BreakScheduleCalculator.buildWindows(0L, 180, isStrictMode = true)
        val first = windows[0]
        assertNull(BreakScheduleCalculator.activeBreakAt(windows, first.startMillis - 1))
        assertEquals(first, BreakScheduleCalculator.activeBreakAt(windows, first.startMillis + 1))
        assertEquals(first, BreakScheduleCalculator.nextBreakAfter(windows, 0L))
        assertEquals(1, BreakScheduleCalculator.completedBreaksCount(windows, first.endMillis))
    }

    // --- Classifier ---

    @Test
    fun classifier_identifiesSocialGamesStudyAndDistraction() {
        assertEquals(AppCategory.SOCIAL, AppClassifier.classify("com.instagram.android", "Instagram"))
        assertEquals(AppCategory.GAMES, AppClassifier.classify("com.supercell.clashofclans", "Clash of Clans"))
        assertEquals(AppCategory.STUDY, AppClassifier.classify("org.khanacademy.android", "Khan Academy"))
        assertTrue(AppClassifier.isDistractionPopupTarget("com.google.android.youtube"))
        assertFalse(AppClassifier.isDistractionPopupTarget("org.khanacademy.android"))
    }

    // --- Alarm Scheduler ---

    @Test
    fun alarmScheduler_oneShotInPastMovesToTomorrow() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 23, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val alarm = FocusAlarm(id = "a1", hour = 6, minute = 30, repeatDays = emptyList())
        val next = Calendar.getInstance().apply {
            timeInMillis = AlarmScheduler.nextAlarmMillis(alarm, now.timeInMillis)
        }
        assertEquals(24, next.get(Calendar.DAY_OF_MONTH))
        assertEquals(6, next.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, next.get(Calendar.MINUTE))
    }

    // --- Schedule & Timer Display ---

    @Test
    fun calculateDuration_sameDayAndCrossMidnight() {
        assertEquals(120, ScheduleReceiver.calculateDuration("09:00", "11:00"))
        assertEquals(120, ScheduleReceiver.calculateDuration("23:00", "01:00"))
        assertEquals(0, ScheduleReceiver.calculateDuration("25:99", "10:00"))
    }

    @Test
    fun nextOccurrence_rejectsInvalidTimeAndDay() {
        assertNull(ScheduleAlarms.nextOccurrence("bad", 1))
        assertNull(ScheduleAlarms.nextOccurrence("09:00", 0))
    }

    @Test
    fun homeUiState_formatsHoursAndMinutes() {
        val multiHour = HomeUiState(
            isTimerActive = true,
            remainingTimeMillis = (3 * 3600 + 5 * 60 + 9) * 1000L
        )
        assertEquals("3:05:09", multiHour.timerDisplay)

        val underHour = HomeUiState(
            isTimerActive = true,
            remainingTimeMillis = (25 * 60 + 7) * 1000L
        )
        assertEquals("25:07", underHour.timerDisplay)
    }
}
