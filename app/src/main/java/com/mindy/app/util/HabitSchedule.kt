package com.mindy.app.util

import com.mindy.app.data.db.HabitEntity
import java.time.LocalDate

/**
 * جدولة العادات: أيام محددة في الأسبوع (ISO: الاثنين=١ ... الأحد=٧) أو هدف أسبوعي.
 * كل الدوال نقية وقابلة للاختبار.
 */
object HabitSchedule {

    val dayNames = mapOf(
        1 to "الاثنين",
        2 to "الثلاثاء",
        3 to "الأربعاء",
        4 to "الخميس",
        5 to "الجمعة",
        6 to "السبت",
        7 to "الأحد"
    )

    fun parseDays(raw: String): Set<Int> =
        raw.split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()

    fun encodeDays(days: Set<Int>): String = days.filter { it in 1..7 }.sorted().joinToString(",")

    fun isScheduledOn(habit: HabitEntity, date: LocalDate): Boolean {
        if (habit.frequency == "WEEKLY") return true
        val days = parseDays(habit.daysOfWeek)
        if (days.isEmpty()) return true
        return days.contains(date.dayOfWeek.value)
    }

    fun isScheduledToday(habit: HabitEntity): Boolean = isScheduledOn(habit, LocalDate.now())

    /** عدد الأيام المتوقعة في نطاق (شامل الطرفين) */
    fun expectedInRange(habit: HabitEntity, fromEpochDay: Long, toEpochDay: Long): Int {
        if (fromEpochDay > toEpochDay) return 0
        val span = toEpochDay - fromEpochDay + 1
        if (habit.frequency == "WEEKLY") {
            val weeks = span.toDouble() / 7.0
            return Math.max(1, Math.round(weeks * habit.targetPerWeek).toInt())
        }
        val days = parseDays(habit.daysOfWeek)
        if (days.isEmpty()) return span.toInt()
        var count = 0
        var cursor = fromEpochDay
        while (cursor <= toEpochDay) {
            if (days.contains(LocalDate.ofEpochDay(cursor).dayOfWeek.value)) count++
            cursor++
        }
        return count
    }

    fun label(habit: HabitEntity): String {
        if (habit.frequency == "WEEKLY") return "${habit.targetPerWeek} مرات أسبوعيًا"
        val days = parseDays(habit.daysOfWeek)
        if (days.isEmpty()) return "كل يوم"
        if (days.size == 7) return "كل يوم"
        return days.sorted().mapNotNull { dayNames[it] }.joinToString("، ")
    }
}
