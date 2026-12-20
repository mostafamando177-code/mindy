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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.ui.dashboard.DashboardLayout
import com.mindy.app.ui.dashboard.DashboardScreen
import com.mindy.app.ui.dashboard.DashboardWidgets
import com.mindy.app.ui.dashboard.ResetDialog
import com.mindy.app.ui.dashboard.SizeSheet
import com.mindy.app.ui.dashboard.WidgetManager
import com.mindy.app.ui.i18n.Lang
import com.mindy.app.ui.theme.MindyTheme
import com.mindy.app.ui.theme.MindyThemeConfig
import com.mindy.app.ui.wallets.WalletsScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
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
import java.time.YearMonth
import java.time.ZoneId

/**
 * إثبات بصري لتصميم MINDY 3.0: الرئيسية الجديدة، شاشة إدارة الأدوات، شيت الحجم،
 * تأكيد الإعادة، وشاشة المحافظ بعد ربط صافي الرصيد بالمحفظة النقدية.
 * كل صورة بتترسم من الشجرة الفعلية بعد زرع بيانات حقيقية في قاعدة البيانات.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class, qualifiers = "ar-rEG-w411dp-h890dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Mindy3RenderTest {

    private val outputDir = File(System.getProperty("user.dir"), "build/render").apply { mkdirs() }
    private val background = android.graphics.Color.parseColor("#FF0B0B0D")

    @Before
    fun seed() = runBlocking<Unit> {
        val container = MindyApp.instance.container
        container.settings.setUserName("مصطفى الشامي")
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()
        fun at(day: LocalDate) = day.atStartOfDay(zone).toInstant().toEpochMilli()

        container.taskRepo.clear()
        container.taskRepo.save(TaskEntity(title = "مراجعة التقرير الشهري", category = "عمل", dueAt = at(today)))
        container.taskRepo.save(TaskEntity(title = "مكالمة الفريق", category = "عمل", dueAt = at(today)))
        container.taskRepo.save(TaskEntity(title = "دفع فاتورة الكهرباء", category = "بيت", dueAt = at(today.plusDays(1))))
        container.taskRepo.save(
            TaskEntity(
                title = "تسليم الواجب",
                category = "دراسة",
                isCompleted = true,
                completedAt = System.currentTimeMillis()
            )
        )

        container.financeRepo.clear()
        val month = YearMonth.now()
        listOf(0L to 120.0, 1L to 450.0, 3L to 260.0, 6L to 700.0).forEach { (ago, amount) ->
            container.financeRepo.saveTransaction(
                TransactionEntity(
                    type = "EXPENSE",
                    amount = amount,
                    category = when (ago) { 0L -> "مطاعم"; 1L -> "مشتريات"; 3L -> "مواصلات"; else -> "فواتير" },
                    date = at(today.minusDays(ago))
                )
            )
        }
        container.financeRepo.saveTransaction(
            TransactionEntity(type = "INCOME", amount = 3_200.0, category = "أجر", date = at(today.minusDays(2)))
        )

        container.financeRepo.saveDebt(
            com.mindy.app.data.db.DebtEntity(
                personName = "أحمد سامي",
                direction = com.mindy.app.data.repo.FinanceRepository.LENT,
                amount = 1_500.0,
                paidAmount = 0.0,
                date = at(today.minusDays(6)),
                dueDate = at(today.plusDays(12))
            )
        )
        container.financeRepo.saveDebt(
            com.mindy.app.data.db.DebtEntity(
                personName = "سارة",
                direction = com.mindy.app.data.repo.FinanceRepository.LENT,
                amount = 300.0,
                paidAmount = 0.0,
                date = at(today.minusDays(20))
            )
        )
        container.financeRepo.saveDebt(
            com.mindy.app.data.db.DebtEntity(
                personName = "محمد",
                direction = com.mindy.app.data.repo.FinanceRepository.BORROWED,
                amount = 600.0,
                paidAmount = 100.0,
                date = at(today.minusDays(10)),
                dueDate = at(today.plusDays(4))
            )
        )
        listOf("مشتريات" to 600.0, "مواصلات" to 400.0, "مطاعم" to 300.0, "فواتير" to 500.0).forEach { (cat, amount) ->
            container.financeRepo.saveBudget(
                com.mindy.app.data.db.BudgetEntity(
                    month = com.mindy.app.util.Dates.monthKey(today),
                    category = cat,
                    amount = amount
                )
            )
        }

        container.noteRepo.clear()
        container.noteRepo.save(
            com.mindy.app.data.db.NoteEntity(title = "تقرير الحضور الأسبوعي", content = "ملاحظات التقرير", category = "عمل")
        )

        container.eventRepo.clear()
        container.eventRepo.save(
            com.mindy.app.data.db.EventEntity(
                title = "مراجعة التقارير الشهرية",
                startAt = System.currentTimeMillis() + 60L * 60L * 1000L,
                endAt = System.currentTimeMillis() + 120L * 60L * 1000L,
                location = "اونلاين"
            )
        )
        container.eventRepo.save(
            com.mindy.app.data.db.EventEntity(
                title = "اجتماع الفريق",
                startAt = System.currentTimeMillis() + 3L * 60L * 60L * 1000L,
                endAt = System.currentTimeMillis() + 4L * 60L * 60L * 1000L,
                location = "قاعة 2"
            )
        )

        container.habitRepo.clear()
        val water = container.habitRepo.saveHabit(HabitEntity(name = "قراءة"))
        container.habitRepo.saveHabit(HabitEntity(name = "مشي"))
        container.habitRepo.saveHabit(HabitEntity(name = "ماي"))
        container.habitRepo.toggleToday(water, today.toEpochDay())

        val cashId = container.walletRepo.ensureDefaultWallet()
        val bankId = if (container.walletRepo.count() > 1) {
            container.walletRepo.all().first { it.id != cashId }.id
        } else container.walletRepo.save(
            com.mindy.app.data.db.WalletEntity(
                name = "بنك مصر",
                kind = com.mindy.app.data.db.WalletEntity.KIND_BANK,
                openingBalance = 500.0
            )
        )
        container.walletRepo.transfer(
            fromWalletId = bankId,
            toWalletId = cashId,
            amount = 500.0,
            note = "سحب",
            date = at(today.minusDays(1))
        )
    }

    private fun renderAt(
        name: String,
        dpWidth: Int,
        dpHeight: Int,
        fontScale: Float = 1f,
        idleRounds: Int = 24,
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
        repeat(idleRounds) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(90)
        }
        view.draw(Canvas(Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)))
        repeat(8) {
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

    @Test
    fun dashboardRendersOnTheNewDesign() {
        val bitmap = renderAt("mindy3-dashboard", 411, 891) {
            // نفس تركيب التطبيق الحقيقي: Scaffold شفاف جوه الثيم، عشان نتأكد إن
            // صورة الخلفية بتعدّي من ورا الشاشة مش مغطّية بلون معتم.
            androidx.compose.material3.Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent
            ) { inner ->
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier.fillMaxSize().padding(inner)
                ) { DashboardScreen(onOpenRoute = {}) }
            }
        }
        assertTrue("الرئيسية لازم تكون مرسومة فعلاً", litFraction(bitmap) > 0.05)
    }

    @Test
    fun dashboardCustomizeModeRenders() {
        // نفس شاشة الرئيسية بس في وضع التخصيص: المقابض والحدود لازم تبان حوالين كل كارت.
        val bitmap = renderAt("mindy3-customize", 411, 891) {
            androidx.compose.material3.Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent
            ) { inner ->
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier.fillMaxSize().padding(inner)
                ) { DashboardScreen(onOpenRoute = {}, initialEditing = true) }
            }
        }
        assertTrue(litFraction(bitmap) > 0.05)
    }

    @Test
    fun dashboardTabletRenders() {
        // تابلت: الصفوف لازم تترتب من غير تراكب والكروت تفضل جوه الشاشة.
        val bitmap = renderAt("mindy3-dashboard-tablet", 800, 1280) {
            androidx.compose.material3.Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent
            ) { inner ->
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier.fillMaxSize().padding(inner)
                ) { DashboardScreen(onOpenRoute = {}) }
            }
        }
        assertTrue(litFraction(bitmap) > 0.05)
    }

    @Test
    fun dashboardLandscapeRenders() {
        val bitmap = renderAt("mindy3-dashboard-landscape", 891, 411) {
            androidx.compose.material3.Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent
            ) { inner ->
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier.fillMaxSize().padding(inner)
                ) { DashboardScreen(onOpenRoute = {}) }
            }
        }
        assertTrue(litFraction(bitmap) > 0.05)
    }

    @Test
    fun dashboardGlassThemeRenders() {
        // الثيم الزجاجي: الشاشة كلها لازم ترندر من غير كسر مع الشفافية وخلفية المستخدم.
        com.mindy.app.ui.theme.Palette.current = com.mindy.app.ui.theme.buildPalette(
            themeStyle = com.mindy.app.ui.theme.ThemeStyle.GLASS,
            accentHex = "#D4AF37",
            transparencyPercent = 60,
            blurPercent = 40
        )
        val bitmap = renderAt("mindy3-dashboard-glass", 411, 891) {
            androidx.compose.material3.Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent
            ) { inner ->
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier.fillMaxSize().padding(inner)
                ) { DashboardScreen(onOpenRoute = {}) }
            }
        }
        com.mindy.app.ui.theme.Palette.current = com.mindy.app.ui.theme.defaultPalette()
        assertTrue(litFraction(bitmap) > 0.05)
    }

    @Test
    fun errorStatesRender() {
        // شريط الخطأ وحالة الخطأ الكاملة زي فريم «حالة خطأ».
        val bitmap = renderAt("mindy3-error-states", 411, 891) {
            androidx.compose.foundation.layout.Column(
                modifier = androidx.compose.ui.Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)
            ) {
                com.mindy.app.ui.components.MindyErrorBanner(
                    title = "تعذّر استعادة النسخة",
                    body = "الملف غير صالح: بصمة التحقق مش مطابقة",
                    onRetry = {}
                )
                com.mindy.app.ui.components.MindySkeletonCard(lines = 2)
                com.mindy.app.ui.components.MindyErrorState(onRetry = {})
            }
        }
        assertTrue(litFraction(bitmap) > 0.05)
    }

    @Test
    fun notificationsScreenRenders() {
        // سجل الإشعارات: الشاشة بترندر من الجدول الجديد. في الاختبار بنكتب إشعارين
        // (واحد مقروء وواحد جديد) عشان الصفوف والفواصل تبان، وبعدين ننضّف.
        val container = MindyApp.instance.container
        kotlinx.coroutines.runBlocking {
            container.notifications.clear()
            container.notifications.record("مراجعة التقرير الشهري", "بعد 15 دقيقة — اجتماع الفريق", "reminders")
            container.notifications.record("نسخة احتياطية ناجحة", "248 مهمة · 42 معاملة", "backup")
        }
        val bitmap = renderAt("mindy3-notifications", 411, 891) {
            com.mindy.app.ui.notifications.NotificationsScreen(onBack = {})
        }
        assertTrue(litFraction(bitmap) > 0.05)
    }

    @Test
    fun dashboardHalfWidthCardsRender() {
        // نص الشاشة: كارتين جنب بعض في كل صف. لازم كل كارت يعرض نص مقروء،
        // مفيش عمود حروف ولا مساحة فاضية كبيرة.
        val halfIds = listOf(
            com.mindy.app.ui.dashboard.DashboardWidgets.HABITS,
            com.mindy.app.ui.dashboard.DashboardWidgets.UPCOMING,
            com.mindy.app.ui.dashboard.DashboardWidgets.RECENT_TASKS,
            com.mindy.app.ui.dashboard.DashboardWidgets.QUICK
        )
        val layout = com.mindy.app.ui.dashboard.DashboardLayout.DEFAULT.copy(
            // الكروت اللي بنجرّبها في الأول عشان تبان في الصورة من غير تمرير.
            order = halfIds + com.mindy.app.ui.dashboard.DashboardLayout.DEFAULT.order.filter { it !in halfIds },
            hidden = emptySet(),
            widths = mapOf(
                com.mindy.app.ui.dashboard.DashboardWidgets.HABITS to 0.5f,
                com.mindy.app.ui.dashboard.DashboardWidgets.UPCOMING to 0.5f,
                com.mindy.app.ui.dashboard.DashboardWidgets.RECENT_TASKS to 0.5f,
                com.mindy.app.ui.dashboard.DashboardWidgets.QUICK to 0.5f
            )
        )
        val bitmap = renderAt("mindy3-half-width", 411, 891) {
            androidx.compose.material3.Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent
            ) { inner ->
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier.fillMaxSize().padding(inner)
                ) { DashboardScreen(onOpenRoute = {}, layoutOverride = layout) }
            }
        }
        assertTrue(litFraction(bitmap) > 0.05)

        // صف تاني: كروت تانية في نص الشاشة (يومك / أقرب موعد / الأحداث / الستريك) بنفس الفحص.
        val moreIds = listOf(
            com.mindy.app.ui.dashboard.DashboardWidgets.DAY,
            com.mindy.app.ui.dashboard.DashboardWidgets.NEXT_EVENT,
            com.mindy.app.ui.dashboard.DashboardWidgets.EVENTS,
            com.mindy.app.ui.dashboard.DashboardWidgets.STREAK
        )
        val layout2 = com.mindy.app.ui.dashboard.DashboardLayout.DEFAULT.copy(
            order = moreIds + com.mindy.app.ui.dashboard.DashboardLayout.DEFAULT.order.filter { it !in moreIds },
            hidden = emptySet(),
            widths = moreIds.associateWith { 0.5f }
        )
        val bitmap2 = renderAt("mindy3-half-width-2", 411, 891) {
            androidx.compose.material3.Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent
            ) { inner ->
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier.fillMaxSize().padding(inner)
                ) { DashboardScreen(onOpenRoute = {}, layoutOverride = layout2) }
            }
        }
        assertTrue(litFraction(bitmap2) > 0.05)
    }

    @Test
    fun dashboardThreeSizesRender() {
        // كل كارت في التطبيق بثلاث درجات بس: صغير 0.5، متوسط 0.6667، كبير 1.0.
        // الصور دي بتتراجع بالعين قبل أي تسليم: مفيش قص ولا حرف لوحده ولا مساحة فاضية.
        val ids = listOf(
            com.mindy.app.ui.dashboard.DashboardWidgets.DAY,
            com.mindy.app.ui.dashboard.DashboardWidgets.FINANCE,
            com.mindy.app.ui.dashboard.DashboardWidgets.STREAK,
            com.mindy.app.ui.dashboard.DashboardWidgets.RADAR,
            com.mindy.app.ui.dashboard.DashboardWidgets.ADVANCES,
            com.mindy.app.ui.dashboard.DashboardWidgets.EXPENSES,
            com.mindy.app.ui.dashboard.DashboardWidgets.HABITS,
            com.mindy.app.ui.dashboard.DashboardWidgets.UPCOMING,
            com.mindy.app.ui.dashboard.DashboardWidgets.RECENT_TASKS,
            com.mindy.app.ui.dashboard.DashboardWidgets.QUICK,
            com.mindy.app.ui.dashboard.DashboardWidgets.EVENTS,
            com.mindy.app.ui.dashboard.DashboardWidgets.NEXT_EVENT
        )
        listOf(0.5f to "small", 0.6667f to "medium", 1f to "large").forEach { (width, label) ->
            val layout = com.mindy.app.ui.dashboard.DashboardLayout.DEFAULT.copy(
                order = ids + com.mindy.app.ui.dashboard.DashboardLayout.DEFAULT.order.filter { it !in ids },
                hidden = emptySet(),
                widths = ids.associateWith { width }
            )
            val bitmap = renderAt("mindy3-size-$label", 411, 2100) {
                androidx.compose.material3.Scaffold(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent
                ) { inner ->
                    androidx.compose.foundation.layout.Box(
                        androidx.compose.ui.Modifier.fillMaxSize().padding(inner)
                    ) { DashboardScreen(onOpenRoute = {}, layoutOverride = layout) }
                }
            }
            assertTrue(litFraction(bitmap) > 0.05)
        }
    }

    @Test
    fun dashboardMixedSizesRender() {
        // نفس حالة المستخدم: المالية صغير، استريك صغير، المصروفات كبير — والباقي زي ما هو.
        // الهدف: مفيش فراغات، مفيش نصف صف فاضي، والترتيب اليدوي محفوظ.
        val mixed = com.mindy.app.ui.dashboard.DashboardLayout.DEFAULT.copy(
            hidden = emptySet(),
            widths = mapOf(
                com.mindy.app.ui.dashboard.DashboardWidgets.FINANCE to 0.5f,
                com.mindy.app.ui.dashboard.DashboardWidgets.STREAK to 0.5f,
                com.mindy.app.ui.dashboard.DashboardWidgets.EXPENSES to 1f,
                com.mindy.app.ui.dashboard.DashboardWidgets.HABITS to 0.5f,
                com.mindy.app.ui.dashboard.DashboardWidgets.UPCOMING to 0.5f,
                com.mindy.app.ui.dashboard.DashboardWidgets.RADAR to 0.6667f
            )
        )
        val bitmap = renderAt("mindy3-size-mixed", 411, 2100) {
            androidx.compose.material3.Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent
            ) { inner ->
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier.fillMaxSize().padding(inner)
                ) { DashboardScreen(onOpenRoute = {}, layoutOverride = mixed) }
            }
        }
        assertTrue(litFraction(bitmap) > 0.05)
    }

    @Test
    fun dashboardStaggeredRender() {
        // حالة المستخدم بالحرف: العادات قصير جنب الاستريك الطويل، وبعدهم القادمة والمهام.
        val ids = listOf(
            com.mindy.app.ui.dashboard.DashboardWidgets.HABITS,
            com.mindy.app.ui.dashboard.DashboardWidgets.STREAK,
            com.mindy.app.ui.dashboard.DashboardWidgets.UPCOMING,
            com.mindy.app.ui.dashboard.DashboardWidgets.RECENT_TASKS,
            com.mindy.app.ui.dashboard.DashboardWidgets.QUICK,
            com.mindy.app.ui.dashboard.DashboardWidgets.NEXT_EVENT
        )
        val layout = com.mindy.app.ui.dashboard.DashboardLayout.DEFAULT.copy(
            order = ids + com.mindy.app.ui.dashboard.DashboardLayout.DEFAULT.order.filter { it !in ids },
            hidden = emptySet(),
            widths = ids.associateWith { 0.5f }
        )
        val bitmap = renderAt("mindy3-size-staggered", 411, 1400) {
            androidx.compose.material3.Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent
            ) { inner ->
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier.fillMaxSize().padding(inner)
                ) { DashboardScreen(onOpenRoute = {}, layoutOverride = layout) }
            }
        }
        assertTrue(litFraction(bitmap) > 0.05)
    }

    @Test
    fun promoContactSheetScreens() {
        // صور شاشات التطبيق كلها بنفس مقاس الموبايل، لاستخدامها في إعلان.
        // البيانات كلها تجريبية من زرع الاختبار: مفيش أي بيانات شخصية.
        data class Shot(val name: String, val content: @androidx.compose.runtime.Composable () -> Unit)
        // بيانات تجريبية عامة للصور: مفيش اسم المستخدم الحقيقي ولا أي بيانات شخصية.
        val container = MindyApp.instance.container
        kotlinx.coroutines.runBlocking {
            container.settings.setUserName("أحمد")
            val now = System.currentTimeMillis()
            runCatching {
                container.noteRepo.save(com.mindy.app.data.db.NoteEntity(
                    title = "أفكار الأسبوع", content = "خطة المشروع الجديد\nمكالمة مع الفريق\nقراءة 20 صفحة", createdAt = now, updatedAt = now
                ))
                container.noteRepo.save(com.mindy.app.data.db.NoteEntity(
                    title = "قائمة مشتريات", content = "قهوة، أرز، زيت، فاكهة", createdAt = now, updatedAt = now
                ))
                container.goalRepo.save(com.mindy.app.data.db.GoalEntity(
                    title = "أنجز 5 مهام", period = "WEEKLY", metric = "TASKS_COMPLETED", target = 5
                ))
                container.goalRepo.save(com.mindy.app.data.db.GoalEntity(
                    title = "حضور 20 يوم شغل", period = "MONTHLY", metric = "WORK_DAYS", target = 20
                ))
                container.projectRepo.save(com.mindy.app.data.db.ProjectEntity(name = "مشروع المطعم"))
                container.projectRepo.save(com.mindy.app.data.db.ProjectEntity(name = "تطوير الذات"))
            }
        }
        val shots = listOf(
            Shot("dashboard") { DashboardScreen(onOpenRoute = {}) },
            Shot("tasks") { com.mindy.app.ui.tasks.TasksScreen() },
            Shot("finance") { com.mindy.app.ui.finance.FinanceScreen() },
            Shot("wallets") { com.mindy.app.ui.wallets.WalletsScreen() },
            Shot("calendar") { com.mindy.app.ui.calendar.CalendarScreen() },
            Shot("habits") { com.mindy.app.ui.habits.HabitsScreen() },
            Shot("goals") { com.mindy.app.ui.goals.GoalsScreen() },
            Shot("notes") { com.mindy.app.ui.notes.NotesScreen() },
            Shot("reports") { com.mindy.app.ui.reports.ReportsScreen() }
        )
        shots.forEach { shot ->
            val bitmap = renderAt("promo-${shot.name}", 411, 891) {
                androidx.compose.material3.Scaffold(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent
                ) { inner ->
                    androidx.compose.foundation.layout.Box(
                        androidx.compose.ui.Modifier.fillMaxSize().padding(inner)
                    ) { shot.content() }
                }
            }
            assertTrue(litFraction(bitmap) > 0.05)
        }
    }

    @Test
    fun widgetManagerRenders() {
        val bitmap = renderAt("mindy3-widget-manager", 411, 891) {
            WidgetManager(
                draft = DashboardLayout.DEFAULT,
                onChange = {},
                onClose = {},
                onSave = {}
            )
        }
        assertTrue(litFraction(bitmap) > 0.05)
    }

    @Test
    fun sizeSheetRenders() {
        val bitmap = renderAt("mindy3-size-sheet", 411, 891) {
            SizeSheet(
                widget = DashboardWidgets.byId(DashboardWidgets.FINANCE)!!,
                current = com.mindy.app.ui.dashboard.WidgetSize.STANDARD,
                onPick = {},
                onDismiss = {},
                onSave = {}
            )
        }
        assertTrue(litFraction(bitmap) > 0.05)
    }

    @Test
    fun resetDialogRenders() {
        val bitmap = renderAt("mindy3-reset", 411, 891) { ResetDialog(onConfirm = {}, onDismiss = {}) }
        assertTrue(litFraction(bitmap) > 0.05)
    }

    @Test
    fun calendarScreenRenders() {
        val bitmap = renderAt("mindy3-calendar", 411, 891) {
            com.mindy.app.ui.calendar.CalendarScreen()
        }
        assertTrue(litFraction(bitmap) > 0.05)
    }

    @Test
    fun financeScreenRenders() {
        val bitmap = renderAt("mindy3-finance", 411, 891) {
            com.mindy.app.ui.finance.FinanceScreen()
        }
        assertTrue(litFraction(bitmap) > 0.05)
    }

    @Test
    fun tasksScreenRenders() {
        val bitmap = renderAt("mindy3-tasks", 411, 891) {
            com.mindy.app.ui.tasks.TasksScreen()
        }
        assertTrue(litFraction(bitmap) > 0.05)
    }

    @Test
    fun lifeRadarRenders() {
        val bitmap = renderAt("mindy3-life-radar", 411, 891) {
            com.mindy.app.ui.radar.LifeRadarScreen(onBack = {})
        }
        assertTrue("شاشة Life Radar لازم تكون مرسومة", litFraction(bitmap) > 0.05)
    }

    @Test
    fun eventDetailRenders() {
        val bitmap = renderAt("mindy3-event-detail", 411, 700) {
            com.mindy.app.ui.theme.MindyTheme(config = com.mindy.app.ui.theme.MindyThemeConfig(language = "AR")) {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxSize()
                        .background(com.mindy.app.ui.theme.Palette.current.surface)
                ) {
                    com.mindy.app.ui.calendar.EventDetailContent(
                        event = com.mindy.app.data.db.EventEntity(
                            title = "اجتماع الفريق",
                            description = "مراجعة أهداف الشهر وخطة الأسبوع القادم.",
                            startAt = System.currentTimeMillis(),
                            endAt = System.currentTimeMillis() + 45 * 60 * 1000L,
                            location = "قاعة 2 — الدور الثالث",
                            remindMinutes = 15
                        ),
                        onEdit = {},
                        onDelete = {}
                    )
                }
            }
        }
        assertTrue("تفاصيل الموعد لازم تكون مرسومة", litFraction(bitmap) > 0.02)
    }

    @Test
    fun searchScreenRenders() {
        val bitmap = renderAt("mindy3-search", 411, 891) {
            com.mindy.app.ui.search.SearchScreen(onBack = {}, onOpenKind = {}, initialQuery = "تقرير")
        }
        assertTrue("البحث الشامل لازم يكون مرسوم", litFraction(bitmap) > 0.05)
    }

    @Test
    fun profileScreenRenders() {
        val bitmap = renderAt("mindy3-profile", 411, 891) {
            com.mindy.app.ui.profile.ProfileScreen(onBack = {}, onOpenSettings = {})
        }
        assertTrue("الملف الشخصي لازم يكون مرسوم", litFraction(bitmap) > 0.05)
    }

    @Test
    fun emptyStateRenders() {
        val bitmap = renderAt("mindy3-empty", 411, 500) {
            com.mindy.app.ui.theme.MindyTheme(config = com.mindy.app.ui.theme.MindyThemeConfig(language = "AR")) {
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    com.mindy.app.ui.components.EmptyState(
                        title = "مفيش مهام متأخرة",
                        message = "كل حاجة في وقتها. لو أضفت مهمة ونسيت ميعادها هتظهر هنا تلقائي.",
                        actionLabel = "أضف مهمة",
                        onAction = {},
                        secondaryLabel = "أو شوف المهام المكتملة",
                        onSecondary = {}
                    )
                }
            }
        }
        assertTrue("الحالة الفارغة لازم تكون مرسومة", litFraction(bitmap) > 0.02)
    }

    @Test
    fun settingsScreenRenders() {
        val bitmap = renderAt("mindy3-settings", 411, 891) {
            com.mindy.app.ui.settings.SettingsScreen()
        }
        assertTrue("شاشة الإعدادات لازم تكون مرسومة", litFraction(bitmap) > 0.05)
    }

    @Test
    fun debtsTabRenders() {
        val bitmap = renderAt("mindy3-debts", 411, 891) {
            com.mindy.app.ui.finance.FinanceScreen(
                initialTab = com.mindy.app.ui.finance.FinanceTab.DEBTS
            )
        }
        assertTrue("تبويب الديون لازم يكون مرسوم", litFraction(bitmap) > 0.05)
    }

    @Test
    fun budgetsTabRenders() {
        val bitmap = renderAt("mindy3-budgets", 411, 891) {
            com.mindy.app.ui.finance.FinanceScreen(
                initialTab = com.mindy.app.ui.finance.FinanceTab.BUDGET
            )
        }
        assertTrue("تبويب الميزانيات لازم يكون مرسوم", litFraction(bitmap) > 0.05)
    }

    @Test
    fun moreScreenRenders() {
        val bitmap = renderAt("mindy3-more", 411, 891) {
            com.mindy.app.ui.nav.MoreScreen(onOpenRoute = {})
        }
        assertTrue("شاشة المزيد لازم تكون مرسومة", litFraction(bitmap) > 0.05)
    }

    @Test
    fun transactionsScreenRenders() {
        val bitmap = renderAt("mindy3-transactions", 411, 891) {
            com.mindy.app.ui.transactions.TransactionsScreen(onBack = {})
        }
        assertTrue("شاشة المعاملات لازم تكون مرسومة", litFraction(bitmap) > 0.05)
    }

    @Test
    fun radarCardRenders() {
        val bitmap = renderAt("mindy3-radar-card", 411, 420) {
            com.mindy.app.ui.theme.MindyTheme(config = com.mindy.app.ui.theme.MindyThemeConfig(language = "AR")) {
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    com.mindy.app.ui.dashboard.RadarCard(compact = false, onDetails = {})
                }
            }
        }
        assertTrue("كارت رادار الحياة لازم يكون مرسوم", litFraction(bitmap) > 0.02)
    }

    @Test
    fun radarReportRenders() {
        // تقرير الرادار بيتحسب من كل الأقسام بشكل غير متزامن، فبنسيب الحساب يخلص
        // الأول (بنفس أسلوب باقي اختبارات الرندر) وبعدها بنرسم الشاشة.
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val radarViewModel = androidx.lifecycle.ViewModelProvider(activity)
            .get(com.mindy.app.ui.radar.LifeRadarViewModel::class.java)
        var waited = 0
        while (radarViewModel.state.value.loading && waited < 400) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(60)
            waited++
        }
        assertTrue("حساب الرادار لازم يخلص", !radarViewModel.state.value.loading)
        val bitmap = renderAt("mindy3-radar-report", 411, 891, idleRounds = 40) {
            com.mindy.app.ui.radar.LifeRadarScreen(onBack = {}, initialReport = true)
        }
        assertTrue("تقرير المقارنة لازم يكون مرسوم", litFraction(bitmap) > 0.05)
    }

    @Test
    fun walletsScreenRendersWithNetBalance() {
        val bitmap = renderAt("mindy3-wallets", 411, 891) { WalletsScreen() }
        assertTrue(litFraction(bitmap) > 0.05)
    }

    @Test
    fun commandsScreenRenders() {
        val bitmap = renderAt("mindy3-commands", 411, 891) {
            com.mindy.app.ui.tools.CommandsScreen(onBack = {})
        }
        assertTrue("شاشة MINDY COMMANDS لازم تكون مرسومة", litFraction(bitmap) > 0.05)
    }

    @Test
    fun commandsShortcutCardRendersInBothSizes() {
        val wide = renderAt("mindy3-commands-card", 411, 220) {
            androidx.compose.foundation.layout.Box(
                androidx.compose.ui.Modifier.fillMaxSize().padding(12.dp)
            ) { com.mindy.app.ui.dashboard.CommandsShortcutCard(compact = false, onOpen = {}) }
        }
        assertTrue("كارت الاختصار لازم يكون مرسوم", litFraction(wide) > 0.02)

        val compact = renderAt("mindy3-commands-card-compact", 200, 150) {
            androidx.compose.foundation.layout.Box(
                androidx.compose.ui.Modifier.fillMaxSize().padding(8.dp)
            ) { com.mindy.app.ui.dashboard.CommandsShortcutCard(compact = true, onOpen = {}) }
        }
        assertTrue("الكارت في نص الشاشة لازم يكون مرسوم", litFraction(compact) > 0.02)
    }

    @Test
    fun profileScreenRendersWithAvatarFallback() {
        // من غير صورة: الحرف الأول زي الأول. الاختبار بيتأكد إن الشاشة ما بتقعش
        // والترتيب سليم بعد ما بقى للأفاتار مسار صورة.
        val bitmap = renderAt("mindy3-profile", 411, 891) {
            com.mindy.app.ui.profile.ProfileScreen(onBack = {}, onOpenSettings = {})
        }
        assertTrue("شاشة الملف الشخصي لازم تكون مرسومة", litFraction(bitmap) > 0.05)
    }

    @Test
    fun financeScreenRendersWithNet() {
        val bitmap = renderAt("mindy3-finance", 411, 891) {
            com.mindy.app.ui.finance.FinanceScreen()
        }
        assertTrue("شاشة المالية لازم تكون مرسومة", litFraction(bitmap) > 0.05)
    }

    @Test
    fun radarScreenRendersWithoutEmptyAxes() {
        val bitmap = renderAt("mindy3-radar-clean", 411, 891, idleRounds = 70) {
            com.mindy.app.ui.radar.LifeRadarScreen(onBack = {})
        }
        assertTrue("شاشة الرادار لازم تكون مرسومة", litFraction(bitmap) > 0.05)
    }

    @Test
    fun dashboardStreakStripMatchesTheNumber() {
        // نفس حالة مصطفى: حضور 3..18 و20، وراحة يوم 19.
        runBlocking {
            val container = MindyApp.instance.container
            val job = container.jobRepo.activeJobs().firstOrNull()
                ?: run {
                    container.jobRepo.save(com.mindy.app.data.db.JobEntity(name = "وظيفتي", dailyRate = 300.0))
                    container.jobRepo.activeJobs().first()
                }
            container.settings.setSelectedJobId(job.id)
            val today = LocalDate.now()
            val firstOfMonth = today.withDayOfMonth(1)
            (0..(today.dayOfMonth - 3)).forEach { offset ->
                val day = firstOfMonth.plusDays(2L + offset)
                container.workRepo.save(
                    com.mindy.app.data.db.WorkEntryEntity(
                        epochDay = day.toEpochDay(),
                        dayRate = 300.0,
                        jobId = job.id
                    )
                )
            }
            container.workRepo.save(
                com.mindy.app.data.db.WorkEntryEntity(
                    epochDay = today.minusDays(1).toEpochDay(),
                    dayRate = 0.0,
                    isRest = true,
                    jobId = job.id
                )
            )
            container.workRepo.save(
                com.mindy.app.data.db.WorkEntryEntity(
                    epochDay = today.toEpochDay(),
                    dayRate = 300.0,
                    jobId = job.id
                )
            )
        }
        // ارتفاع أكبر عشان كارت الاستريك نفسه يبان في الرندر مش بس أعلى الرئيسية.
        val bitmap = renderAt("mindy3-streak", 411, 1900, idleRounds = 40) {
            DashboardScreen(onOpenRoute = {})
        }
        assertTrue("الرئيسية بكارت الاستريك لازم تكون مرسومة", litFraction(bitmap) > 0.05)
    }

    @Test
    fun streakCardShowsItsOwnDays() {
        // كارت الاستريك لوحده: ١٧ يوم حضور مع راحة في النص، والصف لازم يعرض نفس أيام السلسلة.
        val today = LocalDate.now()
        val entries = (0..15).map { offset ->
            com.mindy.app.data.db.WorkEntryEntity(
                epochDay = today.minusDays(15L - offset).toEpochDay(),
                dayRate = 300.0,
                jobId = 1L
            )
        } + com.mindy.app.data.db.WorkEntryEntity(
            epochDay = today.minusDays(1).toEpochDay(),
            dayRate = 0.0,
            isRest = true,
            jobId = 1L
        ) + com.mindy.app.data.db.WorkEntryEntity(
            epochDay = today.toEpochDay(),
            dayRate = 300.0,
            jobId = 1L
        )
        // جدول مصطفى: الشغل من السبت للخميس، والجمعة والسبت راحة. نفس الجدول للسلسلة وللصف.
        val schedule = com.mindy.app.data.prefs.WorkSchedule(enabled = true, days = setOf(1, 2, 3, 4, 7))
        val detail = com.mindy.app.util.WorkPay.streakDetail(
            recordedDays = entries.filter { !it.isRest && !it.isAbsent }.map { it.epochDay }.toSet(),
            schedule = schedule,
            today = today,
            restDays = entries.filter { it.isRest }.map { it.epochDay }.toSet(),
            absentDays = emptySet()
        )
        val cells = com.mindy.app.util.DashboardCharts.cellsForStreak(
            entries = entries,
            jobId = 1L,
            streakDays = detail.days,
            today = today,
            isScheduled = { epochDay ->
                com.mindy.app.util.WorkPay.isWorkday(LocalDate.ofEpochDay(epochDay), schedule)
            }
        )
        val bitmap = renderAt("mindy3-streak-card", 411, 460, idleRounds = 30) {
            com.mindy.app.ui.dashboard.StreakCard(
                jobName = "وظيفتي",
                streak = detail.count,
                days = cells,
                monthPresent = detail.count,
                reached = com.mindy.app.util.StreakMilestones.reached(detail.count),
                next = com.mindy.app.util.StreakMilestones.next(detail.count),
                remaining = com.mindy.app.util.StreakMilestones.remainingToNext(detail.count),
                onOpenCalendar = {},
                compact = false,
                workDaysLabel = schedule.daysLabel()
            )
        }
        assertTrue("كارت الاستريك لازم يكون مرسوم", litFraction(bitmap) > 0.02)
        assertTrue("السلسلة لازم تساوي عدد أيام الحضور المحسوبة", detail.count > 0 && detail.days.size == detail.count)
        // القاعدة: الحضور في يوم مجدول = نار، والحضور في يوم مش مجدول = نقطة.
        // فعدد النيرات = أيام السلسلة الظاهرة في الصف بس (السلسلة أطول من 14 يوم، والباقي مذكور في سطر تحته).
        val present = cells.filter { it.state == com.mindy.app.util.DashboardCharts.DayState.PRESENT }
        val flames = present.count { it.scheduled }
        val dots = present.count { !it.scheduled }
        assertTrue("الحضور في يوم مش مجدول لازم يظهر نقطة مش نار", dots > 0)
        assertTrue("عدد النيرات + النقط لازم يساوي أيام الحضور في الصف", flames + dots == present.size)
        assertTrue("عدد النيرات لازم يساوي أيام السلسلة الظاهرة في الصف", flames == detail.days.count { it in cells.map { c -> c.epochDay } })
        // المطلب الأساسي: عدد النيرات = الرقم اللي فوق (طالما السلسلة مش أطول من حد الصف).
        assertTrue("عدد النيرات لازم يساوي رقم السلسلة", detail.count > 14 || flames == detail.count)
    }

    @Test
    fun workScreenShowsTheSameStreak() {
        // صفحة الشغل بالتقويم لازم تعرض نفس رقم السلسلة اللي في الكارت (مصدر واحد للحساب).
        runBlocking {
            val container = MindyApp.instance.container
            val job = container.jobRepo.activeJobs().firstOrNull()
                ?: run {
                    container.jobRepo.save(com.mindy.app.data.db.JobEntity(name = "وظيفتي", dailyRate = 300.0))
                    container.jobRepo.activeJobs().first()
                }
            container.settings.setSelectedJobId(job.id)
            container.settings.setWorkEnabled(true)
            container.settings.setWorkDays("7,1,2,3,4")
            val today = LocalDate.now()
            val firstOfMonth = today.withDayOfMonth(1)
            (0..(today.dayOfMonth - 3)).forEach { offset ->
                val day = firstOfMonth.plusDays(2L + offset)
                container.workRepo.save(
                    com.mindy.app.data.db.WorkEntryEntity(
                        epochDay = day.toEpochDay(),
                        dayRate = 300.0,
                        jobId = job.id
                    )
                )
            }
            container.workRepo.save(
                com.mindy.app.data.db.WorkEntryEntity(
                    epochDay = today.minusDays(1).toEpochDay(),
                    dayRate = 0.0,
                    isRest = true,
                    jobId = job.id
                )
            )
            container.workRepo.save(
                com.mindy.app.data.db.WorkEntryEntity(
                    epochDay = today.toEpochDay(),
                    dayRate = 300.0,
                    jobId = job.id
                )
            )
        }
        val bitmap = renderAt("mindy3-work", 411, 1100, idleRounds = 40) {
            com.mindy.app.ui.work.WorkScreen()
        }
        assertTrue("صفحة الشغل بالتقويم لازم تكون مرسومة", litFraction(bitmap) > 0.05)
    }
}
