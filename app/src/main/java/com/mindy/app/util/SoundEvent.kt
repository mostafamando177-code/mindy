package com.mindy.app.util

import androidx.annotation.RawRes
import com.mindy.app.R
import com.mindy.app.data.prefs.SoundStyle

/** تصنيفات التحكم: أزرار / إنجاز / تنبيه. كل صوت تابع لواحد منهم. */
enum class SoundCategory { BUTTONS, ACHIEVEMENTS, ALERTS }

/**
 * كل حدث صوتي في التطبيق: الملف المدمج، تصنيفه، أقل مدة بين تشغيلين متتاليين
 * (عشان الضغط المتكرر ما يعملش تداخل)، وأقل نمط بيسمح بتشغيله.
 */
enum class SoundEvent(
    @RawRes val res: Int,
    val category: SoundCategory,
    val minIntervalMs: Long,
    val minStyle: SoundStyle
) {
    TAP(R.raw.sfx_tap, SoundCategory.BUTTONS, 70, SoundStyle.INTERACTIVE),
    NAV(R.raw.sfx_nav, SoundCategory.BUTTONS, 140, SoundStyle.BALANCED),
    PAGE_OPEN(R.raw.sfx_open, SoundCategory.BUTTONS, 500, SoundStyle.BALANCED),
    TOGGLE(R.raw.sfx_toggle, SoundCategory.BUTTONS, 90, SoundStyle.BALANCED),
    SAVE_OK(R.raw.sfx_success, SoundCategory.ACHIEVEMENTS, 300, SoundStyle.BALANCED),
    DELETE_OK(R.raw.sfx_delete, SoundCategory.ALERTS, 300, SoundStyle.BALANCED),
    REJECTED(R.raw.sfx_error, SoundCategory.ALERTS, 300, SoundStyle.BALANCED),
    TASK_DONE(R.raw.sfx_task, SoundCategory.ACHIEVEMENTS, 220, SoundStyle.CALM),
    HABIT_DONE(R.raw.sfx_habit, SoundCategory.ACHIEVEMENTS, 220, SoundStyle.CALM),
    GOAL_REACHED(R.raw.sfx_goal, SoundCategory.ACHIEVEMENTS, 500, SoundStyle.CALM),
    ATTENDANCE(R.raw.sfx_attend, SoundCategory.ACHIEVEMENTS, 350, SoundStyle.BALANCED),
    ABSENCE(R.raw.sfx_absence, SoundCategory.ALERTS, 350, SoundStyle.BALANCED),
    PAYDAY(R.raw.sfx_pay, SoundCategory.ALERTS, 700, SoundStyle.BALANCED),
    REMINDER(R.raw.sfx_reminder, SoundCategory.ALERTS, 700, SoundStyle.CALM),
    TIMER_END(R.raw.sfx_timer, SoundCategory.ALERTS, 700, SoundStyle.CALM),
    STREAK(R.raw.sfx_streak, SoundCategory.ACHIEVEMENTS, 700, SoundStyle.CALM),
    ALL_DONE(R.raw.sfx_alldone, SoundCategory.ACHIEVEMENTS, 900, SoundStyle.CALM);

    /** أعلى صوت في كل تصنيف، للتجربة من الإعدادات. */
    companion object {
        fun sampleFor(category: SoundCategory): SoundEvent = when (category) {
            SoundCategory.BUTTONS -> TAP
            SoundCategory.ACHIEVEMENTS -> SAVE_OK
            SoundCategory.ALERTS -> REMINDER
        }
    }
}

/**
 * القرار الوحيد "هل يتشغّل الصوت ده؟": المفتاح الرئيسي، ثم تصنيفه، ثم النمط.
 * الشاشة والمشغّل بيستخدموا نفس الدالة، فأي مفتاح في الإعدادات بيأثر فعلاً.
 */
fun shouldPlaySound(prefs: com.mindy.app.data.prefs.SoundPrefs, event: SoundEvent): Boolean {
    if (!prefs.enabled) return false
    val categoryOn = when (event.category) {
        SoundCategory.BUTTONS -> prefs.buttonSounds
        SoundCategory.ACHIEVEMENTS -> prefs.achievementSounds
        SoundCategory.ALERTS -> prefs.alertSounds
    }
    if (!categoryOn) return false
    return prefs.style.ordinal >= event.minStyle.ordinal
}
