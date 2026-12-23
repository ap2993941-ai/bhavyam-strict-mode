package com.disciplinedminds

import com.disciplinedminds.ui.home.HomeUiState
import com.disciplinedminds.ui.schedule.ScheduleAlarms
import com.disciplinedminds.ui.schedule.ScheduleReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class ScheduleAndTimerTest {

    @Test
    fun calculateDuration_sameDay() {
        assertEquals(120, ScheduleReceiver.calculateDuration("09:00", "11:00"))
    }

    @Test
    fun calculateDuration_crossMidnight() {
        assertEquals(120, ScheduleReceiver.calculateDuration("23:00", "01:00"))
    }

    @Test
    fun calculateDuration_invalidInputReturnsZero() {
        assertEquals(0, ScheduleReceiver.calculateDuration("25:99", "10:00"))
        assertEquals(0, ScheduleReceiver.calculateDuration("bad", "10:00"))
    }

    @Test
    fun nextOccurrence_rejectsInvalidTimeAndDay() {
        assertNull(ScheduleAlarms.nextOccurrence("bad", 1))
        assertNull(ScheduleAlarms.nextOccurrence("09:00", 0))
        assertNull(ScheduleAlarms.nextOccurrence("24:00", 1))
    }

    @Test
    fun nextOccurrence_skipsNearImmediateFire() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 23, 9, 0, 0) // Wednesday (dayOfWeek = 3)
            set(Calendar.MILLISECOND, 0)
        }
        val next = ScheduleAlarms.nextOccurrence("09:00", 3, now.timeInMillis)
        assertNotNull(next)
        val diffDays = ((next!!.timeInMillis - now.timeInMillis) / (24L * 60 * 60 * 1000)).toInt()
        assertEquals(7, diffDays)
    }

    @Test
    fun homeUiState_formatsTimerDisplay() {
        val state = HomeUiState(isTimerActive = true, remainingTimeMillis = (65 * 60 + 7) * 1000L)
        assertEquals("65:07", state.timerDisplay)
        assertEquals("Timer Active", state.blockingStatusLabel)
    }
}
