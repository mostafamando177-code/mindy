package com.mindy.app.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.mindy.app.MainActivity
import com.mindy.app.MindyApp
import com.mindy.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class Notifier(private val context: Context) {

    /** كتابة سجل الإشعارات في الخلفية — ما تعطّلش إظهار الإشعار نفسه. */
    private val historyScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun record(title: String, text: String, channel: String) {
        val app = context.applicationContext as? MindyApp ?: return
        historyScope.launch {
            runCatching { app.container.notifications.record(title, text, channel) }
        }
    }

    companion object {
        const val CHANNEL_REMINDERS = "mindy_reminders"
        const val CHANNEL_TIMERS = "mindy_timers"
        const val CHANNEL_HABITS = "mindy_habits"
        const val ID_ONGOING_TIMER = 90001
    }

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val reminders = NotificationChannel(
            CHANNEL_REMINDERS,
            "التذكيرات والمواعيد",
            NotificationManager.IMPORTANCE_HIGH
        ).apply { description = "تذكير بالمهام والمواعيد" }
        val timers = NotificationChannel(
            CHANNEL_TIMERS,
            "المؤقتات وجلسات التركيز",
            NotificationManager.IMPORTANCE_LOW
        ).apply { description = "حالة المؤقت أثناء العمل في الخلفية" }
        val habits = NotificationChannel(
            CHANNEL_HABITS,
            "تذكير العادات",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "تذكير يومي بالعادات" }
        manager.createNotificationChannel(reminders)
        manager.createNotificationChannel(timers)
        manager.createNotificationChannel(habits)
    }

    private fun contentIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun notify(id: Int, title: String, text: String, channel: String = CHANNEL_REMINDERS) {
        ensureChannels()
        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent())
        try {
            NotificationManagerCompat.from(context).notify(id, builder.build())
            // بعد ما الإشعار يظهر فعلاً، نحفظه في السجل المحلي للشاشة.
            record(title, text, channel)
        } catch (e: SecurityException) {
            // إذن الإشعارات غير ممنوح - لا نكسر التطبيق
        }
    }

    fun showOngoingTimer(title: String, text: String, endAt: Long, countDown: Boolean) {
        ensureChannels()
        val builder = NotificationCompat.Builder(context, CHANNEL_TIMERS)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentIntent())
            .setWhen(endAt)
            .setUsesChronometer(true)
            .setChronometerCountDown(countDown)
        try {
            NotificationManagerCompat.from(context).notify(ID_ONGOING_TIMER, builder.build())
        } catch (e: SecurityException) {
        }
    }

    fun cancel(id: Int) {
        try {
            NotificationManagerCompat.from(context).cancel(id)
        } catch (e: SecurityException) {
        }
    }
}
