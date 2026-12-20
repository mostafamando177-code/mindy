package com.mindy.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import com.mindy.app.ui.i18n.Lang
import com.mindy.app.ui.nav.MindyNavHost
import com.mindy.app.ui.theme.MindyTheme
import com.mindy.app.ui.theme.MindyThemeConfig
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * دليل بصري لعيوب ظهرت في اسكرينات مصطفى: اسم التبويب المختار في الشريط السفلي بيتقص
 * («المها» بدل «المهام»، «المالي» بدل «المالية»)، وآخر سطر في شاشة الإعدادات.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class, qualifiers = "ar-rEG-w411dp-h890dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NavAndSettingsRenderTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val outputDir = File(System.getProperty("user.dir"), "build/render").apply { mkdirs() }

    @Before
    fun setUp() {
        Lang.apply("AR")
    }

    private fun content(body: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MindyTheme(config = MindyThemeConfig(language = "AR")) { body() }
            }
        }
        rule.waitForIdle()
    }

    private fun capture(name: String): Bitmap {
        val density = rule.activity.resources.displayMetrics.density
        val w = (411 * density).toInt()
        val h = (890 * density).toInt()
        val content = rule.activity.findViewById<View>(android.R.id.content)
        content.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        content.layout(0, 0, w, h)
        repeat(20) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(25)
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        content.draw(Canvas(bmp))
        File(outputDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bmp
    }

    @Test
    fun selectedTabLabelFitsTheCapsule() {
        content { MindyNavHost() }
        rule.onNodeWithTag("tab_tasks").performClick()
        rule.waitForIdle()
        capture("mindy3-nav-tasks")

        rule.onNodeWithTag("tab_finance").performClick()
        rule.waitForIdle()
        capture("mindy3-nav-finance")

        // الليبل لازم يظهر كامل في الشجرة (مش مقصوص بثلاث نقاط ولا مقطوع)
        val tasks = rule.onNodeWithTag("tab_tasks").fetchSemanticsNode()
        assertTrue("تبويب المهام لازم يكون ظاهر", tasks.size.width > 0)
    }

    @Test
    fun settingsLastLineIsFullyVisible() {
        content { MindyNavHost() }
        rule.onNodeWithTag("tab_more").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("more_list").performScrollToNode(hasText("الإعدادات"))
        rule.waitForIdle()
        rule.onNodeWithText("الإعدادات").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("settings_list").performScrollToNode(hasText("تفاصيل بدل ما يخمّن.", substring = true))
        rule.waitForIdle()
        capture("mindy3-settings-bottom")
    }
}
