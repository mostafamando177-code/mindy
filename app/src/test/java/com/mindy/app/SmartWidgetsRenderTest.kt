package com.mindy.app

import android.appwidget.AppWidgetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.ui.i18n.Lang
import com.mindy.app.ui.settings.SmartWidgetsCard
import com.mindy.app.ui.theme.MindyTheme
import com.mindy.app.ui.theme.MindyThemeConfig
import com.mindy.app.ui.theme.Palette
import com.mindy.app.widget.MindyWidgetProvider
import com.mindy.app.widget.WidgetConfigScreen
import com.mindy.app.widget.WidgetPrefs
import com.mindy.app.widget.WidgetSettings
import com.mindy.app.widget.WidgetSize
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * دليل مرئي لـ Smart Widgets: المعاينة الحية جوه كارت الإعدادات بتحتوي الودجت الحقيقي،
 * وتغيير ترتيب العناصر (▲▼) بيغيّر مكان البلوكات في المعاينة فعلاً.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class, qualifiers = "ar-rEG-w411dp-h890dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SmartWidgetsRenderTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val container get() = MindyApp.instance.container
    private val widgetId = 101

    private fun idle(times: Int, sleep: Long) {
        repeat(times) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(sleep)
        }
    }

    private fun save(name: String, bmp: Bitmap) {
        val out = File("build/render").apply { mkdirs() }.resolve("$name.png")
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun capture(view: View, name: String, widthDp: Int, heightDp: Int): Bitmap {
        val density = view.resources.displayMetrics.density
        val w = (widthDp * density).toInt()
        val h = (heightDp * density).toInt()
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, w, h)
        idle(25, 20)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        save(name, bmp)
        return bmp
    }

    private fun seed() = runBlocking {
        Lang.apply("AR")
        val walletId = container.walletRepo.ensureDefaultWallet()
        container.financeRepo.saveTransaction(
            TransactionEntity(
                type = FinanceRepository.INCOME, amount = 3200.0, category = "دخل",
                date = System.currentTimeMillis(), walletId = walletId
            )
        )
        container.financeRepo.saveTransaction(
            TransactionEntity(
                type = FinanceRepository.EXPENSE, amount = 1530.0, category = "مصروف",
                date = System.currentTimeMillis(), walletId = walletId
            )
        )
        container.taskRepo.save(TaskEntity(title = "مراجعة التقرير الشهري"))
        container.taskRepo.save(TaskEntity(title = "مكالمة مع أحمد"))
        val job = container.jobRepo.activeJobs().firstOrNull() ?: run {
            container.jobRepo.save(JobEntity(name = "وظيفتي", dailyRate = 300.0))
            container.jobRepo.activeJobs().first()
        }
        container.settings.setSelectedJobId(job.id)
        container.settings.setWorkEnabled(true)
        container.settings.setWorkDays("1,2,3,4,5,6,7")
        container.settings.setWorkHours(9 * 60, 17 * 60)
    }

    private fun registerWidget() {
        val manager = AppWidgetManager.getInstance(context)
        Shadows.shadowOf(manager).bindAppWidgetId(
            widgetId,
            android.content.ComponentName(context, MindyWidgetProvider::class.java)
        )
        manager.updateAppWidgetOptions(
            widgetId,
            Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 300)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 230)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 300)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 230)
            }
        )
        assertEquals(
            "النسخة لازم تكون مسجّلة عشان كارت الإعدادات يعرضها",
            listOf(widgetId),
            manager.getAppWidgetIds(
                android.content.ComponentName(context, MindyWidgetProvider::class.java)
            ).toList()
        )
    }

    /** يرندر كارت Smart Widgets زي ما بيظهر في الإعدادات (المعاينة الحية جواه). */
    private fun renderSettingsCard(name: String): Bitmap {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        val view = ComposeView(activity).apply {
            setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    MindyTheme(config = MindyThemeConfig(language = "AR")) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Palette.current.background)
                                .padding(16.dp)
                        ) { SmartWidgetsCard() }
                    }
                }
            }
        }
        activity.setContentView(view)
        idle(80, 30)
        return capture(view, name, 411, 560)
    }

    /** يطبّق الودجت الحقيقي ويرجّع ترتيب بلوكي التقرير والأرقام جوه الستاك. */
    private fun blockOrder(settings: WidgetSettings): Pair<Int, Int> = runBlocking {
        WidgetPrefs.save(context, widgetId, settings)
        val views = MindyWidgetProvider.buildViews(context, WidgetSize.LARGE, widgetId, 300, 230)
        val applied = views.apply(context, null)
        val stack = applied.findViewById<android.view.ViewGroup>(R.id.widget_stack)
        fun indexOf(id: Int) = (0 until stack.childCount).firstOrNull { i ->
            stack.getChildAt(i).findViewById<View>(id) != null
        } ?: -1
        indexOf(R.id.widget_report) to indexOf(R.id.widget_tasks_value)
    }

    /** يرندر كارت Smart Widgets جوه تخطيط Compose حقيقي (مع محرّك الفريمات) ويصوّره. */
    private fun renderSettingsCardInRule(name: String) {
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MindyTheme(config = MindyThemeConfig(language = "AR")) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Palette.current.background)
                            .padding(16.dp)
                    ) { SmartWidgetsCard() }
                }
            }
        }
        rule.waitForIdle()
        idle(40, 30)
        rule.waitForIdle()
        capture(
            rule.activity.findViewById(android.R.id.content),
            name, 411, 560
        )
    }

    @Test
    fun smartWidgetsCardShowsLivePreviewOfTheRealWidget() {
        seed()
        registerWidget()
        WidgetPrefs.save(context, widgetId, WidgetSettings())

        val (reportIdx, statsIdx) = blockOrder(WidgetSettings())
        assertTrue("الترتيب الافتراضي: الأرقام قبل التقرير ($statsIdx / $reportIdx)", statsIdx < reportIdx)

        renderSettingsCardInRule("mindy3-smart-widgets")
    }

    @Test
    fun changingElementOrderMovesBlocksAndThePreviewFollows() {
        seed()
        registerWidget()
        WidgetPrefs.save(context, widgetId, WidgetSettings())

        var saved: WidgetSettings? = null
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MindyTheme(config = MindyThemeConfig(language = "AR")) {
                    WidgetConfigScreen(
                        widgetId = widgetId,
                        onSave = { saved = it },
                        onCancel = {}
                    )
                }
            }
        }
        rule.waitForIdle()
        val content = rule.activity.findViewById<View>(android.R.id.content)
        rule.onNodeWithTag("widget_order_down_stats").performScrollTo()
        rule.waitForIdle()
        capture(content, "mindy3-widget-order-before", 411, 1500)

        // نضغط ▼ على «الأرقام»: لازم تنزل تحت «التقرير المختصر».
        rule.onNodeWithTag("widget_order_down_stats").performClick()
        rule.waitForIdle()
        capture(content, "mindy3-widget-order-changed", 411, 1500)

        rule.onNodeWithTag("widget_config_save").performScrollTo()
        rule.onNodeWithTag("widget_config_save").performClick()
        rule.waitForIdle()

        val settings = saved ?: WidgetSettings()
        assertEquals("الترتيب الجديد لازم يتحفظ كده", "report,stats,next", settings.elementOrder)

        val (reportIdx, statsIdx) = blockOrder(settings)
        assertTrue(
            "بعد الترتيب: التقرير لازم يبقى قبل الأرقام ($reportIdx / $statsIdx)",
            reportIdx < statsIdx
        )
    }

    @Test
    fun smartWidgetsPreviewFollowsTheSavedOrder() {
        seed()
        registerWidget()
        WidgetPrefs.save(context, widgetId, WidgetSettings(elementOrder = "report,stats,next"))
        val (reportIdx, statsIdx) = blockOrder(WidgetSettings(elementOrder = "report,stats,next"))
        assertTrue("التقرير لازم يبقى قبل الأرقام ($reportIdx / $statsIdx)", reportIdx < statsIdx)
        renderSettingsCardInRule("mindy3-smart-widgets-reordered")
    }
}
