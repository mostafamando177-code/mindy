package com.mindy.app

import com.mindy.app.util.Dates
import com.mindy.app.util.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class MoneyAndDatesTest {

    @Test
    fun formatsMoneyWithGrouping() {
        assertEquals("1,234.50 ج.م", Money.format(1234.5, "ج.م"))
        assertEquals("1,000 ج.م", Money.format(1000.0, "ج.م"))
        assertEquals("0 ج.م", Money.format(0.0, "ج.م"))
        assertEquals("-250.25 ج.م", Money.format(-250.25, "ج.م"))
    }

    @Test
    fun parsesAmounts() {
        assertEquals(12.5, Money.parse("12.5")!!, 0.0001)
        assertEquals(12.5, Money.parse("12,5")!!, 0.0001)
        assertNull(Money.parse("abc"))
        assertNull(Money.parse(""))
    }

    @Test
    fun dayBoundariesAreConsistent() {
        val date = LocalDate.of(2026, 3, 15)
        val start = Dates.toMillis(date, LocalTime.MIDNIGHT)
        assertEquals(date, Dates.toLocalDate(start))
        assertTrue(Dates.endOfDay(date) > start)
        assertEquals(date, Dates.toLocalDate(Dates.endOfDay(date)))
    }

    @Test
    fun weekStartsOnSaturday() {
        val wednesday = LocalDate.of(2026, 3, 18)
        val start = Dates.startOfWeek(wednesday)
        assertEquals(java.time.DayOfWeek.SATURDAY, start.dayOfWeek)
        assertEquals(LocalDate.of(2026, 3, 14), start)
    }

    @Test
    fun monthKeyFormat() {
        assertEquals("2026-03", Dates.monthKey(LocalDate.of(2026, 3, 1)))
    }

    @Test
    fun formatsDurations() {
        assertEquals("01:05", Dates.formatDuration(65))
        assertEquals("1:01:05", Dates.formatDuration(3665))
    }
}
