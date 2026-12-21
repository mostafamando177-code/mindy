package com.mindy.app.tools

object TimeTools {

    fun toSeconds(hours: Int, minutes: Int, seconds: Int): Long =
        hours.toLong() * 3600 + minutes.toLong() * 60 + seconds.toLong()

    fun add(a: Long, b: Long): Long = a + b

    fun subtract(a: Long, b: Long): Long = a - b

    fun format(seconds: Long): String {
        val negative = seconds < 0
        val abs = if (negative) -seconds else seconds
        val h = abs / 3600
        val m = (abs % 3600) / 60
        val s = abs % 60
        val text = String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s)
        return if (negative) "-$text" else text
    }

    /** الفرق بين وقتين على مدار اليوم بالثواني (قد يكون سالباً) */
    fun differenceBetween(startSeconds: Long, endSeconds: Long): Long = endSeconds - startSeconds

    fun daysBetweenDates(fromEpochDay: Long, toEpochDay: Long): Long = toEpochDay - fromEpochDay
}
