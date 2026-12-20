package com.mindy.app.widget

import android.content.Context

/**
 * إعدادات كل نسخة ويدجت على حدة، محفوظة بمفتاح appWidgetId
 * (بتفضل بعد إعادة تشغيل الهاتف وبعد تحديث التطبيق لأنها في SharedPreferences).
 */
data class WidgetSettings(
    val showTasks: Boolean = true,
    val showMoney: Boolean = true,
    val showHabits: Boolean = true,
    val showReport: Boolean = true,
    val showNext: Boolean = true,
    val showWordmark: Boolean = true,
    val accentColor: Int = 0xFFD4AF37.toInt(),
    val backgroundAlpha: Int = 255
)

object WidgetPrefs {

    private const val FILE = "mindy_widgets"
    private const val KEY_PREFIX = "widget_"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(context: Context, widgetId: Int): WidgetSettings {
        val p = prefs(context)
        val d = WidgetSettings()
        return WidgetSettings(
            showTasks = p.getBoolean("${KEY_PREFIX}${widgetId}_tasks", d.showTasks),
            showMoney = p.getBoolean("${KEY_PREFIX}${widgetId}_money", d.showMoney),
            showHabits = p.getBoolean("${KEY_PREFIX}${widgetId}_habits", d.showHabits),
            showReport = p.getBoolean("${KEY_PREFIX}${widgetId}_report", d.showReport),
            showNext = p.getBoolean("${KEY_PREFIX}${widgetId}_next", d.showNext),
            showWordmark = p.getBoolean("${KEY_PREFIX}${widgetId}_wordmark", d.showWordmark),
            accentColor = p.getInt("${KEY_PREFIX}${widgetId}_accent", d.accentColor),
            backgroundAlpha = p.getInt("${KEY_PREFIX}${widgetId}_alpha", d.backgroundAlpha)
        )
    }

    fun save(context: Context, widgetId: Int, settings: WidgetSettings) {
        prefs(context).edit()
            .putBoolean("${KEY_PREFIX}${widgetId}_tasks", settings.showTasks)
            .putBoolean("${KEY_PREFIX}${widgetId}_money", settings.showMoney)
            .putBoolean("${KEY_PREFIX}${widgetId}_habits", settings.showHabits)
            .putBoolean("${KEY_PREFIX}${widgetId}_report", settings.showReport)
            .putBoolean("${KEY_PREFIX}${widgetId}_next", settings.showNext)
            .putBoolean("${KEY_PREFIX}${widgetId}_wordmark", settings.showWordmark)
            .putInt("${KEY_PREFIX}${widgetId}_accent", settings.accentColor)
            .putInt("${KEY_PREFIX}${widgetId}_alpha", settings.backgroundAlpha)
            .apply()
    }

    fun reset(context: Context, widgetId: Int) = save(context, widgetId, WidgetSettings())

    fun delete(context: Context, widgetId: Int) {
        prefs(context).edit().apply {
            listOf("tasks", "money", "habits", "report", "next", "wordmark", "accent", "alpha").forEach {
                remove("${KEY_PREFIX}${widgetId}_$it")
            }
        }.apply()
    }
}
