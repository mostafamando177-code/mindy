package com.mindy.app

import android.database.sqlite.SQLiteDatabase
import com.mindy.app.data.db.ActivityLogSchema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * ترحيل ١١ → ١٢: جدول سجل النشاط بس، ومفيش أي تغيير على الجداول القديمة.
 * المطلوب: البيانات القديمة تفضل كما هي، والجدول الجديد يتعمل بفهارسه،
 * وتكتب فيه سطور بالشكل اللي الكيان بيتوقعه، وإلا القاعدة ما تفتحش بعد التحديث.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class Migration11To12Test {

    private fun columns(db: SQLiteDatabase, table: String): List<String> {
        val out = mutableListOf<String>()
        db.rawQuery("PRAGMA table_info(`$table`)", null).use { c ->
            while (c.moveToNext()) out.add(c.getString(1))
        }
        return out
    }

    private fun count(db: SQLiteDatabase, sql: String): Long =
        db.rawQuery(sql, null).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }

    private fun createV11(db: SQLiteDatabase) {
        // جداول قديمة مبسطة: المهم إن بياناتها تفضل موجودة بعد الترحيل.
        db.execSQL(
            "CREATE TABLE `tasks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `dueAt` INTEGER, `priority` INTEGER NOT NULL, `category` TEXT NOT NULL, `isCompleted` INTEGER NOT NULL, `completedAt` INTEGER, `remindMinutes` INTEGER, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE `transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, `amount` REAL NOT NULL, `category` TEXT NOT NULL, `description` TEXT NOT NULL, `date` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
        )
        db.execSQL("INSERT INTO `tasks` (`title`,`description`,`priority`,`category`,`isCompleted`,`createdAt`,`updatedAt`) VALUES ('مهمة قبل الترقية','',1,'عام',0,1000,1000)")
        db.execSQL("INSERT INTO `transactions` (`type`,`amount`,`category`,`description`,`date`,`createdAt`) VALUES ('EXPENSE',50.0,'طعام','',2000,2000)")
    }

    private fun migrate(db: SQLiteDatabase) {
        db.execSQL(ActivityLogSchema.CREATE)
        db.execSQL(ActivityLogSchema.CREATE_INDEX_AT)
        db.execSQL(ActivityLogSchema.CREATE_INDEX_SECTION)
        db.execSQL(ActivityLogSchema.CREATE_INDEX_ACTION)
    }

    @Test
    fun theNewTableIsCreatedAndOldDataIsUntouched() {
        val file = File.createTempFile("mindy-m11-12", ".db").apply { delete() }
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            createV11(db)
            migrate(db)

            assertEquals("المهمة القديمة لسه موجودة", 1L, count(db, "SELECT COUNT(*) FROM tasks"))
            assertEquals("الحركة القديمة لسه موجودة", 1L, count(db, "SELECT COUNT(*) FROM transactions"))
            assertEquals("الجدول الجديد فاضي", 0L, count(db, "SELECT COUNT(*) FROM activity_log"))

            assertEquals(
                listOf("id", "at", "action", "section", "summary"),
                columns(db, "activity_log")
            )
            db.rawQuery("PRAGMA index_list(`activity_log`)", null).use { c ->
                val indexes = mutableListOf<String>()
                while (c.moveToNext()) indexes.add(c.getString(1))
                assertTrue("فهرس الوقت", indexes.any { it.contains("at") })
                assertTrue("فهرس القسم", indexes.any { it.contains("section") })
                assertTrue("فهرس العملية", indexes.any { it.contains("action") })
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun activityRowsWriteAndReadInTheShapeTheEntityExpects() {
        val file = File.createTempFile("mindy-m11-12b", ".db").apply { delete() }
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            createV11(db)
            migrate(db)

            db.execSQL(
                "INSERT INTO `activity_log` (`at`,`action`,`section`,`summary`) VALUES (5000,'ADD','tasks','مهمة')"
            )
            db.execSQL(
                "INSERT INTO `activity_log` (`at`,`action`,`section`,`summary`) VALUES (6000,'DELETE','finance','حركة مالية')"
            )

            assertEquals(2L, count(db, "SELECT COUNT(*) FROM activity_log"))
            db.rawQuery("SELECT action, section, summary FROM activity_log ORDER BY at DESC LIMIT 1", null).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("DELETE", c.getString(0))
                assertEquals("finance", c.getString(1))
                assertEquals("حركة مالية", c.getString(2))
            }
        } finally {
            db.close()
        }
    }
}
