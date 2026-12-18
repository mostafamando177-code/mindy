package com.mindy.app

import com.mindy.app.data.prefs.SoundPrefs
import com.mindy.app.data.prefs.SoundStyle
import com.mindy.app.data.prefs.WorkSchedule
import com.mindy.app.util.SoundEvent
import com.mindy.app.util.shouldPlaySound
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * كل مفتاح في إعدادات الأصوات لازم يمنع فعلاً، والنمط بيتحكم في نوع الأحداث.
 * وقاعدة الوردية الصالحة واحدة للشاشة والمخزن والاستعادة.
 */
class SoundPolicyTest {

    @Test
    fun theMasterSwitchStopsEverything() {
        val on = SoundPrefs(enabled = true, style = SoundStyle.INTERACTIVE)
        val off = on.copy(enabled = false)
        assertTrue("المفتاح شغال: الصوت بيمشي", shouldPlaySound(on, SoundEvent.TASK_DONE))
        assertFalse("المفتاح مقفول: ولا صوت", shouldPlaySound(off, SoundEvent.TASK_DONE))
        assertFalse("ولا حتى صوت التنبيه", shouldPlaySound(off, SoundEvent.REMINDER))
    }

    @Test
    fun eachCategorySwitchStopsOnlyItsOwnSounds() {
        val prefs = SoundPrefs(enabled = true, style = SoundStyle.INTERACTIVE)
        assertFalse(
            "أزرار مقفولة: صوت الضغط بيقف",
            shouldPlaySound(prefs.copy(buttonSounds = false), SoundEvent.TAP)
        )
        assertTrue(
            "والإنجاز لسه شغال",
            shouldPlaySound(prefs.copy(buttonSounds = false), SoundEvent.TASK_DONE)
        )
        assertFalse(
            "إنجاز مقفول",
            shouldPlaySound(prefs.copy(achievementSounds = false), SoundEvent.HABIT_DONE)
        )
        assertFalse(
            "تنبيهات مقفولة",
            shouldPlaySound(prefs.copy(alertSounds = false), SoundEvent.TIMER_END)
        )
    }

    @Test
    fun theStyleDecidesWhichEventsAreAllowed() {
        val calm = SoundPrefs(enabled = true, style = SoundStyle.CALM)
        val balanced = calm.copy(style = SoundStyle.BALANCED)
        val interactive = calm.copy(style = SoundStyle.INTERACTIVE)

        assertTrue("الهادئ بيشغّل الإنجاز", shouldPlaySound(calm, SoundEvent.TASK_DONE))
        assertFalse("الهادئ ما بيشغّلش صوت لمس", shouldPlaySound(calm, SoundEvent.TAP))
        assertFalse("ولا صوت تنقل", shouldPlaySound(calm, SoundEvent.NAV))
        assertTrue("المتوازن بيشغّل التنقل", shouldPlaySound(balanced, SoundEvent.NAV))
        assertFalse("بس مش صوت اللمس", shouldPlaySound(balanced, SoundEvent.TAP))
        assertTrue("والتفاعلي بيشغّل اللمس", shouldPlaySound(interactive, SoundEvent.TAP))
    }

    @Test
    fun aZeroLengthShiftIsNeverValid() {
        assertTrue("9 لـ 5 مساءً صالحة", WorkSchedule.isValidHours(9 * 60, 17 * 60))
        assertTrue("وردية ليلية صالحة", WorkSchedule.isValidHours(22 * 60, 6 * 60))
        assertFalse("بداية = نهاية مش وردية", WorkSchedule.isValidHours(9 * 60, 9 * 60))
        assertFalse("ساعة سالبة", WorkSchedule.isValidHours(-1, 17 * 60))
        assertFalse("ساعة خارج اليوم", WorkSchedule.isValidHours(9 * 60, 24 * 60))
    }
}
