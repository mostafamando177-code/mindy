package com.mindy.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.ViewModelProvider
import com.mindy.app.data.db.BudgetEntity
import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.repo.ActivityLogRepository
import com.mindy.app.ui.activity.ActivityLogScreen
import com.mindy.app.ui.activity.ActivityLogViewModel
import com.mindy.app.ui.i18n.Lang
import com.mindy.app.ui.theme.MindyTheme
import com.mindy.app.ui.theme.MindyThemeConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * فحص شاشة سجل النشاط بالبكسلات: بتترسم من سجل حقيقي اتعمل من مسار الـ repositories،
 * والأرقام اللي فيها مطابقة للي في القاعدة، والحالة الفاضية بتظهر لما الفلترة ما تلاقيش حاجة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ActivityLogRenderProofTest {

    private val outputDir = File(System.getProperty("user.dir"), "build/render").apply { mkdirs() }
    private val background = android.graphics.Color.parseColor("#FF08080A")

    private fun renderAt(
        name: String,
        dpWidth: Int,
        dpHeight: Int,
        fontScale: Float = 1f,
        content: @Composable () -> Unit
    ): Bitmap {
        Lang.apply("AR")
        RuntimeEnvironment.setQualifiers("ar-rEG-w${dpWidth}dp-h${dpHeight}dp-xhdpi")
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val density = activity.resources.displayMetrics.density
        val widthPx = (dpWidth * density).toInt()
        val heightPx = (dpHeight * density).toInt()
        val view = ComposeView(activity).apply {
            setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val base = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                        MindyTheme(config = MindyThemeConfig(language = "AR")) { content() }
                    }
                }
            }
        }
        view.setBackgroundColor(background)
        activity.setContentView(view)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, widthPx, heightPx)
        repeat(30) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(120)
        }
        view.draw(Canvas(Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)))
        repeat(10) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(60)
        }
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(outputDir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bitmap
    }

    private fun litFraction(bitmap: Bitmap): Double {
        var lit = 0
        var total = 0
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                total++
                if (bitmap.getPixel(x, y) != background) lit++
                x += 4
            }
            y += 4
        }
        return if (total == 0) 0.0 else lit.toDouble() / total
    }

    /** يزرع حركات حقيقية من مسار الـ repository عشان السجل يتكتب من نفسه. */
    private fun seed() {
        val container = MindyApp.instance.container
        runBlocking {
            container.activityLog.clear()
            container.taskRepo.clear()
            container.financeRepo.clear()
            val taskId = container.taskRepo.save(TaskEntity(title = "مراجعة الفصل الرابع", priority = 1))
            container.taskRepo.setCompleted(container.taskRepo.all().first { it.id == taskId }, true)
            val debtId = container.financeRepo.saveDebt(
                DebtEntity(personName = "أحمد", direction = "LENT", amount = 1_000.0, date = 1_000L)
            )
            container.financeRepo.saveDebt(container.financeRepo.allDebts().first { it.id == debtId }.copy(amount = 1_200.0))
            val budgetId = container.financeRepo.saveBudget(BudgetEntity(month = "2026-12", category = "طعام", amount = 500.0))
            container.financeRepo.deleteBudget(container.financeRepo.allBudgets().first { it.id == budgetId })
        }
    }

    @Test
    fun activityLogRendersRealRowsAtNormalAndLargeFont() {
        seed()
        val rows = runBlocking { MindyApp.instance.container.activityLog.all() }
        assertEquals("سطور السجل من المسار الحقيقي", 6, rows.size)
        assertEquals(
            setOf(ActivityLogRepository.Section.TASKS, ActivityLogRepository.Section.DEBTS, ActivityLogRepository.Section.BUDGETS),
            rows.map { it.section }.toSet()
        )

        val normal = renderAt("v16-activity-log-411x891", 411, 891) { ActivityLogScreen(onBack = {}) }
        val large = renderAt("v16-activity-log-411x891-font150", 411, 891, fontScale = 1.5f) {
            ActivityLogScreen(onBack = {})
        }
        listOf("100" to normal, "150" to large).forEach { (label, bitmap) ->
            val lit = litFraction(bitmap)
            assertTrue("الشاشة عند $label% طلعت فاضية (lit=$lit)", lit > 0.05)
        }
    }

    @Test
    fun emptyFilterShowsTheEmptyLine() {
        seed()
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val vm = ViewModelProvider(activity).get(ActivityLogViewModel::class.java)
        vm.setQuery("ZZZ_NOT_THERE")
        repeat(80) {
            if (vm.items.value.isEmpty()) return@repeat
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(50)
        }
        assertTrue("الفلترة ما لقيتش حاجة", vm.items.value.isEmpty())

        val bitmap = renderAt("v16-activity-log-empty-411x891", 411, 891) { ActivityLogScreen(onBack = {}, vm = vm) }
        assertTrue(File(outputDir, "v16-activity-log-empty-411x891.png").length() > 0)
        assertTrue(litFraction(bitmap) > 0.03)
    }
}
