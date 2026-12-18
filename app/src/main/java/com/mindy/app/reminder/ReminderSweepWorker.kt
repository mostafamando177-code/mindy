package com.mindy.app.reminder

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mindy.app.MindyApp

class ReminderSweepWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        const val NAME = "mindy_reminder_sweep"
    }

    override suspend fun doWork(): Result {
        return try {
            val app = applicationContext as MindyApp
            val container = app.container
            val scheduler = ReminderScheduler(applicationContext)
            container.taskRepo.pendingWithDue().forEach { scheduler.armTask(it) }
            container.eventRepo.upcomingWithReminder().forEach { scheduler.armEvent(it) }
            container.habitRepo.allHabits().forEach { if (!it.isArchived) scheduler.armHabit(it) }
            // نفس التوليد في الفحص الدوري: بيغطي الأيام اللي التطبيق ما اتفتحش فيها.
            runCatching { container.taskSeries.ensureAll() }
            TimerRecovery.reconcile(container)
            runCatching { WorkPayReminder.armAll(container) }
            runCatching { WorkStartReminder.armAll(container) }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
