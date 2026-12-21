package com.mindy.app.util

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

object Dates {

    val arabic: Locale = Locale("ar")
    private fun locale(): Locale =
        if (com.mindy.app.ui.i18n.Lang.current == "EN") Locale.US else arabic
    val zone: ZoneId get() = ZoneId.systemDefault()

    private fun dayMonthYear(): DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", locale())
    private fun shortDate(): DateTimeFormatter = DateTimeFormatter.ofPattern("d/M/yyyy", locale())
    private fun timeFormat(): DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", locale())
    private fun dayName(): DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE", locale())
    private fun monthYear(): DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", locale())

    fun toLocalDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    fun toLocalDateTime(millis: Long): LocalDateTime = Instant.ofEpochMilli(millis).atZone(zone).toLocalDateTime()
    fun toMillis(date: LocalDate, time: LocalTime = LocalTime.MIDNIGHT): Long =
        date.atTime(time).atZone(zone).toInstant().toEpochMilli()

    fun startOfDay(date: LocalDate = LocalDate.now()): Long = toMillis(date, LocalTime.MIDNIGHT)
    fun endOfDay(date: LocalDate = LocalDate.now()): Long = toMillis(date, LocalTime.MAX)
    fun startOfToday(): Long = startOfDay(LocalDate.now())

    fun startOfWeek(date: LocalDate = LocalDate.now()): LocalDate {
        var d = date
        while (d.dayOfWeek != DayOfWeek.SATURDAY) d = d.minusDays(1)
        return d
    }

    fun startOfMonth(ym: YearMonth = YearMonth.now()): Long = toMillis(ym.atDay(1))
    fun endOfMonth(ym: YearMonth = YearMonth.now()): Long = toMillis(ym.atEndOfMonth(), LocalTime.MAX)
    fun monthKey(date: LocalDate = LocalDate.now()): String =
        String.format(Locale.US, "%04d-%02d", date.year, date.monthValue)

    fun formatDate(millis: Long): String = toLocalDate(millis).format(dayMonthYear())
    fun formatShortDate(millis: Long): String = toLocalDate(millis).format(shortDate())
    fun formatTime(millis: Long): String {
        val time = toLocalDateTime(millis)
        if (com.mindy.app.ui.i18n.Lang.current == "EN") return time.format(timeFormat())
        // العربي: 12 ساعة + «ص/م» بأرقام لاتينية زي باقي التطبيق، بدل AM/PM الإنجليزي.
        val hour = time.hour
        val display = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        val suffix = if (hour < 12) "ص" else "م"
        return String.format(Locale.US, "%d:%02d %s", display, time.minute, suffix)
    }
    fun formatDateTime(millis: Long): String = "${formatDate(millis)} • ${formatTime(millis)}"
    fun formatDayName(millis: Long): String = toLocalDate(millis).format(dayName())
    fun formatMonthYear(date: LocalDate = LocalDate.now()): String = date.format(monthYear())

    fun relativeDayLabel(millis: Long): String {
        val today = LocalDate.now()
        val target = toLocalDate(millis)
        return when (ChronoUnit.DAYS.between(today, target)) {
            0L -> com.mindy.app.ui.i18n.tr("اليوم")
            1L -> com.mindy.app.ui.i18n.tr("غداً")
            -1L -> com.mindy.app.ui.i18n.tr("أمس")
            else -> formatDate(millis)
        }
    }

    fun isToday(millis: Long): Boolean = toLocalDate(millis) == LocalDate.now()
    fun isOverdue(millis: Long): Boolean = millis < System.currentTimeMillis()

    fun daysBetween(from: LocalDate, to: LocalDate): Long = ChronoUnit.DAYS.between(from, to)

    fun epochDay(date: LocalDate = LocalDate.now()): Long = date.toEpochDay()
    fun dateOfEpochDay(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)

    fun formatDuration(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%02d:%02d", m, s)
    }
}
