package com.mindy.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.ui.i18n.Lang
import com.mindy.app.ui.jobs.JobsScreen
import com.mindy.app.ui.theme.MindyTheme
import com.mindy.app.ui.theme.MindyThemeConfig
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.work.WorkScreen
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.time.LocalDate

/**
 * إثبات بصري لإصلاحات واجهة ظهرت على جهاز مصطفى في vc10:
 * سطر توضيح الاستريك كان مقصوص في الشريط العلوي، وأسماء أيام الأسبوع كانت بتطلع «الا»،
 * ونافذة تعديل الوظيفة كانت شفافة والليبلز بخلفية سودا وحقل «نهاية الشغل» متكبس لشريحة رفيعة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class, qualifiers = "ar-rEG-w411dp-h890dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DeviceFixesRenderTest {

    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val container get() = MindyApp.instance.container
    private val outputDir = File(System.getProperty("user.dir"), "build/render").apply { mkdirs() }
    private var seededJobId: Long = 0

    private fun idle(times: Int, sleep: Long) {
        repeat(times) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(sleep)
        }
    }

    private fun save(name: String, bmp: Bitmap) {
        File(outputDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Before
    fun seed() = runBlocking<Unit> {
        Lang.apply("AR")
        container.workRepo.clear()
        container.jobRepo.all().forEach { container.jobRepo.delete(it.id) }
        val job = JobEntity(
            name = "وظيفتي",
            workDays = "1,2,3,4,5,6,7",
            startMinute = 9 * 60,
            endMinute = 17 * 60,
            dailyRate = 300.0,
            paydayDay = 3,
            isActive = true
        )
        container.jobRepo.save(job)
        seededJobId = runBlocking { container.jobRepo.all().first { it.name == job.name }.id }
        container.settings.setSelectedJobId(seededJobId)
        container.settings.setWorkEnabled(true)
        container.settings.setWorkDays("1,2,3,4,5,6,7")
        container.settings.setWorkHours(9 * 60, 17 * 60)
        val today = LocalDate.now()
        for (i in 1..6) {
            container.workRepo.save(
                WorkEntryEntity(
                    epochDay = today.minusDays(i.toLong()).toEpochDay(),
                    isAbsent = false,
                    checkInMinute = 540,
                    checkOutMinute = 1020,
                    dayRate = 300.0,
                    jobId = job.id
                )
            )
        }
    }

    private fun renderScreen(name: String, widthDp: Int, heightDp: Int, content: @androidx.compose.runtime.Composable () -> Unit) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val density = activity.resources.displayMetrics.density
        val w = (widthDp * density).toInt()
        val h = (heightDp * density).toInt()
        val view = ComposeView(activity).apply {
            setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    MindyTheme(config = MindyThemeConfig(language = "AR")) { content() }
                }
            }
        }
        activity.setContentView(view)
        idle(70, 30)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, w, h)
        idle(20, 20)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        save(name, bmp)
    }

    @Test
    fun workScreenStreakLineAndWeekdayHeaders() {
        val all = runBlocking { container.workRepo.all() }
        val job = runBlocking { container.jobRepo.all().firstOrNull { it.id == seededJobId } }
        val schedule = com.mindy.app.util.JobScheduleResolver.schedule(
            job,
            com.mindy.app.data.prefs.WorkSchedule(
                enabled = true,
                days = (1..7).toSet(),
                startMinute = 9 * 60,
                endMinute = 17 * 60
            )
        )
        println("PROBE selectedJob=$seededJobId entries=" + all.map { "${it.epochDay}:job${it.jobId}:rest${it.isRest}:absent${it.isAbsent}" })
        println("PROBE scheduleEnabled=" + schedule.enabled + " days=" + schedule.days)
        println("PROBE streak=" + com.mindy.app.util.WorkPay.streakForJob(all, seededJobId, schedule, LocalDate.now()))
        renderScreen("mindy3-work-fixed", 411, 890) { WorkScreen() }
    }

    @Test
    fun jobEditorDialogIsOpaqueAndFieldsFit() {
        // 1) صفحة الوظائف زي ما المستخدم شايفها (عشان نبين إن الحوار بقى معتم ومش شفاف فوقها).
        val page = renderScreenReturning("mindy3-jobs-page", 411, 890) { JobsScreen() }

        // 2) نفس الحوار اللي بيفتح من زرار «تعديل»، بنرسمه في نافذة حقيقية ونصوّرها فوق الصفحة.
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val density = activity.resources.displayMetrics.density
        val w = (411 * density).toInt()
        val h = (890 * density).toInt()
        val job = runBlocking { container.jobRepo.all().first() }
        val view = ComposeView(activity).apply {
            setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    MindyTheme(config = MindyThemeConfig(language = "AR")) {
                        com.mindy.app.ui.jobs.JobEditorDialog(job = job, onDismiss = {}, onSave = {})
                    }
                }
            }
        }
        activity.setContentView(view)
        idle(60, 30)

        val dialog = ShadowDialog.getLatestDialog()
        assertTrue("نافذة تعديل الوظيفة لازم تكون مفتوحة", dialog != null && dialog.isShowing)
        val decor = dialog.window!!.decorView
        // بنقيس الحوار بحجمه الطبيعي (AT_MOST) مش بالعرض الكامل، عشان يبان زي ما هو على الجهاز.
        decor.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.AT_MOST)
        )
        decor.layout(0, 0, decor.measuredWidth, decor.measuredHeight)
        idle(25, 25)

        val full = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(full)
        canvas.drawBitmap(page, 0f, 0f, null)
        canvas.save()
        canvas.translate(
            ((w - decor.measuredWidth) / 2f).coerceAtLeast(0f),
            ((h - decor.measuredHeight) / 2f).coerceAtLeast(0f)
        )
        decor.draw(canvas)
        canvas.restore()
        save("mindy3-job-dialog-fixed", full)
    }

    private fun renderScreenReturning(name: String, widthDp: Int, heightDp: Int, content: @androidx.compose.runtime.Composable () -> Unit): Bitmap {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val density = activity.resources.displayMetrics.density
        val w = (widthDp * density).toInt()
        val h = (heightDp * density).toInt()
        val view = ComposeView(activity).apply {
            setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    MindyTheme(config = MindyThemeConfig(language = "AR")) { content() }
                }
            }
        }
        activity.setContentView(view)
        idle(70, 30)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, w, h)
        idle(20, 20)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        save(name, bmp)
        return bmp
    }
}
