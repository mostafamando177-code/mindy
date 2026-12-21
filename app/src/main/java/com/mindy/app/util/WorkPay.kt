package com.mindy.app.util

import com.mindy.app.data.db.WorkAdvanceEntity
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.data.prefs.WorkSchedule
import java.time.LocalDate
import java.time.YearMonth

/**
 * قواعد الأجر وحضور الشغل — منطق خالص قابل للاختبار.
 *
 * قاعدة يوم القبض المعتمدة: يوم القبض هو اليوم رقم X من كل شهر (يُقصّ لآخر يوم في الشهر
 * لو كان الشهر أقصر). والمبلغ المتوقع في يوم القبض = مجموع أجر أيام الحضور المسجّلة في
 * الشهر الميلادي السابق كاملاً، لأن القبض يأتي بعد إغلاق الشهر.
 */
object WorkPay {

    fun paydayIn(month: YearMonth, paydayDay: Int): LocalDate {
        val day = paydayDay.coerceIn(1, 31).coerceAtMost(month.lengthOfMonth())
        return month.atDay(day)
    }

    /** أقرب يوم قبض قادم (أو اليوم نفسه لو هو يوم القبض). */
    fun nextPayday(today: LocalDate, paydayDay: Int): LocalDate {
        val thisMonth = paydayIn(YearMonth.from(today), paydayDay)
        return if (!thisMonth.isBefore(today)) thisMonth else paydayIn(YearMonth.from(today).plusMonths(1), paydayDay)
    }

    /** يوم القبض الخاص بفترة شهر: اليوم X من الشهر اللي بعده (مقصوص لآخر يوم في الشهر). */
    fun paydayForPeriod(month: YearMonth, paydayDay: Int): LocalDate =
        paydayIn(month.plusMonths(1), paydayDay)

    /**
     * هل مبلغ الفترة بقى مستحق؟ يعني يوم القبض بتاعها جه أو عدّى.
     * "مستحق" مش "اتدفع": التطبيق مش بيسجّل مبلغ مستلم مؤكد.
     */
    fun isDue(month: YearMonth, paydayDay: Int, today: LocalDate = LocalDate.now()): Boolean =
        !paydayForPeriod(month, paydayDay).isAfter(today)

    /** الشهر الذي يُدفع في يوم القبض القادم: الشهر السابق دائماً. */
    fun periodForPayday(today: LocalDate, paydayDay: Int): YearMonth =
        YearMonth.from(nextPayday(today, paydayDay)).minusMonths(1)

    /** أجر أيام العمل فقط: أيام الراحة المسجّلة أجرها صفر فلا تُحسب ولا تُخصم مرتين. */
    fun expectedFor(entries: List<WorkEntryEntity>, month: YearMonth): Double {
        val from = month.atDay(1).toEpochDay()
        val to = month.atEndOfMonth().toEpochDay()
        return entries.filter { it.epochDay in from..to && !it.isRest && !it.isAbsent }.sumOf { it.dayRate }
    }

    fun absentDaysIn(entries: List<WorkEntryEntity>, month: YearMonth): Int {
        val from = month.atDay(1).toEpochDay()
        val to = month.atEndOfMonth().toEpochDay()
        return entries.count { it.epochDay in from..to && it.isAbsent }
    }

    fun restDaysIn(entries: List<WorkEntryEntity>, month: YearMonth): Int {
        val from = month.atDay(1).toEpochDay()
        val to = month.atEndOfMonth().toEpochDay()
        return entries.count { it.epochDay in from..to && it.isRest }
    }

    /**
     * السلف المخصومة من الفترة = المتبقي على كل سلفة بعد السداد (القاعدة الثانية)،
     * مش المبلغ الأصلي: سلفة ٢٥٠ اتسدد منها ١٠٠ بتخصم ١٥٠ بس.
     */
    fun advancesIn(advances: List<WorkAdvanceEntity>, month: YearMonth): Double {
        val from = month.atDay(1).toEpochDay()
        val to = month.atEndOfMonth().toEpochDay()
        return PayRules.money(
            advances.filter { it.epochDay in from..to }
                .sumOf { PayRules.outstandingAdvance(it.amount, it.repaidAmount) }
        )
    }

