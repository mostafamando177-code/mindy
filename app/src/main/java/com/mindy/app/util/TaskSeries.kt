package com.mindy.app.util

import java.time.ZoneId

/**
 * تخطيط سلاسل المهام المتكررة: كل مرة ليها رقم داخل السلسلة، والمرة الجاية
 * بتتحسب من آخر مرة موجودة، مش من عنوان المهمة ولا من تاريخ النهاردة.
 */
object TaskSeries {

    /** أقصى عدد مرات تتولد في التشغيل الواحد: يمنع أي حلقة طويلة لو التطبيق اتقفل شهور. */
    const val MAX_PER_RUN = 31

    data class Occurrence(val index: Int, val dueAt: Long)

    /** المرة الجاية بعد آخر مرة موجودة، سواء استحقت ولا لسه. */
    fun nextAfter(
        lastDueAt: Long,
        rule: String,
        every: Int,
        anchorEpochDay: Long,
        lastIndex: Int,
        zone: ZoneId = ZoneId.systemDefault()
    ): Occurrence? {
        val next = TaskRepeat.nextDueAt(lastDueAt, rule, every, anchorEpochDay, zone) ?: return null
        return Occurrence(lastIndex + 1, next)
    }

    /**
     * المرات اللي المفروض تتولد لحد [now]: كل مرة فاتت (متأخرة) ومرة واحدة جاية
     * عشان تبان في التقويم، وبحد أقصى [max].
     */
    fun dueAfter(
        lastDueAt: Long,
        rule: String,
        every: Int,
        anchorEpochDay: Long,
        lastIndex: Int,
        now: Long,
        max: Int = MAX_PER_RUN,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<Occurrence> {
        val out = ArrayList<Occurrence>()
        var due = lastDueAt
        var index = lastIndex
        while (out.size < max) {
            val next = TaskRepeat.nextDueAt(due, rule, every, anchorEpochDay, zone) ?: break
            index += 1
            out.add(Occurrence(index, next))
            due = next
            if (next > now) break
        }
        return out
    }
}
