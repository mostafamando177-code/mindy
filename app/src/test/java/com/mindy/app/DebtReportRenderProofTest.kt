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
import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.export.ReportBuilder
import com.mindy.app.export.ReportExtrasBuilder
import com.mindy.app.export.ReportPeriod
import com.mindy.app.ui.i18n.Lang
import com.mindy.app.ui.reports.ReportsScreen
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
import java.time.LocalDate

/**
 * قسم «الديون والتحصيل» في شاشة التقارير: بيتأكد من الأرقام من نفس مسار البيانات،
 * وبيرسم الشاشة طويلة (عشان القسم اللي تحت يبان) عند خط 100% و150%.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DebtReportRenderProofTest {

    private val outputDir = File(System.getProperty("user.dir"), "build/render").apply { mkdirs() }
    private val background = android.graphics.Color.parseColor("#FF08080A")

    private fun render(name: String, dpWidth: Int, dpHeight: Int, fontScale: Float, content: @Composable () -> Unit): Bitmap {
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
        repeat(35) {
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

    private fun seedDebts() {
        val container = MindyApp.instance.container
        runBlocking {
            // تنظيف كامل: الحركات والديون ودفعاتها، عشان الأرقام تبقى من اللي زرعناه بس
            container.database.debtPaymentDao().deleteAll()
            container.financeRepo.clear()
            val lent = container.financeRepo.saveDebt(
                DebtEntity(personName = "أحمد", direction = FinanceRepository.LENT, amount = 1_000.0, date = 1_000L)
            )
            container.debtLedger.addPayment(lent, 300.0)
            val borrowed = container.financeRepo.saveDebt(
                DebtEntity(personName = "سارة", direction = FinanceRepository.BORROWED, amount = 500.0, date = 1_000L)
            )
            container.debtLedger.addPayment(borrowed, 200.0)
            // دين قديم مسدد قبل الفترة: ماياخدش صف
            container.financeRepo.saveDebt(
                DebtEntity(
                    personName = "خالد", direction = FinanceRepository.LENT, amount = 200.0,
                    paidAmount = 200.0, date = 1_000L, isSettled = true
                )
            )

            // وظيفة بأيام حضور وسلفة، عشان سطر «صافي: … ج.م» يبان في تقرير الوظائف.
            // بننضّف الوظائف الأول عشان الرسم ما يبقاش فيه نفس الوظيفة مكررة من تست قبله.
            container.workRepo.clear()
            container.jobRepo.all().forEach { container.jobRepo.delete(it.id) }
            val jobId = container.jobRepo.save(
                com.mindy.app.data.db.JobEntity(
                    name = "المدرسة", dailyRate = 160.0, workDays = "1,2,3,4,5,6,7",
                    startMinute = 8 * 60, endMinute = 14 * 60, paydayDay = 3,
                    isActive = true, usesDefaultName = false
                )
            )
            val today = java.time.LocalDate.now()
            listOf(1, 2, 3, 4, 5, 6).forEach { day ->
                val epochDay = today.withDayOfMonth(day).toEpochDay()
                container.workRepo.save(
                    com.mindy.app.data.db.WorkEntryEntity(
                        jobId = jobId, epochDay = epochDay, checkInMinute = 8 * 60,
                        checkOutMinute = 14 * 60, dayRate = 160.0
                    )
                )
            }
            container.workRepo.saveAdvance(
                com.mindy.app.data.db.WorkAdvanceEntity(
                    jobId = jobId, epochDay = today.withDayOfMonth(4).toEpochDay(), amount = 80.0
                )
            )
        }
    }

    @Test
    fun debtSectionCarriesRealNumbers() {
        seedDebts()
        val container = MindyApp.instance.container
        val (from, to) = ReportBuilder.rangeFor(ReportPeriod.MONTH, LocalDate.now())
        val report = runBlocking {
            ReportExtrasBuilder.debts(container.financeRepo.allDebts(), container.debtPaymentRepo.all(), from, to)
        }
        assertEquals("عدد الديون المسجلة", 3, report.debtsCount)
        assertEquals("اللي حصّلته من أحمد", 300.0, report.collectedFromOthersInPeriod, 0.0001)
        assertEquals("اللي سددته لسارة", 200.0, report.paidToOthersInPeriod, 0.0001)
        assertEquals("صفين بس", 2, report.rows.size)
        assertTrue("خالد مش ظاهر", report.rows.none { it.personName == "خالد" })
        assertEquals(700.0, report.rows.first { it.personName == "أحمد" }.remaining, 0.0001)
    }

    @Test
    fun reportsScreenRendersWithTheDebtSection() {
        seedDebts()
        val bitmap = render("v16b-reports-debts-411x2600", 411, 2600, 1f) { ReportsScreen() }
        assertTrue("الشاشة طلعت فاضية", litFraction(bitmap) > 0.05)
    }

    @Test
    fun reportsScreenRendersWithTheDebtSectionAt150() {
        seedDebts()
        val bitmap = render("v16b-reports-debts-411x3400-font150", 411, 3400, 1.5f) { ReportsScreen() }
        assertTrue("الشاشة طلعت فاضية عند 150%", litFraction(bitmap) > 0.05)
    }
}
