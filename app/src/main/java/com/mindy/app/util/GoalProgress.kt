package com.mindy.app.util

import com.mindy.app.data.db.GoalSchema
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * حدود فترة الهدف والتقدّم نحوه.
 *
 * الأسبوع بيبدأ بنفس قاعدة التقويم في التطبيق (Dates.startOfWeek)، فمفيش قاعدتين مختلفتين،
 * والشهر بيبدأ أول يوم فيه.
 * التقدّم بيتحسب من تواريخ مسجّلة فعلًا، ومفيش أي تعديل على البيانات نفسها.
 */
object GoalProgress {

    data class Window(val fromMillis: Long, val toMillis: Long, val fromDay: Long, val toDay: Long)

    fun window(period: String, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): Window {
        val start: LocalDate = if (period == GoalSchema.PERIOD_MONTHLY) {
            YearMonth.from(today).atDay(1)
        } else {
            // نفس دالة التقويم بالحرف: أي تغيير في بداية الأسبوع بيوصل للاثنين مع بعض.
            Dates.startOfWeek(today)
        }
        val end: LocalDate = if (period == GoalSchema.PERIOD_MONTHLY) {
            YearMonth.from(today).atEndOfMonth()
        } else {
            start.plusDays(6)
        }
        return Window(
            fromMillis = start.atStartOfDay(zone).toInstant().toEpochMilli(),
            toMillis = end.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1,
            fromDay = start.toEpochDay(),
            toDay = end.toEpochDay()
        )
    }

    /** نسبة التقدم ٠..١، والقيمة المستهدفة الصفر بتتحسب صفر بدل قسمة على صفر. */
    fun fraction(current: Int, target: Int): Float {
        if (target <= 0) return 0f
        return (current.toFloat() / target.toFloat()).coerceIn(0f, 1f)
    }

    fun isDone(current: Int, target: Int): Boolean = target > 0 && current >= target

    /** تحويل تاريخ بالمللي إلى يوم، عشان نعدّ الأيام المسجلة بدون تكرار. */
    fun epochDayOf(millis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toEpochDay()
}
