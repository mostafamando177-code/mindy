package com.mindy.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import com.mindy.app.ui.nav.MindyNavHost
import com.mindy.app.ui.theme.BackgroundMotion
import com.mindy.app.ui.theme.MindyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * حركة الخلفية: تعمل أثناء الانتقال فقط، وترجع للسكون بعد فتح الصفحة.
 * (قياس آلي على ساعة الاختبار، وليس قياسًا لسلاسة جهاز حقيقي.)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class, qualifiers = "ar-rEG-w411dp-h890dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BackgroundMotionTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun open() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MindyTheme { MindyNavHost() }
            }
        }
        rule.mainClock.advanceTimeBy(1200)
        rule.waitForIdle()
    }

    @Test
    fun backgroundIsStillAtRest() {
        open()
        rule.mainClock.advanceTimeBy(1500)
        assertEquals(0f, BackgroundMotion.pulse, 0.001f)
    }

    @Test
    fun backgroundMovesDuringNavigationThenSettles() {
        open()
        rule.onNodeWithTag("tab_tasks").performClick()
        rule.mainClock.advanceTimeBy(180)
        val during = BackgroundMotion.pulse
        assertTrue("الحركة لم تبدأ أثناء الانتقال", during > 0f)
        rule.mainClock.advanceTimeBy(2500)
        assertEquals(0f, BackgroundMotion.pulse, 0.001f)
    }

    @Test
    fun motionStopsAgainAfterRepeatedNavigation() {
        open()
        rule.onNodeWithTag("tab_tasks").performClick()
        rule.mainClock.advanceTimeBy(1500)
        rule.onNodeWithTag("tab_calendar").performClick()
        rule.mainClock.advanceTimeBy(3000)
        assertEquals(0f, BackgroundMotion.pulse, 0.001f)
    }
}
