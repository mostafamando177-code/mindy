package com.mindy.app.util

import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.prefs.WorkSchedule

/**
 * جدول ويوم قبض كل وظيفة: الوظيفة بتاخد الأولوية على الإعدادات العامة،
 * وأي قيمة ناقصة أو غلط في الوظيفة بترجع للإعدادات بدل ما تكسر الحساب.
 *
 * الدالة نقيّة (بدون أندرويد) عشان قواعد الأولوية تتختبر لوحدها.
 */
object JobScheduleResolver {

    fun paydayDay(job: JobEntity?, fallback: Int): Int {
        if (job == null) return fallback
        return if (job.paydayDay in 1..31) job.paydayDay else fallback
    }

    fun schedule(job: JobEntity?, fallback: WorkSchedule): WorkSchedule {
        if (job == null) return fallback
        val days = job.workDays.split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()
        val start = job.startMinute.takeIf { it in 0..(23 * 60 + 59) } ?: fallback.startMinute
        val end = job.endMinute.takeIf { it in 0..(23 * 60 + 59) } ?: fallback.endMinute
        val effectiveDays = if (days.isEmpty()) fallback.days else days
        // لو الوظيفة نفسها محددة أيام صريحة، جدولها فعّال. لو مفيش أيام في الوظيفة،
        // مفتاح «مفعّلة/موقوفة» في الإعدادات هو اللي يحكم (وحفظ المواعيد بيفرّغ أيام الوظيفة
        // لما المستخدم يوقفها، فالمفتاح بيفضل شغّال).
        return WorkSchedule(
            enabled = effectiveDays.isNotEmpty() && (days.isNotEmpty() || fallback.enabled),
            days = effectiveDays,
            startMinute = start,
            endMinute = end
        ).normalized()
    }
}
