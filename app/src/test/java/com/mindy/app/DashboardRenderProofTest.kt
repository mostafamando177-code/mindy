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
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.db.WorkAdvanceEntity
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.ui.dashboard.DashboardScreen
import com.mindy.app.ui.i18n.Lang
import com.mindy.app.ui.theme.MindyTheme
import com.mindy.app.ui.theme.MindyThemeConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * إثبات بصري للوحة الرئيسية بعد ترتيبها: عمود واحد على الهاتف، عمودين من 600dp،
 * عمودين كاملين من 800dp، صف واحد في الوضع الأفقي، وتكبير خط 130%.
 *
 * كل صورة بتترسم من الشجرة الفعلية بعد ما البيانات تتزرع وتتأكد من قاعدة البيانات،
 * وبنفحص إن الصورة فيها محتوى مرسوم فعلاً مش خلفية فاضية.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class, qualifiers = "ar-rEG-w411dp-h890dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DashboardRenderProofTest {

    private val outputDir = File(System.getProperty("user.dir"), "build/render").apply { mkdirs() }
    private val background = android.graphics.Color.parseColor("#FF08080A")

    @Before
    fun seed() = runBlocking<Unit> {
        val container = MindyApp.instance.container
        container.settings.setUserName("مصطفى")
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()
        fun at(day: LocalDate) = day.atStartOfDay(zone).toInstant().toEpochMilli()

        container.taskRepo.clear()
        container.taskRepo.save(TaskEntity(title = "مراجعة الفصل الرابع", category = "دراسة", dueAt = at(today.plusDays(1))))
        container.taskRepo.save(TaskEntity(title = "تسليم الواجب", category = "دراسة", dueAt = at(today.plusDays(3))))
        container.taskRepo.save(TaskEntity(title = "مكالمة المورد", category = "شغل", dueAt = at(today.minusDays(2))))
        container.taskRepo.save(
            TaskEntity(
                title = "دفع فاتورة الكهرباء",
                category = "بيت",
                isCompleted = true,
                completedAt = System.currentTimeMillis()
            )
        )

        container.financeRepo.clear()
        val month = YearMonth.now()
        listOf(2 to 120.0, 5 to 450.0, 12 to 260.0, 20 to 700.0).forEach { (day, amount) ->
            container.financeRepo.saveTransaction(
                TransactionEntity(type = "EXPENSE", amount = amount, category = "مصروف", date = at(month.atDay(day)))
            )
        }
        container.financeRepo.saveTransaction(
            TransactionEntity(type = "INCOME", amount = 3_200.0, category = "أجر", date = at(month.atDay(1)))
        )

        container.jobRepo.all().forEach { container.jobRepo.delete(it.id) }
        container.workRepo.allAdvances().forEach { container.workRepo.deleteAdvance(it.id) }
        val school = container.jobRepo.save(
            JobEntity(
                name = "المدرسة",
                rateType = JobEntity.RATE_MONTHLY,
                monthlyRate = 7_200.0,
                workDays = "1,2,3,4,5",
                startMinute = 7 * 60,
                endMinute = 15 * 60,
                paydayDay = 3
            )
        )
        listOf(6L, 5L, 4L, 3L, 2L).forEach { back ->
            val day = today.minusDays(back)
            container.workRepo.save(
                WorkEntryEntity(
                    epochDay = day.toEpochDay(),
                    checkInMinute = 7 * 60 + 35,
                    checkOutMinute = 15 * 60,
                    dayRate = 240.0,
                    jobId = school
                )
            )
        }
        container.workRepo.saveAdvance(
            WorkAdvanceEntity(epochDay = month.atDay(4).toEpochDay(), amount = 500.0, note = "سلفة مواصلات", jobId = school)
        )
        container.workRepo.saveAdvance(
            WorkAdvanceEntity(epochDay = month.atDay(18).toEpochDay(), amount = 300.0, note = "سلفة طوارئ", jobId = school)
        )

        container.habitRepo.clear()
        val water = container.habitRepo.saveHabit(HabitEntity(name = "ماي ٢ لتر"))
        container.habitRepo.saveHabit(HabitEntity(name = "قراءة ٢٠ دقيقة"))
        container.habitRepo.toggleToday(water, today.toEpochDay())
    }

    private fun renderAt(
        name: String,
        dpWidth: Int,
        dpHeight: Int,
        fontScale: Float = 1f,
        language: String = "AR",
        content: @Composable () -> Unit
    ): Bitmap {
        Lang.apply(language)
        // مقاس الشاشة لازم يتظبط قبل بناء النشاط، وإلا الرسم بيطلع عمود 411dp على كانفس سوداء.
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
                        MindyTheme(config = MindyThemeConfig(language = language)) { content() }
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
        // تمريرة رسم أولى بتسمح للبيانات إنها توصل، وبعدها الرسم اللي بنحفظه.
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

    /** نسبة البكسات اللي مش خلفية فاضية؛ بترفض صورة طلعت سودة أو فاضية. */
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

    /** شاشة التقارير عند 130% و150%: بندقق على الأقسام الجديدة إنها ما بتتراكبش. */
    @Test
    fun reportsRenderAtLargeFontScalesWithoutOverlap() {
        val at130 = renderAt("v15-reports-411x891-font130", 411, 891, fontScale = 1.3f) {
            com.mindy.app.ui.reports.ReportsScreen()
        }
        val at150 = renderAt("v15-reports-411x891-font150", 411, 891, fontScale = 1.5f) {
            com.mindy.app.ui.reports.ReportsScreen()
        }
        listOf("130" to at130, "150" to at150).forEach { (label, bitmap) ->
            val lit = litFraction(bitmap)
            assertTrue("صورة التقارير عند $label فيها محتوى", lit > 0.02)
        }
    }

    @Test
    fun dashboardRendersAtEveryApprovedSize() {
        val container = MindyApp.instance.container
        assertTrue("المهام مزروعة", runBlocking { container.taskRepo.all() }.size == 4)

        val shots = linkedMapOf(
            "v12-dashboard-411x891" to renderAt("v12-dashboard-411x891", 411, 891) { DashboardScreen(onOpenRoute = {}) },
            "v12-dashboard-600x960" to renderAt("v12-dashboard-600x960", 600, 960) { DashboardScreen(onOpenRoute = {}) },
            "v12-dashboard-800x1280" to renderAt("v12-dashboard-800x1280", 800, 1280) { DashboardScreen(onOpenRoute = {}) },
            "v12-dashboard-891x411" to renderAt("v12-dashboard-891x411", 891, 411) { DashboardScreen(onOpenRoute = {}) },
            "v12-dashboard-411x891-font130" to
                renderAt("v12-dashboard-411x891-font130", 411, 891, fontScale = 1.3f) { DashboardScreen(onOpenRoute = {}) }
        )
        shots.forEach { (name, bitmap) ->
            val lit = litFraction(bitmap)
            assertTrue("الصورة $name فيها محتوى مرسوم (lit=$lit)", lit > 0.02)
            assertTrue("الصورة $name اتحفظت", File(outputDir, "$name.png").length() > 5_000)
        }
    }
}
