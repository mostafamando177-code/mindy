package com.mindy.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.mindy.app.MainActivity
import com.mindy.app.MindyApp
import com.mindy.app.R
import com.mindy.app.util.Dates
import com.mindy.app.util.Money
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * ويدجت MINDY 3.0 على شاشة الهاتف: أسود وذهبي.
 * بيعرض التاريخ، وعدد المهام المتبقية، وصافي الرصيد (نفس رقم المحفظة النقدية في التطبيق)،
 * وأقرب موعد. الأرقام بتتقرأ من نفس قاعدة البيانات المحلية — مفيش أي شبكة ولا نسخ بيانات.
 * بيتحدّث دوريًا كل نص ساعة (أقل مدة يسمح بيها أندرويد)، وفورًا مع كل فتح للتطبيق
 * أو تعديل بيانات من خلال [refresh].
 */
class MindyWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val views = buildViews(context)
                appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        /** تحديث كل ويدجتات MINDY بعد أي تغيير في البيانات (بيفشل بهدوء لو مفيش ويدجت). */
        fun refresh(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context) ?: return
                val component = ComponentName(context, MindyWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isEmpty()) return
                CoroutineScope(Dispatchers.IO).launch {
                    runCatching {
                        val views = buildViews(context)
                        ids.forEach { id -> manager.updateAppWidget(id, views) }
                    }
                }
            }
        }

        private suspend fun buildViews(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_mindy3)
            val app = context.applicationContext as? MindyApp
            val container = app?.container
            var pending = 0
            var balance = 0.0
            var currency = "ج.م"
            var nextLabel = ""
            if (container != null) {
                pending = runCatching { container.taskRepo.pendingCount().first() }.getOrDefault(0)
                balance = runCatching { container.walletRepo.netBalance() }.getOrDefault(0.0)
                currency = runCatching { container.settings.settings.first().currency }.getOrDefault("ج.م")
                val upcoming = runCatching { container.eventRepo.observeUpcoming(1).first() }.getOrDefault(emptyList())
                nextLabel = upcoming.firstOrNull()?.let { event ->
                    "${event.title} • ${Dates.relativeDayLabel(event.startAt)} ${Dates.formatTime(event.startAt)}"
                } ?: "مفيش مواعيد قريبة"
            }
            val now = LocalDateTime.now()
            views.setTextViewText(R.id.widget_date, Dates.formatDate(now.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()))
            views.setTextViewText(
                R.id.widget_greeting,
                if (com.mindy.app.util.Greeting.isMorning(now.toLocalTime())) "صباح الخير" else "مساء الخير"
            )
            views.setTextViewText(R.id.widget_tasks_value, pending.toString())
            views.setTextViewText(R.id.widget_balance_value, Money.format(balance, currency))
            views.setTextViewText(R.id.widget_next, nextLabel)

            val open = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                open,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            return views
        }
    }
}
