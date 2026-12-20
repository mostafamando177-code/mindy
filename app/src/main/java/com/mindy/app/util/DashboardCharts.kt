package com.mindy.app.util

import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.db.WorkAdvanceEntity
import com.mindy.app.data.db.WorkEntryEntity
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * أرقام الشاشة الرئيسية: الرسوم الشهرية، السلف، وحالات أيام الحضور.
 *
 * كل دالة هنا نقيّة وبتاخد السجلات المحفوظة زي ما هي، فالحساب بيتختبر لوحده
 * والشاشة بترسم بس. قاعدة منع الازدواج: المصروفات من حركات المصروف بس،
 * والسلف من سجل سلف الشغل بس، ومفيش إضافة تلقائية للمرتب المتوقع على الدخل.
 */
object DashboardCharts {

    enum class Bucket { DAY, WEEK }

    /** عمود واحد في رسم المصروفات: فترة بتاريخ بدايتها ونهايتها وإجماليها. */
    data class ExpensePoint(
        val startDay: Long,
        val endDay: Long,
        val total: Double,
        /** فترة الأسبوع الأخيرة ممكن تكون ناقصة (مثلاً ٢٩–٣١). */
        val isPartial: Boolean
    )

    /** عمود واحد في رسم السلف: يوم فيه عمليات سلف. */
    data class AdvancePoint(
        /** أول يوم في الفترة المعروضة (يوم واحد في التقسيم اليومي، أو بداية الأسبوع). */
        val startDay: Long,
        /** آخر يوم في الفترة؛ بيساوي startDay في التقسيم اليومي. */
        val endDay: Long,
        val totalOriginal: Double,
        val count: Int
    )

    /** حالة يوم في شريط الحضور: الرمز والنص بيتحسبوا من نفس القيمة. */
    enum class DayState { PRESENT, REST, ABSENT, UNRECORDED }

    /** حالة سطر السلسلة: تقدّم، سلسلة اتقطعت بسبب يوم مش مسجّل، أو بداية جديدة. */
    enum class StreakNote { PROGRESS, BROKEN_CHAIN, NEW_START }

    /**
     * السلسلة صفر ومعاها أيام حضور مسجّلة في آخر عشرة = يوم شغل فات من غير تسجيل،
     * فالسطر بيقول السبب بدل ما يبدأ من جديد كأن مفيش تاريخ.
     */
    fun streakNoteFor(streak: Int, presentInLastTen: Int): StreakNote = when {
        streak > 0 -> StreakNote.PROGRESS
        presentInLastTen > 0 -> StreakNote.BROKEN_CHAIN
        else -> StreakNote.NEW_START
    }

    /**
     * خلية يوم في صف السلسلة. [scheduled] = اليوم ده يوم شغل في جدول الوظيفة.
     * الحضور في يوم مش مجدول بيتعلّم بنقطة بدل النار، فعدد النيرات يساوي رقم السلسلة بالظبط.
     */
    data class DayCell(val epochDay: Long, val state: DayState, val scheduled: Boolean = true)

