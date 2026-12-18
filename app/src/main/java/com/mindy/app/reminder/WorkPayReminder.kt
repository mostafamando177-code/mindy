package com.mindy.app.reminder

import com.mindy.app.AppContainer
import com.mindy.app.util.WorkPay
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

/**
 * تنبيه يوم القبض عبر مسار المنبّهات المحلي نفسه الذي تستخدمه التذكيرات:
 * منبّه على الساعة 9:00 صباح يوم القبض، ويُعاد ضبطه عند إعادة تشغيل الجهاز أو تغيير
 * الوقت (BootReceiver)، وكل ست ساعات (الفحص الدوري)، وعند فتح التطبيق، وبعد أي تعديل
 * في الحضور أو السلف أو الأجر.
 */
object WorkPayReminder {

    const val REQUEST_CODE = 5_000_001
    const val NOTIFICATION_ID = 80001
    const val KIND_PAYDAY = "payday"
    const val HOUR = 9
    const val MINUTE = 0

    /**
     * يوم القبض اللي لسه قدامه وقت لتنبيه ٩ صباحًا.
     * لو النهارده يوم القبض والـ٩ عدّت، القبض القادم هو الشهر الجاي — بدل ما يفضل من غير منبّه.
     */
    fun nextAlertDay(now: java.time.LocalDateTime, paydayDay: Int): LocalDate {
        val next = WorkPay.nextPayday(now.toLocalDate(), paydayDay)
        val at = next.atTime(LocalTime.of(HOUR, MINUTE))
        return if (at.isAfter(now)) next
        else WorkPay.paydayIn(YearMonth.from(next).plusMonths(1), paydayDay)
    }

    /**
     * ضبط تنبيه يوم القبض. فيه وظائف نشطة؟ التنبيهات بتتضبط لكل وظيفة بهويتها،
     * ومفيش هوية "payday" قديمة جنبها — الهويتين كانوا بيعملوا منبّهين على نفس الـ٩:٠٠.
     */
    suspend fun armNext(container: AppContainer) = armPayday(container, cancelStaleIds = false)

    /** إعادة ضبط كاملة: نفس المسار، وكمان إلغاء هويات وظائف مش نشطة. */
    suspend fun armAll(
        container: AppContainer,
        settingsSnapshot: com.mindy.app.data.prefs.AppSettings? = null,
        jobsSnapshot: List<com.mindy.app.data.db.JobEntity>? = null
    ) = armPayday(container, cancelStaleIds = true, settingsSnapshot = settingsSnapshot, jobsSnapshot = jobsSnapshot)

    private suspend fun armPayday(
        container: AppContainer,
        cancelStaleIds: Boolean,
        settingsSnapshot: com.mindy.app.data.prefs.AppSettings? = null,
        jobsSnapshot: List<com.mindy.app.data.db.JobEntity>? = null
    ) {
        val settings = settingsSnapshot ?: container.settings.settings.first()
        val jobs = jobsSnapshot ?: runCatching { container.jobRepo.activeJobs() }.getOrDefault(emptyList())
        if (jobs.isEmpty()) {
            armLegacySingle(container)
            if (cancelStaleIds) cancelStale(container, emptySet())
            return
        }
        // هوية واحدة للقبض: القديمة بتتلغي دايمًا قبل ضبط هويات الوظائف.
        container.reminders.cancelIdentity(ReminderScheduler.IDENTITY_PAYDAY)
        jobs.forEach { job ->
            val paydayDay = com.mindy.app.util.JobScheduleResolver.paydayDay(job, settings.paydayDay)
            val next = nextAlertDay(java.time.LocalDateTime.now(), paydayDay)
            val triggerAt = next.atTime(LocalTime.of(HOUR, MINUTE))
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val text = textFor(container, YearMonth.from(next).minusMonths(1), job.id)
            container.reminders.scheduleFor(
                identity = ReminderScheduler.paydayIdentity(job.id),
                triggerAt = triggerAt,
                preferredCode = ReminderScheduler.paydayCode(job.id),
                title = "يوم القبض — ${job.name}",
                text = text,
                channel = Notifier.CHANNEL_REMINDERS,
                kind = KIND_PAYDAY
            )
        }
        if (cancelStaleIds) cancelStale(container, jobs.map { it.id }.toSet())
    }

