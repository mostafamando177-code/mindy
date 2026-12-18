package com.mindy.app.tools

object PercentTools {

    /** كم يساوي نسبة مئوية من قيمة */
    fun percentOf(percent: Double, value: Double): Double = value * percent / 100.0

    /** قيمة تمثل كم بالمئة من الكل */
    fun ratio(part: Double, whole: Double): Double? =
        if (whole == 0.0) null else part / whole * 100.0

    /** نسبة التغير من قيمة إلى أخرى */
    fun change(from: Double, to: Double): Double? =
        if (from == 0.0) null else (to - from) / from * 100.0

    /** قيمة بعد خصم نسبة */
    fun afterDiscount(value: Double, percent: Double): Double = value - percentOf(percent, value)

    /** قيمة بعد إضافة نسبة */
    fun afterIncrease(value: Double, percent: Double): Double = value + percentOf(percent, value)
}
