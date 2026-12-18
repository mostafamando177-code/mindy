package com.mindy.app

import com.mindy.app.util.DashboardClock
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

/** ساعة الرئيسية: 12 ساعة بعلامة AM/PM صريحة، بالحالات الحدّية. */
class DashboardClockTest {

    @Test
    fun midnightAndNoonUseTwelveWithTheRightMarker() {
        assertEquals("12:00 AM", DashboardClock.format(LocalTime.MIDNIGHT))
        assertEquals("12:00 PM", DashboardClock.format(LocalTime.NOON))
        assertEquals("12:05 AM", DashboardClock.format(LocalTime.of(0, 5)))
        assertEquals("12:59 PM", DashboardClock.format(LocalTime.of(12, 59)))
    }

    @Test
    fun normalTimesAreTwelveHourWithMinutes() {
        assertEquals("10:46 AM", DashboardClock.format(LocalTime.of(10, 46)))
        assertEquals("10:46 PM", DashboardClock.format(LocalTime.of(22, 46)))
        assertEquals("1:07 PM", DashboardClock.format(LocalTime.of(13, 7)))
        assertEquals("11:59 PM", DashboardClock.format(LocalTime.of(23, 59)))
    }
}
