package com.mindy.app

import com.mindy.app.data.prefs.WorkSchedule
import com.mindy.app.reminder.WorkStartReminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** حساب تنبيهي الشغل: قبل الميعاد بنص ساعة وفي الميعاد، على أيام العمل المحفوظة. */
class WorkStartReminderTest {

    private val weekdays = WorkSchedule(
        enabled = true,
        days = setOf(1, 2, 3, 4, 5),
        startMinute = 9 * 60,
        endMinute = 17 * 60
    )

    @Test
    fun sameDayWhenStartIsStillAhead() {
        val now = LocalDateTime.of(2026, 12, 16, 8, 0) // الأربعاء
        assertEquals(LocalDateTime.of(2026, 12, 16, 9, 0), WorkStartReminder.nextStart(weekdays, now))
        assertEquals(
            LocalDateTime.of(2026, 12, 16, 8, 30),
            WorkStartReminder.beforeTime(WorkStartReminder.nextStart(weekdays, now)!!)
        )
    }

    @Test
    fun nextWorkDayAfterStartPassed() {
        val now = LocalDateTime.of(2026, 12, 16, 10, 0)
        assertEquals(LocalDateTime.of(2026, 12, 17, 9, 0), WorkStartReminder.nextStart(weekdays, now))
    }

    @Test
    fun weekendIsSkipped() {
        val fridayEvening = LocalDateTime.of(2026, 12, 18, 20, 0)
        assertEquals(LocalDateTime.of(2026, 12, 21, 9, 0), WorkStartReminder.nextStart(weekdays, fridayEvening))
    }

    @Test
    fun disabledOrEmptyScheduleHasNoAlert() {
        assertNull(WorkStartReminder.nextStart(weekdays.copy(enabled = false), LocalDateTime.of(2026, 12, 16, 8, 0)))
        assertNull(WorkStartReminder.nextStart(weekdays.copy(days = emptySet()), LocalDateTime.of(2026, 12, 16, 8, 0)))
    }

    @Test
    fun leadIsEditableAndDefaultIsThirty() {
        val start = LocalDateTime.of(2026, 12, 16, 9, 0)
        assertEquals(LocalDateTime.of(2026, 12, 16, 8, 30), WorkStartReminder.beforeTime(start))
        assertEquals(LocalDateTime.of(2026, 12, 16, 8, 45), WorkStartReminder.beforeTime(start, 15))
        assertEquals(LocalDateTime.of(2026, 12, 16, 8, 0), WorkStartReminder.beforeTime(start, 60))
    }

    @Test
    fun alertTitleFollowsSelectedLead() {
        assertEquals("بعد ربع ساعة يبدأ الشغل", WorkStartReminder.titleFor(15))
        assertEquals("بعد نص ساعة يبدأ الشغل", WorkStartReminder.titleFor(30))
        assertEquals("بعد تلاتة أرباع الساعة يبدأ الشغل", WorkStartReminder.titleFor(45))
        assertEquals("بعد ساعة يبدأ الشغل", WorkStartReminder.titleFor(60))
        assertEquals("بعد 10 دقيقة يبدأ الشغل", WorkStartReminder.titleFor(10))
    }

    @Test
    fun labelIsTwentyFourHour() {
        assertEquals("09:05", WorkStartReminder.timeLabel(LocalDateTime.of(LocalDate.of(2026, 12, 16), java.time.LocalTime.of(9, 5))))
    }
}
