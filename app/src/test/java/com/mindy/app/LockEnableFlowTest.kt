package com.mindy.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.ui.i18n.Lang
import com.mindy.app.ui.settings.SettingsScreen
import com.mindy.app.ui.theme.MindyTheme
import com.mindy.app.ui.theme.MindyThemeConfig
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * مسار التفعيل الكامل من شاشة الإعدادات: الضغط على مفتاح القفل لازم يفتح حوار تعيين الرمز.
 * ده الاختبار اللي كان ناقص: الاختبار القديم كان بيختبر الكنترولر بس، فما التقطش
 * إن الحوار كان جوه الـ LazyColumn (عنصر مش ظاهر = ما بيتركبش = مفيش حاجة بتحصل).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class LockEnableFlowTest {

    @get:Rule
    val compose = createComposeRule()

    /** كل اختبار يبدأ من إعدادات نظيفة: القفل مقفول افتراضيًا. */
    @Before
    fun resetLockSetting() {
        val app = ApplicationProvider.getApplicationContext<MindyApp>()
        runBlocking { app.container.settings.setLockEnabled(false) }
    }

    @Test
    fun tappingTheLockSwitchOpensThePinDialog() {
        Lang.apply("AR")
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MindyTheme(config = MindyThemeConfig(language = "AR")) { SettingsScreen() }
            }
        }
        compose.waitForIdle()

        // الحوار مقفول في البداية
        assertTrue("مفيش حوار قبل الضغط", compose.onAllNodesWithTag("lock_dialog").fetchSemanticsNodes().isEmpty())

        // القسم ده تحت في القائمة، فالمستخدم بيعمل scroll له الأول — نفس المسار الحقيقي.
        compose.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("lock_switch"))
        compose.waitForIdle()
        compose.onNodeWithTag("lock_switch").performClick()
        compose.waitForIdle()

        // بعد الضغط: حوار تعيين الرمز ظاهر
        compose.onNodeWithTag("lock_dialog").assertIsDisplayed()
        compose.onNodeWithTag("lock_pin_new").assertIsDisplayed()
    }

    /**
     * المسار الكامل مش ظهور الحوار بس: كتابة رمز صناعي، تأكيده، الحفظ،
     * وبعدها البوابة لازم تكون مقفولة وتفتح بالرمز الصح وترفض الغلط.
     */
    @Test
    fun savingThePinLocksTheGateAndThePinOpensIt() {
        val app = ApplicationProvider.getApplicationContext<MindyApp>()
        Lang.apply("AR")
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MindyTheme(config = MindyThemeConfig(language = "AR")) { SettingsScreen() }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("lock_switch"))
        compose.waitForIdle()
        compose.onNodeWithTag("lock_switch").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("lock_pin_new").performTextInput("4321")
        compose.onNodeWithTag("lock_pin_confirm").performTextInput("4321")
        compose.waitForIdle()
        compose.onNodeWithTag("lock_save").performClick()
        compose.waitForIdle()

        // الحفظ: الإعدادات اتخزنت والبوابة اتقفلت
        val saved = runBlocking { app.container.settings.settings.first() }
        assertTrue("القفل مش متسجل في الإعدادات", saved.lockEnabled)
        assertTrue("مفيش salt محفوظ", saved.lockSalt.isNotBlank())
        assertTrue("مفيش hash محفوظ", saved.lockHash.isNotBlank())
        // الحفظ بيحصل في coroutine، فبننتظر الحالة بدل ما نقرأها مرة واحدة.
        val gateClosed = runBlocking {
            withTimeoutOrNull(5_000) {
                while (!app.container.appLock.locked.value) kotlinx.coroutines.delay(20)
                true
            } ?: false
        }
        assertTrue("البوابة مش مقفولة بعد الحفظ", gateClosed)

        // الرمز الغلط يترفض، والصح يفتح
        assertTrue("الرمز الغلط اتقبل", !runBlocking { app.container.appLock.unlock("0000") })
        assertTrue("البوابة فضلت مقفولة بعد رمز غلط", app.container.appLock.locked.value)
        assertTrue("الرمز الصح اترفض", runBlocking { app.container.appLock.unlock("4321") })
        assertTrue("البوابة ما فتحتش بالرمز الصح", !app.container.appLock.locked.value)
    }
}
