package com.mindy.app.util

/**
 * قرار تنبيه الميزانية: هل تجاوز الإنفاق حدًا جديدًا (٨٠٪ أو ١٠٠٪) بعد إضافة حركة؟
 * دالة نقية قابلة للاختبار.
 */
object BudgetAlert {

    const val WARN_PERCENT = 80
    const val OVER_PERCENT = 100

    fun crossedThreshold(before: Double, after: Double, limit: Double): Int? {
        if (limit <= 0.0) return null
        val beforePercent = before / limit * 100.0
        val afterPercent = after / limit * 100.0
        return when {
            beforePercent < OVER_PERCENT && afterPercent >= OVER_PERCENT -> OVER_PERCENT
            beforePercent < WARN_PERCENT && afterPercent >= WARN_PERCENT -> WARN_PERCENT
            else -> null
        }
    }

    fun messageFor(threshold: Int, label: String, spent: Double, limit: Double, currency: String): String =
        if (threshold >= OVER_PERCENT) {
            "تجاوزت $label: أنفقت ${Money.format(spent, currency)} من أصل ${Money.format(limit, currency)}."
        } else {
            "اقتربت من $label: أنفقت ${Money.format(spent, currency)} من أصل ${Money.format(limit, currency)}."
        }
}