    /** المتوقع الصافي = أجر أيام الحضور في الفترة ناقص السلف المسجّلة داخل نفس الفترة. */
    fun netExpected(
        entries: List<WorkEntryEntity>,
        advances: List<WorkAdvanceEntity>,
        month: YearMonth
    ): Double = expectedFor(entries, month) - advancesIn(advances, month)

    /** المتوقع القابل للعرض: لا يظهر مبلغ سالب. */
    fun payableExpected(
        entries: List<WorkEntryEntity>,
        advances: List<WorkAdvanceEntity>,
        month: YearMonth
    ): Double = netExpected(entries, advances, month).coerceAtLeast(0.0)

    /** نقص منفصل عندما تتجاوز السلف أجر الفترة (بدون أي سياسة سداد مفترضة). */
    fun shortfall(
        entries: List<WorkEntryEntity>,
        advances: List<WorkAdvanceEntity>,
        month: YearMonth
    ): Double = (advancesIn(advances, month) - expectedFor(entries, month)).coerceAtLeast(0.0)

    /**
     * أيام الخصم للمرتب الشهري من السجلات: الغياب المسجّل + الراحة المسجّلة في يوم مجدول.
     * الراحة في يوم مش مجدول مش خصم، والغياب والراحة في نفس اليوم بيتحسبوا مرة واحدة.
     */
    fun unpaidDaysForMonthly(
        entries: List<WorkEntryEntity>,
        month: YearMonth,
        schedule: WorkSchedule
    ): Int = PayRules.unpaidDeductionDays(
        month = month,
        schedule = schedule,
        absentDays = entries.filter { it.isAbsent }.map { it.epochDay }.toSet(),
        restDays = entries.filter { it.isRest }.map { it.epochDay }.toSet()
    )

    /** المكافآت المسجّلة في الشهر: بتزيد المتوقع الصافي، وبتظهر في سطر لوحدها. */
    fun rewardsIn(adjustments: List<com.mindy.app.data.db.PayAdjustmentEntity>, month: YearMonth): Double {
        val from = month.atDay(1).toEpochDay()
        val to = month.atEndOfMonth().toEpochDay()
        return PayRules.money(
            adjustments.filter {
                it.epochDay in from..to && it.kind == com.mindy.app.data.db.PayAdjustmentEntity.REWARD
            }.sumOf { it.amount }
        )
    }

    /** الخصومات المسجّلة في الشهر: بتنقص المتوقع الصافي، ومش بتختلط بخصم الغياب. */
    fun deductionsIn(adjustments: List<com.mindy.app.data.db.PayAdjustmentEntity>, month: YearMonth): Double {
        val from = month.atDay(1).toEpochDay()
        val to = month.atEndOfMonth().toEpochDay()
        return PayRules.money(
            adjustments.filter {
                it.epochDay in from..to && it.kind == com.mindy.app.data.db.PayAdjustmentEntity.DEDUCTION
            }.sumOf { it.amount }
        )
    }

    /**
     * المتوقع الصافي لفترة شهر: أجر أيام الحضور − السلف المتبقية + المكافآت − الخصومات.
     * الأجر هنا من الأيام المسجّلة (أجر اليوم المحفوظ)، والغياب والراحة بأجر صفر فمش بيتخصموا مرتين.
     */
    fun netFor(
        entries: List<WorkEntryEntity>,
        advances: List<WorkAdvanceEntity>,
        adjustments: List<com.mindy.app.data.db.PayAdjustmentEntity>,
        month: YearMonth
    ): Double = PayRules.money(
        expectedFor(entries, month) - advancesIn(advances, month) + rewardsIn(adjustments, month) - deductionsIn(adjustments, month)
    )

