package com.mindy.app

import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.util.WorkPay
import com.mindy.app.data.prefs.WorkSchedule
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/**
 * قاعدة السلسلة (streak) مكتوبة هنا كاختبار، عشان تفضل واضحة وثابتة:
 *
 * ١) السلسلة بتتحسب على أيام العمل المجدولة بس، راجعة من النهاردة للورا.
 * ٢) يوم حضور مسجّل: بيزوّد السلسلة.
 * ٣) يوم راحة مسجّل: ما بيزوّدش وما بيقطعش — بيعدّي.
 * ٤) غياب مسجّل: بيقطع السلسلة.
 * ٥) يوم شغل فات من غير أي تسجيل: بيقطع السلسلة.
 * ٦) النهاردة نفسها لو لسه مش مسجّلة: ما بتقطعش (اليوم ما خلصش).
 * ٧) الرقم اللي بيتعرض = عدد أيام الحضور اللي السلسلة بتضمها، وصف الشرايط بيعرض نفس الأيام.
 */
class StreakRuleTest {

    private val today = LocalDate.of(2026, 12, 20) // الأحد
    private val allDays = WorkSchedule(enabled = true, days = setOf(1, 2, 3, 4, 5, 6, 7), startMinute = 9 * 60, endMinute = 17 * 60)

    private fun entry(day: Int, rest: Boolean = false, absent: Boolean = false) = WorkEntryEntity(
        epochDay = LocalDate.of(2026, 12, day).toEpochDay(),
        dayRate = 300.0,
        isRest = rest,
        isAbsent = absent,
        jobId = 1L
    )

    @Test
    fun restInsideTheChainDoesNotBreakAndDoesNotCount() {
        // حضوره الحقيقي: 3..18 و20، ويوم 19 راحة.
        val entries = (3..18).map { entry(it) } + entry(19, rest = true) + entry(20)
        val detail = WorkPay.streakDetail(
            recordedDays = entries.filter { !it.isRest && !it.isAbsent }.map { it.epochDay }.toSet(),
            schedule = allDays,
            today = today,
            restDays = entries.filter { it.isRest }.map { it.epochDay }.toSet(),
            absentDays = entries.filter { it.isAbsent }.map { it.epochDay }.toSet()
        )
        assertEquals("١٦ يوم حضور من 3 لـ18 + 20 = ١٧", 17, detail.count)
        assertEquals("أيام السلسلة لازم تكون ١٧ يوم", 17, detail.days.size)
        assertEquals(LocalDate.of(2026, 12, 3).toEpochDay(), detail.days.first())
        assertEquals(LocalDate.of(2026, 12, 20).toEpochDay(), detail.days.last())
    }

    @Test
    fun absenceBreaksTheChain() {
        val entries = (3..18).map { entry(it) } + entry(19, absent = true) + entry(20)
        val count = WorkPay.streak(
            recordedDays = entries.filter { !it.isRest && !it.isAbsent }.map { it.epochDay }.toSet(),
            schedule = allDays,
            today = today,
            restDays = entries.filter { it.isRest }.map { it.epochDay }.toSet(),
            absentDays = entries.filter { it.isAbsent }.map { it.epochDay }.toSet()
        )
        assertEquals("غياب يوم 19 يقطع السلسلة، فالباقي يوم 20 بس", 1, count)
    }

    @Test
    fun unrecordedPastWorkdayBreaksTheChain() {
        val entries = (3..10).map { entry(it) } + entry(20)
        val count = WorkPay.streak(
            recordedDays = entries.map { it.epochDay }.toSet(),
            schedule = allDays,
            today = today
        )
        assertEquals("فيه أيام شغل فاتت من غير تسجيل، فالسلسلة يوم واحد", 1, count)
    }

    @Test
    fun todayNotRecordedYetKeepsYesterdaysChain() {
        val entries = (17..19).map { entry(it) }
        val count = WorkPay.streak(
            recordedDays = entries.map { it.epochDay }.toSet(),
            schedule = allDays,
            today = today
        )
        assertEquals("النهاردة لسه ما اتسجلتش، والسلسلة بتاعة 17..19 = ٣", 3, count)
    }

    @Test
    fun nonWorkdaysAreSkippedEntirely() {
        // جدول الشغل من الأحد للخميس: الجمعة (18) والسبت (19) مش أيام شغل.
        val schedule = WorkSchedule(
            enabled = true,
            days = setOf(7, 1, 2, 3, 4),
            startMinute = 9 * 60,
            endMinute = 17 * 60
        )
        val entries = listOf(entry(17), entry(20))
        val count = WorkPay.streak(
            recordedDays = entries.map { it.epochDay }.toSet(),
            schedule = schedule,
            today = today
        )
        assertEquals("17 و20 يومين شغل بحضور، والجمعة والسبت مش أيام شغل", 2, count)
    }
}
