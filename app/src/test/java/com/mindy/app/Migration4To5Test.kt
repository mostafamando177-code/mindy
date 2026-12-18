package com.mindy.app

import android.database.sqlite.SQLiteDatabase
import com.mindy.app.data.db.Phase2Schema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * ترحيل ٤ → ٥: جداول جديدة وأعمدة إضافية فقط.
 * المطلوب: كل سجل قديم يفضل كما هو وياخد وظيفة ومحفظة افتراضيتين،
 * والأعمدة الجديدة تطابق تعريف الكيانات وإلا فشل فتح القاعدة بعد التحديث.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class Migration4To5Test {

    private fun columns(db: SQLiteDatabase, table: String): List<String> {
        val out = mutableListOf<String>()
        db.rawQuery("PRAGMA table_info(`$table`)", null).use { c ->
            while (c.moveToNext()) out.add(c.getString(1))
        }
        return out
    }

    private fun sum(db: SQLiteDatabase, sql: String): Double =
        db.rawQuery(sql, null).use { c -> if (c.moveToFirst()) c.getDouble(0) else 0.0 }

    private fun count(db: SQLiteDatabase, sql: String): Long =
        db.rawQuery(sql, null).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }

    private fun createV4(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE `tasks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `dueAt` INTEGER, `priority` INTEGER NOT NULL, `category` TEXT NOT NULL, `isCompleted` INTEGER NOT NULL, `completedAt` INTEGER, `remindMinutes` INTEGER, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE `transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, `amount` REAL NOT NULL, `category` TEXT NOT NULL, `description` TEXT NOT NULL, `date` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE `work_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, `checkInMinute` INTEGER NOT NULL, `checkOutMinute` INTEGER NOT NULL, `dayRate` REAL NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `isRest` INTEGER NOT NULL, `isAbsent` INTEGER NOT NULL DEFAULT 0)"
        )
        db.execSQL(
            "CREATE TABLE `work_advances` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, `amount` REAL NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
        )
        db.execSQL("INSERT INTO `tasks` (`title`,`description`,`priority`,`category`,`isCompleted`,`createdAt`,`updatedAt`) VALUES ('مهمة قديمة','',1,'عام',0,1000,1000)")
        db.execSQL("INSERT INTO `transactions` (`type`,`amount`,`category`,`description`,`date`,`createdAt`) VALUES ('EXPENSE',123.45,'طعام','',2000,2000)")
        db.execSQL("INSERT INTO `work_entries` (`epochDay`,`checkInMinute`,`checkOutMinute`,`dayRate`,`note`,`createdAt`,`isRest`,`isAbsent`) VALUES (20000,540,1020,300.0,'',3000,0,0)")
        db.execSQL("INSERT INTO `work_advances` (`epochDay`,`amount`,`note`,`createdAt`) VALUES (19990,250.0,'سلفة',4000)")
    }

    private fun migrate(db: SQLiteDatabase) {
        db.execSQL(Phase2Schema.CREATE_JOBS)
        db.execSQL(Phase2Schema.CREATE_WALLETS)
        db.execSQL(Phase2Schema.CREATE_TRANSFERS)
        db.execSQL(Phase2Schema.CREATE_SAVINGS)
        db.execSQL(Phase2Schema.CREATE_PROJECTS)
        db.execSQL(Phase2Schema.CREATE_DEBT_PAYMENTS)
        db.execSQL(Phase2Schema.ADD_WORK_ENTRY_JOB)
        db.execSQL(Phase2Schema.ADD_WORK_ADVANCE_JOB)
        db.execSQL(Phase2Schema.ADD_TRANSACTION_WALLET)
        db.execSQL(Phase2Schema.ADD_TASK_PROJECT)
        db.execSQL(Phase2Schema.ADD_WORK_ADVANCE_REPAID)
        db.execSQL(Phase2Schema.seedDefaultJob())
        db.execSQL(Phase2Schema.seedDefaultWallet())
        db.execSQL("UPDATE `work_entries` SET `jobId` = 1")
        db.execSQL("UPDATE `work_advances` SET `jobId` = 1")
        db.execSQL("UPDATE `transactions` SET `walletId` = 1")
    }

    @Test
    fun oldRecordsSurviveAndAttachToDefaults() {
        val file = File.createTempFile("mindy-m4-5", ".db").apply { delete() }
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            createV4(db)
            migrate(db)

            assertEquals(1L, count(db, "SELECT COUNT(*) FROM tasks"))
            assertEquals(1L, count(db, "SELECT COUNT(*) FROM transactions"))
            db.rawQuery("SELECT amount, walletId FROM transactions", null).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(123.45, c.getDouble(0), 0.0001)
                assertEquals("الحركة القديمة تنسب للمحفظة الافتراضية", 1L, c.getLong(1))
            }
            db.rawQuery("SELECT dayRate, jobId FROM work_entries", null).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(300.0, c.getDouble(0), 0.0001)
                assertEquals("يوم الحضور القديم ينسب للوظيفة الافتراضية", 1L, c.getLong(1))
            }
            db.rawQuery("SELECT amount, jobId, repaidAmount FROM work_advances", null).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(250.0, c.getDouble(0), 0.0001)
                assertEquals(1L, c.getLong(1))
                assertEquals("السلفة القديمة غير مسددة", 0.0, c.getDouble(2), 0.0001)
            }

            assertEquals(1L, count(db, "SELECT COUNT(*) FROM jobs"))
            assertEquals(1L, count(db, "SELECT COUNT(*) FROM wallets"))
            db.rawQuery("SELECT name, paydayDay FROM jobs", null).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(Phase2Schema.DEFAULT_JOB_NAME, c.getString(0))
                assertEquals(3, c.getInt(1))
            }
            db.rawQuery("SELECT isDefault, openingBalance FROM wallets", null).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("المحفظة الافتراضية معلّمة", 1, c.getInt(0))
                assertEquals("رصيد افتتاحي صفر حتى لا يتغير أي رقم قديم", 0.0, c.getDouble(1), 0.0001)
            }

            assertTrue(columns(db, "jobs").containsAll(listOf("id", "name", "rateType", "dailyRate", "monthlyRate", "workDays", "startMinute", "endMinute", "paydayDay", "isActive", "createdAt")))
            assertTrue(columns(db, "wallets").containsAll(listOf("id", "name", "kind", "openingBalance", "isDefault", "createdAt")))
            assertTrue(columns(db, "savings_goals").containsAll(listOf("id", "name", "targetAmount", "savedAmount", "deadlineEpochDay", "isArchived", "createdAt")))
            assertTrue(columns(db, "debt_payments").containsAll(listOf("id", "debtId", "amount", "date", "note")))
            assertTrue(columns(db, "projects").containsAll(listOf("id", "name", "colorIndex", "isArchived", "createdAt")))
            assertTrue(columns(db, "wallet_transfers").containsAll(listOf("id", "fromWalletId", "toWalletId", "amount", "note", "date")))
        } finally {
            db.close()
            file.delete()
        }
    }

    /** إجماليات المحفظة بعد الترقية لازم تساوي إجماليات الحركات القديمة بالحرف. */
    @Test
    fun walletTotalsMatchTheOldTotalsExactly() {
        val file = File.createTempFile("mindy-m4-5-totals", ".db").apply { delete() }
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            createV4(db)
            db.execSQL("INSERT INTO `transactions` (`type`,`amount`,`category`,`description`,`date`,`createdAt`) VALUES ('INCOME',5000.0,'راتب','',5000,5000)")
            val incomeBefore = sum(db, "SELECT COALESCE(SUM(amount),0) FROM transactions WHERE type='INCOME'")
            val expenseBefore = sum(db, "SELECT COALESCE(SUM(amount),0) FROM transactions WHERE type='EXPENSE'")

            migrate(db)

            assertEquals(incomeBefore, sum(db, "SELECT COALESCE(SUM(amount),0) FROM transactions WHERE type='INCOME'"), 0.0001)
            assertEquals(expenseBefore, sum(db, "SELECT COALESCE(SUM(amount),0) FROM transactions WHERE type='EXPENSE'"), 0.0001)
            assertEquals(
                "كل الحركات القديمة على المحفظة الافتراضية",
                count(db, "SELECT COUNT(*) FROM transactions WHERE walletId = 1"),
                count(db, "SELECT COUNT(*) FROM transactions")
            )
            val walletBalance = sum(
                db,
                "SELECT COALESCE(w.openingBalance,0) + COALESCE((SELECT SUM(t.amount) FROM transactions t WHERE t.walletId = w.id AND t.type='INCOME'),0) " +
                    "- COALESCE((SELECT SUM(t.amount) FROM transactions t WHERE t.walletId = w.id AND t.type='EXPENSE'),0) FROM wallets w WHERE w.id = 1"
            )
            assertEquals("رصيد المحفظة = صافي الحركات القديمة", incomeBefore - expenseBefore, walletBalance, 0.0001)
        } finally {
            db.close()
            file.delete()
        }
    }

    @Test
    fun migrationIsRegisteredAsVersionFourToFive() {
        assertEquals(4, com.mindy.app.data.db.MindyDatabase.MIGRATION_4_5.startVersion)
        assertEquals(5, com.mindy.app.data.db.MindyDatabase.MIGRATION_4_5.endVersion)
    }
}
