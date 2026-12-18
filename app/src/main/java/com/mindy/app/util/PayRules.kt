package com.mindy.app.util

import com.mindy.app.data.prefs.WorkSchedule
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.round

/**
 * قواعد المرتب الجديدة التي وافق عليها المستخدم (٤ قواعد)، كحسابات نقيّة قابلة للاختبار:
 *
 * 1) خصم يوم غياب أو راحة غير مدفوعة من المرتب الشهري = المرتب ÷ عدد أيام الشغل المجدولة
 *    في الشهر نفسه (مش ÷ ٣٠).
 * 2) السلفة: بيتخصم المتبقي بعد السداد الجزئي، مش أصل السلفة.
 * 3) المكافآت والخصومات بتدخل في صافي المرتب المتوقع، وكل واحدة بسطر منفصل.
 * 4) الادخار حركة داخلية: المبلغ بينتقل من المحفظة للهدف، مش مصروف ومش تحويل خارجي.
 *
 * الأجر اليومي القديم (١٠.٥) ما بيتغيّرش: دوال WorkPay القديمة باقية زي ما هي،
 * والقواعد دي بتتطبّق على الوظائف والمرتب الشهري الجديدة بس.
 */
object PayRules {

    /** تقريب مبلغ لقرشين، بنفس طريقة باقي التطبيق. */
    fun money(value: Double): Double = round(value * 100.0) / 100.0

    /** عدد أيام الشغل المجدولة داخل الشهر، من جدول الوظيفة (أو الإعدادات كاحتياطي). */
    fun scheduledWorkdays(month: YearMonth, schedule: WorkSchedule): Int {
        if (!schedule.enabled || schedule.days.isEmpty()) return 0
        var count = 0
        var date = month.atDay(1)
        val last = month.atEndOfMonth()
        while (!date.isAfter(last)) {
            if (schedule.days.contains(date.dayOfWeek.value)) count++
            date = date.plusDays(1)
        }
        return count
    }

    /**
     * خصم الغياب أو الراحة غير المدفوعة من المرتب الشهري.
     * المقسوم عليه هو أيام الشغل المجدولة؛ لو صفر (مفيش جدول) الخصم صفر بدل قسمة على صفر.
     * النتيجة مش بتزيد عن المرتب نفسه.
     */
    fun monthlyDeduction(monthlyRate: Double, unpaidDays: Int, scheduledDays: Int): Double {
        if (monthlyRate <= 0.0 || unpaidDays <= 0 || scheduledDays <= 0) return 0.0
        val perDay = monthlyRate / scheduledDays
        return money((perDay * unpaidDays).coerceAtMost(monthlyRate))
    }

    /**
     * أيام الخصم من المرتب الشهري: كل غياب مسجّل، وكل راحة مسجّلة في يوم مجدول
     * (الراحة غير المدفوعة). اليوم المش مجدول في الجدول مش بيتخصم، واليوم اللي عليه
     * غياب وراحة مع بعض بيتحسب مرة واحدة.
     */
    fun unpaidDeductionDays(
        month: YearMonth,
        schedule: WorkSchedule,
        absentDays: Set<Long>,
        restDays: Set<Long>
    ): Int {
        val from = month.atDay(1).toEpochDay()
        val to = month.atEndOfMonth().toEpochDay()
        val candidates = (absentDays + restDays).filter { it in from..to }
        return candidates.count { day ->
            if (day in absentDays) return@count true
            val weekday = java.time.LocalDate.ofEpochDay(day).dayOfWeek.value
            schedule.enabled && schedule.days.contains(weekday)
        }
    }

    /**
     * صافي المرتب المتوقع: المرتب − خصم الغياب − السلف المتبقية + المكافآت − الخصومات.
     * السلفة بتتخصم بقيمتها المتبقية بس (بعد أي سداد جزئي).
     */
    fun expectedNet(
        monthlyRate: Double,
        unpaidDeduction: Double,
        outstandingAdvances: Double,
        rewards: Double,
        deductions: Double
    ): Double {
        val net = monthlyRate - unpaidDeduction - outstandingAdvances + rewards - deductions
        return money(net)
    }

    /** المتبقي على السلفة بعد السداد الجزئي، ومش بينزل تحت صفر. */
    fun outstandingAdvance(amount: Double, repaid: Double): Double =
        money((amount - repaid).coerceAtLeast(0.0))

    /** مجموع السلف المتبقية لدفعات متعددة — كل سلفة بتتحسب مرة واحدة بس. */
    fun outstandingAdvances(items: List<Pair<Double, Double>>): Double =
        money(items.sumOf { (amount, repaid) -> outstandingAdvance(amount, repaid) })

    /** حدود الشهر كأيام (للفلترة): أول يوم وآخر يوم. */
    fun monthBounds(month: YearMonth): Pair<LocalDate, LocalDate> = month.atDay(1) to month.atEndOfMonth()

    /** هل اليوم داخل الشهر؟ (حدود الفترة شاملة الطرفين). */
    fun inMonth(date: LocalDate, month: YearMonth): Boolean =
        date.year == month.year && date.monthValue == month.monthValue

    /** اسم يوم الأسبوع بنفس ترقيم التطبيق: ١ = السبت ... ٧ = الجمعة. */
    fun appDayOfWeek(date: LocalDate): Int = when (date.dayOfWeek) {
        DayOfWeek.SATURDAY -> 1
        DayOfWeek.SUNDAY -> 2
        DayOfWeek.MONDAY -> 3
        DayOfWeek.TUESDAY -> 4
        DayOfWeek.WEDNESDAY -> 5
        DayOfWeek.THURSDAY -> 6
        DayOfWeek.FRIDAY -> 7
    }
}
