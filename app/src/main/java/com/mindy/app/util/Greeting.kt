package com.mindy.app.util

import java.time.LocalTime

/**
 * التحية بساعة مصر: صبح من 5:00 لـ 11:59، ومساء من 12:00 لـ 4:59.
 * الحد 12:00 ثابت بالاسم، وعليه اختبار عند 11:59 و12:00 عشان ما يتزحلقش تاني.
 */
object Greeting {
    const val MORNING_START_HOUR = 5
    const val EVENING_START_HOUR = 12

    fun isMorning(time: LocalTime): Boolean = time.hour in MORNING_START_HOUR until EVENING_START_HOUR
}
