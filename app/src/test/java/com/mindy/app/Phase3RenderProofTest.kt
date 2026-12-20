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
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.FocusSessionEntity
import com.mindy.app.data.db.GoalEntity
import com.mindy.app.data.db.GoalSchema
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.repo.DebtLedgerService
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.ui.finance.FinanceViewModel
import com.mindy.app.ui.goals.GoalsViewModel
import com.mindy.app.ui.i18n.Lang
import com.mindy.app.ui.theme.MindyTheme
import com.mindy.app.ui.time.TimeViewModel
import com.mindy.app.util.DebtLedger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

/**
 * رسم فعلي + تحقق من الأرقام لشاشات الأهداف وسجل الديون ومقارنة الميزانية والمؤقت المرتبط بمهمة،
 * بالعربي والإنجليزي. كل صورة بترسم بعد ما الأرقام اللي فيها تتأكد من قاعدة البيانات.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class, qualifiers = "ar-rEG-w411dp-h890dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Phase3RenderProofTest {

    private val outputDir = File(System.getProperty("user.dir"), "build/render").apply { mkdirs() }
    private var debtId = 0L
    private var openTaskId = 0L

    @Before
    fun seed() {
        val container = MindyApp.instance.container
        runBlocking {
            container.goalRepo.clear()
            container.goalRepo.save(GoalEntity(title = "خمس مهام في الأسبوع", period = GoalSchema.PERIOD_WEEKLY, metric = GoalSchema.METRIC_TASKS, target = 5))
            container.goalRepo.save(GoalEntity(title = "عشرين يوم شغل", period = GoalSchema.PERIOD_MONTHLY, metric = GoalSchema.METRIC_WORK_DAYS, target = 20))

            container.taskRepo.clear()
            openTaskId = container.taskRepo.save(TaskEntity(title = "مراجعة الفصل الرابع", category = "دراسة"))

            container.financeRepo.clear()
            debtId = container.financeRepo.saveDebt(
                DebtEntity(personName = "أحمد", direction = FinanceRepository.LENT, amount = 1_000.0, date = 1_000L)
            )
            container.debtLedger.addPayment(debtId, 300.0, note = "دفعة أولى")
            container.debtLedger.addPayment(debtId, 200.0, note = "دفعة ثانية")

            val now = System.currentTimeMillis()
            val thisMonth = YearMonth.now()
            val previousMonth = thisMonth.minusMonths(1)
            fun at(month: YearMonth, day: Int) =
                month.atDay(day).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            container.financeRepo.saveTransaction(
                TransactionEntity(type = "EXPENSE", amount = 1_200.0, category = "طعام", date = at(thisMonth, 2))
            )
            container.financeRepo.saveTransaction(
                TransactionEntity(type = "EXPENSE", amount = 450.0, category = "مواصلات", date = at(thisMonth, 3))
            )
            container.financeRepo.saveTransaction(
                TransactionEntity(type = "EXPENSE", amount = 900.0, category = "طعام", date = at(previousMonth, 4))
            )
            container.financeRepo.saveTransaction(
                TransactionEntity(type = "EXPENSE", amount = 500.0, category = "ترفيه", date = at(previousMonth, 5))
            )

            container.database.focusDao().deleteAll()
            container.database.focusDao().insert(
                FocusSessionEntity(
                    type = "FOCUS",
                    label = "مراجعة الفصل الرابع",
                    startedAt = now - 25 * 60 * 1000L,
                    endedAt = now,
                    plannedSeconds = 1_500,
                    actualSeconds = 1_500,
                    isCompleted = true,
                    taskId = openTaskId
                )
            )
        }
    }

    @After
    fun resetLanguage() {
        Lang.apply("AR")
    }

    /** تدفقات الشاشات بتشتغل بس لما حد يجمعها، فبنفتح جامع مؤقت وبنستنى القيمة. */
    private fun <T> awaitCollected(flow: kotlinx.coroutines.flow.StateFlow<T>, ok: (T) -> Boolean): T = runBlocking {
        val job = launch(Dispatchers.Main.immediate) {
            flow.collect { }
        }
        try {
            await({ flow.value }, ok)
        } finally {
            job.cancel()
        }
    }

    private fun <T> await(read: () -> T, ok: (T) -> Boolean): T {
        repeat(80) {
            val value = read()
            if (ok(value)) return value
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(50)
        }
        return read()
    }

    private fun renderIn(
        activity: ComponentActivity,
        name: String,
        height: Int = 2200,
        rtl: Boolean = true,
        language: String = "AR",
        content: @Composable () -> Unit
    ) {
        Lang.apply(language)
        val view = ComposeView(activity).apply {
            setContent {
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                ) {
                    MindyTheme(config = com.mindy.app.ui.theme.MindyThemeConfig(language = language)) { content() }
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
        repeat(30) {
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

    private fun render(
        name: String,
        height: Int = 2200,
        rtl: Boolean = true,
        language: String = "AR",
        content: @Composable () -> Unit
    ) {
        renderIn(Robolectric.buildActivity(ComponentActivity::class.java).setup().get(), name, height, rtl, language, content)
    }

    @Test
    fun goalsScreenShowsTheSeededGoalsAndTheirProgress() {
        val container = MindyApp.instance.container
        val goals = runBlocking { container.goalRepo.all() }
        assertEquals("هدفين مزروعين", 2, goals.size)
        assertEquals(setOf("خمس مهام في الأسبوع", "عشرين يوم شغل"), goals.map { it.title }.toSet())

        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val viewModel = ViewModelProvider(activity).get(GoalsViewModel::class.java)
        val shown = awaitCollected(viewModel.goals) { it.size == 2 }
        assertEquals("الشاشة شايفة الهدفين", 2, shown.size)

        renderIn(activity, "phase3-goals") { com.mindy.app.ui.goals.GoalsScreen() }
        assertTrue(File(outputDir, "phase3-goals.png").length() > 0)
    }

    @Test
    fun debtLedgerCountsEveryPaymentOnceAndStopsAtTheRemaining() = runBlocking {
        val container = MindyApp.instance.container
        assertEquals(500.0, container.debtPaymentRepo.paidTotal(debtId), 0.0001)
        val debt = container.database.debtDao().byId(debtId)!!
        assertEquals("المسدد محفوظ على الدين", 500.0, debt.paidAmount, 0.0001)
        assertEquals(500.0, DebtLedger.remaining(debt), 0.0001)
        assertTrue("الدين لسه مش مسدد", !debt.isSettled)

        // دفعة أكبر من المتبقي تُرفض ولا تتسجل
        val rejected = container.debtLedger.addPayment(debtId, 600.0)
        assertTrue("الدفعة الزيادة مرفوضة", rejected is DebtLedgerService.Result.Rejected)
        assertEquals("مفيش صف اتسجل", 2, container.debtPaymentRepo.forDebt(debtId).size)

        // دفعة بالمتبقي بالظبط تقفل الدين
        val settled = container.debtLedger.addPayment(debtId, 500.0)
        assertTrue("الدفعة الأخيرة اتسجلت", settled is DebtLedgerService.Result.Recorded)
        val closed = container.database.debtDao().byId(debtId)!!
        assertTrue("الدين بقى مسدد", closed.isSettled)
        assertEquals(0.0, DebtLedger.remaining(closed), 0.0001)

        // نفس نسخة الـ ViewModel اللي الشاشة هتستخدمها، مربوطة بالدين ومحمّلة قبل الرسم
        val ledgerActivity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ledgerViewModel = ViewModelProvider(ledgerActivity)
            .get(com.mindy.app.ui.finance.DebtLedgerViewModel::class.java)
        ledgerViewModel.bind(debtId)
        awaitCollected(ledgerViewModel.debt) { it != null }
        assertTrue("الشاشة شايفة الدين", ledgerViewModel.debt.value != null)
        renderIn(ledgerActivity, "phase3-debt-ledger", 2000) {
            com.mindy.app.ui.finance.DebtLedgerScreen(debtId, {})
        }
        assertTrue(File(outputDir, "phase3-debt-ledger.png").length() > 0)
    }

    @Test
    fun budgetComparisonUsesThisMonthAgainstThePreviousOne() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val viewModel = ViewModelProvider(activity).get(FinanceViewModel::class.java)
        val rows = awaitCollected(viewModel.budgetComparison) { it.isNotEmpty() }
        viewModel.setTab(com.mindy.app.ui.finance.FinanceTab.BUDGET)
        assertTrue("فيه صفوف مقارنة", rows.isNotEmpty())

        val food = rows.first { it.category == "طعام" }
        assertEquals(1_200.0, food.current, 0.0001)
        assertEquals(900.0, food.previous, 0.0001)
        assertEquals(300.0, food.delta, 0.0001)
        assertEquals(300.0 / 900.0, food.percentChange!!, 0.0001)

        val transport = rows.first { it.category == "مواصلات" }
        assertEquals(450.0, transport.current, 0.0001)
        assertEquals(0.0, transport.previous, 0.0001)
        assertNull("مفيش نسبة لما الشهر السابق صفر", transport.percentChange)

        assertEquals("إجمالي الشهر الحالي", 1_650.0, rows.sumOf { it.current }, 0.0001)
        assertEquals("إجمالي الشهر السابق", 1_400.0, rows.sumOf { it.previous }, 0.0001)

        renderIn(activity, "phase3-finance-budget", 3600) { com.mindy.app.ui.finance.FinanceScreen() }
        assertTrue(File(outputDir, "phase3-finance-budget.png").length() > 0)
    }

    @Test
    fun timerSessionKeepsItsTaskLinkAndTheTaskStaysSelectable() {
        val container = MindyApp.instance.container
        val session = runBlocking { container.database.focusDao().all() }.single()
        assertEquals("الجلسة مربوطة بالمهمة", openTaskId, session.taskId)
        assertEquals("مراجعة الفصل الرابع", session.label)

        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val viewModel = ViewModelProvider(activity).get(TimeViewModel::class.java)
        val tasks = awaitCollected(viewModel.openTasks) { list -> list.any { it.id == openTaskId } }
        assertTrue("المهمة متاحة للاختيار في المؤقت", tasks.any { it.id == openTaskId })

        // مؤقت شغّال مربوط بالمهمة: الشاشة بتفتح على تاب العد التنازلي
        viewModel.startCountdown(25, "مراجعة الفصل الرابع", openTaskId)
        val running = awaitCollected(viewModel.timer) { it.countdownEndAt > 0 && it.countdownTaskId == openTaskId }
        assertTrue("المؤقت شغّال ومربوط بالمهمة", running.countdownEndAt > 0 && running.countdownTaskId == openTaskId)
        renderIn(activity, "phase3-time", 2400) { com.mindy.app.ui.time.TimeScreen() }
        assertTrue(File(outputDir, "phase3-time.png").length() > 0)
    }

    @Test
    fun englishScreensUseEnglishTextAndLayout() {
        Lang.apply("EN")
        assertEquals("القاموس بيرجّع إنجليزي", "Tasks", com.mindy.app.ui.i18n.tr("المهام"))
        assertEquals("نصوص الواجهة بالإنجليزي", "EN", com.mindy.app.ui.i18n.EnglishStrings.lang)

        val goalsActivity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val goalsViewModel = ViewModelProvider(goalsActivity).get(GoalsViewModel::class.java)
        awaitCollected(goalsViewModel.goals) { it.size == 2 }
        renderIn(goalsActivity, "phase3-goals-en", rtl = false, language = "EN") { com.mindy.app.ui.goals.GoalsScreen() }

        render("phase3-debt-ledger-en", 2000, rtl = false, language = "EN") {
            com.mindy.app.ui.finance.DebtLedgerScreen(debtId, {})
        }

        // المقارنة بالبكسلات مش بحجم الملف: الخلفية بتغطي معظم الصورة، فحجم الملف
        // مش مقياس موثوق لفرق النص والاتجاه.
        val arabicBitmap = android.graphics.BitmapFactory.decodeFile(File(outputDir, "phase3-goals.png").path)
        val englishBitmap = android.graphics.BitmapFactory.decodeFile(File(outputDir, "phase3-goals-en.png").path)
        assertTrue("النسختين لازم يكونوا موجودين", arabicBitmap != null && englishBitmap != null)
        val w = minOf(arabicBitmap.width, englishBitmap.width)
        val h = minOf(arabicBitmap.height, englishBitmap.height)
        var different = 0
        var total = 0
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                total++
                if (arabicBitmap.getPixel(x, y) != englishBitmap.getPixel(x, y)) different++
                x += 3
            }
            y += 3
        }
        val ratio = different.toDouble() / total
        assertTrue("النسخة الإنجليزية مختلفة فعليًا عن العربية (نسبة اختلاف البكسلات = $ratio)", ratio > 0.002)
    }

    @Test
    fun theUiPaymentPathGoesThroughTheServiceAndCannotDoubleCount() = runBlocking {
        val container = MindyApp.instance.container
        val id = container.financeRepo.saveDebt(
            DebtEntity(personName = "سلمى", direction = FinanceRepository.LENT, amount = 1_000.0, date = 2_000L)
        )
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val viewModel = ViewModelProvider(activity).get(FinanceViewModel::class.java)
        val debt = container.database.debtDao().byId(id)!!

        viewModel.addDebtPayment(debt, 400.0, note = "من الشاشة")
        var afterFirst = 0.0
        repeat(60) {
            afterFirst = container.database.debtDao().byId(id)!!.paidAmount
            if (afterFirst > 0.0) return@repeat
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(50)
        }
        assertEquals("الدفعة من الشاشة بتحدّث الإجمالي", 400.0, afterFirst, 0.0001)

        // دفعة أكبر من المتبقي بتترفض، ومفيش سطر بيتسجل
        viewModel.addDebtPayment(debt, 900.0)
        Thread.sleep(300)
        assertEquals("مفيش سطر زيادة", 1, container.debtPaymentRepo.forDebt(id).size)
        assertEquals(400.0, container.database.debtDao().byId(id)!!.paidAmount, 0.0001)
    }

    @Test
    fun nothingOutsideTheServiceWritesPaymentRows() {
        val root = File("src/main/java")
        assertTrue("مسار المصادر موجود", root.isDirectory)
        val offenders = root.walkTopDown()
            .filter { it.isFile && it.name.endsWith(".kt") }
            .filter { file ->
                val text = file.readText()
                text.contains("debtPaymentRepo.addPayment") || text.contains("debtPaymentDao().insert(")
            }
            .filterNot { it.path.contains("DebtLedgerService") }
            .map { it.path }
            .toList()
        assertTrue("مفيش كتابة دفعة خارج الخدمة الذرية: $offenders", offenders.isEmpty())
    }
}
