package com.mindy.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
 * تحقق فعلي من أن كل اختصار في لوحة التحكم ينقل إلى قسمه:
 * ضغط حقيقي على البلاطة (بمعرّف ثابت) ثم التأكد من ظهور الشاشة المقصودة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class, qualifiers = "ar-rEG-w411dp-h890dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DashboardNavigationTest {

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
        // ترتيب التصميم المعتمد بيحط بطاقة الاستريك تحت الشاشة الأولى، فبنمرّر لها
        // قبل ما نتأكد إنها موجودة، وبعدها بنرجع لأول القائمة عشان البلاطات تتلمس من فوق.
        rule.onNodeWithTag("dashboard_root").performScrollToNode(hasText("استريك الشغل"))
        rule.waitForIdle()
        rule.onNodeWithText("استريك الشغل").assertIsDisplayed()
        // الرئيسية بقت Column بيتسكرول (مش LazyColumn)، فمفيش «index» نرجع بيه؛
        // كل بلاطة بتتوصل بـperformScrollToNode جوه tap() قبل ما تتلمس.
        rule.waitForIdle()
    }

    private fun tap(tag: String) {
        // القائمة تمرّر أولًا حتى تُبنى البلاطة (LazyColumn لا يبني ما هو خارج الشاشة)
        rule.onNode(hasScrollAction()).performScrollToNode(hasTestTag(tag))
        rule.waitForIdle()
        rule.onNodeWithTag(tag).performClick()
        rule.waitForIdle()
    }

    @Test
    fun tasksShortcutOpensTasks() {
        tap("shortcut_tasks")
        rule.onNodeWithText("ابحث في المهام").assertIsDisplayed()
    }

    @Test
    fun calendarShortcutOpensCalendar() {
        tap("shortcut_calendar")
        rule.onNodeWithText("شهري").assertIsDisplayed()
    }

    @Test
    fun notesShortcutOpensNotes() {
        tap("shortcut_notes")
        rule.onNodeWithText("ابحث في الملاحظات").assertIsDisplayed()
    }

    @Test
    fun financeShortcutOpensFinance() {
        tap("shortcut_finance")
        rule.onNodeWithText("الإدارة المالية").assertIsDisplayed()
    }

    @Test
    fun habitsShortcutOpensHabits() {
        tap("shortcut_habits")
        rule.onNodeWithText("مجدولة اليوم", substring = true).assertIsDisplayed()
    }

    @Test
    fun timeShortcutOpensTimeManager() {
        tap("shortcut_time")
        rule.onNodeWithText("إدارة الوقت").assertIsDisplayed()
    }

    @Test
    fun filesShortcutOpensFileManager() {
        tap("shortcut_files")
        rule.onNodeWithText("إدارة الملفات").assertIsDisplayed()
    }

    @Test
    fun reportsShortcutOpensReports() {
        tap("shortcut_reports")
        rule.onNodeWithText("التقارير والإحصائيات").assertIsDisplayed()
    }

    @Test
    fun toolsShortcutOpensTools() {
        tap("shortcut_tools")
        rule.onNodeWithText("كل الأدوات تعمل بدون إنترنت").assertIsDisplayed()
    }

    @Test
    fun settingsShortcutOpensSettings() {
        tap("shortcut_settings")
        // صفحة الإعدادات صارت أطول بعد إضافة الأوامر السريعة ومواعيد التنبيهات،
        // فنتحقق من قسم ثابت في أعلاها بدل عنصر انتقل لأسفل.
        rule.onNodeWithTag("about_credit").assertIsDisplayed()
    }

    @Test
    fun moreTabOpensMoreScreen() {
        rule.onNodeWithText("المزيد").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("كل أقسام MINDY").assertIsDisplayed()
    }
}
