package com.mindy.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.mindy.app.data.db.EventEntity
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.util.Dates
import java.time.LocalDate
import java.time.LocalTime

class ReminderScheduler(private val context: Context) {

    /** سجل الهويات: بيخلّينا نلغي منبّهات قديمة ونمنع تكرار الأرقام. */
    val registry = AlarmRegistry(context)

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TEXT = "extra_text"
        const val EXTRA_ID = "extra_id"
        const val EXTRA_CHANNEL = "extra_channel"
        const val EXTRA_KIND = "extra_kind"
        const val EXTRA_HABIT_ID = "extra_habit_id"
        const val EXTRA_HABIT_HOUR = "extra_habit_hour"
        const val EXTRA_HABIT_MINUTE = "extra_habit_minute"
        const val EXTRA_HABIT_DAYS = "extra_habit_days"

        const val KIND_TASK = "task"
        const val KIND_EVENT = "event"
        const val KIND_HABIT = "habit"
        const val KIND_TIMER = "timer"

        const val EXTRA_TIMER_STARTED = "extra_timer_started"
        const val EXTRA_TIMER_PLANNED = "extra_timer_planned"
        const val EXTRA_TIMER_TYPE = "extra_timer_type"
        const val EXTRA_TIMER_TASK = "timer_task"

        const val IDENTITY_TIMER = "timer"
        const val IDENTITY_PAYDAY = "payday"
        const val IDENTITY_WORK_BEFORE = "work:before"
        const val IDENTITY_WORK_AT = "work:at"

        /** هويات مستقلة لكل وظيفة: تنبيه قبل الشغل، تنبيه في الميعاد، وتنبيه يوم القبض. */
        fun workBeforeIdentity(jobId: Long): String = "work:before:job:$jobId"
        fun workAtIdentity(jobId: Long): String = "work:at:job:$jobId"
        fun paydayIdentity(jobId: Long): String = "pay:job:$jobId"

        fun workBeforeCode(jobId: Long): Int = 7_000_000 + (jobId % 50_000L).toInt()
        fun workAtCode(jobId: Long): Int = 7_100_000 + (jobId % 50_000L).toInt()
        fun paydayCode(jobId: Long): Int = 7_200_000 + (jobId % 50_000L).toInt()

        /** كل الهويات اللي بتخص وظيفة معيّنة. */
        fun jobIdentities(jobId: Long): List<String> =
            listOf(workBeforeIdentity(jobId), workAtIdentity(jobId), paydayIdentity(jobId))

        fun taskIdentity(taskId: Long): String = "task:$taskId"
        fun eventIdentity(eventId: Long): String = "event:$eventId"
        fun habitIdentity(habitId: Long): String = "habit:$habitId"

