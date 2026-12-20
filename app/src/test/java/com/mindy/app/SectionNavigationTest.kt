package com.mindy.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import com.mindy.app.ui.nav.MindyNavHost
import com.mindy.app.ui.theme.MindyTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * تنقّل بين الأقسام: من أي شاشة، الضغط على قسم في الشريط السفلي يفتحه مباشرة
 * بلا حاجة للضغط على «رجوع» أولًا. والرجوع العادي يظل يعمل داخل الشاشات الفرعية.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class, qualifiers = "ar-rEG-w411dp-h890dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SectionNavigationTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun openApp() {
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MindyTheme { MindyNavHost() }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithTag("dashboard_root").assertIsDisplayed()
    }

    private fun tab(tag: String) {
        rule.onNodeWithTag(tag).performClick()
        rule.waitForIdle()
    }

    private fun openFromMore(label: String) {
        tab("tab_more")
        // القائمة بقت أطول بعد أقسام المرحلة ٢، فبنمرّر للعنصر قبل الضغط
        rule.onNodeWithTag("more_list").performScrollToNode(hasText(label))
        rule.onAllNodesWithText(label).onFirst().performClick()
        rule.waitForIdle()
    }

    private fun back() {
        rule.activity.onBackPressedDispatcher.onBackPressed()
        rule.waitForIdle()
    }

    @Test
    fun tabsSwitchDirectlyBetweenTopSections() {
        tab("tab_tasks")
        rule.onNodeWithText("ابحث في المهام").assertIsDisplayed()
        tab("tab_calendar")
        rule.onNodeWithText("شهري").assertIsDisplayed()
        tab("tab_finance")
        // عنوان شاشة المالية بقى «المالية»، والكلمة ممكن تتكرر (تاب + عنوان).
        rule.onAllNodesWithText("المالية").onFirst().assertIsDisplayed()
        tab("tab_home")
        rule.onNodeWithTag("dashboard_root").assertIsDisplayed()
    }

    @Test
    fun tabFromNotesOpensTasksWithoutBack() {
        openFromMore("الملاحظات")
        rule.onNodeWithText("ابحث في الملاحظات").assertIsDisplayed()
        tab("tab_tasks")
        rule.onNodeWithText("ابحث في المهام").assertIsDisplayed()
    }

    @Test
    fun tabFromHabitsOpensCalendarWithoutBack() {
        openFromMore("العادات")
        tab("tab_calendar")
        rule.onNodeWithText("شهري").assertIsDisplayed()
    }

    @Test
    fun tabFromSettingsOpensFinanceWithoutBack() {
        openFromMore("الإعدادات")
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag("about_credit"))
        rule.waitForIdle()
        rule.onNodeWithTag("about_credit").assertIsDisplayed()
        tab("tab_finance")
        rule.onAllNodesWithText("المالية").onFirst().assertIsDisplayed()
    }

    @Test
    fun tabFromReportsOpensHomeWithoutBack() {
        openFromMore("التقارير")
        tab("tab_home")
        rule.onNodeWithTag("dashboard_root").assertIsDisplayed()
    }

    @Test
    fun moreTabReturnsToMoreListNotLastOpenedSection() {
        openFromMore("الملاحظات")
        rule.onNodeWithText("ابحث في الملاحظات").assertIsDisplayed()
        tab("tab_more")
        rule.onNodeWithText("كل أدوات MINDY").assertIsDisplayed()
    }

    @Test
    fun shortcutOpenedSectionSwitchesByTab() {
        // الرئيسية صارت أطول (سلسلة الشُعل واختصار الشغل)، فالشبكة تحتاج تمرير قبل الضغط.
        rule.onNodeWithTag("dashboard_root").performScrollToNode(hasTestTag("shortcut_notes"))
        rule.waitForIdle()
        rule.onNodeWithTag("shortcut_notes").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("ابحث في الملاحظات").assertIsDisplayed()
        tab("tab_tasks")
        rule.onNodeWithText("ابحث في المهام").assertIsDisplayed()
    }

    @Test
    fun backStillLeavesSecondarySectionToMore() {
        openFromMore("الملاحظات")
        rule.onNodeWithText("ابحث في الملاحظات").assertIsDisplayed()
        back()
        rule.onNodeWithText("كل أدوات MINDY").assertIsDisplayed()
    }

    @Test
    fun backStillLeavesSettingsToMore() {
        openFromMore("الإعدادات")
        // الإعدادات طويلة، فبنمرّر لعنصر ثابت في آخرها بدل ما نفترض إنه ظاهر.
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag("about_credit"))
        rule.waitForIdle()
        rule.onNodeWithTag("about_credit").assertIsDisplayed()
        back()
        rule.onNodeWithText("كل أدوات MINDY").assertIsDisplayed()
    }
}
