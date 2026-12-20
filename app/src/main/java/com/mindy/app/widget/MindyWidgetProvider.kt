package com.mindy.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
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
 * ويدجت MINDY 3.0 على شاشة الهاتف: أسود وذهبي، وثلاثة أحجام حقيقية.
 *
 * - صغير: ملخص سريع لإنجاز اليوم.
 * - متوسط: المهام المتبقية وصافي الشهر وأقرب موعد.
 * - كبير: تقرير مختصر (مهام + عادات + مال) مع أقرب موعد.
 *
 * كل الأرقام بتيجي من نفس مصادر الرئيسية ومحرك الحسابات المركزي [com.mindy.app.util.Metrics]،
 * مفيش أي حساب خاص بالودجت. بيتحدّث فورًا مع كل فتح/خروج من التطبيق ومع تغيير الحجم،
 * ودوريًا كل نص ساعة من إعدادات الودجت.
 */
/** أحجام الودجت: كل حجم ليه layout ومحتوى. */
enum class WidgetSize { SMALL, MEDIUM, LARGE }

class MindyWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                appWidgetIds.forEach { id -> runCatching { updateOne(context, appWidgetManager, id) } }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching { updateOne(context, appWidgetManager, appWidgetId) }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        // زر التحديث اليدوي جوه الودجت.
        if (intent.action == ACTION_REFRESH) refresh(context)
    }

    companion object {

        const val ACTION_REFRESH = "com.mindy.app.widget.ACTION_REFRESH"

        fun sizeFor(minWidthDp: Int, minHeightDp: Int): WidgetSize = when {
            minHeightDp in 1..129 -> WidgetSize.SMALL
            minHeightDp in 130..199 -> WidgetSize.MEDIUM
            minHeightDp >= 200 -> WidgetSize.LARGE
            minWidthDp in 1..149 -> WidgetSize.SMALL
            else -> WidgetSize.MEDIUM
        }

        /** ترتيب البلوكات الافتراضي لكل حجم. */
        fun defaultOrder(size: WidgetSize): List<String> = when (size) {
            WidgetSize.LARGE -> listOf("stats", "report", "next")
            WidgetSize.MEDIUM -> listOf("stats", "next")
            WidgetSize.SMALL -> listOf("stats", "next")
        }

        /** الترتيب الفعلي: اللي المستخدم اختاره، وأي بلوك ناقص بيتضاف في آخر القائمة. */
        fun resolveOrder(size: WidgetSize, raw: String): List<String> {
            val defaults = defaultOrder(size)
            val chosen = raw.split(',').map { it.trim() }.filter { it in defaults }.distinct()
            return chosen + defaults.filter { it !in chosen }
        }

        /** بيضيف بلوكات الودجت بترتيب المستخدم (RemoteViews مابتدعمش ترتيب أبناء layout ثابت). */
        private fun addBlocks(context: Context, views: RemoteViews, size: WidgetSize, settings: WidgetSettings) {
            val pkg = context.packageName
            views.addView(R.id.widget_stack, RemoteViews(pkg, R.layout.widget_part_header))
            views.addView(R.id.widget_stack, RemoteViews(pkg, R.layout.widget_part_greeting))
            resolveOrder(size, settings.elementOrder).forEach { key ->
                val part = when (key) {
                    "stats" ->
                        if (size == WidgetSize.LARGE) R.layout.widget_part_stats_large
                        else R.layout.widget_part_stats_medium
                    "report" -> R.layout.widget_part_report
                    else -> R.layout.widget_part_next
                }
                views.addView(R.id.widget_stack, RemoteViews(pkg, part))
            }
        }

        private fun layoutOf(size: WidgetSize): Int = when (size) {
            WidgetSize.SMALL -> R.layout.widget_mindy_small
            WidgetSize.MEDIUM -> R.layout.widget_mindy3
            WidgetSize.LARGE -> R.layout.widget_mindy_large
        }

        /** تحديث كل ويدجتات MINDY بعد أي تغيير في البيانات (بيفشل بهدوء لو مفيش ويدجت). */
        fun refresh(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context) ?: return
                val component = ComponentName(context, MindyWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isEmpty()) return
                CoroutineScope(Dispatchers.IO).launch {
                    ids.forEach { id -> runCatching { updateOne(context, manager, id) } }
                }
            }
        }

        /** PendingIntent بيفتح التطبيق على قسم محدد. */
        private fun openApp(context: Context, route: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(WidgetNav.EXTRA_ROUTE, route)
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        /** زر التحديث اليدوي: broadcast للـprovider نفسه. */
        private fun refreshIntent(context: Context): PendingIntent {
            val intent = Intent(context, MindyWidgetProvider::class.java).setAction(ACTION_REFRESH)
            return PendingIntent.getBroadcast(
                context,
                200,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private suspend fun updateOne(context: Context, manager: AppWidgetManager, id: Int) {
            val options = runCatching { manager.getAppWidgetOptions(id) }.getOrNull()
            val width = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0
            val height = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 0
            manager.updateAppWidget(id, buildViews(context, sizeFor(width, height), id, width, height))
        }

        /**
         * نفس مصادر الرئيسية بالظبط: المهام المفتوحة، صافي الشهر (دخل − مصروف)، العادات،
         * أقرب موعد (حدث أو وردية من جدول الوظيفة المختارة)، وتقرير مختصر من نفس الأرقام.
         */
        internal suspend fun buildViews(
            context: Context,
            size: WidgetSize = WidgetSize.MEDIUM,
            widgetId: Int = 0,
            widthDp: Int = 0,
            heightDp: Int = 0
        ): RemoteViews {
            // إعدادات كل نسخة ويدجت: العناصر الظاهرة والألوان والخلفية وحجم الخط وترتيب البلوكات.
            val widgetSettings = WidgetPrefs.load(context, widgetId)
            val views = RemoteViews(
                context.packageName,
                if (size == WidgetSize.SMALL) R.layout.widget_mindy_small else R.layout.widget_stack
            )
            if (size != WidgetSize.SMALL) addBlocks(context, views, size, widgetSettings)
            val app = context.applicationContext as? MindyApp
            val container = app?.container
            var pending = 0
            var percent = 0
            var habitsDone = 0
            var habitsTotal = 0
            var balance = 0.0
            var currency = "ج.م"
            var nextLabel = "مفيش مواعيد قريبة"
            var report = ""
            var doneTasks = 0
            var totalTasks = 0
            if (container != null) {
                val settings = runCatching { container.settings.settings.first() }
                    .getOrDefault(com.mindy.app.data.prefs.AppSettings())
                currency = settings.currency
                val tasks = runCatching { container.taskRepo.all() }.getOrDefault(emptyList())
                val taskStats = com.mindy.app.util.Metrics.taskStats(
                    tasks = tasks,
                    nowMillis = System.currentTimeMillis(),
                    startOfTodayMillis = Dates.startOfToday()
                )
                pending = taskStats.pending
                percent = taskStats.percent
                doneTasks = taskStats.done
                totalTasks = taskStats.total
                val habits = runCatching { container.habitRepo.allHabits() }.getOrDefault(emptyList())
                val logs = runCatching { container.habitRepo.allLogs() }.getOrDefault(emptyList())
                val habitStats = com.mindy.app.util.Metrics.habitStats(habits, logs, Dates.epochDay())
                habitsDone = habitStats.done
                habitsTotal = habitStats.total
                balance = runCatching {
                    val range = com.mindy.app.data.repo.monthRange()
                    val tx = container.financeRepo.allTransactions()
                    com.mindy.app.util.Metrics.moneyStats(tx, range.first, range.second).net
                }.getOrDefault(0.0)
                // أقرب وردية: نفس دالة تنبيه بداية الشغل ونفس جدول الوظيفة (بما فيه أيام الشغل).
                val now = LocalDateTime.now()
                val nextShift = runCatching {
                    container.jobRepo.activeJobs()
                        .sortedBy { if (it.id == settings.selectedJobId) 0 else 1 }
                        .mapNotNull { job ->
                            val schedule = com.mindy.app.util.JobScheduleResolver.schedule(job, settings.workSchedule)
                            com.mindy.app.reminder.WorkStartReminder.nextStart(schedule, now)?.let { start -> job.name to start }
                        }
                        .minByOrNull { it.second }
                }.getOrNull()
                val nextEvent = runCatching { container.eventRepo.observeUpcoming(1).first().firstOrNull() }.getOrNull()
                val zone = java.time.ZoneId.systemDefault()
                val shiftMillis = nextShift?.second?.atZone(zone)?.toInstant()?.toEpochMilli()
                nextLabel = when {
                    nextEvent != null && (shiftMillis == null || nextEvent.startAt <= shiftMillis) -> {
                        val day = if (Dates.isToday(nextEvent.startAt)) "" else Dates.formatShortDate(nextEvent.startAt) + " · "
                        nextEvent.title + " • " + day + Dates.formatTime(nextEvent.startAt)
                    }
                    nextShift != null -> nextShift.first + " — شغل • " +
                        nextShift.second.format(
                            java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale("ar"))
                        )
                    else -> "مفيش مواعيد قريبة"
                }
                // تقرير مختصر من نفس الأرقام: مهام + عادات + أهداف باقية.
                val goalsRemaining = runCatching {
                    val goals = container.goalRepo.all().filter { !it.isArchived }
                    val work = container.workRepo.all()
                    com.mindy.app.util.Metrics.goalsRemaining(goals, tasks, work, logs)
                }.getOrDefault(0)
                val goalsText = when (goalsRemaining) {
                    0 -> "مفيش أهداف باقية"
                    1 -> "باقي هدف واحد"
                    2 -> "باقي هدفين"
                    in 3..10 -> "باقي $goalsRemaining أهداف"
                    else -> "باقي $goalsRemaining هدف"
                }
                report = "أنجزت $doneTasks من $totalTasks مهمة • التزمت بـ$habitsDone من $habitsTotal عادة • $goalsText"
            }
            val now = LocalDateTime.now()
            val settings = widgetSettings
            views.setTextViewText(R.id.widget_date, Dates.formatDate(now.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()))
            views.setTextViewText(R.id.widget_next, nextLabel)
            // كل حجم بيملا الحقول الموجودة في الـlayout بتاعه بس.
            when (size) {
                WidgetSize.SMALL -> {
                    views.setTextViewText(R.id.widget_percent, "$percent%")
                }
                WidgetSize.MEDIUM -> {
                    views.setTextViewText(
                        R.id.widget_greeting,
                        if (com.mindy.app.util.Greeting.isMorning(now.toLocalTime())) "صباح الخير" else "مساء الخير"
                    )
                    views.setTextViewText(R.id.widget_tasks_value, pending.toString())
                    views.setTextViewText(R.id.widget_balance_value, Money.format(balance, currency))
                }
                WidgetSize.LARGE -> {
                    views.setTextViewText(
                        R.id.widget_greeting,
                        if (com.mindy.app.util.Greeting.isMorning(now.toLocalTime())) "صباح الخير" else "مساء الخير"
                    )
                    views.setTextViewText(R.id.widget_tasks_value, pending.toString())
                    views.setTextViewText(R.id.widget_habits_value, "$habitsDone/$habitsTotal")
                    views.setTextViewText(R.id.widget_balance_value, Money.format(balance, currency))
                    views.setTextViewText(R.id.widget_report, report)
                    views.setViewVisibility(
                        R.id.widget_report_title,
                        if (settings.showReportTitle) android.view.View.VISIBLE else android.view.View.GONE
                    )
                }
            }

            fun applyAccent(vararg ids: Int) = ids.forEach { views.setTextColor(it, settings.accentColor) }
            if (size == WidgetSize.SMALL) {
                applyAccent(R.id.widget_percent)
                views.setViewVisibility(R.id.widget_next, if (settings.showNext) android.view.View.VISIBLE else android.view.View.GONE)
            } else if (size == WidgetSize.MEDIUM) {
                applyAccent(R.id.widget_tasks_value, R.id.widget_balance_value)
                views.setViewVisibility(R.id.widget_tasks_value, if (settings.showTasks) android.view.View.VISIBLE else android.view.View.GONE)
                views.setViewVisibility(R.id.widget_tasks_label, if (settings.showTasks) android.view.View.VISIBLE else android.view.View.GONE)
                views.setViewVisibility(R.id.widget_balance_value, if (settings.showMoney) android.view.View.VISIBLE else android.view.View.GONE)
                views.setViewVisibility(R.id.widget_balance_label, if (settings.showMoney) android.view.View.VISIBLE else android.view.View.GONE)
                views.setViewVisibility(R.id.widget_next, if (settings.showNext) android.view.View.VISIBLE else android.view.View.GONE)
            } else {
                applyAccent(R.id.widget_tasks_value, R.id.widget_habits_value, R.id.widget_balance_value)
                views.setViewVisibility(R.id.widget_tasks_value, if (settings.showTasks) android.view.View.VISIBLE else android.view.View.GONE)
                views.setViewVisibility(R.id.widget_habits_value, if (settings.showHabits) android.view.View.VISIBLE else android.view.View.GONE)
                views.setViewVisibility(R.id.widget_balance_value, if (settings.showMoney) android.view.View.VISIBLE else android.view.View.GONE)
                views.setViewVisibility(R.id.widget_report, if (settings.showReport) android.view.View.VISIBLE else android.view.View.GONE)
                views.setViewVisibility(R.id.widget_next, if (settings.showNext) android.view.View.VISIBLE else android.view.View.GONE)
            }
            if (size == WidgetSize.SMALL) {
                views.setViewVisibility(R.id.widget_wordmark, android.view.View.GONE)
            }
            // المساحة المتاحة بتحكم التفاصيل: كل ما الودجت يبقى أقصر، بنشيل الأقل أهمية.
            val veryShort = heightDp in 1..85
            val shortWidget = heightDp in 1..100
            if (size == WidgetSize.SMALL) {
                // 2×1 / 4×1: نسبة الإنجاز والتاريخ بس، والرقم بحجم يناسب الارتفاع.
                // الودجت العريض القصير (4×1) فيه مساحة أفقية كبيرة: نكبّر الرقم والتسمية شوية.
                val wideShort = veryShort && widthDp >= 200
                views.setTextViewTextSize(
                    R.id.widget_percent, android.util.TypedValue.COMPLEX_UNIT_SP,
                    when {
                        veryShort -> 19f
                        else -> 30f
                    }
                )
                views.setTextViewTextSize(
                    R.id.widget_percent_label, android.util.TypedValue.COMPLEX_UNIT_SP, 9f
                )
                // الودجت القصير جداً (73dp): صف العنوان لازم يصغر عشان التسمية تحت الرقم تبان كاملة.
                if (veryShort) {
                    views.setTextViewTextSize(R.id.widget_date, android.util.TypedValue.COMPLEX_UNIT_SP, 7f)
                    views.setTextViewTextSize(R.id.widget_refresh, android.util.TypedValue.COMPLEX_UNIT_SP, 9f)
                }
                // التسمية تفضل ظاهرة دايماً (الرقم من غير تسمية مش مفهوم).
                views.setViewVisibility(R.id.widget_percent_label, android.view.View.VISIBLE)
                if (shortWidget) views.setViewVisibility(R.id.widget_next, android.view.View.GONE)
            } else if (size == WidgetSize.MEDIUM) {
                // 4×2: العنوان الترحيبي بياخد مساحة سطر كامل، فبنشيله في الارتفاع المتوسط.
                if (heightDp in 1..125) views.setViewVisibility(R.id.widget_greeting, android.view.View.GONE)
            }
            // خلفية الكارت (بزوايا مدورة وحد ذهبي) وحجم الخط من إعدادات النسخة دي.
            views.setInt(
                R.id.widget_root,
                "setBackgroundResource",
                when (settings.backgroundStyle) {
                    1 -> R.drawable.widget_card_dark
                    2 -> R.drawable.widget_card_gray
                    else -> R.drawable.widget_card
                }
            )
            runCatching {
                views.setFloat(R.id.widget_root, "setAlpha", settings.backgroundAlpha / 255f)
            }
            if (settings.fontScale != 1f) {
                fun scale(id: Int, base: Float) = views.setTextViewTextSize(
                    id, android.util.TypedValue.COMPLEX_UNIT_SP, base * settings.fontScale
                )
                scale(R.id.widget_tasks_value, 22f)
                scale(R.id.widget_balance_value, 22f)
                scale(R.id.widget_next, 11f)
                if (size == WidgetSize.SMALL) scale(R.id.widget_percent, 28f)
                if (size == WidgetSize.LARGE) {
                    scale(R.id.widget_habits_value, 20f)
                    scale(R.id.widget_report, 11f)
                }
            }

            // كل عنصر بيفتح القسم بتاعه، وزر التحديث بيبعت أمر تحديث للويدجت.
            views.setOnClickPendingIntent(R.id.widget_root, openApp(context, com.mindy.app.ui.nav.Routes.DASHBOARD, 100))
            views.setOnClickPendingIntent(R.id.widget_date, openApp(context, com.mindy.app.ui.nav.Routes.CALENDAR, 101))
            when (size) {
                WidgetSize.SMALL -> {
                    views.setOnClickPendingIntent(R.id.widget_percent, openApp(context, com.mindy.app.ui.nav.Routes.TASKS, 102))
                }
                WidgetSize.MEDIUM -> {
                    views.setOnClickPendingIntent(R.id.widget_tasks_value, openApp(context, com.mindy.app.ui.nav.Routes.TASKS, 103))
                    views.setOnClickPendingIntent(R.id.widget_balance_value, openApp(context, com.mindy.app.ui.nav.Routes.FINANCE, 104))
                    views.setOnClickPendingIntent(R.id.widget_next, openApp(context, com.mindy.app.ui.nav.Routes.CALENDAR, 105))
                }
                WidgetSize.LARGE -> {
                    views.setOnClickPendingIntent(R.id.widget_tasks_value, openApp(context, com.mindy.app.ui.nav.Routes.TASKS, 106))
                    views.setOnClickPendingIntent(R.id.widget_habits_value, openApp(context, com.mindy.app.ui.nav.Routes.HABITS, 107))
                    views.setOnClickPendingIntent(R.id.widget_balance_value, openApp(context, com.mindy.app.ui.nav.Routes.FINANCE, 108))
                    views.setOnClickPendingIntent(R.id.widget_report, openApp(context, com.mindy.app.ui.nav.Routes.REPORTS, 109))
                    views.setOnClickPendingIntent(R.id.widget_next, openApp(context, com.mindy.app.ui.nav.Routes.CALENDAR, 110))
                }
            }
            views.setOnClickPendingIntent(R.id.widget_refresh, refreshIntent(context))
            return views
        }
    }
}
