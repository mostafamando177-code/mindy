package com.mindy.app

import com.mindy.app.data.db.GoalSchema
import com.mindy.app.util.GoalProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * فترات الأهداف والتقدم نحوها: الأسبوع يبدأ السبت، والشهر يبدأ أول يوم،
 * والنسبة محدودة بين صفر وواحد بدون قسمة على صفر.
 */
class GoalProgressTest {

    private val zone: ZoneId = ZoneId.of("Africa/Cairo")

    @Test
    fun weeklyWindowStartsOnSaturdayAndCoversSevenDays() {
        val thursday = LocalDate.of(2026, 12, 17)
        val window = GoalProgress.window(GoalSchema.PERIOD_WEEKLY, thursday, zone)
        assertEquals(LocalDate.of(2026, 12, 12).toEpochDay(), window.fromDay)
        assertEquals(LocalDate.of(2026, 12, 18).toEpochDay(), window.toDay)
        assertTrue(window.fromMillis < window.toMillis)
    }

    @Test
    fun weeklyWindowOnSaturdayStartsThatDay() {
        val saturday = LocalDate.of(2026, 12, 12)
        val window = GoalProgress.window(GoalSchema.PERIOD_WEEKLY, saturday, zone)
        assertEquals(saturday.toEpochDay(), window.fromDay)
        assertEquals(saturday.plusDays(6).toEpochDay(), window.toDay)
    }

    @Test
    fun monthlyWindowCoversTheWholeMonth() {
        val window = GoalProgress.window(GoalSchema.PERIOD_MONTHLY, LocalDate.of(2026, 2, 14), zone)
        assertEquals(LocalDate.of(2026, 2, 1).toEpochDay(), window.fromDay)
        assertEquals(LocalDate.of(2026, 2, 28).toEpochDay(), window.toDay)
    }

    @Test
    fun fractionIsClampedAndSafeForZeroTarget() {
        assertEquals(0f, GoalProgress.fraction(5, 0), 0.0001f)
        assertEquals(0.5f, GoalProgress.fraction(5, 10), 0.0001f)
        assertEquals(1f, GoalProgress.fraction(15, 10), 0.0001f)
    }

    @Test
    fun doneOnlyWhenTargetIsReached() {
        assertFalse(GoalProgress.isDone(4, 5))
        assertTrue(GoalProgress.isDone(5, 5))
        assertFalse("هدف بقيمة صفر مش هدف", GoalProgress.isDone(0, 0))
    }

    @Test
    fun epochDayMatchesTheLocalCalendarDay() {
        val date = LocalDate.of(2026, 12, 17)
        val millis = date.atTime(23, 30).atZone(zone).toInstant().toEpochMilli()
        assertEquals(date.toEpochDay(), GoalProgress.epochDayOf(millis, zone))
    }
}
