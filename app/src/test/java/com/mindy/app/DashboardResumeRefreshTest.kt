package com.mindy.app

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.backup.BackupPayload
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.ui.dashboard.DashboardScreen
import com.mindy.app.ui.dashboard.DashboardViewModel
import com.mindy.app.ui.i18n.Lang
import com.mindy.app.ui.theme.MindyTheme
import com.mindy.app.ui.theme.MindyThemeConfig
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * مسار الرجوع الحقيقي: الرئيسية بتتفتح، المستخدم يروح الإعدادات ويسترجع نسخة،
 * وبعدها يرجع للرئيسية — الحياة بتمشي STARTED وبعدها RESUMED، والمفروض الأرقام تتقرأ من جديد
 * من غير أي نداء يدوي على loadStreak.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DashboardResumeRefreshTest {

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

    @Test
    fun returningToTheDashboardAfterARestoreReloadsTheNumbers() = runBlocking {
        container.workRepo.clear()
        container.jobRepo.all().forEach { container.jobRepo.delete(it.id) }

        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        Lang.apply("AR")
        val view = ComposeView(activity).apply {
            setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    MindyTheme(config = MindyThemeConfig(language = "AR")) {
                        DashboardScreen(onOpenRoute = {})
                    }
                }
            }
        }
        activity.setContentView(view)
        settle { true }

        val viewModel = ViewModelProvider(activity).get(DashboardViewModel::class.java)
        settle { true }
        assertEquals("قبل الاسترجاع: استريك صفر", 0, viewModel.streak.value)
        assertEquals("قبل الاسترجاع: صفر أيام", 0, viewModel.workDays.value)

        // الاسترجاع بيحصل والتطبيق في الخلفية (زي ما المستخدم عمل من الإعدادات)
        controller.pause().stop()
        val today = LocalDate.now()
        val days = listOf(today, today.minusDays(1), today.minusDays(2))
        val payload = BackupPayload(
            workEntries = days.map {
                WorkEntryEntity(
                    epochDay = it.toEpochDay(),
                    checkInMinute = 8 * 60,
                    checkOutMinute = 16 * 60,
                    dayRate = 200.0
                )
            }
        )
        container.backup.restore(payload) { }
        settle { true }
        assertEquals("وهو في الخلفية: لسه على اللقطة القديمة", 0, viewModel.workDays.value)

        // الرجوع للرئيسية: نفس دورة الحياة اللي بتحصل فعلًا
        controller.start().resume()
        settle { viewModel.workDays.value > 0 }
        assertTrue("بعد الرجوع: أيام الحضور ظهرت من غير أي نداء يدوي", viewModel.workDays.value > 0)
        assertTrue("بعد الرجوع: الاستريك بقى أكبر من صفر", viewModel.streak.value > 0)
        assertEquals("عدد الأيام = اللي في النسخة", days.size, viewModel.workDays.value)
    }
}
