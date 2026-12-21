package com.mindy.app.data.prefs

/**
 * مواعيد الشغل: أيام العمل ووقت البداية والنهاية.
 * تُخزَّن محلياً في إعدادات التطبيق، وتدخل في النسخة الاحتياطية.
 */
data class WorkSchedule(
    val enabled: Boolean = false,
    val days: Set<Int> = DEFAULT_DAYS,
    val startMinute: Int = 9 * 60,
    val endMinute: Int = 17 * 60
) {
    fun isWorkDay(dayOfWeek: Int): Boolean = enabled && days.contains(dayOfWeek)

    fun daysLabel(): String =
        if (days.isEmpty()) com.mindy.app.ui.i18n.tr("لا توجد أيام محددة")
        else dayOrder.filter { days.contains(it) }.joinToString("، ") { dayName(it) }

    fun hoursLabel(): String = "${formatMinute(startMinute)} – ${formatMinute(endMinute)}"

    /** شغل بيعدّي نص الليل: النهاية أصغر من البداية، فالشغل بيكمل تاني يوم. */
    val isOvernight: Boolean get() = endMinute < startMinute

    /**
     * طول الوردية بالدقايق: نفس اليوم لو النهاية بعده، أو لحد تاني يوم لو النهاية أصغر.
     * بداية = نهاية معناها وردية بطول صفر، وهي الحالة الوحيدة اللي مش مسموحة.
     */
    fun durationMinutes(): Int = when {
        endMinute > startMinute -> endMinute - startMinute
        endMinute < startMinute -> endMinute + MINUTES_PER_DAY - startMinute
        else -> 0
    }

    /** رسالة الخطأ الوحيدة في مواعيد الشغل: وردية بطول صفر. */
    fun validationError(): String? =
        if (startMinute == endMinute) com.mindy.app.ui.i18n.tr("مدة الشغل لازم تكون أكبر من صفر.") else null

    val isValid: Boolean get() = validationError() == null

    fun durationLabel(): String {
        val minutes = durationMinutes()
        val hours = minutes / 60
        val rest = minutes % 60
        val hourWord = com.mindy.app.ui.i18n.tr("ساعة")
        val hoursWord = com.mindy.app.ui.i18n.tr("ساعات")
        val minuteWord = com.mindy.app.ui.i18n.tr("دقيقة")
        return when {
            hours > 0 && rest > 0 -> "$hours $hourWord $rest $minuteWord"
            hours > 0 -> "$hours $hoursWord"
            else -> "$rest $minuteWord"
        }
    }

    fun summary(): String =
        if (enabled) "${daysLabel()} • ${hoursLabel()}" else com.mindy.app.ui.i18n.tr("غير مفعّلة")

    fun encodeDays(): String = days.sorted().joinToString(",")

    /**
     * يعيد نسخة في المدى الصحيح: الساعات داخل اليوم والأيام داخل 1..7.
     * ومابيغيّرش النهاية: النهاية الأصغر من البداية معناها وردية بتكمل تاني يوم،
     * مش غلط يتصلّح لوحده — التصليح الصامت كان بيحوّل ٦م–١٢ص لساعة واحدة.
     */
    fun normalized(): WorkSchedule = copy(
        days = days.filter { it in 1..7 }.toSet(),
        startMinute = startMinute.coerceIn(0, MINUTES_PER_DAY - 1),
        endMinute = endMinute.coerceIn(0, MINUTES_PER_DAY - 1)
    )

    companion object {
        /**
         * قاعدة واحدة للوردية الصالحة، بتستخدمها الشاشة والمخزن والاستعادة:
         * البداية والنهاية لازم يكونوا في اليوم، ومش متساويين — وردية بطول صفر مش وردية.
         */
        fun isValidHours(startMinute: Int, endMinute: Int): Boolean =
            startMinute in 0..(23 * 60 + 59) &&
                endMinute in 0..(23 * 60 + 59) &&
                startMinute != endMinute

        const val MINUTES_PER_DAY = 24 * 60

        /** الأحد أول الأسبوع كما هو متعارف عليه في مصر. */
        val dayOrder = listOf(7, 1, 2, 3, 4, 5, 6)
        val DEFAULT_DAYS: Set<Int> = setOf(7, 1, 2, 3, 4)

        private val names = mapOf(
            1 to "الاثنين",
            2 to "الثلاثاء",
            3 to "الأربعاء",
            4 to "الخميس",
            5 to "الجمعة",
            6 to "السبت",
            7 to "الأحد"
        )

        fun dayName(dayOfWeek: Int): String =
            com.mindy.app.ui.i18n.tr(names[dayOfWeek] ?: "")

        fun decodeDays(raw: String): Set<Int> =
            raw.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..7 }.toSet()

        fun formatMinute(minute: Int): String {
            val total = minute.coerceIn(0, 23 * 60 + 59)
            val hour24 = total / 60
            val minuteOfHour = total % 60
            val period = com.mindy.app.ui.i18n.tr(if (hour24 < 12) "ص" else "م")
            // منتصف الليل بيتكتب 00:xx (مش 12:xx) عشان يتفرق بوضوح عن الظهر 12:xx،
            // وساعة الظهر تفضل 12:xx. غير كده الساعة بنظام 12 ساعة عادي.
            val hourText = when {
                hour24 == 0 -> "00"
                hour24 % 12 == 0 -> "12"
                else -> (hour24 % 12).toString()
            }
            return "$hourText:${minuteOfHour.toString().padStart(2, '0')} $period"
        }
    }
}
