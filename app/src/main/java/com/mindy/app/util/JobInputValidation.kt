package com.mindy.app.util

/** أخطاء إدخال شاشة الوظيفة، كل واحد ليه رسالة واحدة في الشاشة. */
enum class JobInputError { START_HOUR, END_HOUR, SAME_HOURS, PAYDAY, RATE }

/**
 * تحقّق واحد لإدخال الوظيفة، الشاشة بتستخدمه قبل الحفظ، وبنختبره لوحده.
 * مفيش قيمة افتراضية صامتة: الإدخال الغلط بيترفض برسالة، مش بيتحوّل لـ 9 أو 17.
 */
fun validateJobInput(startHour: Int?, endHour: Int?, payday: Int?, rate: Double?): JobInputError? = when {
    startHour == null || startHour !in 0..23 -> JobInputError.START_HOUR
    endHour == null || endHour !in 0..23 -> JobInputError.END_HOUR
    startHour == endHour -> JobInputError.SAME_HOURS
    payday == null || payday !in 1..31 -> JobInputError.PAYDAY
    rate == null || rate < 0.0 -> JobInputError.RATE
    else -> null
}
