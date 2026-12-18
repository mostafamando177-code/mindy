package com.mindy.app.reminder

import com.mindy.app.AppContainer
import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.prefs.AppSettings
import com.mindy.app.util.JobScheduleResolver
import kotlinx.coroutines.flow.first

/**
 * إعادة جدولة كل المنبّهات بعد تغيير شامل في البيانات المحفوظة (استعادة نسخة احتياطية).
 *
 * القاعدة اللي بيمشي عليها: لقطة واحدة من الإعدادات والسجلات في أول الدالة، وكل الجدولة
 * والإلغاء بيتحسبوا من اللقطة دي. مفيش قراءة تانية في النص، فمستحيل الجدولة تخلط
 * بين إعدادات قبل الاستعادة وإعدادات بعدها.
 *
 * وبعد الجدولة بيتحسب «المتوقع» من نفس اللقطة: كل منبّه متوقع بيتسجل، وأي منبّه تاني
 * بيتلغي — بالهوية، وكمان بالكود الثابت بتاعه، عشان لو خريطة الهوية نفسها ضاعت
 * (استعادة بتبدّل السجلات) ما يفضلش منبّه قديم شغّال من غير ما حد يلاقيه.
 *
 * منبّه المؤقت مستثنى: حالته محفوظة في الإعدادات ومش جزء من سجلات النسخة، وبيعيد ضبطها
 * TimerRecovery عند فتح التطبيق أو إعادة تشغيل الجهاز.
 */
object ReminderRearm {

    suspend fun afterRestore(container: AppContainer) {
        val scheduler = container.reminders
        val registry = scheduler.registry

        // لقطة واحدة: إعدادات + كل السجلات اللي بتولّد منبّهات.
        val settings: AppSettings = container.settings.settings.first()
        val tasks = runCatching { container.taskRepo.all() }.getOrDefault(emptyList())
        val events = runCatching { container.eventRepo.all() }.getOrDefault(emptyList())
        val habits = runCatching { container.habitRepo.allHabits() }.getOrDefault(emptyList())
        val debts = runCatching { container.financeRepo.allDebts() }.getOrDefault(emptyList())
        val jobs = runCatching { container.jobRepo.activeJobs() }.getOrDefault(emptyList())

        val keep = mutableSetOf(
            ReminderScheduler.IDENTITY_TIMER,
            ReminderScheduler.IDENTITY_PAYDAY,
            ReminderScheduler.IDENTITY_WORK_BEFORE,
            ReminderScheduler.IDENTITY_WORK_AT
        )

        tasks.forEach { task ->
            keep += ReminderScheduler.taskIdentity(task.id)
            runCatching { scheduler.armTask(task) }
        }
        events.forEach { event ->
            keep += ReminderScheduler.eventIdentity(event.id)
            runCatching { scheduler.armEvent(event) }
        }
        habits.forEach { habit ->
            keep += ReminderScheduler.habitIdentity(habit.id)
            runCatching { scheduler.armHabit(habit) }
        }
        debts.forEach { debt ->
            keep += DebtReminder.identity(debt.id)
            runCatching { DebtReminder.arm(container, debt) }
        }
        jobs.forEach { job ->
            ReminderScheduler.jobIdentities(job.id).forEach { keep += it }
        }

        // الجدولة من نفس اللقطة، مش من قراءة تانية للإعدادات.
        runCatching { WorkStartReminder.armAll(container, settings, jobs) }
        runCatching { WorkPayReminder.armAll(container, settings, jobs) }

        // أي هوية مسجّلة ومش متوقعة تتلغي.
        (registry.identities() - keep).forEach { stale ->
            runCatching { scheduler.cancelIdentity(stale) }
        }

        // وأي منبّه شغل/قبض مش متوقع بيتلغي بكوده الثابت كمان، حتى لو الهوية نفسها ضاعت.
        runCatching { cancelUnexpectedWorkAlerts(container, settings, jobs) }
    }

    /**
     * يلغي منبّهات الشغل والقبض اللي اللقطة الحالية مش بتتوقعها.
     * الشغل بيتطلب لما الشغل يكون مفعّل وجدول الوظيفة فيه أيام والتنبيه نفسه مفتوح.
     */
    private fun cancelUnexpectedWorkAlerts(container: AppContainer, settings: AppSettings, jobs: List<JobEntity>) {
        val scheduler = container.reminders
        val activeIds = jobs.map { it.id }.toSet()
        val knownIds = activeIds + scheduler.registry.identities()
            .filter { it.startsWith("work:") || it.startsWith("pay:") }
            .mapNotNull { it.substringAfterLast(':').toLongOrNull() }

        if (jobs.isEmpty()) {
            // السلوك القديم بهوية واحدة: تلغي لو التنبيه مقفول.
            if (!settings.workAlertBefore) {
                scheduler.cancel(WorkStartReminder.REQUEST_BEFORE)
                scheduler.cancelIdentity(ReminderScheduler.IDENTITY_WORK_BEFORE)
            }
            if (!settings.workAlertAtStart) {
                scheduler.cancel(WorkStartReminder.REQUEST_AT)
                scheduler.cancelIdentity(ReminderScheduler.IDENTITY_WORK_AT)
            }
            return
        }

        knownIds.forEach { jobId ->
            val job = jobs.firstOrNull { it.id == jobId }
            val schedule = job?.let { JobScheduleResolver.schedule(it, settings.workSchedule) }
            val scheduled = schedule != null && schedule.enabled && schedule.days.isNotEmpty()
            val beforeWanted = job != null && scheduled && settings.workAlertBefore
            val atWanted = job != null && scheduled && settings.workAlertAtStart
            if (!beforeWanted) {
                scheduler.cancel(ReminderScheduler.workBeforeCode(jobId))
                scheduler.cancelIdentity(ReminderScheduler.workBeforeIdentity(jobId))
            }
            if (!atWanted) {
                scheduler.cancel(ReminderScheduler.workAtCode(jobId))
                scheduler.cancelIdentity(ReminderScheduler.workAtIdentity(jobId))
            }
            if (job == null) {
                scheduler.cancel(ReminderScheduler.paydayCode(jobId))
                scheduler.cancelIdentity(ReminderScheduler.paydayIdentity(jobId))
            }
        }
    }
}
