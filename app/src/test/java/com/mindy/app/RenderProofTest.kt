package com.mindy.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.mindy.app.data.db.EventEntity
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.NoteEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.ui.calendar.CalendarScreen
import com.mindy.app.ui.dashboard.DashboardScreen
import com.mindy.app.ui.finance.FinanceScreen
import com.mindy.app.ui.habits.HabitsScreen
import com.mindy.app.ui.reports.ReportsScreen
import com.mindy.app.ui.settings.SettingsScreen
import com.mindy.app.ui.work.WorkScreen
import com.mindy.app.ui.tasks.TasksScreen
import com.mindy.app.ui.theme.MindyTheme
import com.mindy.app.ui.theme.MindyThemeConfig
import com.mindy.app.ui.theme.ThemeStyle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * يرسم واجهات Compose الحقيقية إلى صور PNG على الحاسوب (بدون جهاز أو محاكي).
 * ليست لقطات من جهاز أندرويد، بل رسم فعلي لنفس كود الواجهة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class, qualifiers = "ar-rEG-w411dp-h890dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RenderProofTest {

    private val outputDir = File(System.getProperty("user.dir"), "build/render").apply { mkdirs() }

    @Before
    fun seed() {
        val container = MindyApp.instance.container
        runBlocking {
            container.taskRepo.clear()
            container.noteRepo.clear()
            container.financeRepo.clear()
            container.eventRepo.clear()
            container.habitRepo.clear()
            val now = System.currentTimeMillis()
            container.taskRepo.save(TaskEntity(title = "مراجعة فصل الرياضيات", description = "تمارين ١ إلى ١٠", priority = 2, category = "دراسة", dueAt = now + 3_600_000L))
            container.taskRepo.save(TaskEntity(title = "دفع فاتورة الكهرباء", priority = 2, category = "فواتير", dueAt = now + 86_400_000L))
            container.taskRepo.save(TaskEntity(title = "مكالمة مع أحمد", priority = 1, category = "شخصي", dueAt = now + 7_200_000L))
            container.taskRepo.save(TaskEntity(title = "شراء مستلزمات", priority = 0, category = "شخصي", isCompleted = true, completedAt = now - 3_600_000L))
            container.noteRepo.save(NoteEntity(title = "أفكار", content = "تطبيق يعمل بدون إنترنت", category = "عمل", isPinned = true))
            container.financeRepo.saveTransaction(TransactionEntity(type = "INCOME", amount = 8500.0, category = "راتب", description = "راتب الشهر", date = now - 86_400_000L * 3))
            container.financeRepo.saveTransaction(TransactionEntity(type = "EXPENSE", amount = 1200.0, category = "طعام", description = "مشتريات البيت", date = now - 86_400_000L * 2))
            container.financeRepo.saveTransaction(TransactionEntity(type = "EXPENSE", amount = 450.0, category = "مواصلات", date = now - 86_400_000L))
            container.eventRepo.save(EventEntity(title = "موعد طبيب الأسنان", startAt = now + 5_400_000L, endAt = now + 9_000_000L, location = "عيادة النور", remindMinutes = 30))
            container.habitRepo.saveHabit(HabitEntity(name = "قراءة ٢٠ صفحة", frequency = "DAILY"))
            container.habitRepo.saveHabit(HabitEntity(name = "تمرين رياضي", frequency = "DAILY", daysOfWeek = "1,3,6"))
            container.workRepo.clear()
            val today = java.time.LocalDate.now()
            val currencyRate = 300.0
            for (offset in listOf(1L, 2L, 3L, 4L, 5L)) {
                val day = today.minusDays(offset)
                if (day.dayOfWeek.value !in listOf(5, 6)) {
                    container.workRepo.save(
                        com.mindy.app.data.db.WorkEntryEntity(
                            epochDay = day.toEpochDay(),
                            checkInMinute = 9 * 60,
                            checkOutMinute = 17 * 60,
                            dayRate = currencyRate
                        )
                    )
                }
            }
            container.settings.setWorkDailyRate(currencyRate)
            container.settings.setPaydayDay(25)
            container.settings.setWorkEnabled(true)
            container.settings.setWorkDays("7,1,2,3,4")
            container.workRepo.saveAdvance(
                com.mindy.app.data.db.WorkAdvanceEntity(epochDay = today.minusDays(20).toEpochDay(), amount = 250.0, note = "سلفة")
            )
            container.financeRepo.saveBudget(com.mindy.app.data.db.BudgetEntity(month = com.mindy.app.util.Dates.monthKey(), category = "", amount = 5000.0))
            container.financeRepo.saveBudget(com.mindy.app.data.db.BudgetEntity(month = com.mindy.app.util.Dates.monthKey(), category = "طعام", amount = 1500.0))
        }
    }

    private fun render(name: String, height: Int = 2200, content: @Composable () -> Unit) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view = ComposeView(activity).apply {
            setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    MindyTheme { content() }
                }
            }
        }
        view.setBackgroundColor(android.graphics.Color.parseColor("#FF08080A"))
        activity.setContentView(view)
        shadowOf(Looper.getMainLooper()).idle()
        val width = 1080
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, width, height)
        // نمنح المهام غير المتزامنة (قراءة قاعدة البيانات) وقتًا للوصول قبل الرسم
        repeat(12) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(120)
        }
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, width, height)
        shadowOf(Looper.getMainLooper()).idle()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(outputDir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun renderSplashCredit() {
        render("splash-credit") { com.mindy.app.ui.SplashScreen() }
    }

    @Test
    fun renderSettingsCredit() {
        render("settings-credit") { SettingsScreen() }
    }

    @Test
    fun renderSettingsFull() {
        render("settings-full", 4600) { SettingsScreen() }
    }

    @Test
    fun renderBackgroundSelector() {
        val saved = runBlocking { MindyApp.instance.container.settings.settings.first() }
        render("theme-background", 1800) {
            com.mindy.app.ui.settings.ThemeSection(
                settings = saved,
                onStyleChange = {},
                onTransparencyChange = {},
                onBlurChange = {},
                onAccentChange = {},
                onBackgroundChange = {}
            )
        }
    }

    @Test
    fun renderMoreVersion() {
        render("more", 2600) { com.mindy.app.ui.nav.MoreScreen(onOpenRoute = {}) }
    }

    @Test
    fun renderWorkCalendar() {
        render("work-calendar") { WorkScreen() }
    }

    @Test
    fun renderDashboard() {
        render("dashboard") { DashboardScreen(onOpenRoute = {}) }
    }

    @Test
    fun renderTasks() {
        render("tasks") { TasksScreen() }
    }

    @Test
    fun renderFinance() {
        render("finance") { FinanceScreen() }
    }

    @Test
    fun renderHabits() {
        render("habits") { HabitsScreen() }
    }

    @Test
    fun renderReports() {
        render("reports") { ReportsScreen() }
    }

    // ===== لقطات الثيم الزجاجي (نفس كود الواجهة، رسم فعلي على الحاسوب) =====

    private fun renderGlass(name: String, accent: String, transparency: Int, blur: Int, content: @Composable () -> Unit) {
        // نضبط الإعدادات المحفوظة حتى تعكس اللقطة الحالة الحقيقية (المؤشرات والمعاينة مفعّلة)
        runBlocking {
            val s = MindyApp.instance.container.settings
            s.setThemeStyle(ThemeStyle.GLASS)
            s.setAccentHex(accent)
            s.setGlassTransparency(transparency)
            s.setBlurStrength(blur)
        }
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view = ComposeView(activity).apply {
            setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    MindyTheme(
                        config = MindyThemeConfig(
                            themeStyle = ThemeStyle.GLASS,
                            accentHex = accent,
                            transparencyPercent = transparency,
                            blurPercent = blur
                        )
                    ) { content() }
                }
            }
        }
        view.setBackgroundColor(android.graphics.Color.parseColor("#FF08080A"))
        activity.setContentView(view)
        shadowOf(Looper.getMainLooper()).idle()
        val width = 1080
        val height = 2200
        repeat(12) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(120)
        }
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, width, height)
        shadowOf(Looper.getMainLooper()).idle()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(outputDir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun renderGlassDashboard() {
        renderGlass("glass-dashboard", "#D4AF37", 40, 55) { DashboardScreen(onOpenRoute = {}) }
    }

    @Test
    fun renderGlassCalendarWithWorkSchedule() {
        renderGlass("glass-calendar", "#5D9CE8", 45, 50) { CalendarScreen() }
    }

    @Test
    fun renderWork() {
        render("work") { WorkScreen() }
    }

    @Test
    fun renderGlassWork() {
        renderGlass("glass-work", "#43C08A", 40, 50) { WorkScreen() }
    }

    @Test
    fun renderGlassSettings() {
        renderGlass("glass-settings", "#43C08A", 35, 60) { SettingsScreen() }
    }

    private fun renderEnglish(name: String, content: @Composable () -> Unit) {
        runBlocking { MindyApp.instance.container.settings.setLanguage("EN") }
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view = ComposeView(activity).apply {
            setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    MindyTheme(config = MindyThemeConfig(language = "EN")) { content() }
                }
            }
        }
        view.setBackgroundColor(android.graphics.Color.parseColor("#FF08080A"))
        activity.setContentView(view)
        shadowOf(Looper.getMainLooper()).idle()
        val width = 1080
        val height = 2200
        repeat(12) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(120)
        }
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, width, height)
        shadowOf(Looper.getMainLooper()).idle()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(outputDir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        runBlocking { MindyApp.instance.container.settings.setLanguage("AR") }
    }

    @Test
    fun renderEnglishDashboard() {
        renderEnglish("en-dashboard") { DashboardScreen(onOpenRoute = {}) }
    }

    @Test
    fun renderEnglishWork() {
        renderEnglish("en-work") { WorkScreen() }
    }

    @Test
    fun renderEnglishSettings() {
        renderEnglish("en-settings") { SettingsScreen() }
    }
}
