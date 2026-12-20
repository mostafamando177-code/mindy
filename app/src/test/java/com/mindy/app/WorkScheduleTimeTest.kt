package com.mindy.app

import com.mindy.app.data.prefs.WorkSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * قراءة المواعيد والتفريق بين الصبح والمساء:
 * منتصف الليل 00:xx، الظهر 12:xx، ووردية بتعدّي منتصف الليل ساعتـها بتتحسب صح.
 */
class WorkScheduleTimeTest {

    @Test
    fun midnightReadsAsZeroNotTwelve() {
        assertEquals("00:00 ص", WorkSchedule.formatMinute(0))
        assertEquals("00:05 ص", WorkSchedule.formatMinute(5))
        assertEquals("00:30 ص", WorkSchedule.formatMinute(30))
    }

    @Test
    fun noonReadsAsTwelveNotZero() {
        assertEquals("12:00 م", WorkSchedule.formatMinute(12 * 60))
        assertEquals("12:05 م", WorkSchedule.formatMinute(12 * 60 + 5))
    }

    @Test
    fun morningAndEveningAreDistinguished() {
        assertEquals("6:00 ص", WorkSchedule.formatMinute(6 * 60))
        assertEquals("6:00 م", WorkSchedule.formatMinute(18 * 60))
        assertEquals("11:59 ص", WorkSchedule.formatMinute(11 * 60 + 59))
        assertEquals("11:59 م", WorkSchedule.formatMinute(23 * 60 + 59))
    }

    @Test
    fun overnightShiftFromSixPmToMidnightIsSixHours() {
        val shift = WorkSchedule(enabled = true, startMinute = 18 * 60, endMinute = 0)
        assertTrue("وردية بتعدّي منتصف الليل", shift.isOvernight)
        assertEquals(6 * 60, shift.durationMinutes())
        assertEquals("6:00 م – 00:00 ص", shift.hoursLabel())
    }

    @Test
    fun morningShiftFromSixAmToTwoPmIsEightHours() {
        val shift = WorkSchedule(enabled = true, startMinute = 6 * 60, endMinute = 14 * 60)
        assertFalse("وردية نهارية مش بتعدّي منتصف الليل", shift.isOvernight)
        assertEquals(8 * 60, shift.durationMinutes())
        assertEquals("6:00 ص – 2:00 م", shift.hoursLabel())
    }
}
