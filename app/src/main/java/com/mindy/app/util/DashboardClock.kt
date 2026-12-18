package com.mindy.app.util

import java.time.LocalTime
import java.util.Locale

/**
 * ساعة الشاشة الرئيسية: 12 ساعة مع علامة AM/PM صريحة بحروف لاتينية.
 * الطلب على ساعة الرئيسية بس؛ باقي توقيتات التطبيق بتفضل بصيغتها الحالية.
 */
object DashboardClock {

    fun format(time: LocalTime): String {
        val hour24 = time.hour
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val marker = if (hour24 < 12) "AM" else "PM"
        return String.format(Locale.US, "%d:%02d %s", hour12, time.minute, marker)
    }
}
