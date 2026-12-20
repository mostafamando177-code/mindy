package com.mindy.app

import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.util.DataIntegrityChecker
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * فاحص سلامة البيانات: لازم يمشي على قاعدة فاضية وعلى قاعدة فيها بيانات،
 * وما يطلعش أي مشكلة في حالة سليمة — ويلقط الأرقام الغلط لو حصلت.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DataIntegrityCheckerTest {

    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun emptyDatabaseHasNoIntegrityIssues() = runBlocking {
        val container = (context.applicationContext as MindyApp).container
        val report = DataIntegrityChecker.run(container, LocalDate.now())
        assertTrue("لازم يكون فيه فحوصات اتعملت", report.checksRun > 0)
        assertTrue("قاعدة فاضية المفروض مافيهاش مشاكل: ${report.issues}", report.ok)
    }

    @Test
    fun seededDataHasNoIntegrityIssues() = runBlocking {
        val container = (context.applicationContext as MindyApp).container
        val now = System.currentTimeMillis()
        container.taskRepo.save(
            TaskEntity(title = "مهمة مكتملة", isCompleted = true, completedAt = now, createdAt = now)
        )
        container.taskRepo.save(
            TaskEntity(title = "مهمة مفتوحة", isCompleted = false, completedAt = null, createdAt = now)
        )
        val report = DataIntegrityChecker.run(container, LocalDate.now())
        assertTrue("بيانات سليمة المفروض مافيهاش مشاكل: ${report.issues}", report.ok)
    }
}
