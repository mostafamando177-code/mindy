package com.mindy.app

import com.mindy.app.util.TaskRepeat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * حساب تكرار المهام: كل قاعدة بتحسب المرة الجاية من تاريخ محفوظ، والمرساة
 * بتمنع اليوم ينزلق بعد الشهور القصيرة.
 */
class TaskRepeatTest {

    private val zone: ZoneId = ZoneId.of("Africa/Cairo")

    private fun at(date: LocalDate, time: LocalTime = LocalTime.of(9, 0)): Long =
        date.atTime(time).atZone(zone).toInstant().toEpochMilli()

    private fun dateOf(millis: Long): LocalDate =
        java.time.Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    @Test
    fun noRuleProducesNoNextOccurrence() {
        assertNull(TaskRepeat.nextDueAt(at(LocalDate.of(2026, 1, 1)), TaskRepeat.NONE, 1, 0L, zone))
    }

    @Test
    fun unknownRuleIsTreatedAsNoRepeat() {
        assertNull(TaskRepeat.nextDueAt(at(LocalDate.of(2026, 1, 1)), "SOMETIMES", 1, 0L, zone))
    }

    @Test
    fun dailyAdvancesOneDayAndKeepsTheTime() {
        val start = at(LocalDate.of(2026, 1, 1), LocalTime.of(7, 30))
        val next = TaskRepeat.nextDueAt(start, TaskRepeat.DAILY, 1, 0L, zone)!!
        assertEquals(LocalDate.of(2026, 1, 2), dateOf(next))
        assertEquals(
            LocalTime.of(7, 30),
            java.time.Instant.ofEpochMilli(next).atZone(zone).toLocalTime()
        )
    }

    @Test
    fun weeklyAdvancesSevenDays() {
        val start = at(LocalDate.of(2026, 3, 2))
        val next = TaskRepeat.nextDueAt(start, TaskRepeat.WEEKLY, 1, 0L, zone)!!
        assertEquals(LocalDate.of(2026, 3, 9), dateOf(next))
    }

    @Test
    fun customEveryNDays() {
        val start = at(LocalDate.of(2026, 5, 1))
        val next = TaskRepeat.nextDueAt(start, TaskRepeat.CUSTOM, 10, 0L, zone)!!
        assertEquals(LocalDate.of(2026, 5, 11), dateOf(next))
    }

    @Test
    fun zeroOrNegativeStepIsTreatedAsOne() {
        val start = at(LocalDate.of(2026, 5, 1))
        assertEquals(LocalDate.of(2026, 5, 2), dateOf(TaskRepeat.nextDueAt(start, TaskRepeat.DAILY, 0, 0L, zone)!!))
        assertEquals(LocalDate.of(2026, 5, 2), dateOf(TaskRepeat.nextDueAt(start, TaskRepeat.DAILY, -5, 0L, zone)!!))
    }

    @Test
    fun monthlyClampsInShortMonthsAndReturnsToTheAnchorDay() {
        val anchorDay = LocalDate.of(2026, 1, 31)
        val anchor = anchorDay.toEpochDay()
        val first = TaskRepeat.nextDueAt(at(anchorDay), TaskRepeat.MONTHLY, 1, anchor, zone)!!
        assertEquals("فبراير بيقف على آخر يوم فيه", LocalDate.of(2026, 2, 28), dateOf(first))
        val second = TaskRepeat.nextDueAt(first, TaskRepeat.MONTHLY, 1, anchor, zone)!!
        assertEquals("وبعدها يرجع ليوم ٣١ زي المرساة", LocalDate.of(2026, 3, 31), dateOf(second))
    }

    @Test
    fun monthlyEveryTwoMonthsStaysOnTheAnchorDay() {
        val anchorDay = LocalDate.of(2026, 1, 15)
        val anchor = anchorDay.toEpochDay()
        val first = TaskRepeat.nextDueAt(at(anchorDay), TaskRepeat.MONTHLY, 2, anchor, zone)!!
        assertEquals(LocalDate.of(2026, 3, 15), dateOf(first))
        val second = TaskRepeat.nextDueAt(first, TaskRepeat.MONTHLY, 2, anchor, zone)!!
        assertEquals(LocalDate.of(2026, 5, 15), dateOf(second))
    }

    @Test
    fun yearlyFromLeapDayKeepsTheAnchor() {
        val anchorDay = LocalDate.of(2024, 2, 29)
        val anchor = anchorDay.toEpochDay()
        val first = TaskRepeat.nextDueAt(at(anchorDay), TaskRepeat.YEARLY, 1, anchor, zone)!!
        assertEquals(LocalDate.of(2025, 2, 28), dateOf(first))
        val second = TaskRepeat.nextDueAt(first, TaskRepeat.YEARLY, 1, anchor, zone)!!
        assertEquals(LocalDate.of(2026, 2, 28), dateOf(second))
    }

    @Test
    fun anchorForUsesTheStoredAnchorOrTheDueDate() {
        val due = at(LocalDate.of(2026, 7, 4))
        assertEquals(LocalDate.of(2026, 7, 4).toEpochDay(), TaskRepeat.anchorFor(due, 0L, zone))
        assertEquals(19_000L, TaskRepeat.anchorFor(due, 19_000L, zone))
    }
}
