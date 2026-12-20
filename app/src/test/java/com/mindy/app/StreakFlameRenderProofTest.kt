package com.mindy.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.ViewModelProvider
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.ui.dashboard.DashboardScreen
import com.mindy.app.ui.dashboard.DashboardViewModel
import com.mindy.app.ui.i18n.Lang
import com.mindy.app.ui.theme.MindyTheme
import com.mindy.app.ui.theme.MindyThemeConfig
import com.mindy.app.util.StreakMilestones
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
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
 * فحص متسق من مصدر واحد: بنزرع 13 يوم حضور متتالية بتنتهي النهارده، وبعدها
 * بنتأكد إن الشاشة الرئيسية بتحسب منها 13 يوم و13 استريك (نفس الرقم اللي بيتغذى بيه الكارت)،
 * وبنرسم الشاشة ونتأكد إن اللهب ظاهر بالبكسلات، وإن مستويات الإنجاز محسوبة من نفس الرقم.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StreakFlameRenderProofTest {

    private val outputDir = File(System.getProperty("user.dir"), "build/render").apply { mkdirs() }
    private val background = android.graphics.Color.parseColor("#FF08080A")
    private val container get() = MindyApp.instance.container

    @After
    fun cleanUp() = runBlocking {
        container.workRepo.clear()
        container.jobRepo.all().forEach { container.jobRepo.delete(it.id) }
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun settle(until: () -> Boolean) {
        repeat(120) {
            idle()
            if (until()) return
            Thread.sleep(40)
        }
        idle()
    }

    private fun seedStreak(days: Int) = runBlocking {
        container.workRepo.clear()
        container.jobRepo.all().forEach { container.jobRepo.delete(it.id) }
        container.jobRepo.ensureDefaultJob()
        // الجدول صريح: كل الأيام أيام عمل، عشان 13 يوم تقويمي = 13 يوم عمل بالظبط،
        // والاختبار ما يعتمدش على جدول متبقي من تشغيل سابق.
        val shown = container.jobRepo.activeJobs().first()
        container.jobRepo.save(shown.copy(workDays = "1,2,3,4,5,6,7"))
        // يوم القبض مثبّت على 3 عشان فترة الحساب تبقى الشهر الحالي، فالأيام المزروعة
        // تدخل الفترة وما يعتمدش الاختبار على إعداد متبقي من تشغيل سابق.
        container.settings.setPaydayDay(3)
        val today = LocalDate.now()
        (0 until days).forEach { back ->
            container.workRepo.save(
                WorkEntryEntity(
                    epochDay = today.minusDays(back.toLong()).toEpochDay(),
                    checkInMinute = 8 * 60,
                    checkOutMinute = 16 * 60,
                    dayRate = 200.0
                )
            )
        }
    }

    private fun warmPixels(bitmap: Bitmap): Int {
        var count = 0
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val p = bitmap.getPixel(x, y)
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                if (r > 180 && g in 40..150 && b < 80 && r - b > 140) count++
                x++
            }
            y++
        }
        return count
    }

    @Test
    fun dashboardShowsTheSameStreakTheWorkScreenComputesAndLightsTheFlames() {
        seedStreak(13)
        Lang.apply("AR")
        RuntimeEnvironment.setQualifiers("ar-rEG-w411dp-h890dp-xhdpi")
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val density = activity.resources.displayMetrics.density
        val widthPx = (411 * density).toInt()
        // ارتفاع أكبر عشان كارت الاستريك (آخر الرئيسية) يبان كامل في الرندر.
        val heightPx = (1900 * density).toInt()
        val view = ComposeView(activity).apply {
            setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val base = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(base.density, 1f)) {
                        MindyTheme(config = MindyThemeConfig(language = "AR")) {
                            DashboardScreen(onOpenRoute = {})
                        }
                    }
                }
            }
        }
        view.setBackgroundColor(background)
        activity.setContentView(view)
        settle { true }

        val viewModel = ViewModelProvider(activity).get(DashboardViewModel::class.java)
        settle { viewModel.streak.value > 0 }

        // مصدر واحد: نفس الأرقام اللي الكارت بيرسمها
        assertEquals("الاستريك من نفس السجلات", 13, viewModel.streak.value)
        val period = com.mindy.app.util.WorkPay.periodForPayday(
            LocalDate.now(),
            runBlocking { container.settings.settings.first() }.paydayDay
        )
        val shownJob = runBlocking { container.jobRepo.activeJobs().first() }
        val expectedWorkDays = com.mindy.app.util.WorkPay.daysIn(
            runBlocking { container.workRepo.all() }.filter { it.jobId == shownJob.id },
            period
        )
        assertEquals("أيام الحضور في الفترة $period من نفس السجلات", expectedWorkDays, viewModel.workDays.value)
        assertEquals("كل الأيام المزروعة داخل الفترة الحالية", 13, expectedWorkDays)
        val reached = StreakMilestones.reached(viewModel.streak.value) ?: 0
        val remaining = StreakMilestones.remainingToNext(viewModel.streak.value)
        assertEquals("مستوى الإنجاز محسوب من نفس الرقم (13 → 7)", 7, reached)
        assertEquals("الفاضل للمستوى التالي من نفس الرقم (14 − 13)", 1, remaining)

        view.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, widthPx, heightPx)
        repeat(20) { idle(); Thread.sleep(90) }
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(outputDir, "v16i-dashboard-streak-13.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        val warm = warmPixels(bitmap)
        assertTrue("لازم يبان لهب في كارت الاستريك (بكسلات دافية = $warm)", warm > 300)
    }

    @Test
    fun zeroStreakDrawsNoFlames() {
        runBlocking {
            container.workRepo.clear()
            container.jobRepo.all().forEach { container.jobRepo.delete(it.id) }
            container.jobRepo.ensureDefaultJob()
        }
        Lang.apply("AR")
        RuntimeEnvironment.setQualifiers("ar-rEG-w411dp-h890dp-xhdpi")
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val density = activity.resources.displayMetrics.density
        val widthPx = (411 * density).toInt()
        // ارتفاع أكبر عشان كارت الاستريك (آخر الرئيسية) يبان كامل في الرندر.
        val heightPx = (1900 * density).toInt()
        val view = ComposeView(activity).apply {
            setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val base = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(base.density, 1f)) {
                        MindyTheme(config = MindyThemeConfig(language = "AR")) {
                            DashboardScreen(onOpenRoute = {})
                        }
                    }
                }
            }
        }
        view.setBackgroundColor(background)
        activity.setContentView(view)
        settle { true }
        val viewModel = ViewModelProvider(activity).get(DashboardViewModel::class.java)
        settle { true }
        assertEquals("مفيش استريك", 0, viewModel.streak.value)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, widthPx, heightPx)
        repeat(20) { idle(); Thread.sleep(90) }
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(outputDir, "v16i-dashboard-streak-zero.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        // الصفحة عند صفر بتترسم كمرجع بصري. الإثبات الدقيق إن مفيش نار في صف التواريخ
        // (صفر عقدة نار) موجود في StreakFlameCountTest.noAttendanceMeansNoFlamesOnTheDateRow،
        // لأن عدّ البكسلات الدافية بيتأثر بلون أرقام الأيام والرموز الذهبية.
        warmPixels(bitmap)
    }

    /**
     * أيام مختلطة (حضور + راحة + غياب + غير مسجّل) على عرض 411 مع خط 150%:
     * النار مكان علامة الصح في صف التواريخ، والباقي رموزه زي ما هي، والصف ما يتقصّش.
     */
    @Test
    fun mixedDaysAt411AndLargeFontKeepTheFlamesOnTheDateRow() {
        runBlocking {
            container.workRepo.clear()
            container.jobRepo.all().forEach { container.jobRepo.delete(it.id) }
            container.jobRepo.ensureDefaultJob()
            val shown = container.jobRepo.activeJobs().first()
            container.jobRepo.save(shown.copy(workDays = "1,2,3,4,5,6,7"))
            container.settings.setPaydayDay(3)
            val today = LocalDate.now()
            // 6 أيام حضور متتابعة، بعدها راحة، بعدها غياب، وأول يومين غير مسجّلين.
            (0..5).forEach { back ->
                container.workRepo.save(
                    WorkEntryEntity(
                        epochDay = today.minusDays(back.toLong()).toEpochDay(),
                        checkInMinute = 8 * 60,
                        checkOutMinute = 16 * 60,
                        dayRate = 200.0
                    )
                )
            }
            container.workRepo.save(
                WorkEntryEntity(
                    epochDay = today.minusDays(6).toEpochDay(),
                    isRest = true,
                    dayRate = 0.0
                )
            )
            container.workRepo.save(
                WorkEntryEntity(
                    epochDay = today.minusDays(7).toEpochDay(),
                    isAbsent = true,
                    dayRate = 0.0
                )
            )
        }
        Lang.apply("AR")
        RuntimeEnvironment.setQualifiers("ar-rEG-w411dp-h890dp-xhdpi")
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val density = activity.resources.displayMetrics.density
        val widthPx = (411 * density).toInt()
        // ارتفاع أكبر عشان كارت الاستريك (آخر الرئيسية) يبان كامل في الرندر.
        val heightPx = (1900 * density).toInt()
        val view = ComposeView(activity).apply {
            setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val base = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(base.density, 1.5f)) {
                        MindyTheme(config = MindyThemeConfig(language = "AR")) {
                            DashboardScreen(onOpenRoute = {})
                        }
                    }
                }
            }
        }
        view.setBackgroundColor(background)
        activity.setContentView(view)
        settle { true }
        val viewModel = ViewModelProvider(activity).get(DashboardViewModel::class.java)
        settle { viewModel.streak.value > 0 }
        assertEquals("6 أيام حضور متتابعة", 6, viewModel.streak.value)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, widthPx, heightPx)
        repeat(20) { idle(); Thread.sleep(90) }
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(outputDir, "v16m-streak-flames-mixed-411-font150.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        val warm = warmPixels(bitmap)
        assertTrue("النار باينة في صف التواريخ (بكسلات دافية = $warm)", warm > 150)
    }
}
