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
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.db.ProjectEntity
import com.mindy.app.data.db.SavingsGoalEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.db.WalletEntity
import com.mindy.app.ui.theme.MindyTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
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

/**
 * رسم فعلي لشاشات المرحلة ٢ (الوظائف، المحافظ، أهداف الادخار، المشروعات) بنفس كود Compose،
 * بدون جهاز أو محاكي. الصور تُكتب في app/build/render وبتُرفق كدليل بصري.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class, qualifiers = "ar-rEG-w411dp-h890dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Phase2RenderProofTest {

    private val outputDir = File(System.getProperty("user.dir"), "build/render").apply { mkdirs() }

    @Before
    fun seed() {
        val container = MindyApp.instance.container
        runBlocking {
            container.jobRepo.let { repo ->
                repo.all().forEach { repo.delete(it.id) }
                val school = repo.save(
                    JobEntity(
                        name = "المدرسة",
                        dailyRate = 320.0,
                        workDays = "7,1,2,3,4",
                        startMinute = 7 * 60 + 30,
                        endMinute = 15 * 60,
                        paydayDay = 25
                    )
                )
                repo.save(
                    JobEntity(
                        name = "المحل",
                        rateType = JobEntity.RATE_MONTHLY,
                        monthlyRate = 6_000.0,
                        workDays = "6,1,3",
                        startMinute = 18 * 60,
                        endMinute = 22 * 60,
                        paydayDay = 5
                    )
                )
                val today = LocalDate.now()
                container.workRepo.save(
                    com.mindy.app.data.db.WorkEntryEntity(
                        epochDay = today.minusDays(1).toEpochDay(),
                        checkInMinute = 7 * 60 + 35,
                        checkOutMinute = 15 * 60,
                        dayRate = 320.0,
                        jobId = school
                    )
                )
            }
            container.financeRepo.clear()
            container.walletRepo.let { repo ->
                repo.all().forEach { repo.delete(it.id) }
                val cash = repo.save(WalletEntity(name = "نقدية", isDefault = true, openingBalance = 500.0))
                val bank = repo.save(WalletEntity(name = "بنك مصر", kind = WalletEntity.KIND_BANK, openingBalance = 4_200.0))
                repo.save(WalletEntity(name = "فودافون كاش", kind = WalletEntity.KIND_EWALLET, openingBalance = 350.0))
                container.financeRepo.saveTransaction(
                    TransactionEntity(type = "INCOME", amount = 320.0, category = "أجر", date = System.currentTimeMillis(), walletId = cash)
                )
                container.financeRepo.saveTransaction(
                    TransactionEntity(type = "EXPENSE", amount = 180.0, category = "طعام", date = System.currentTimeMillis(), walletId = bank)
                )
                repo.transfer(bank, cash, 150.0)
            }
            container.savingsRepo.let { repo ->
                repo.all().forEach { repo.delete(it.id) }
                repo.save(
                    SavingsGoalEntity(
                        name = "لابتوب جديد",
                        targetAmount = 25_000.0,
                        savedAmount = 9_000.0,
                        deadlineEpochDay = LocalDate.now().plusMonths(5).toEpochDay()
                    )
                )
                repo.save(
                    SavingsGoalEntity(
                        name = "رحلة الصيف",
                        targetAmount = 8_000.0,
                        savedAmount = 2_500.0,
                        deadlineEpochDay = LocalDate.now().plusMonths(3).toEpochDay()
                    )
                )
            }
            container.projectRepo.let { repo ->
                repo.all().forEach { repo.delete(it.id) }
                val study = repo.save(ProjectEntity(name = "دراسة", colorIndex = 1))
                val home = repo.save(ProjectEntity(name = "البيت", colorIndex = 2))
                container.taskRepo.save(TaskEntity(title = "مراجعة الفصل الرابع", category = "دراسة", projectId = study))
                container.taskRepo.save(TaskEntity(title = "تسليم الواجب", category = "دراسة", projectId = study))
                container.taskRepo.save(TaskEntity(title = "تغيير لمبة المطبخ", category = "شخصي", projectId = home))
            }
        }
    }

    private fun <T> await(label: String, read: () -> T, ok: (T) -> Boolean): T {
        repeat(60) {
            val value = read()
            if (ok(value)) return value
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(50)
        }
        return read()
    }

    private fun render(name: String, height: Int = 2200, content: @Composable () -> Unit) {
        renderIn(Robolectric.buildActivity(ComponentActivity::class.java).setup().get(), name, height, content)
    }

    private fun renderIn(
        activity: ComponentActivity,
        name: String,
        height: Int = 2200,
        content: @Composable () -> Unit
    ) {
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
        // الشاشات بتقرا من قاعدة البيانات على خيط خلفي، فبنستنى أطول قبل الرسم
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

    @Test
    fun renderJobs() {
        val container = MindyApp.instance.container
        val fixture = runBlocking { container.jobRepo.all() }
        assertEquals("الوظائف المزروعة في القاعدة", 2, fixture.size)
        assertEquals(setOf("المدرسة", "المحل"), fixture.map { it.name }.toSet())

        // نفس المسار اللي الشاشة بتقرا منه
        val viewModel = com.mindy.app.ui.jobs.JobsViewModel(ApplicationProvider.getApplicationContext())
        val jobs = await("jobs", { viewModel.jobs.value }, { it.size == 2 })
        assertEquals("الـ ViewModel بيشوف الوظيفتين", 2, jobs.size)

        // إضافة وظيفة من نفس المسار
        viewModel.save(JobEntity(name = "عمل حر", rateType = JobEntity.RATE_MONTHLY, monthlyRate = 3_000.0))
        val added = await("add", { viewModel.jobs.value }, { it.size == 3 })
        assertEquals("الإضافة بتظهر فورًا", 3, added.size)
        val freelance = added.first { it.name == "عمل حر" }

        // تعديل الاسم: بقى اسم المستخدم فما يتترجمش
        viewModel.rename(freelance, "تصميم")
        val renamed = await("rename", { viewModel.jobs.value }, { it.any { job -> job.name == "تصميم" } })
        val edited = renamed.first { it.name == "تصميم" }
        assertFalse("الاسم بقى من المستخدم", edited.usesDefaultName)

        // أرشفة: وظيفة عليها حضور ما بتتحذفش، بتتوقف ويفضل سجلها
        val school = renamed.first { it.name == "المدرسة" }
        viewModel.delete(school)
        val archived = await("archive", { viewModel.jobs.value }, { jobsList -> jobsList.any { it.name == "المدرسة" && !it.isActive } })
        assertTrue("الوظيفة اللي عليها حضور اتوقفت وفضلت", archived.any { it.name == "المدرسة" && !it.isActive })
        assertEquals("مفيش وظيفة اتحذفت", 3, archived.size)

        // نفس الـ ViewModel اللي الشاشة هتستخدمه، متجهّز قبل التركيب، فالصورة بتحتوي نفس الحالة المتحقق منها
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val screenViewModel = androidx.lifecycle.ViewModelProvider(activity)
            .get(com.mindy.app.ui.jobs.JobsViewModel::class.java)
        await("screen-vm", { screenViewModel.jobs.value }, { it.size == 3 })
        assertEquals("الـ ViewModel بتاع الشاشة شايف ٣ وظائف", 3, screenViewModel.jobs.value.size)
        renderIn(activity, "phase2-jobs") { com.mindy.app.ui.jobs.JobsScreen() }
        assertTrue("الصورة اتكتبت", File(outputDir, "phase2-jobs.png").length() > 0)
    }

    @Test
    fun renderWallets() {
        // دليل بصري بأرقام متحقق منها: الإجمالي = مجموع الكروت، والتحويل ما بيغيّرش الإجمالي
        val container = MindyApp.instance.container
        val before = runBlocking { container.walletRepo.balances() }
        assertEquals("إجمالي الكروت قبل التحويل", 5_190.0, before.values.sum(), 0.0001)
        val cash = runBlocking { container.walletRepo.all() }.first { it.isDefault }.id
        val bank = runBlocking { container.walletRepo.all() }.first { it.kind == WalletEntity.KIND_BANK }.id
        runBlocking { container.walletRepo.transfer(bank, cash, 100.0) }
        val after = runBlocking { container.walletRepo.balances() }
        assertEquals("التحويل ما بيغيّرش الإجمالي", before.values.sum(), after.values.sum(), 0.0001)
        assertEquals("الرصيد بعد التحويل", 1_070.0, after[cash]!!, 0.0001)
        render("phase2-wallets") { com.mindy.app.ui.wallets.WalletsScreen() }
    }

    @Test
    fun renderSavings() {
        val goals = runBlocking { MindyApp.instance.container.savingsRepo.all() }
        assertEquals("أهداف الادخار المزروعة", 2, goals.size)
        render("phase2-savings") { com.mindy.app.ui.savings.SavingsScreen() }
    }

    @Test
    fun renderProjects() {
        val projects = runBlocking { MindyApp.instance.container.projectRepo.all() }
        assertEquals("المشروعات المزروعة", 2, projects.size)
        render("phase2-projects") { com.mindy.app.ui.projects.ProjectsScreen() }
    }
}
