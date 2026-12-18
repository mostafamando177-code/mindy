package com.mindy.app.reminder

import com.mindy.app.AppContainer
import com.mindy.app.data.prefs.WorkSchedule
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * تنبيهان يوميان مرتبطان بميعاد بداية الشغل المحفوظ في التطبيق:
 * واحد قبل الميعاد بالمدة اللي تختارها من الإعدادات (افتراضي ٣٠ دقيقة)، وواحد في الميعاد نفسه.
 *
 * كل الحساب محلي، ويُعاد الضبط عند فتح التطبيق، وعند تغيير ميعاد الشغل،
 * وعند إعادة تشغيل الجهاز، وكل ست ساعات، وبعد إطلاق أي تنبيه (لليوم التالي).
 * لو الشغل متوقف من الإعدادات أو مفيش أيام محددة، يُلغى التنبيهان.
 */
object WorkStartReminder {

    const val REQUEST_BEFORE = 5_000_002
    const val REQUEST_AT = 5_000_003
    const val NOTIFICATION_BEFORE = 80002
    const val NOTIFICATION_AT = 80003
    const val KIND_WORK_BEFORE = "work_start_before"
    const val KIND_WORK_AT = "work_start_at"
    const val LEAD_MINUTES = 30

    /** أول بداية شغل قادمة بعد اللحظة الحالية، أو null لو الشغل متوقف أو مفيش أيام. */
    fun nextStart(schedule: WorkSchedule, now: LocalDateTime): LocalDateTime? {
        if (!schedule.enabled || schedule.days.isEmpty()) return null
        val time = LocalTime.of(schedule.startMinute / 60, schedule.startMinute % 60)
        for (offset in 0..7) {
            val date = now.toLocalDate().plusDays(offset.toLong())
            if (!schedule.isWorkDay(date.dayOfWeek.value)) continue
            val candidate = date.atTime(time)
            if (candidate.isAfter(now)) return candidate
        }
        return null
    }

    fun beforeTime(start: LocalDateTime, leadMinutes: Int = LEAD_MINUTES): LocalDateTime =
        start.minusMinutes(leadMinutes.toLong())

    /** عنوان التنبيه يقول المدة الحقيقية المختارة، مش نص ثابت على نص ساعة. */
    fun titleFor(leadMinutes: Int): String = when (leadMinutes) {
        15 -> "بعد ربع ساعة يبدأ الشغل"
        30 -> "بعد نص ساعة يبدأ الشغل"
        45 -> "بعد تلاتة أرباع الساعة يبدأ الشغل"
        60 -> "بعد ساعة يبدأ الشغل"
        else -> "بعد $leadMinutes دقيقة يبدأ الشغل"
    }

    fun timeLabel(start: LocalDateTime): String =
        String.format("%02d:%02d", start.hour, start.minute)

    /**
     * ضبط تنبيهات الشغل. فيه وظائف نشطة؟ هويات لكل وظيفة، ومفيش هويات عامة جنبها
     * (الهويتين كانوا بيعملوا منبّهين على نفس الميعاد). مفيش وظائف: السلوك القديم.
     */
    suspend fun armNext(container: AppContainer) = armSchedules(container, cancelStaleIds = false)

    /**
     * @param settingsSnapshot لقطة إعدادات واحدة عند الاستعادة، عشان الجدولة ما تخلطش
     *        بين إعدادات قبل الاستعادة وإعدادات بعدها.
     */
    suspend fun armAll(
        container: AppContainer,
        settingsSnapshot: com.mindy.app.data.prefs.AppSettings? = null,
        jobsSnapshot: List<com.mindy.app.data.db.JobEntity>? = null
    ) = armSchedules(container, cancelStaleIds = true, settingsSnapshot = settingsSnapshot, jobsSnapshot = jobsSnapshot)

