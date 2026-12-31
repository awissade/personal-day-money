package com.personal.daymoney.domain.logic

import com.personal.daymoney.data.local.entity.TaskCompletionEntity
import com.personal.daymoney.data.local.entity.TaskEntity
import com.personal.daymoney.domain.model.RepeatRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class RecurrenceCalculatorTest {

    @Test
    fun `daily weekly and custom recurrence match expected dates`() {
        val anchor = LocalDate.of(2026, 12, 1)

        val dailyTask = TaskEntity(
            id = 1L,
            title = "Daily Journaling",
            anchorDateEpochDay = anchor.toEpochDay(),
            startTimeMinutes = 8 * 60,
            repeatRule = RepeatRule.DAILY
        )
        assertFalse(RecurrenceCalculator.taskOccursOnDate(dailyTask, anchor.minusDays(1)))
        assertTrue(RecurrenceCalculator.taskOccursOnDate(dailyTask, anchor))
        assertTrue(RecurrenceCalculator.taskOccursOnDate(dailyTask, anchor.plusDays(19)))

        val weeklyTask = dailyTask.copy(id = 2L, repeatRule = RepeatRule.WEEKLY)
        assertTrue(RecurrenceCalculator.taskOccursOnDate(weeklyTask, LocalDate.of(2026, 12, 8)))
        assertFalse(RecurrenceCalculator.taskOccursOnDate(weeklyTask, LocalDate.of(2026, 12, 9)))

        val customEvery3Days = dailyTask.copy(
            id = 3L,
            repeatRule = RepeatRule.CUSTOM,
            customIntervalDays = 3
        )
        assertTrue(RecurrenceCalculator.taskOccursOnDate(customEvery3Days, LocalDate.of(2026, 12, 4)))
        assertTrue(RecurrenceCalculator.taskOccursOnDate(customEvery3Days, LocalDate.of(2026, 12, 7)))
        assertFalse(RecurrenceCalculator.taskOccursOnDate(customEvery3Days, LocalDate.of(2026, 12, 5)))
    }

    @Test
    fun `monthly recurrence clamps day 31 cleanly to short and leap February months`() {
        val jan31 = LocalDate.of(2026, 1, 31)
        val monthlyTask = TaskEntity(
            id = 10L,
            title = "Month-end review",
            anchorDateEpochDay = jan31.toEpochDay(),
            startTimeMinutes = 18 * 60,
            repeatRule = RepeatRule.MONTHLY
        )

        // Non-leap February 2026 -> clamps to Feb 28
        assertTrue(RecurrenceCalculator.taskOccursOnDate(monthlyTask, LocalDate.of(2026, 2, 28)))
        assertFalse(RecurrenceCalculator.taskOccursOnDate(monthlyTask, LocalDate.of(2026, 2, 27)))

        // April (30 days) -> clamps to Apr 30
        assertTrue(RecurrenceCalculator.taskOccursOnDate(monthlyTask, LocalDate.of(2026, 4, 30)))

        // Leap year February 2028 -> clamps to Feb 29
        assertTrue(RecurrenceCalculator.taskOccursOnDate(monthlyTask, LocalDate.of(2028, 2, 29)))
        assertFalse(RecurrenceCalculator.taskOccursOnDate(monthlyTask, LocalDate.of(2028, 2, 28)))
    }

    @Test
    fun `multiple tasks on same day sort chronologically and isolate per-day completions`() {
        val date = LocalDate.of(2026, 12, 23)
        val afternoon = TaskEntity(
            id = 1L,
            title = "Afternoon gym",
            anchorDateEpochDay = date.toEpochDay(),
            startTimeMinutes = 15 * 60 + 30,
            repeatRule = RepeatRule.DAILY
        )
        val morning = TaskEntity(
            id = 2L,
            title = "Morning standup",
            anchorDateEpochDay = date.toEpochDay(),
            startTimeMinutes = 9 * 60,
            repeatRule = RepeatRule.DAILY
        )
        val lunch = TaskEntity(
            id = 3L,
            title = "Pay rent & lunch",
            anchorDateEpochDay = date.toEpochDay(),
            startTimeMinutes = 12 * 60 + 15,
            repeatRule = RepeatRule.NONE
        )

        val completionsDec23 = mapOf(
            2L to TaskCompletionEntity(taskId = 2L, dateEpochDay = date.toEpochDay(), isCompleted = true)
        )

        val resolvedDec23 = RecurrenceCalculator.resolveTasksForDate(
            date = date,
            tasks = listOf(afternoon, morning, lunch),
            completionsForDate = completionsDec23
        )

        assertEquals(3, resolvedDec23.size)
        assertEquals(LocalTime.of(9, 0), resolvedDec23[0].startTime)
        assertEquals(LocalTime.of(12, 15), resolvedDec23[1].startTime)
        assertEquals(LocalTime.of(15, 30), resolvedDec23[2].startTime)
        assertTrue(resolvedDec23[0].isDone)
        assertFalse(resolvedDec23[2].isDone)

        // Next day: morning recurring task must NOT be marked done
        val resolvedDec24 = RecurrenceCalculator.resolveTasksForDate(
            date = date.plusDays(1),
            tasks = listOf(afternoon, morning, lunch),
            completionsForDate = emptyMap()
        )
        assertEquals(2, resolvedDec24.size)
        assertFalse(resolvedDec24[0].isDone)
    }
}
