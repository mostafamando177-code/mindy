package com.mindy.app

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.JobEntity
import com.mindy.app.ui.i18n.Lang
import com.mindy.app.ui.theme.MindyTheme
import com.mindy.app.ui.theme.MindyThemeConfig
import com.mindy.app.ui.tools.QuickApply
import com.mindy.app.ui.tools.QuickCommand
import com.mindy.app.ui.tools.QuickCommandRunner
import com.mindy.app.ui.tools.QuickCommands
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * دليل مرئي إن الأمر بتاريخ بيتسجل على اليوم المطلوب: بننفّذ «حضور 14/12» وبعدها
 * بنرندر شاشة الأوامر وشاشة الشغل، وبنحفظ الصور للمراجعة بالعين.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QuickCommandDatedRenderTest {

    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val container get() = MindyApp.instance.container

    private fun render(name: String, widthDp: Int = 411, heightDp: Int = 891, content: @androidx.compose.runtime.Composable () -> Unit): Bitmap {
        val controller = org.robolectric.Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).setup()
        val activity = controller.get()
        var bitmap: Bitmap? = null
        val view = androidx.compose.ui.platform.ComposeView(activity).apply {
            setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    MindyTheme(config = MindyThemeConfig(language = "AR")) {
                        Box(Modifier.fillMaxSize()) { content() }
                    }
                }
            }
        }
        activity.setContentView(view)
        repeat(60) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(30)
        }
        val density = activity.resources.displayMetrics.density
        val w = (widthDp * density).toInt()
        val h = (heightDp * density).toInt()
        view.measure(
            android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec(h, android.view.View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, w, h)
        repeat(20) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bmp))
        bitmap = bmp
        val out = File("build/render").apply { mkdirs() }.resolve("$name.png")
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bitmap!!
    }

    @Test
    fun commandWithDateRecordsThatExactDayAndRenders() {
        runBlocking {
        Lang.apply("AR")
        container.workRepo.clear()
        container.jobRepo.all().forEach { container.jobRepo.delete(it.id) }
        container.jobRepo.save(
            JobEntity(
                name = "وظيفتي",
                workDays = "1,2,3,4,5,6,7",
                startMinute = 9 * 60,
                endMinute = 17 * 60,
                dailyRate = 300.0,
                isActive = true
            )
        )
        val runner = QuickCommandRunner(
            work = container.workRepo,
            tasks = container.taskRepo,
            notes = container.noteRepo,
            finance = container.financeRepo,
            dayRate = { 300.0 },
            today = { LocalDate.now() }
        )
        val today = LocalDate.now()
        val target = today.minusDays(2)
        val command = QuickCommands.parse("حضور ${target.dayOfMonth}/${target.monthValue}", today)
        assertTrue("الأمر لازم يكون حضور بتاريخ", command is QuickCommand.Attendance)
        val result = runner.apply(command)
        assertTrue("الأمر الصالح لازم يتنفّذ: $result", result is QuickApply.Done || result is QuickApply.Ready)

        val entries = container.workRepo.all()
        println("PROBE entries=${entries.map { it.epochDay }} target=${target.toEpochDay()} today=${today.toEpochDay()}")
        assertEquals("يوم واحد اتسجل", 1, entries.size)
        assertEquals("اتسجل على اليوم المطلوب مش النهاردة", target.toEpochDay(), entries.first().epochDay)

        render("mindy3-commands-dated") { com.mindy.app.ui.tools.CommandsScreen(onBack = {}) }
        render("mindy3-work-dated") { com.mindy.app.ui.work.WorkScreen() }
        }
    }
}
