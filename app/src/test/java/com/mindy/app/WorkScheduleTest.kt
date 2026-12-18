package com.mindy.app

import com.mindy.app.data.prefs.WorkSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** مواعيد الشغل: الترميز، التحقق، وأيام العمل. */
class WorkScheduleTest {

    @Test
    fun defaultsAreSundayToThursday() {
        val s = WorkSchedule()
        assertEquals(setOf(7, 1, 2, 3, 4), s.days)
        assertFalse(s.enabled)
        assertEquals(540, s.startMinute)
        assertEquals(1020, s.endMinute)
    }

    @Test
    fun workDayCheckRespectsEnabledFlag() {
        val on = WorkSchedule(enabled = true, days = setOf(7, 1, 2, 3, 4))
        assertTrue(on.isWorkDay(DayOfWeek.SUNDAY.value))
        assertTrue(on.isWorkDay(DayOfWeek.THURSDAY.value))
        assertFalse(on.isWorkDay(DayOfWeek.FRIDAY.value))
        assertFalse(on.copy(enabled = false).isWorkDay(DayOfWeek.SUNDAY.value))
    }

    @Test
    fun daysEncodeAndDecodeRoundTrip() {
        val s = WorkSchedule(days = setOf(6, 1, 3))
        assertEquals("1,3,6", s.encodeDays())
        assertEquals(setOf(1, 3, 6), WorkSchedule.decodeDays("1,3,6"))
        assertEquals(emptySet<Int>(), WorkSchedule.decodeDays(""))
        assertEquals(setOf(2), WorkSchedule.decodeDays("2, 9, x"))
    }

    /**
     * القاعدة الجديدة: النهاية الأصغر من البداية معناها وردية بتكمل تاني يوم،
     * فماب تتصلّحش لساعة واحدة.
     * ٦٠٠ (١٠:٠٠) لـ ٣٠٠ (٥:٠٠ تاني يوم) = ١٩ ساعة، و١٣٢٠ (١٠:٠٠ م) لـ ٣٠٠ = ٧ ساعات.
     */
    @Test
    fun endBeforeStartIsAnOvernightShiftAndIsNotRewritten() {
        val longOvernight = WorkSchedule(enabled = true, startMinute = 600, endMinute = 300).normalized()

        assertEquals("البداية زي ما هي", 600, longOvernight.startMinute)
        assertEquals("النهاية زي ما هي، مفيش تصليح لساعة", 300, longOvernight.endMinute)
        assertTrue(longOvernight.isOvernight)
        assertEquals("١٠:٠٠ لـ ٥:٠٠ تاني يوم = ١٩ ساعة", 19 * 60, longOvernight.durationMinutes())
        assertTrue("وردية ١٠لـ٥ مسموحة", longOvernight.isValid)

        val shortOvernight = WorkSchedule(enabled = true, startMinute = 22 * 60, endMinute = 5 * 60).normalized()
        assertTrue(shortOvernight.isOvernight)
        assertEquals("١٠:٠٠م لـ ٥:٠٠ص = ٧ ساعات", 7 * 60, shortOvernight.durationMinutes())
    }

    @Test
    fun invalidDaysAreDropped() {
        val fixed = WorkSchedule(days = setOf(0, 1, 8, 5)).normalized()
        assertEquals(setOf(1, 5), fixed.days)
    }

    @Test
    fun minuteFormattingUsesArabicPeriods() {
        assertEquals("9:00 ص", WorkSchedule.formatMinute(540))
        assertEquals("12:00 م", WorkSchedule.formatMinute(720))
        assertEquals("12:05 ص", WorkSchedule.formatMinute(5))
        assertEquals("5:30 م", WorkSchedule.formatMinute(1050))
    }

    @Test
    fun labelsDescribeDaysHoursAndDuration() {
        val s = WorkSchedule(enabled = true, days = setOf(7, 1, 2, 3, 4), startMinute = 540, endMinute = 1020)
        assertEquals("الأحد، الاثنين، الثلاثاء، الأربعاء، الخميس", s.daysLabel())
        assertEquals("9:00 ص – 5:00 م", s.hoursLabel())
        assertEquals("8 ساعات", s.durationLabel())
        assertEquals("غير مفعّلة", s.copy(enabled = false).summary())
    }

    @Test
    fun workDayMatchesCalendarDates() {
        val s = WorkSchedule(enabled = true, days = setOf(7, 1, 2, 3, 4))
        val sunday = LocalDate.of(2026, 12, 20)
        assertEquals(DayOfWeek.SUNDAY, sunday.dayOfWeek)
        assertTrue(s.isWorkDay(sunday.dayOfWeek.value))
        assertFalse(s.isWorkDay(sunday.plusDays(5).dayOfWeek.value))
    }
}