    fun dayOf(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate().toEpochDay()

    /** فترات الشهر: يومي، أو أسبوعي من يوم ١ (١–٧، ٨–١٤، …). */
    fun buckets(month: YearMonth, bucket: Bucket): List<Pair<Long, Long>> {
        val first = month.atDay(1).toEpochDay()
        val last = month.atEndOfMonth().toEpochDay()
        if (bucket == Bucket.DAY) return (first..last).map { it to it }
        val out = mutableListOf<Pair<Long, Long>>()
        var start = first
        while (start <= last) {
            val end = minOf(start + 6, last)
            out += start to end
            start = end + 1
        }
        return out
    }

    /**
     * رسم المصروفات لشهر: كل حركة مصروف بتنحسب مرة واحدة في يومها.
     * الدخل والسلف مش مصروفات ومش داخلين هنا.
     */
    fun expensePoints(
        month: YearMonth,
        bucket: Bucket,
        expenses: List<TransactionEntity>,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<ExpensePoint> {
        val byDay = expenses
            .filter { it.type == "EXPENSE" }
            .groupBy { dayOf(it.date, zone) }
            .mapValues { (_, rows) -> rows.sumOf { it.amount } }
        return buckets(month, bucket).map { (start, end) ->
            val total = (start..end).sumOf { byDay[it] ?: 0.0 }
            ExpensePoint(
                startDay = start,
                endDay = end,
                total = PayRules.money(total),
                isPartial = end - start + 1 < 7 && bucket == Bucket.WEEK
            )
        }
    }

    fun expenseTotal(points: List<ExpensePoint>): Double = PayRules.money(points.sumOf { it.total })

    /** إجمالي مصروفات الشهر من نفس السجلات — لازم يساوي مجموع الرسم بالظبط. */
    fun expenseTotalForMonth(month: YearMonth, expenses: List<TransactionEntity>, zone: ZoneId = ZoneId.systemDefault()): Double {
        val first = month.atDay(1).toEpochDay()
        val last = month.atEndOfMonth().toEpochDay()
        return PayRules.money(
            expenses.filter { it.type == "EXPENSE" }.filter { dayOf(it.date, zone) in first..last }.sumOf { it.amount }
        )
    }

    /**
     * رسم السلف: المبالغ الأصلية زي ما اتسجلت (مش المتبقي)، وعدد العمليات.
     * المرتب هو اللي بيخصم المتبقي، فالرسم هنا مش بيعيد حساب السداد.
     */
    fun advancePoints(
        month: YearMonth,
        advances: List<WorkAdvanceEntity>,
        bucket: Bucket = Bucket.DAY
    ): List<AdvancePoint> {
        val first = month.atDay(1).toEpochDay()
        val last = month.atEndOfMonth().toEpochDay()
        val inMonth = advances.filter { it.epochDay in first..last }
        return buckets(month, bucket).mapNotNull { (start, end) ->
            val rows = inMonth.filter { it.epochDay in start..end }
            if (rows.isEmpty()) {
                null
            } else {
                AdvancePoint(
                    startDay = start,
                    endDay = end,
                    totalOriginal = PayRules.money(rows.sumOf { it.amount }),
                    count = rows.size
                )
            }
        }
    }

    fun advancesTotal(points: List<AdvancePoint>): Double = PayRules.money(points.sumOf { it.totalOriginal })

    fun advancesCount(points: List<AdvancePoint>): Int = points.sumOf { it.count }

    /** عمليات يوم واحد من السلف، للكشف عند الضغط على العمود. */
    fun advanceOperationsOn(day: Long, advances: List<WorkAdvanceEntity>): List<WorkAdvanceEntity> =
        advances.filter { it.epochDay == day }.sortedByDescending { it.amount }

    /**
     * آخر عشرة أيام للوظيفة المختارة، الأحدث على اليمين:
     * حضور / راحة مسجّلة / غياب مسجّل / غير مسجّل.
     */
    fun lastTenDays(
        entries: List<WorkEntryEntity>,
        jobId: Long,
        today: LocalDate
    ): List<DayCell> {
        val ofJob = entries.filter { it.jobId == jobId }.associateBy { it.epochDay }
        return (9 downTo 0).map { back ->
            val day = today.minusDays(back.toLong()).toEpochDay()
            val entry = ofJob[day]
            val state = when {
                entry == null -> DayState.UNRECORDED
                entry.isAbsent -> DayState.ABSENT
                entry.isRest -> DayState.REST
                else -> DayState.PRESENT
            }
            DayCell(epochDay = day, state = state)
        }
    }

    /**
     * خلايا صف السلسلة: من أول يوم في السلسلة لحد النهاردة، بأقصى 20 خلية.
     * أيام الراحة اللي جوه المدى بتظهر برمزها، فالصف بيمثل نفس أيام الرقم اللي فوقه.
     */
    fun cellsForStreak(
        entries: List<com.mindy.app.data.db.WorkEntryEntity>,
        jobId: Long,
        streakDays: List<Long>,
        today: LocalDate,
        maxCells: Int = 14,
        isScheduled: (Long) -> Boolean = { true }
    ): List<DayCell> {
        if (streakDays.isEmpty()) return emptyList()
        val ofJob = entries.filter { it.jobId == jobId }.associateBy { it.epochDay }
        val last = today.toEpochDay()
        // البداية = أقدم يوم من أيام السلسلة اللي بيسعها الصف (بحد أقصى maxCells يوم سلسلة)،
        // مش آخر N يوم تقويمي: السلسلة بتعد أيام الشغل بس، فآخر 14 يوم تقويمي ممكن تحتوي
        // أيام سلسلة أقل من الرقم اللي فوق، وساعتها عدد النيرات ما يساويش الرقم.
        val ordered = streakDays.sorted()
        val firstShown = if (ordered.size <= maxCells) ordered.first() else ordered[ordered.size - maxCells]
        val start = minOf(firstShown, last)
        return (start..last).map { day ->
            val entry = ofJob[day]
            val state = when {
                entry == null -> DayState.UNRECORDED
                entry.isAbsent -> DayState.ABSENT
                entry.isRest -> DayState.REST
                else -> DayState.PRESENT
            }
            DayCell(epochDay = day, state = state, scheduled = isScheduled(day))
        }
    }

    fun symbolOf(state: DayState): String = when (state) {
        DayState.PRESENT -> "✓"
        DayState.REST -> "–"
        DayState.ABSENT -> "×"
        DayState.UNRECORDED -> "·"
    }
}

/**
 * مستويات الإنجاز: مصدر واحد للأرقام، بيتقرأ منه الكارت وأي تنبيه أو صوت بعدين.
 * الرقم اللي بيتقاس هو نفس رقم السلسلة المصحّح، مفيش حساب تاني.
 */
object StreakMilestones {

    val levels: List<Int> = listOf(3, 7, 14, 30, 60, 100)

    /** أعلى مستوى تم الوصول له، أو null لو لسه. */
    fun reached(streak: Int): Int? = levels.lastOrNull { streak >= it }

    /** المستوى الجاي، أو null لو وصل لآخر مستوى. */
    fun next(streak: Int): Int? = levels.firstOrNull { streak < it }

    /** الأيام المتبقية للمستوى الجاي، أو null لو خلص المستويات. */
    fun remainingToNext(streak: Int): Int? = next(streak)?.let { it - streak }

    /** هل اليوم ده بالظبط وصل مستوى؟ نقطة واحدة لحفلة الإنجاز. */
    fun justReached(streak: Int): Int? = levels.firstOrNull { it == streak }
}