    private suspend fun armSchedules(
        container: AppContainer,
        cancelStaleIds: Boolean,
        settingsSnapshot: com.mindy.app.data.prefs.AppSettings? = null,
        jobsSnapshot: List<com.mindy.app.data.db.JobEntity>? = null
    ) {
        val settings = settingsSnapshot ?: container.settings.settings.first()
        val jobs = jobsSnapshot ?: runCatching { container.jobRepo.activeJobs() }.getOrDefault(emptyList())
        if (jobs.isEmpty()) {
            armLegacySingle(container, settings)
            if (cancelStaleIds) cancelStale(container, emptySet())
            return
        }
        container.reminders.cancelIdentity(ReminderScheduler.IDENTITY_WORK_BEFORE)
        container.reminders.cancelIdentity(ReminderScheduler.IDENTITY_WORK_AT)
        val now = LocalDateTime.now()
        val lead = settings.workAlertLeadMinutes
        jobs.forEach { job ->
            val schedule = com.mindy.app.util.JobScheduleResolver.schedule(job, settings.workSchedule)
            val start = nextStart(schedule, now)
            val beforeId = ReminderScheduler.workBeforeIdentity(job.id)
            val atId = ReminderScheduler.workAtIdentity(job.id)
            if (start == null) {
                container.reminders.cancelIdentity(beforeId)
                container.reminders.cancelIdentity(atId)
                return@forEach
            }
            val label = timeLabel(start)
            val before = beforeTime(start, lead)
            if (!settings.workAlertBefore || !before.isAfter(now)) {
                container.reminders.cancelIdentity(beforeId)
            } else {
                container.reminders.scheduleFor(
                    identity = beforeId,
                    triggerAt = before.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    preferredCode = ReminderScheduler.workBeforeCode(job.id),
                    title = titleFor(lead),
                    text = "${job.name}: ميعاد شغلك $label بعد $lead دقيقة.",
                    channel = Notifier.CHANNEL_REMINDERS,
                    kind = KIND_WORK_BEFORE
                )
            }
            if (!settings.workAlertAtStart) {
                container.reminders.cancelIdentity(atId)
            } else {
                container.reminders.scheduleFor(
                    identity = atId,
                    triggerAt = start.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    preferredCode = ReminderScheduler.workAtCode(job.id),
                    title = "ميعاد الشغل",
                    text = "${job.name}: بدأ ميعاد شغلك $label.",
                    channel = Notifier.CHANNEL_REMINDERS,
                    kind = KIND_WORK_AT
                )
            }
        }
        if (cancelStaleIds) cancelStale(container, jobs.map { it.id }.toSet())
    }

    /** السلوك القديم بهوية واحدة (توافق مع 1.0.5). */
    private suspend fun armLegacySingle(container: AppContainer, settings: com.mindy.app.data.prefs.AppSettings) {
        val schedule = settings.workSchedule
        val now = LocalDateTime.now()
        val start = nextStart(schedule, now)
        if (start == null) {
            container.reminders.cancelIdentity(ReminderScheduler.IDENTITY_WORK_BEFORE)
            container.reminders.cancelIdentity(ReminderScheduler.IDENTITY_WORK_AT)
            return
        }
        val label = timeLabel(start)
        val lead = settings.workAlertLeadMinutes
        val before = beforeTime(start, lead)
        if (!settings.workAlertBefore) container.reminders.cancelIdentity(ReminderScheduler.IDENTITY_WORK_BEFORE)
        else if (before.isAfter(now)) {
            container.reminders.scheduleFor(
                identity = ReminderScheduler.IDENTITY_WORK_BEFORE,
                triggerAt = before.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                preferredCode = REQUEST_BEFORE,
                title = titleFor(lead),
                text = "ميعاد شغلك $label بعد $lead دقيقة. استعد قبل ما تبدأ.",
                channel = Notifier.CHANNEL_REMINDERS,
                kind = KIND_WORK_BEFORE
            )
        }
        if (!settings.workAlertAtStart) {
            container.reminders.cancelIdentity(ReminderScheduler.IDENTITY_WORK_AT)
            return
        }
        container.reminders.scheduleFor(
            identity = ReminderScheduler.IDENTITY_WORK_AT,
            triggerAt = start.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            preferredCode = REQUEST_AT,
            title = "ميعاد الشغل",
            text = "بدأ ميعاد شغلك $label.",
            channel = Notifier.CHANNEL_REMINDERS,
            kind = KIND_WORK_AT
        )
    }

    /**
     * إلغاء منبّهات وظيفة واحدة بالكود الثابت بتاعها، مش بالهوية بس.
     * الحذف أو الأرشفة لازم يشيل المنبّه حتى لو خريطة الهوية ضاعت أو اتغيّرت.
     */
    fun cancelJob(container: AppContainer, jobId: Long) {
        val scheduler = container.reminders
        runCatching {
            scheduler.cancel(ReminderScheduler.workBeforeCode(jobId))
            scheduler.cancelIdentity(ReminderScheduler.workBeforeIdentity(jobId))
            scheduler.cancel(ReminderScheduler.workAtCode(jobId))
            scheduler.cancelIdentity(ReminderScheduler.workAtIdentity(jobId))
        }
    }

    /** يلغي هويات الشغل اللي بتخص وظائف مش نشطة (اتأرشفت أو اتشالت). */
    private fun cancelStale(container: AppContainer, activeIds: Set<Long>) {
        val prefixes = listOf("work:before:job:", "work:at:job:")
        runCatching {
            container.reminders.registry.identities()
                .filter { identity -> prefixes.any { identity.startsWith(it) } }
                .forEach { identity ->
                    val id = identity.substringAfterLast(':').toLongOrNull() ?: return@forEach
                    if (id !in activeIds) {
                        // بالهوية وبالكود: أي واحدة فيهم تكفي لو التانية ضاعت.
                        container.reminders.cancelIdentity(identity)
                        runCatching {
                            container.reminders.cancel(ReminderScheduler.workBeforeCode(id))
                            container.reminders.cancel(ReminderScheduler.workAtCode(id))
                        }
                    }
                }
        }
    }
}
