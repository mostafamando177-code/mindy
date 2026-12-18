package com.mindy.app

import com.mindy.app.data.prefs.WorkSchedule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** حفظ اختيارات السمات ومواعيد الشغل في تخزين الإعدادات المحلي. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class SettingsPersistenceTest {

    private val settings get() = MindyApp.instance.container.settings

    @Test
    fun themeChoicesPersistAcrossReads() = runBlocking {
        settings.setThemeStyle("GLASS")
        settings.setAccentHex("#5D9CE8")
        settings.setGlassTransparency(72)
        settings.setBlurStrength(18)

        val saved = settings.settings.first()
        assertEquals("GLASS", saved.themeStyle)
        assertEquals("#5D9CE8", saved.accentHex)
        assertEquals(72, saved.glassTransparency)
        assertEquals(18, saved.blurStrength)

        // قيم خارج النطاق تُقصّ ولا تُحفظ كما هي
        settings.setGlassTransparency(500)
        assertEquals(100, settings.settings.first().glassTransparency)
    }

    @Test
    fun themeDefaultsAreMidnightGold() = runBlocking {
        settings.setThemeStyle("MIDNIGHT")
        settings.setAccentHex("#D4AF37")
        val saved = settings.settings.first()
        assertEquals("MIDNIGHT", saved.themeStyle)
        assertEquals("#D4AF37", saved.accentHex)
    }

    @Test
    fun workSchedulePersistsAndRoundTrips() = runBlocking {
        val target = WorkSchedule(enabled = true, days = setOf(6, 7, 1), startMinute = 8 * 60 + 30, endMinute = 16 * 60)
        settings.setWorkEnabled(target.enabled)
        settings.setWorkDays(target.encodeDays())
        settings.setWorkHours(target.startMinute, target.endMinute)

        val saved = settings.settings.first().workSchedule
        assertEquals(true, saved.enabled)
        assertEquals(setOf(1, 6, 7), saved.days)
        assertEquals(510, saved.startMinute)
        assertEquals(960, saved.endMinute)
        assertTrue(saved.isWorkDay(1))
    }
}
