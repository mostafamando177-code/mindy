package com.mindy.app.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * حساب تكرار المهام: المرة الجاية بتحافظ على يوم السلسلة الأصلي (المرساة)،
 * فمهمة يوم ٣١ مش بتنزلق لآخر الشهر بعد أول شهر قصير.
 *
 * القاعدة: المهمة المتكررة متسجلة كسجل منفصل لكل مرة. إكمال مرة لا يعدّل
 * تاريخها المحفوظ، بل ينشئ سجل جديد للمرة الجاية.
 */
object TaskRepeat {

    const val NONE = "NONE"
    const val DAILY = "DAILY"
    const val WEEKLY = "WEEKLY"
    const val MONTHLY = "MONTHLY"
    const val YEARLY = "YEARLY"
    const val CUSTOM = "CUSTOM"

    val ALL = listOf(NONE, DAILY, WEEKLY, MONTHLY, YEARLY, CUSTOM)

    /** هل القاعدة معروفة؟ أي نص غريب يتعامل معاملة "بدون تكرار". */
    fun isRepeat(rule: String): Boolean = rule in ALL && rule != NONE

    /**
     * تاريخ المرة الجاية بعد [dueAt]. بيرجع null لو القاعدة بدون تكرار أو مش معروفة.
     * [every] هو الفاصل (يوم/أسبوع/شهر/سنة حسب القاعدة)، وأقل قيمة مقبولة ١.
     * [anchorEpochDay] هو يوم السلسلة الأصلي؛ صفر معناها خُد يوم [dueAt] نفسه.
     */
    fun nextDueAt(
        dueAt: Long,
        rule: String,
        every: Int,
        anchorEpochDay: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (!isRepeat(rule)) return null
        val step = every.coerceAtLeast(1)
        val current = Instant.ofEpochMilli(dueAt).atZone(zone)
        val currentDate = current.toLocalDate()
        val anchor = if (anchorEpochDay > 0L) LocalDate.ofEpochDay(anchorEpochDay) else currentDate
        val nextDate: LocalDate = when (rule) {
            DAILY, CUSTOM -> currentDate.plusDays(step.toLong())
            WEEKLY -> currentDate.plusWeeks(step.toLong())
            MONTHLY -> stepFrom(anchor, currentDate, step) { base, k -> base.plusMonths(k) }
            YEARLY -> stepFrom(anchor, currentDate, step) { base, k -> base.plusYears(k) }
            else -> null
        } ?: return null
        return nextDate.atTime(current.toLocalTime()).atZone(zone).toInstant().toEpochMilli()
    }

    /** يوم المرساة المحفوظ للمهمة، أو يوم الاستحقاق لو لسه مش محفوظ. */
    fun anchorFor(dueAt: Long, anchorEpochDay: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        if (anchorEpochDay > 0L) anchorEpochDay
        else Instant.ofEpochMilli(dueAt).atZone(zone).toLocalDate().toEpochDay()

    /** أول مضاعف للفاصل بعد التاريخ الحالي، محسوب من المرساة عشان اليوم ما ينزلقش. */
    private inline fun stepFrom(
        anchor: LocalDate,
        current: LocalDate,
        step: Int,
        plus: (LocalDate, Long) -> LocalDate
    ): LocalDate {
        var k = 1L
        while (k <= 600L) {
            val candidate = plus(anchor, k * step)
            if (candidate.isAfter(current)) return candidate
            k++
        }
        return plus(current, step.toLong())
    }
}
