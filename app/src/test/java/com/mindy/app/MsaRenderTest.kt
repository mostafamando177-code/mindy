package com.mindy.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.LayoutDirection
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.ui.dashboard.DashboardScreen
import com.mindy.app.ui.i18n.Lang
import com.mindy.app.ui.radar.LifeRadarScreen
import com.mindy.app.ui.settings.SettingsScreen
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

/** رندر الشاشات الأساسية بالعربية الفصحى: الرئيسية والرادار والإعدادات. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class, qualifiers = "ar-rEG-w411dp-h890dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MsaRenderTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val outputDir = File(System.getProperty("user.dir"), "build/render").apply { mkdirs() }
    private val container get() = MindyApp.instance.container

    @Before
    fun seed() = runBlocking<Unit> {
        container.settings.setLanguage("AR_MSA")
        Lang.apply("AR_MSA")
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
        val weekAgo = System.currentTimeMillis() - 8L * 24 * 60 * 60 * 1000
        container.taskRepo.save(
            TaskEntity(title = "مهمة الأسبوع اللي فات", category = "عمل", isCompleted = true, completedAt = weekAgo)
        )
        container.financeRepo.saveTransaction(
            TransactionEntity(type = FinanceRepository.EXPENSE, amount = 400.0, category = "مصروف", date = weekAgo, walletId = walletId)
        )
    }

    private fun settle() {
        repeat(30) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(30)
        }
    }

    private fun capture(name: String, heightDp: Int = 890) {
        val density = rule.activity.resources.displayMetrics.density
        val w = (411 * density).toInt()
        val h = (heightDp * density).toInt()
        val view = rule.activity.findViewById<View>(android.R.id.content)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, w, h)
        settle()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        File(outputDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun content(block: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MindyTheme(config = MindyThemeConfig(language = "AR_MSA")) { block() }
            }
        }
        settle()
    }

    @Test
    fun msaDashboard() {
        content { DashboardScreen(onOpenRoute = {}) }
        settle()
        capture("mindy3-msa-dashboard")
    }

    @Test
    fun msaRadar() {
        content { LifeRadarScreen(onBack = {}) }
        // نستنى لحد ما الأرقام تتحسب، مش نصور حالة التحميل.
        runCatching {
            rule.waitUntil(timeoutMillis = 15_000) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                rule.onAllNodesWithText("خريطة المجالات").fetchSemanticsNodes().isNotEmpty()
            }
        }
        settle()
        capture("mindy3-msa-radar")
        runCatching {
            rule.onNodeWithTag("radar_tips_go").performScrollTo()
            rule.waitForIdle()
        }
        settle()
        capture("mindy3-msa-radar-tips")
    }

    @Test
    fun msaSettings() {
        content { SettingsScreen() }
        settle()
        capture("mindy3-msa-settings", heightDp = 1600)
    }
}