        fun taskRequestCode(taskId: Long): Int = 1_000_000 + (taskId % 100_000).toInt()
        fun eventRequestCode(eventId: Long): Int = 2_000_000 + (eventId % 100_000).toInt()
        fun habitRequestCode(habitId: Long): Int = 3_000_000 + (habitId % 100_000).toInt()
        const val TIMER_REQUEST_CODE = 4_000_001
    }

    private fun alarmManager(): AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    /**
     * الجدولة الأساسية. بترجع false لو الميعاد عدّى (ومابتسيبش منبّه قديم مكانه).
     * من غير هوية، الرقم اللي بتديه هو اللي بيتستخدم زي ما هو.
     */
    fun schedule(triggerAt: Long, requestCode: Int, title: String, text: String, channel: String, kind: String): Boolean =
        setAlarm(triggerAt, requestCode, title, text, channel, kind)

    /**
     * جدولة منبّه بهوية ثابتة: نفس الهوية = نفس رقم الطلب = تحديث مكانه مش تكرار،
     * ولو الميعاد بقى في الماضي بيتلغي بدل ما يفضل في الطابور.
     */
    fun scheduleFor(
        identity: String,
        triggerAt: Long,
        preferredCode: Int,
        title: String,
        text: String,
        channel: String,
        kind: String
    ): Boolean {
        if (triggerAt <= System.currentTimeMillis()) {
            cancelIdentity(identity)
            return false
        }
        val code = registry.codeFor(identity, preferredCode)
        return setAlarm(triggerAt, code, title, text, channel, kind)
    }

    private fun setAlarm(triggerAt: Long, requestCode: Int, title: String, text: String, channel: String, kind: String): Boolean {
        if (triggerAt <= System.currentTimeMillis()) return false
        val manager = alarmManager() ?: return false
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_TEXT, text)
            putExtra(EXTRA_ID, requestCode)
            putExtra(EXTRA_CHANNEL, channel)
            putExtra(EXTRA_KIND, kind)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
            if (exact) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
        } catch (e: SecurityException) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
        return true
    }

    fun scheduleDailyHabit(
        triggerAt: Long,
        habitId: Long,
        habitName: String,
        hour: Int,
        minute: Int,
        days: String = ""
    ): Boolean {
        val identity = habitIdentity(habitId)
        if (triggerAt <= System.currentTimeMillis()) {
            cancelIdentity(identity)
            return false
        }
        val manager = alarmManager() ?: return false
        val requestCode = registry.codeFor(identity, habitRequestCode(habitId))
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, "تذكير عادة")
            putExtra(EXTRA_TEXT, habitName)
            putExtra(EXTRA_ID, requestCode)
            putExtra(EXTRA_CHANNEL, Notifier.CHANNEL_HABITS)
            putExtra(EXTRA_KIND, KIND_HABIT)
            putExtra(EXTRA_HABIT_ID, habitId)
            putExtra(EXTRA_HABIT_HOUR, hour)
            putExtra(EXTRA_HABIT_MINUTE, minute)
            putExtra(EXTRA_HABIT_DAYS, days)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
            if (exact) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        } catch (e: SecurityException) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
        return true
    }

    fun cancel(requestCode: Int) {
        val manager = alarmManager() ?: return
        val intent = Intent(context, ReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        manager.cancel(pending)
        registry.forgetCode(requestCode)
    }

    /** إلغاء بالهوية: بيلغي الرقم اللي اتخصص للهوية دي فعلاً، مش رقم مفترض. */
    fun cancelIdentity(identity: String) {
        val code = registry.codeOf(identity) ?: return
        registry.forget(identity)
        val manager = alarmManager() ?: return
        val intent = Intent(context, ReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            code,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        manager.cancel(pending)
    }

    fun scheduleTimer(
        endAt: Long,
        label: String,
        startedAt: Long = 0L,
        plannedSeconds: Int = 0,
        type: String = "COUNTDOWN",
        taskId: Long = 0L
    ): Boolean {
        val manager = alarmManager() ?: return false
        val requestCode = registry.codeFor(IDENTITY_TIMER, TIMER_REQUEST_CODE)
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, "انتهى المؤقت")
            putExtra(EXTRA_TEXT, label)
            putExtra(EXTRA_ID, requestCode)
            putExtra(EXTRA_CHANNEL, Notifier.CHANNEL_TIMERS)
            putExtra(EXTRA_KIND, KIND_TIMER)
            putExtra(EXTRA_TIMER_STARTED, startedAt)
            putExtra(EXTRA_TIMER_PLANNED, plannedSeconds)
            putExtra(EXTRA_TIMER_TYPE, type)
            putExtra(EXTRA_TIMER_TASK, taskId)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
            if (exact) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, pending)
            else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, pending)
        } catch (e: SecurityException) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, pending)
        }
        return true
    }

    fun cancelTimer() = cancelIdentity(IDENTITY_TIMER)

    fun armTask(task: TaskEntity) {
        val identity = taskIdentity(task.id)
        if (task.isCompleted || task.dueAt == null) {
            cancelIdentity(identity)
            return
        }
        val lead = (task.remindMinutes ?: 0) * 60_000L
        scheduleFor(
            identity,
            task.dueAt - lead,
            taskRequestCode(task.id),
            "تذكير بمهمة",
            task.title,
            Notifier.CHANNEL_REMINDERS,
            KIND_TASK
        )
    }

    fun armEvent(event: EventEntity) {
        val lead = (event.remindMinutes ?: 0) * 60_000L
        scheduleFor(
            eventIdentity(event.id),
            event.startAt - lead,
            eventRequestCode(event.id),
            "تذكير بموعد",
            event.title,
            Notifier.CHANNEL_REMINDERS,
            KIND_EVENT
        )
    }

    fun armHabit(habit: HabitEntity) {
        val identity = habitIdentity(habit.id)
        if (habit.isArchived) {
            cancelIdentity(identity)
            return
        }
        val hour = habit.reminderHour ?: run {
            cancelIdentity(identity)
            return
        }
        val minute = habit.reminderMinute ?: 0
        val target = nextScheduledTrigger(habit, hour, minute) ?: run {
            cancelIdentity(identity)
            return
        }
        scheduleDailyHabit(target, habit.id, habit.name, hour, minute, habit.daysOfWeek)
    }

    /** أول موعد قادم يوافق الأيام المجدولة للعادة (خلال ١٤ يوماً) */
    fun nextScheduledTrigger(habit: HabitEntity, hour: Int, minute: Int): Long? {
        val today: LocalDate = LocalDate.now()
        for (offset in 0..13) {
            val candidate = today.plusDays(offset.toLong())
            val at = Dates.toMillis(candidate, LocalTime.of(hour, minute))
            if (at <= System.currentTimeMillis()) continue
            if (com.mindy.app.util.HabitSchedule.isScheduledOn(habit, candidate)) return at
        }
        return null
    }

    fun cancelHabit(habitId: Long) = cancelIdentity(habitIdentity(habitId))
}
