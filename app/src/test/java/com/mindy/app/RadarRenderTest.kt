package com.mindy.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.ui.i18n.Lang
import com.mindy.app.ui.nav.MindyNavHost
import com.mindy.app.ui.radar.LifeRadarScreen
import com.mindy.app.ui.theme.MindyTheme
import com.mindy.app.ui.theme.MindyThemeConfig
import kotlinx.coroutines.runBlocking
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
 * دليل بصري لإصلاحين في شاشة الرادار: أسماء المحاور الستة كاملة جوه الكارت
 * (كانت بتفيض بره الشاشة)، والشريط السفلي بأيقوناته الصح و«المزيد» متحدد على شاشات المزيد.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class, qualifiers = "ar-rEG-w411dp-h890dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RadarRenderTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val outputDir = File(System.getProperty("user.dir"), "build/render").apply { mkdirs() }
    private val container get() = MindyApp.instance.container

    @Before
    fun seed() = runBlocking<Unit> {
        Lang.apply("AR")
        container.taskRepo.clear()
        container.taskRepo.save(TaskEntity(title = "مراجعة التقرير", category = "عمل", isCompleted = true, completedAt = System.currentTimeMillis()))
        container.taskRepo.save(TaskEntity(title = "مكالمة الفريق", category = "عمل"))
        val walletId = container.walletRepo.ensureDefaultWallet()
        container.financeRepo.saveTransaction(
            TransactionEntity(type = FinanceRepository.INCOME, amount = 3200.0, category = "دخل", date = System.currentTimeMillis(), walletId = walletId)
        )
        container.financeRepo.saveTransaction(
            TransactionEntity(type = FinanceRepository.EXPENSE, amount = 1530.0, category = "مصروف", date = System.currentTimeMillis(), walletId = walletId)
        )
        container.habitRepo.saveHabit(HabitEntity(name = "قراءة 20 دقيقة"))
        // بيانات الفترة السابقة (الأسبوع اللي فات) عشان فرق المؤشر يتحسب فعلاً.
        val weekAgo = System.currentTimeMillis() - 8L * 24 * 60 * 60 * 1000
        container.taskRepo.save(
            TaskEntity(title = "مهمة الأسبوع اللي فات", category = "عمل", isCompleted = true, completedAt = weekAgo)
        )
        container.financeRepo.saveTransaction(
            TransactionEntity(type = FinanceRepository.EXPENSE, amount = 400.0, category = "مصروف", date = weekAgo, walletId = walletId)
        )
    }

    private fun capture(name: String, heightDp: Int = 890): Bitmap {
        val density = rule.activity.resources.displayMetrics.density
        val w = (411 * density).toInt()
        val h = (heightDp * density).toInt()
        val view = rule.activity.findViewById<View>(android.R.id.content)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, w, h)
        repeat(25) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(25)
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        File(outputDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bmp
    }

    @Test
    fun radarChartLabelsStayInsideTheCard() {
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MindyTheme(config = MindyThemeConfig(language = "AR")) {
                    LifeRadarScreen(onBack = {})
                }
            }
        }
        rule.waitForIdle()
        repeat(30) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(30)
        }
        rule.waitForIdle()
        // مش بنصوّر غير لما الأرقام تتحسب فعلاً (مش شاشة تحميل).
        runCatching {
            rule.waitUntil(timeoutMillis = 10_000) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                rule.onAllNodesWithText("بيتم حساب أرقامك…").fetchSemanticsNodes().isEmpty()
            }
        }
        repeat(20) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(30)
        }
        capture("mindy3-radar-fixed")
        // ننزل لآخر الصفحة عشان كارت النصائح يبان كامل في صورة تانية.
        runCatching {
            rule.onNodeWithTag("radar_tips_go").performScrollTo()
            rule.waitForIdle()
        }
        repeat(20) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(30)
        }
        capture("mindy3-radar-tips")
    }

    @Test
    fun navBarOnRadarShowsCorrectIconsAndSelectedMore() {
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MindyTheme(config = MindyThemeConfig(language = "AR")) { MindyNavHost() }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithTag("tab_more").performClick()
        rule.waitForIdle()
        settle()
        // أول صفحة «المزيد» — الأيقونات الجديدة.
        capture("mindy3-more-top")

        // آخر صفحة «المزيد» — آخر كارت مش بيتقطع تحت الشريط.
        runCatching {
            repeat(5) {
                rule.onNodeWithTag("more_list").performTouchInput { swipeUp() }
                rule.waitForIdle()
            }
        }
        settle()
        capture("mindy3-more-bottom")

        // نرجع لأول الليستة ونفتح الرادار عشان الشريط يبان في نفس السيناريو.
        runCatching {
            repeat(6) {
                rule.onNodeWithTag("more_list").performTouchInput { swipeDown() }
                rule.waitForIdle()
            }
        }
        settle()
        val radar = rule.onAllNodes(hasText("رادار الحياة", substring = true))[0]
        runCatching {
            radar.performScrollTo()
            rule.waitForIdle()
            radar.performClick()
            rule.waitForIdle()
        }
        settle()
        runCatching {
            rule.waitUntil(timeoutMillis = 10_000) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                rule.onAllNodesWithText("بيتم حساب أرقامك…").fetchSemanticsNodes().isEmpty()
            }
        }
        settle()
        capture("mindy3-radar-nav")
    }

    private fun settle() {
        repeat(20) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(30)
        }
    }
}
