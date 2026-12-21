package com.mindy.app

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.prefs.SettingsRepository
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.ui.calendar.CalendarScreen
import com.mindy.app.ui.dashboard.DashboardScreen
import com.mindy.app.ui.finance.FinanceScreen
import com.mindy.app.ui.habits.HabitsScreen
import com.mindy.app.ui.i18n.Lang
import com.mindy.app.ui.i18n.MsaDict
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.radar.LifeRadarScreen
import com.mindy.app.ui.radar.LifeRadarViewModel
import com.mindy.app.ui.radar.RadarArea
import com.mindy.app.ui.radar.RadarPeriod
import com.mindy.app.ui.radar.radarTips
import com.mindy.app.ui.radar.routeForRadarArea
import com.mindy.app.ui.settings.SettingsScreen
import com.mindy.app.ui.tasks.TasksScreen
import com.mindy.app.ui.theme.MindyTheme
import com.mindy.app.ui.theme.MindyThemeConfig
import com.mindy.app.ui.tools.CommandsScreen
import com.mindy.app.ui.tools.commands.CommandEngine
import com.mindy.app.ui.tools.commands.CommandExecutor
import com.mindy.app.ui.tools.commands.PlannedOp
import com.mindy.app.widget.MindyWidgetProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger

/**
 * اختبار تشغيل حقيقي (مش رندر) على نفس الكوميت اللي اتبنى منه vc13:
 * تبديل اللغة وحفظها، الأوامر في الوضعين، الرادار والنصائح، ثبات البيانات، والودجة.
 * كل سطر طباعة بيبدأ بـ «RT|» عشان يبقى دليل في اللوج.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class, qualifiers = "ar-rEG-w411dp-h890dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RuntimeAcceptanceTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val app get() = ApplicationProvider.getApplicationContext<MindyApp>()
    private val container get() = app.container

    private fun log(line: String) = println("RT| $line")

    private fun settle() {
        repeat(30) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(25)
        }
    }

    // ---------- 1) تبديل اللغة + الحفظ بعد إعادة التشغيل ----------

    @Test
    fun t1_languageSwitchAndPersistence() = runBlocking<Unit> {
        container.settings.setLanguage("AR")
        Lang.apply("AR")
        val egyptian = tr("روح للقسم")
        log("t1 اللغة المصرية: «$egyptian»")

        container.settings.setLanguage("AR_MSA")
        Lang.apply("AR_MSA")
        val msa = tr("روح للقسم")
        log("t1 الفصحى بدون restart: «$msa»")

        // إعادة تشغيل: مستودع إعدادات جديد يقرأ من نفس التخزين، وبعده Lang.apply
        val freshRepo = SettingsRepository(app)
        val stored = freshRepo.settings.first().language
        Lang.apply(stored)
        val afterRestart = tr("روح للقسم")
        log("t1 اللغة المحفوظة بعد «إعادة التشغيل»: $stored → «$afterRestart»")

        container.settings.setLanguage("AR")
        Lang.apply("AR")
        val back = tr("روح للقسم")
        log("t1 الرجوع للمصري: «$back»")

        assertEquals("روح للقسم", egyptian)
        assertEquals("اذهب إلى القسم", msa)
        assertEquals("AR_MSA", stored)
        assertEquals(msa, afterRestart)
        assertEquals(egyptian, back)
        log("t1 PASS")
    }

    // ---------- 2) مسح نصوص الشاشات في وضع الفصحى ----------

    @Test
    fun t2_msaScreenTextScan() {
        runBlocking { container.settings.setLanguage("AR_MSA") }
        Lang.apply("AR_MSA")

        var screen by mutableStateOf(0)
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MindyTheme(config = MindyThemeConfig(language = "AR_MSA")) {
                    when (screen) {
                        0 -> DashboardScreen(onOpenRoute = {})
                        1 -> TasksScreen()
                        2 -> CalendarScreen()
                        3 -> FinanceScreen()
                        4 -> SettingsScreen()
                        5 -> LifeRadarScreen(onBack = {})
                        6 -> CommandsScreen(onBack = {})
                        else -> HabitsScreen()
                    }
                }
            }
        }

        val names = listOf("الرئيسية", "المهام", "التقويم", "المالية", "الإعدادات", "الرادار", "مركز الأوامر", "العادات")
        var total = 0
        var leaks = 0
        names.forEachIndexed { index, name ->
            screen = index
            settle()
            val texts = collectTexts()
            val bad = texts.filter { text ->
                val msa = MsaDict[text]
                (msa != null && msa != text) || text.isBlank()
            }
            val dashes = texts.count { it == "—" }
            total += texts.size
            leaks += bad.size
            log("t2 [$name] نصوص=${texts.size} مخالفات=${bad.size} بدائل-رقم(—)=$dashes" + if (bad.isEmpty()) "" else " → $bad")
        }
        log("t2 إجمالي النصوص المفحوصة=$total مخالفات=$leaks")
        assertEquals("نصوص مصرية/فاضية في وضع الفصحى: $leaks", 0, leaks)
        log("t2 PASS")
    }

    private fun collectTexts(): List<String> {
        val nodes: List<androidx.compose.ui.semantics.SemanticsNode> = runCatching {
            rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes()
        }.getOrDefault(listOf())
        val texts = mutableListOf<String>()
        nodes.forEach { node ->
            val values = node.config[SemanticsProperties.Text]
            for (annotated in values) texts.add(annotated.text)
        }
        return texts.distinct()
    }

    // ---------- 3) نفس الأوامر في الوضعين ----------

    @Test
    fun t3_commandsSameResultBothModes() = runBlocking<Unit> {
        val today = LocalDate.now()
        val commands = listOf("حضرت الشغل", "صرفت 50 مواصلات", "حضور 20/12")

        suspend fun signature(mode: String): List<String> {
            container.settings.setLanguage(mode)
            Lang.apply(mode)
            container.workRepo.clear()
            val beforeExpense = container.financeRepo.sum(FinanceRepository.EXPENSE, 0L, Long.MAX_VALUE)
            val beforeTasks = container.taskRepo.all().size
            val out = mutableListOf<String>()
            val executor = CommandExecutor(container)
            commands.forEach { text ->
                val world = executor.world(today)
                val ops: List<PlannedOp> = CommandEngine.plan(text, world, today)
                val op = ops.firstOrNull()
                if (op == null) {
                    out.add("$text → لا أمر")
                } else if (!op.ready) {
                    out.add("$text → موقوف: ${op.preview}")
                } else {
                    val result = executor.run(op.action!!, today)
                    out.add("$text → ${op.preview} | $result")
                }
            }
            val afterExpense = container.financeRepo.sum(FinanceRepository.EXPENSE, 0L, Long.MAX_VALUE)
            val afterTasks = container.taskRepo.all().size
            val workToday = container.workRepo.byDay(today.toEpochDay())
            val workDec20 = container.workRepo.byDay(LocalDate.of(2026, 12, 20).toEpochDay())
            out.add("الأثر: مصروف+=${afterExpense - beforeExpense} مهام+=${afterTasks - beforeTasks} حضور-اليوم=${workToday != null} حضور-20/12=${workDec20 != null}")
            log("t3 [$mode] ${out.joinToString(" ‖ ")}")
            return out
        }

        val egyptian = signature("AR")
        val msa = signature("AR_MSA")
        container.settings.setLanguage("AR")
        Lang.apply("AR")
        val blocked = (egyptian + msa).filter { it.contains("لا أمر") || it.contains("موقوف") }
        log("t3 أوامر ما اتفهمتش في أحد الوضعين=${blocked.size} → $blocked")
        assertEquals("في أمر ما اتفهمش في أحد الوضعين", 0, blocked.size)
        assertEquals("أثر الأوامر على البيانات مختلف بين الوضعين", egyptian.last(), msa.last())
        assertEquals("عدد الأوامر المنفذة مختلف", egyptian.size, msa.size)
        log("t3 PASS")
    }

    // ---------- 4) الرادار: المجالات + النصائح بتتغير بالفترة + وجهة الزر ----------

    @Test
    fun t4_radarTipsAndRoutes() = runBlocking<Unit> {
        container.settings.setLanguage("AR_MSA")
        Lang.apply("AR_MSA")
        // بيانات عمرها 40 يوم: مش موجودة في نافذة الأسبوع، وموجودة في نافذة ٣ شهور.
        val old = System.currentTimeMillis() - 40L * 24 * 60 * 60 * 1000
        val wallet = container.walletRepo.ensureDefaultWallet()
        container.taskRepo.save(
            TaskEntity(title = "مهمة قديمة", category = "عمل", isCompleted = true, completedAt = old)
        )
        container.financeRepo.saveTransaction(
            TransactionEntity(type = FinanceRepository.EXPENSE, amount = 900.0, category = "مصروف", date = old, walletId = wallet)
        )
        container.habitRepo.saveHabit(HabitEntity(name = "قراءة"))

        val vm = LifeRadarViewModel(app)
        val tipsByPeriod = mutableMapOf<String, List<String>>()
        RadarPeriod.entries.forEach { period ->
            vm.setPeriod(period)
            var waited = 0
            while (waited < 8000) {
                settle()
                val state = vm.state.value
                if (!state.loading && state.result != null) break
                waited += 250
            }
            val result = vm.state.value.result
            assertNotNull("الرادار لسه بيحمّل في فترة ${period.label}", result)
            val tips = radarTips(result!!)
            tipsByPeriod[period.label] = tips.map { it.text }
            log("t4 [${period.label}] مجالات=${result.areas.size} نصائح=${tips.size} → ${tips.map { it.text }}")
            assertEquals("عدد المجالات في ${period.label}", 6, result.areas.size)
        }
        val expected = mapOf(
            "work" to "tasks",
            "money" to "finance",
            "goals" to "goals",
            "habits" to "habits",
            "time" to "time",
            "learning" to "time"
        )
        RadarArea.entries.forEach { area ->
            val route = routeForRadarArea(area.id)
            log("t4 وجهة ${area.id} (${area.title}) → $route")
            assertEquals("وجهة الزر لمجال ${area.id}", expected[area.id], route)
        }

        val distinct = tipsByPeriod.values.map { it.joinToString("|") }.distinct().size
        log("t4 نصائح مختلفة بين الفترات=$distinct من ${tipsByPeriod.size}")
        assertTrue("النصائح مش بتتغير مع الفترة", distinct > 1)
        log("t4 PASS")
    }

    // ---------- 4ب) النصائح بعد تبديل اللغة على نفس العملية ----------

    @Test
    fun t4b_tipsFollowLanguageSwitch() = runBlocking<Unit> {
        container.settings.setLanguage("AR")
        Lang.apply("AR")
        val vm = LifeRadarViewModel(app)
        var waited = 0
        while (waited < 8000) {
            settle()
            if (!vm.state.value.loading && vm.state.value.result != null) break
            waited += 250
        }
        val before = radarTips(vm.state.value.result!!).map { it.text }
        log("t4b نصائح بالمصري: $before")

        container.settings.setLanguage("AR_MSA")
        Lang.apply("AR_MSA")
        vm.refresh()
        waited = 0
        while (waited < 8000) {
            settle()
            if (!vm.state.value.loading && vm.state.value.result != null) break
            waited += 250
        }
        val after = radarTips(vm.state.value.result!!).map { it.text }
        log("t4b نصائح بعد التبديل للفصحى: $after")
        val leaked = after.filter { text -> MsaDict[text]?.let { it != text } == true }
        log("t4b نصائح فضلت بالمصري بعد التبديل=${leaked.size} → $leaked")
        container.settings.setLanguage("AR")
        Lang.apply("AR")
        assertEquals("نصائح فضلت بالمصري بعد التبديل للفصحى", 0, leaked.size)
        log("t4b PASS")
    }

    // ---------- 5) ثبات البيانات بعد إعادة الفتح ----------

    @Test
    fun t5_dataPersistsAcrossReopen() = runBlocking<Unit> {
        val title = "مهمة اختبار الثبات"
        container.taskRepo.save(TaskEntity(title = title))
        val wallet = container.walletRepo.ensureDefaultWallet()
        container.financeRepo.saveTransaction(
            TransactionEntity(type = FinanceRepository.EXPENSE, amount = 77.0, category = "مواصلات", date = System.currentTimeMillis(), walletId = wallet)
        )

        // إعادة فتح: حاوية جديدة بالكامل (قاعدة بيانات + مستودعات جديدة) على نفس الملفات
        val reopened = AppContainer(app)
        val tasks = reopened.taskRepo.all().filter { it.title == title }
        val expense = reopened.financeRepo.allTransactions().any { it.amount == 77.0 }
        log("t5 بعد إعادة الفتح: المهمة موجودة=${tasks.size} المصروف موجود=$expense")

        val vm = LifeRadarViewModel(app)
        var waited = 0
        while (waited < 8000) {
            settle()
            if (!vm.state.value.loading && vm.state.value.result != null) break
            waited += 250
        }
        val result = vm.state.value.result
        log("t5 الرادار بعد إعادة الفتح: مؤشر=${result?.overall} فيه بيانات=${vm.state.value.hasAnyData}")

        assertEquals("المهمة ضاعت بعد إعادة الفتح", 1, tasks.size)
        assertTrue("المصروف ضاع بعد إعادة الفتح", expense)
        assertNotNull("الرادار ما اتحسبش بعد إعادة الفتح", result)
        log("t5 PASS")
    }

    // ---------- 6) الودجة ----------

    @Test
    fun t6_widgetFollowsData() = runBlocking<Unit> {
        container.taskRepo.clear()
        val before = widgetTexts()
        container.taskRepo.save(TaskEntity(title = "مهمة ودجة 1"))
        container.taskRepo.save(TaskEntity(title = "مهمة ودجة 2"))
        val after = widgetTexts()
        log("t6 قبل: $before")
        log("t6 بعد:  $after")
        assertTrue("نصوص الودجة ما اتغيرتش بعد إضافة مهام", before != after)
        log("t6 PASS (بناء الودجة بيقرأ نفس المصادر؛ التحديث الفعلي بيحصل عند فتح التطبيق MainActivity.kt:36,48)")
    }

    private suspend fun widgetTexts(): List<String> {
        val views = MindyWidgetProvider.buildViews(app)
        val view = views.apply(app, null)
        val activity = org.robolectric.Robolectric.buildActivity(ComponentActivity::class.java)
            .create().start().resume().visible().get()
        activity.setContentView(view)
        settle()
        val texts = mutableListOf<String>()
        fun walk(v: android.view.View) {
            if (v is android.widget.TextView && v.visibility == android.view.View.VISIBLE) texts.add(v.text.toString())
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(view)
        return texts
    }

    // ---------- 4ج) نصيحة مجال ضعيف بعد تبديل اللغة على نفس العملية ----------

    @Test
    fun t4c_weakAreaTipFollowsLanguage() = runBlocking<Unit> {
        container.settings.setLanguage("AR")
        Lang.apply("AR")
        val wallet = container.walletRepo.ensureDefaultWallet()
        container.financeRepo.saveTransaction(
            TransactionEntity(
                type = FinanceRepository.EXPENSE,
                amount = 700.0,
                category = "مصروف",
                date = System.currentTimeMillis(),
                walletId = wallet
            )
        )
        val vm = LifeRadarViewModel(app)
        fun awaitResult() {
            var waited = 0
            while (waited < 8000) {
                settle()
                if (!vm.state.value.loading && vm.state.value.result != null) return
                waited += 250
            }
        }
        awaitResult()
        val egyptian = radarTips(vm.state.value.result!!).map { it.text }
        log("t4c بالمصري: $egyptian")

        container.settings.setLanguage("AR_MSA")
        Lang.apply("AR_MSA")
        vm.refresh()
        awaitResult()
        val msa = radarTips(vm.state.value.result!!).map { it.text }
        log("t4c بعد التبديل للفصحى: $msa")

        val leaked = msa.filter { text -> MsaDict[text]?.let { it != text } == true }
        log("t4c نصائح فضلت بالمصري بعد التبديل=${leaked.size} → $leaked")
        container.settings.setLanguage("AR")
        Lang.apply("AR")
        assertEquals("نصائح فضلت بالمصري بعد التبديل للفصحى", 0, leaked.size)
        log("t4c PASS")
    }

    private val unused = AtomicInteger(0)
}
