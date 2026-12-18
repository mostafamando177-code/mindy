package com.mindy.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mindy.app.MindyApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) return

        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val container = (appContext as MindyApp).container
                val scheduler = ReminderScheduler(appContext)
                container.taskRepo.pendingWithDue().forEach { scheduler.armTask(it) }
                container.eventRepo.upcomingWithReminder().forEach { scheduler.armEvent(it) }
                container.habitRepo.allHabits().forEach { if (!it.isArchived) scheduler.armHabit(it) }
                container.financeRepo.allDebts().forEach { if (!it.isSettled) DebtReminder.arm(container, it) }
                TimerRecovery.reconcile(container)
                WorkPayReminder.armAll(container)
                WorkStartReminder.armAll(container)
            } catch (e: Exception) {
                // لا نوقف عملية الإقلاع بسبب فشل إعادة الجدولة
            } finally {
                pending.finish()
            }
        }
    }
}
