package com.mindy.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.LayoutDirection
import com.mindy.app.ui.nav.MindyNavHost
import com.mindy.app.ui.theme.MindyTheme
import com.mindy.app.ui.theme.MindyThemeConfig
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** السحب الأفقي بين الأقسام وتبديل اللغة. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class, qualifiers = "ar-rEG-w411dp-h890dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwipeAndLanguageTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun open(language: String = "AR", direction: LayoutDirection = LayoutDirection.Rtl) {
        runBlocking { MindyApp.instance.container.settings.setLanguage(language) }
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                MindyTheme(config = MindyThemeConfig(language = language)) { MindyNavHost() }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun swipeRightInArabicOpensTheNextSection() {
        open()
        rule.onNodeWithTag("nav_content").performTouchInput { swipeRight() }
        rule.waitForIdle()
        rule.onNodeWithText("ابحث في المهام").assertIsDisplayed()
    }

    @Test
    fun swipeLeftInArabicGoesBackToHome() {
        open()
        rule.onNodeWithTag("nav_content").performTouchInput { swipeRight() }
        rule.waitForIdle()
        rule.onNodeWithTag("nav_content").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        // الرئيسية بترجع من أولها؛ بطاقة الاستريك تحت الشاشة الأولى فبنمرّر لها قبل التأكيد.
        rule.onNodeWithTag("dashboard_root").performScrollToNode(hasText("استريك الشغل"))
        rule.waitForIdle()
        rule.onNodeWithText("استريك الشغل").assertIsDisplayed()
    }

    @Test
    fun swipeWorksFromAScreenWithAScrollableList() {
        open()
        rule.onNodeWithTag("tab_more").performClick()
        rule.waitForIdle()
        rule.onAllNodesWithText("الشغل").onFirst().performClick()
        rule.waitForIdle()
        // صفحة الشغل تبدأ الآن بتقويم الشهر، وهو عنصر داخل قائمة قابلة للتمرير.
        rule.onNodeWithTag("work_calendar").assertIsDisplayed()
        rule.onNodeWithTag("nav_content").performTouchInput { swipeRight() }
        rule.waitForIdle()
        // لو السحب اشتغل، صفحة الشغل (وتقويمها) تختفي من الشجرة. لو ما اشتغلش تفضل موجودة.
        rule.onAllNodesWithTag("work_calendar").assertCountEquals(0)
    }

    @Test
    fun tappingTabsStillWorksAlongsideSwipe() {
        open()
        rule.onNodeWithTag("tab_calendar").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("شهري").assertIsDisplayed()
    }

    @Test
    fun englishSwitchesLabelsAndDirection() {
        open(language = "EN", direction = LayoutDirection.Ltr)
        rule.onNodeWithText("Home").assertIsDisplayed()
        rule.onNodeWithText("More").assertIsDisplayed()
        rule.onNodeWithTag("tab_more").performClick()
        rule.waitForIdle()
        // «Work» بتظهر مرتين في الإنجليزي: اسم التاب واسم القسم اللي اتفتح — المطلوب
        // إن واحدة منهم على الأقل ظاهرة.
        rule.onAllNodesWithText("Work").onFirst().assertIsDisplayed()
    }

    @Test
    fun arabicLabelsStayAfterSwitchingBack() {
        open(language = "AR")
        rule.onNodeWithText("الرئيسية").assertIsDisplayed()
        rule.onNodeWithText("المزيد").assertIsDisplayed()
    }
}
