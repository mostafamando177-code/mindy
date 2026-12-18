package com.mindy.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mindy.app.MindyApp
import com.mindy.app.data.db.FocusSessionEntity
import com.mindy.app.util.Dates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

class ReminderReceiver : BroadcastReceiver() {

    /** أول يوم قادم يطابق جدول العادة (كل يوم إذا كانت الأيام فارغة) */
    private fun nextScheduledDay(days: String, hour: Int, minute: Int): Long? {
        val parsed = days.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..7 }.toSet()
        for (offset in 1..14) {
            val date = LocalDate.now().plusDays(offset.toLong())
            if (parsed.isEmpty() || parsed.contains(date.dayOfWeek.value)) {
                return Dates.toMillis(date, LocalTime.of(hour, minute))
            }
        }
        return null
    }

    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: "تذكير"
        val text = intent.getStringExtra(ReminderScheduler.EXTRA_TEXT).orEmpty()
        val id = intent.getIntExtra(ReminderScheduler.EXTRA_ID, 1)
        val channel = intent.getStringExtra(ReminderScheduler.EXTRA_CHANNEL)
            ?: Notifier.CHANNEL_REMINDERS
        val kind = intent.getStringExtra(ReminderScheduler.EXTRA_KIND).orEmpty()

        if (kind == WorkPayReminder.KIND_PAYDAY) {
            val pending = goAsync()
            val appContext = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val container = (appContext as com.mindy.app.MindyApp).container
                    val period = java.time.YearMonth.now().minusMonths(1)
                    val body = WorkPayReminder.textFor(container, period)
                    Notifier(appContext).notify(WorkPayReminder.NOTIFICATION_ID, "يوم القبض", body, channel)
                    WorkPayReminder.armAll(container)
                } catch (e: Exception) {
                    Notifier(appContext).notify(WorkPayReminder.NOTIFICATION_ID, title, text, channel)
                } finally {
                    pending.finish()
                }
            }
            return
        }

        Notifier(context).notify(id, title, text, channel)

        if (kind == WorkStartReminder.KIND_WORK_BEFORE || kind == WorkStartReminder.KIND_WORK_AT) {
            val pendingWork = goAsync()
            val appContextWork = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val container = (appContextWork as com.mindy.app.MindyApp).container
                    WorkStartReminder.armAll(container)
                } catch (e: Exception) {
                    // لا نوقف التنبيه الحالي بسبب فشل الجدولة القادمة
                } finally {
                    pendingWork.finish()
                }
            }
            return
        }

        if (kind == ReminderScheduler.KIND_TIMER) {
            val startedAt = intent.getLongExtra(ReminderScheduler.EXTRA_TIMER_STARTED, 0L)
            val planned = intent.getIntExtra(ReminderScheduler.EXTRA_TIMER_PLANNED, 0)
            val type = intent.getStringExtra(ReminderScheduler.EXTRA_TIMER_TYPE) ?: "COUNTDOWN"
            val timerTaskId = intent.getLongExtra(ReminderScheduler.EXTRA_TIMER_TASK, 0L)
            if (startedAt > 0L && planned > 0) {
                val pending = goAsync()
                val appContext = context.applicationContext
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val container = (appContext as MindyApp).container
                        container.focusRepo.save(
                            FocusSessionEntity(
                                type = type,
                                label = text,
                                startedAt = startedAt,
                                endedAt = System.currentTimeMillis(),
                                plannedSeconds = planned,
                                actualSeconds = planned,
                                isCompleted = true,
                                taskId = if (timerTaskId > 0L) timerTaskId else null
                            )
                        )
                    } catch (e: Exception) {
                    } finally {
                        pending.finish()
                    }
                }
            }
        }

        if (kind == ReminderScheduler.KIND_HABIT) {
            val habitId = intent.getLongExtra(ReminderScheduler.EXTRA_HABIT_ID, 0L)
            val hour = intent.getIntExtra(ReminderScheduler.EXTRA_HABIT_HOUR, -1)
            val minute = intent.getIntExtra(ReminderScheduler.EXTRA_HABIT_MINUTE, 0)
            if (habitId > 0 && hour in 0..23) {
                val days = intent.getStringExtra(ReminderScheduler.EXTRA_HABIT_DAYS).orEmpty()
                val next = nextScheduledDay(days, hour, minute)
                if (next != null) {
                    ReminderScheduler(context).scheduleDailyHabit(next, habitId, text, hour, minute, days)
                }
            }
        }
    }
}