    fun periodLabel(month: YearMonth): String =
        "${month.atDay(1).dayOfMonth}/${month.monthValue}/${month.year} – ${month.atEndOfMonth().dayOfMonth}/${month.monthValue}/${month.year}"

    fun daysIn(entries: List<WorkEntryEntity>, month: YearMonth): Int {
        val from = month.atDay(1).toEpochDay()
        val to = month.atEndOfMonth().toEpochDay()
        return entries.count { it.epochDay in from..to && !it.isRest && !it.isAbsent }
    }

    /**
     * سلسلة وظيفة واحدة: القاعدة الوحيدة المستخدمة في شاشة الشغل والرئيسية مع بعض.
     * حضور فقط، الراحة المسجّلة لا تزيد ولا تقطع، الغياب المسجّل يقطع.
     */
    fun streakForJob(
        entries: List<WorkEntryEntity>,
        jobId: Long,
        schedule: WorkSchedule,
        today: LocalDate = LocalDate.now()
    ): Int {
        val ofJob = entries.filter { it.jobId == jobId }
        return streak(
            recordedDays = ofJob.filter { !it.isRest && !it.isAbsent }.map { it.epochDay }.toSet(),
            schedule = schedule,
            today = today,
            restDays = ofJob.filter { it.isRest }.map { it.epochDay }.toSet(),
            absentDays = ofJob.filter { it.isAbsent }.map { it.epochDay }.toSet()
        )
    }

    /**
     * سلسلة الحضور: أيام العمل المجدولة التي سُجّل فيها حضور متتابعة.
     * أيام الراحة في الجدول لا تقطع السلسلة، واليوم الحالي غير المسجّل لا يقطعها لأنه لم ينته بعد.
     */
    fun streak(
        recordedDays: Set<Long>,
        schedule: WorkSchedule,
        today: LocalDate,
        restDays: Set<Long> = emptySet(),
        absentDays: Set<Long> = emptySet(),
        maxLookbackDays: Int = 400
    ): Int = streakDetail(recordedDays, schedule, today, restDays, absentDays, maxLookbackDays).count

    /**
     * السلسلة بأيامها: بيرجع نفس عدد [streak] ومعاه أيام الحضور اللي بتكوّنها (من الأقدم للأحدث)،
     * عشان الصف اللي تحت الرقم يعرض أيام السلسلة نفسها بدل عدد ثابت.
     */
    fun streakDetail(
        recordedDays: Set<Long>,
        schedule: WorkSchedule,
        today: LocalDate,
        restDays: Set<Long> = emptySet(),
        absentDays: Set<Long> = emptySet(),
        maxLookbackDays: Int = 400
    ): StreakDetail {
        var count = 0
        var day = today
        var steps = 0
        val counted = mutableListOf<Long>()
        while (steps < maxLookbackDays) {
            val epochDay = day.toEpochDay()
            val isWorkday = if (schedule.enabled) schedule.days.contains(day.dayOfWeek.value) else true
            when {
                absentDays.contains(epochDay) -> break // غياب صريح: يقطع السلسلة
                restDays.contains(epochDay) -> Unit // يوم راحة مسجّل: لا يزيد ولا يقطع
                isWorkday && recordedDays.contains(epochDay) -> {
                    count++
                    counted.add(epochDay)
                }
                isWorkday && day != today -> break
            }
            day = day.minusDays(1)
            steps++
        }
        return StreakDetail(count, counted.sorted())
    }

    /** هل اليوم مجدول كيوم شغل؟ */
    fun isWorkday(date: LocalDate, schedule: WorkSchedule): Boolean =
        if (schedule.enabled) schedule.days.contains(date.dayOfWeek.value) else true

    /** عدد أيام السلسلة + أيام الحضور اللي بتكوّنها. */
    data class StreakDetail(val count: Int, val days: List<Long>)
}
