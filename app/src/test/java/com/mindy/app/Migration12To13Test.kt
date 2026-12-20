package com.mindy.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.NotificationEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * إثبات حقيقي لترحيل 12 → 13:
 * بنعمل نسخة من قاعدة بيانات الإصدار 12 (بجداولها وصفوفها الحقيقية)، نشيل منها جدول
 * الإشعارات ونرجّع رقم الإصدار لـ12، وبعدين نفتحها بـRoom مع MIGRATION_12_13 ونتأكد إن:
 * ١) كل الصفوف القديمة زي ما هي، ٢) جدول الإشعارات اتعمل وبيتكتب فيه وبيتقرا، ٣) مفيش جدول اتمسح.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class Migration12To13Test {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val fixtureName = "migration_fixture.db"

    @Test
    fun migratesFrom12To13WithoutLosingRows() { runBlocking {
        val live = MindyApp.instance.container.database

        // صفوف حقيقية في الإصدار الحالي عشان نتأكد إنها بتفضل بعد الترحيل.
        live.taskDao().deleteAll()
        live.taskDao().insertAll(
            listOf(
                com.mindy.app.data.db.TaskEntity(title = "مهمة قديمة ١", category = "عمل"),
                com.mindy.app.data.db.TaskEntity(title = "مهمة قديمة ٢", category = "بيت")
            )
        )
        live.transactionDao().deleteAll()
        live.transactionDao().insertAll(
            listOf(
                com.mindy.app.data.db.TransactionEntity(
                    type = "EXPENSE",
                    amount = 123.0,
                    category = "اختبار",
                    date = System.currentTimeMillis()
                )
            )
        )
        val tasksBefore = live.taskDao().all().size
        val transactionsBefore = live.transactionDao().all().size
        assertTrue("لازم يكون فيه صفوف قبل الترحيل", tasksBefore >= 2)

        // ١) نسخة من الملف الحقيقي (بعد ما نتأكد إن الـ WAL اتصب في الملف).
        live.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
        context.deleteDatabase(fixtureName)
        val source = context.getDatabasePath("mindy.db")
        val target = context.getDatabasePath(fixtureName)
        target.parentFile?.mkdirs()
        source.copyTo(target, overwrite = true)
        File(source.path + "-wal").takeIf { it.exists() }?.copyTo(File(target.path + "-wal"), overwrite = true)
        File(source.path + "-shm").takeIf { it.exists() }?.copyTo(File(target.path + "-shm"), overwrite = true)

        // ٢) نرجّع الملف لحالة الإصدار 12: نشيل جدول الإشعارات وبصمة Room، ونرجّع الرقم لـ12.
        SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("DROP TABLE IF EXISTS `notification_history`")
            db.execSQL("DELETE FROM room_master_table")
            db.version = 12
        }

        // ٣) نفتح بنفس كود التطبيق مع الترحيل.
        val migrated = Room.databaseBuilder(context, MindyDatabase::class.java, fixtureName)
            .addMigrations(MindyDatabase.MIGRATION_12_13)
            .allowMainThreadQueries()
            .build()

        val tasksAfter = migrated.taskDao().all()
        val transactionsAfter = migrated.transactionDao().all()

        assertEquals("عدد المهام لازم يفضل زي ما هو", tasksBefore, tasksAfter.size)
        assertEquals("عدد المعاملات لازم يفضل زي ما هو", transactionsBefore, transactionsAfter.size)
        assertTrue(
            "نصوص المهام القديمة لازم تفضل موجودة",
            tasksAfter.map { it.title }.containsAll(listOf("مهمة قديمة ١", "مهمة قديمة ٢"))
        )

        // ٤) جدول الإشعارات موجود وشغال بعد الترحيل.
        migrated.notificationDao().insert(
            NotificationEntity(title = "إشعار بعد الترحيل", body = "اتكتب بنجاح", channel = "reminders")
        )
        val rows = migrated.notificationDao().all()
        assertEquals(1, rows.size)
        assertEquals("إشعار بعد الترحيل", rows.first().title)
        migrated.notificationDao().markAllRead()
        assertEquals(0, migrated.notificationDao().unreadCountOnce())

        migrated.close()
        context.deleteDatabase(fixtureName)
    } }
}
