package com.mindy.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.MindyDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** مسار الترقية الحقيقي: قاعدة بيانات بإصدار ٢ وبها بيانات، ثم فتحها بالنسخة الجديدة. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class UpgradePathTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private lateinit var dbFile: File

    private val v2Ddl = listOf(
            "CREATE TABLE IF NOT EXISTS `tasks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `dueAt` INTEGER, `priority` INTEGER NOT NULL, `category` TEXT NOT NULL, `isCompleted` INTEGER NOT NULL, `completedAt` INTEGER, `remindMinutes` INTEGER, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `startAt` INTEGER NOT NULL, `endAt` INTEGER NOT NULL, `location` TEXT NOT NULL, `remindMinutes` INTEGER, `taskId` INTEGER, `colorIndex` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `category` TEXT NOT NULL, `colorIndex` INTEGER NOT NULL, `isPinned` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, `amount` REAL NOT NULL, `category` TEXT NOT NULL, `description` TEXT NOT NULL, `date` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `debts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `personName` TEXT NOT NULL, `direction` TEXT NOT NULL, `amount` REAL NOT NULL, `paidAmount` REAL NOT NULL, `date` INTEGER NOT NULL, `dueDate` INTEGER, `note` TEXT NOT NULL, `isSettled` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `budgets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `month` TEXT NOT NULL, `category` TEXT NOT NULL, `amount` REAL NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `habits` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `description` TEXT NOT NULL, `frequency` TEXT NOT NULL, `targetPerWeek` INTEGER NOT NULL, `daysOfWeek` TEXT NOT NULL, `reminderHour` INTEGER, `reminderMinute` INTEGER, `colorIndex` INTEGER NOT NULL, `isArchived` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `habit_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `habitId` INTEGER NOT NULL, `epochDay` INTEGER NOT NULL, `completedAt` INTEGER NOT NULL)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_habit_logs_habitId_epochDay` ON `habit_logs` (`habitId`, `epochDay`)",
            "CREATE TABLE IF NOT EXISTS `focus_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, `label` TEXT NOT NULL, `startedAt` INTEGER NOT NULL, `endedAt` INTEGER NOT NULL, `plannedSeconds` INTEGER NOT NULL, `actualSeconds` INTEGER NOT NULL, `isCompleted` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `file_sources` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `treeUri` TEXT NOT NULL, `displayName` TEXT NOT NULL, `addedAt` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `file_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `uri` TEXT NOT NULL, `name` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `size` INTEGER NOT NULL, `category` TEXT NOT NULL, `isFavorite` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, `lastOpenedAt` INTEGER)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_file_entries_uri` ON `file_entries` (`uri`)"
    )

    private fun buildV2Database(extraStatements: List<String> = emptyList()) {
        dbFile = File(context.cacheDir, "upgrade-test.db")
        if (dbFile.exists()) dbFile.delete()
        val db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        v2Ddl.forEach { db.execSQL(it) }
        extraStatements.forEach { db.execSQL(it) }
        db.execSQL("INSERT INTO tasks (id, title, description, dueAt, priority, category, isCompleted, completedAt, remindMinutes, createdAt, updatedAt) VALUES (1, 'مهمة قديمة', '', NULL, 2, 'عام', 0, NULL, NULL, 1000, 1000)")
        db.execSQL("INSERT INTO notes (id, title, content, category, colorIndex, isPinned, createdAt, updatedAt) VALUES (1, 'ملاحظة قديمة', 'نص', 'عام', 0, 1, 1000, 1000)")
        db.execSQL("INSERT INTO transactions (id, type, amount, category, description, date, createdAt) VALUES (1, 'EXPENSE', 50.0, 'طعام', 'قديمة', 1000, 1000)")
        db.version = 2
        db.close()
    }

    private fun declaredVersion(): Int =
        MindyDatabase.VERSION

    private fun openRoom(): MindyDatabase = Room.databaseBuilder(context, MindyDatabase::class.java, dbFile.absolutePath)
        .addMigrations(*MindyDatabase.ALL_MIGRATIONS)
        .allowMainThreadQueries()
        .build()

    @After
    fun tearDown() {
        if (::dbFile.isInitialized && dbFile.exists()) dbFile.delete()
    }

    @Test
    fun upgradingFromV2KeepsOldRecordsAndAddsWorkTables() = runBlocking {
        buildV2Database()
        val db = openRoom()
        try {
            assertEquals("مهمة قديمة", db.taskDao().all().first().title)
            assertEquals("ملاحظة قديمة", db.noteDao().all().first().title)
            assertEquals(1, db.transactionDao().all().size)
            assertEquals(0, db.workDao().all().size)
            assertEquals(0, db.workAdvanceDao().all().size)
            assertEquals(declaredVersion(), db.openHelper.readableDatabase.version)
        } finally {
            db.close()
        }
    }

    @Test
    fun repairAfterAFailedAttemptLeavesNoBrokenTables() = runBlocking {
        buildV2Database(
            listOf(
                "CREATE TABLE IF NOT EXISTS `work_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, `checkInMinute` INTEGER NOT NULL, `checkOutMinute` INTEGER NOT NULL, `dayRate` REAL NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `isRest` INTEGER NOT NULL DEFAULT 0)",
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_work_entries_epochDay` ON `work_entries` (`epochDay`)",
                "CREATE TABLE IF NOT EXISTS `work_advances` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, `amount` REAL NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `isRest` INTEGER NOT NULL DEFAULT 0)"
            )
        )
        val db = openRoom()
        try {
            assertEquals("مهمة قديمة", db.taskDao().all().first().title)
            assertEquals(0, db.workDao().all().size)
            assertEquals(0, db.workAdvanceDao().all().size)
            db.workDao().upsert(com.mindy.app.data.db.WorkEntryEntity(epochDay = 20_000L, dayRate = 100.0))
            assertEquals(1, db.workDao().all().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun freshInstallCreatesVersionThreeDirectly() = runBlocking {
        dbFile = File(context.cacheDir, "fresh-test.db")
        if (dbFile.exists()) dbFile.delete()
        val db = openRoom()
        try {
            assertEquals(declaredVersion(), db.openHelper.readableDatabase.version)
            db.workDao().upsert(com.mindy.app.data.db.WorkEntryEntity(epochDay = 20_001L, dayRate = 50.0))
            assertEquals(1, db.workDao().all().size)
        } finally {
            db.close()
        }
    }
}