    /** السلوك القديم: هوية واحدة لما مفيش وظائف (توافق مع 1.0.5). */
    private suspend fun armLegacySingle(container: AppContainer) {
        val settings = container.settings.settings.first()
        // يوم القبض بيتبع الوظيفة النشطة لو فيه وظائف، وإلا الإعدادات العامة.
        val paydayDay = runCatching { container.jobRepo.activeJobs().firstOrNull()?.paydayDay }
            .getOrNull() ?: settings.paydayDay
        val activeJobId = runCatching { container.jobRepo.activeJobs().firstOrNull()?.id }.getOrNull() ?: 0L
        val next = nextAlertDay(java.time.LocalDateTime.now(), paydayDay)
        val triggerAt = next.atTime(LocalTime.of(HOUR, MINUTE))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val text = textFor(container, YearMonth.from(next).minusMonths(1), activeJobId)
        container.reminders.scheduleFor(
            identity = ReminderScheduler.IDENTITY_PAYDAY,
            triggerAt = triggerAt,
            preferredCode = REQUEST_CODE,
            title = "يوم القبض",
            text = text,
            channel = Notifier.CHANNEL_REMINDERS,
            kind = KIND_PAYDAY
        )
    }

    suspend fun textFor(container: AppContainer, period: YearMonth, jobId: Long = 0L): String {
        val settings = container.settings.settings.first()
        val allEntries = container.workRepo.all()
        val allAdvances = container.workRepo.allAdvances()
        // نص التنبيه يخص الوظيفة النشطة: مفيش خلط بين وظيفتين في نفس الرقم.
        val entries = if (jobId > 0L) allEntries.filter { it.jobId == jobId } else allEntries
        val advances = if (jobId > 0L) allAdvances.filter { it.jobId == jobId } else allAdvances
        val deducted = WorkPay.advancesIn(advances, period)
        val days = WorkPay.daysIn(entries, period)
        val rest = WorkPay.restDaysIn(entries, period)
        val payable = WorkPay.payableExpected(entries, advances, period)
        val shortfall = WorkPay.shortfall(entries, advances, period)
        val currency = settings.currency
        return buildString {
            append("الفترة ${WorkPay.periodLabel(period)} • أيام عمل: $days • راحة: $rest")
            append(" • المتوقع: ${formatMoney(payable)} $currency")
            if (deducted > 0) append(" (بعد خصم سلف ${formatMoney(deducted)})")
            if (shortfall > 0) append(" • سلف أكبر من أجر الفترة بمقدار ${formatMoney(shortfall)} $currency ومحتاجة تسوية")
            append(". الرقم تقديري من تسجيلاتك.")
        }
    }

    fun formatMoney(value: Double): String {
        val rounded = Math.round(value * 100.0) / 100.0
        return if (rounded == rounded.toLong().toDouble()) rounded.toLong().toString() else String.format("%.2f", rounded)
    }

    /** إلغاء منبّه قبض وظيفة واحدة بالكود الثابت كمان، مش بالهوية بس. */
    fun cancelJob(container: AppContainer, jobId: Long) {
        runCatching {
            container.reminders.cancel(ReminderScheduler.paydayCode(jobId))
            container.reminders.cancelIdentity(ReminderScheduler.paydayIdentity(jobId))
        }
    }

    private fun cancelStale(container: AppContainer, activeIds: Set<Long>) {
        runCatching {
            container.reminders.registry.identities()
                .filter { it.startsWith("pay:job:") }
                .forEach { identity ->
                    val id = identity.substringAfterLast(':').toLongOrNull() ?: return@forEach
                    if (id !in activeIds) {
                        container.reminders.cancelIdentity(identity)
                        runCatching { container.reminders.cancel(ReminderScheduler.paydayCode(id)) }
                    }
                }
        }
    }
}
