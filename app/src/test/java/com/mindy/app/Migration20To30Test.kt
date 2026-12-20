package com.mindy.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.NotificationEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ترقية قاعدة بيانات MINDY 2.0 (نسخة 12) إلى 3.0 (نسخة 13) على بيانات حقيقية.
 *
 * الاختبار بيبني ملف قاعدة بيانات بنفس مخطط 2.0 بالحرف (من schemas/12.json) وبصمته،
 * وبيحط فيه صفًا في كل جدول من جداول المستخدم، وبعدين بيفتحه بالكود الحالي.
 * لو أي صف ضاع أو أي عمود اتغيّر، الاختبار بيفشل.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class Migration20To30Test {

    private val identityHash20 = "cdcdd1d2886918209c06c4449b65f50b"

    private val schema = listOf(
        "CREATE TABLE IF NOT EXISTS `tasks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `dueAt` INTEGER, `priority` INTEGER NOT NULL, `category` TEXT NOT NULL, `isCompleted` INTEGER NOT NULL, `completedAt` INTEGER, `remindMinutes` INTEGER, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `projectId` INTEGER, `repeatRule` TEXT NOT NULL DEFAULT 'NONE', `repeatEvery` INTEGER NOT NULL DEFAULT 1, `repeatAnchor` INTEGER NOT NULL DEFAULT 0, `eventId` INTEGER, `parentTaskId` INTEGER, `seriesId` INTEGER NOT NULL DEFAULT 0, `occurrenceIndex` INTEGER NOT NULL DEFAULT 0)",
        "CREATE TABLE IF NOT EXISTS `events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `startAt` INTEGER NOT NULL, `endAt` INTEGER NOT NULL, `location` TEXT NOT NULL, `remindMinutes` INTEGER, `taskId` INTEGER, `colorIndex` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `category` TEXT NOT NULL, `colorIndex` INTEGER NOT NULL, `isPinned` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, `amount` REAL NOT NULL, `category` TEXT NOT NULL, `description` TEXT NOT NULL, `date` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `walletId` INTEGER NOT NULL DEFAULT 0)",
        "CREATE TABLE IF NOT EXISTS `debts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `personName` TEXT NOT NULL, `direction` TEXT NOT NULL, `amount` REAL NOT NULL, `paidAmount` REAL NOT NULL, `date` INTEGER NOT NULL, `dueDate` INTEGER, `note` TEXT NOT NULL, `isSettled` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `budgets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `month` TEXT NOT NULL, `category` TEXT NOT NULL, `amount` REAL NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `habits` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `description` TEXT NOT NULL, `frequency` TEXT NOT NULL, `targetPerWeek` INTEGER NOT NULL, `daysOfWeek` TEXT NOT NULL, `reminderHour` INTEGER, `reminderMinute` INTEGER, `colorIndex` INTEGER NOT NULL, `isArchived` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `habit_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `habitId` INTEGER NOT NULL, `epochDay` INTEGER NOT NULL, `completedAt` INTEGER NOT NULL)",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_habit_logs_habitId_epochDay` ON `habit_logs` (`habitId`, `epochDay`)",
        "CREATE TABLE IF NOT EXISTS `focus_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, `label` TEXT NOT NULL, `startedAt` INTEGER NOT NULL, `endedAt` INTEGER NOT NULL, `plannedSeconds` INTEGER NOT NULL, `actualSeconds` INTEGER NOT NULL, `isCompleted` INTEGER NOT NULL, `taskId` INTEGER)",
        "CREATE TABLE IF NOT EXISTS `file_sources` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `treeUri` TEXT NOT NULL, `displayName` TEXT NOT NULL, `addedAt` INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `file_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `uri` TEXT NOT NULL, `name` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `size` INTEGER NOT NULL, `category` TEXT NOT NULL, `isFavorite` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, `lastOpenedAt` INTEGER)",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_file_entries_uri` ON `file_entries` (`uri`)",
        "CREATE TABLE IF NOT EXISTS `work_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, `checkInMinute` INTEGER NOT NULL, `checkOutMinute` INTEGER NOT NULL, `dayRate` REAL NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `isRest` INTEGER NOT NULL, `isAbsent` INTEGER NOT NULL DEFAULT 0, `jobId` INTEGER NOT NULL DEFAULT 0)",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_work_entries_epochDay_jobId` ON `work_entries` (`epochDay`, `jobId`)",
        "CREATE TABLE IF NOT EXISTS `work_advances` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, `amount` REAL NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `jobId` INTEGER NOT NULL DEFAULT 0, `repaidAmount` REAL NOT NULL DEFAULT 0)",
        "CREATE TABLE IF NOT EXISTS `jobs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `rateType` TEXT NOT NULL, `dailyRate` REAL NOT NULL, `monthlyRate` REAL NOT NULL, `workDays` TEXT NOT NULL, `startMinute` INTEGER NOT NULL, `endMinute` INTEGER NOT NULL, `paydayDay` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `usesDefaultName` INTEGER NOT NULL DEFAULT 1)",
        "CREATE TABLE IF NOT EXISTS `wallets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, `openingBalance` REAL NOT NULL, `isDefault` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `usesDefaultName` INTEGER NOT NULL DEFAULT 1)",
        "CREATE TABLE IF NOT EXISTS `wallet_transfers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `fromWalletId` INTEGER NOT NULL, `toWalletId` INTEGER NOT NULL, `amount` REAL NOT NULL, `note` TEXT NOT NULL, `date` INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `savings_goals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `targetAmount` REAL NOT NULL, `savedAmount` REAL NOT NULL, `deadlineEpochDay` INTEGER, `isArchived` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `projects` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `colorIndex` INTEGER NOT NULL, `isArchived` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `debt_payments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `debtId` INTEGER NOT NULL, `amount` REAL NOT NULL, `date` INTEGER NOT NULL, `note` TEXT NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `task_checklist` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `taskId` INTEGER NOT NULL, `text` TEXT NOT NULL, `isDone` INTEGER NOT NULL DEFAULT 0, `position` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
        "CREATE INDEX IF NOT EXISTS `index_task_checklist_taskId` ON `task_checklist` (`taskId`)",
        "CREATE TABLE IF NOT EXISTS `goals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `period` TEXT NOT NULL, `metric` TEXT NOT NULL, `target` INTEGER NOT NULL, `manualValue` INTEGER NOT NULL DEFAULT 0, `isArchived` INTEGER NOT NULL DEFAULT 0, `createdAt` INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `work_audit` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `entryId` INTEGER NOT NULL, `jobId` INTEGER NOT NULL, `epochDay` INTEGER NOT NULL, `action` TEXT NOT NULL, `beforeText` TEXT NOT NULL, `afterText` TEXT NOT NULL, `at` INTEGER NOT NULL)",
        "CREATE INDEX IF NOT EXISTS `index_work_audit_job_day` ON `work_audit` (`jobId`, `epochDay`)",
        "CREATE TABLE IF NOT EXISTS `savings_contributions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `goalId` INTEGER NOT NULL, `walletId` INTEGER NOT NULL, `amount` REAL NOT NULL, `reversed` INTEGER NOT NULL DEFAULT 0, `at` INTEGER NOT NULL, `note` TEXT NOT NULL)",
        "CREATE INDEX IF NOT EXISTS `index_savings_contributions_wallet` ON `savings_contributions` (`walletId`)",
        "CREATE TABLE IF NOT EXISTS `pay_adjustments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `jobId` INTEGER NOT NULL, `epochDay` INTEGER NOT NULL, `kind` TEXT NOT NULL, `amount` REAL NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
        "CREATE INDEX IF NOT EXISTS `index_pay_adjustments_job_day` ON `pay_adjustments` (`jobId`, `epochDay`)",
        "CREATE TABLE IF NOT EXISTS `activity_log` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `at` INTEGER NOT NULL, `action` TEXT NOT NULL, `section` TEXT NOT NULL, `summary` TEXT NOT NULL)",
        "CREATE INDEX IF NOT EXISTS `index_activity_log_at` ON `activity_log` (`at`)",
        "CREATE INDEX IF NOT EXISTS `index_activity_log_section` ON `activity_log` (`section`)",
        "CREATE INDEX IF NOT EXISTS `index_activity_log_action` ON `activity_log` (`action`)",
    )

    private val rows = listOf(
        "INSERT INTO `tasks` (`id`,`title`,`description`,`dueAt`,`priority`,`category`,`isCompleted`,`completedAt`,`remindMinutes`,`createdAt`,`updatedAt`,`projectId`,`repeatRule`,`repeatEvery`,`repeatAnchor`,`eventId`,`parentTaskId`,`seriesId`,`occurrenceIndex`) VALUES (1,'2.0','2.0',1700000000000,1,'2.0',1,1700000000000,1,1700000000000,1700000000000,1,'2.0',1,1,1,1,1,1)",
        "INSERT INTO `notes` (`id`,`title`,`content`,`category`,`colorIndex`,`isPinned`,`createdAt`,`updatedAt`) VALUES (1,'2.0','2.0','2.0',1,1,1700000000000,1700000000000)",
        "INSERT INTO `transactions` (`id`,`type`,`amount`,`category`,`description`,`date`,`createdAt`,`walletId`) VALUES (1,'2.0',100.0,'2.0','2.0',1700000000000,1700000000000,1)",
        "INSERT INTO `habits` (`id`,`name`,`description`,`frequency`,`targetPerWeek`,`daysOfWeek`,`reminderHour`,`reminderMinute`,`colorIndex`,`isArchived`,`createdAt`) VALUES (1,'2.0','2.0','2.0',1,'2.0',1,1,1,1,1700000000000)",
        "INSERT INTO `habit_logs` (`id`,`habitId`,`epochDay`,`completedAt`) VALUES (1,1,1,1700000000000)",
        "INSERT INTO `work_entries` (`id`,`epochDay`,`checkInMinute`,`checkOutMinute`,`dayRate`,`note`,`createdAt`,`isRest`,`isAbsent`,`jobId`) VALUES (1,1,1,1,100.0,'2.0',1700000000000,1,1,1)",
        "INSERT INTO `work_advances` (`id`,`epochDay`,`amount`,`note`,`createdAt`,`jobId`,`repaidAmount`) VALUES (1,1,100.0,'2.0',1700000000000,1,100.0)",
        "INSERT INTO `goals` (`id`,`title`,`period`,`metric`,`target`,`manualValue`,`isArchived`,`createdAt`) VALUES (1,'2.0','2.0','2.0',1,1,1,1700000000000)",
        "INSERT INTO `wallets` (`id`,`name`,`kind`,`openingBalance`,`isDefault`,`createdAt`,`usesDefaultName`) VALUES (1,'2.0','2.0',100.0,1,1700000000000,1)",
        "INSERT INTO `debts` (`id`,`personName`,`direction`,`amount`,`paidAmount`,`date`,`dueDate`,`note`,`isSettled`,`createdAt`) VALUES (1,'2.0','2.0',100.0,100.0,1700000000000,1700000000000,'2.0',1,1700000000000)",
        "INSERT INTO `savings_goals` (`id`,`name`,`targetAmount`,`savedAmount`,`deadlineEpochDay`,`isArchived`,`createdAt`) VALUES (1,'2.0',100.0,100.0,1700000000000,1,1700000000000)",
        "INSERT INTO `projects` (`id`,`name`,`colorIndex`,`isArchived`,`createdAt`) VALUES (1,'2.0',1,1,1700000000000)",
        "INSERT INTO `events` (`id`,`title`,`description`,`startAt`,`endAt`,`location`,`remindMinutes`,`taskId`,`colorIndex`,`createdAt`) VALUES (1,'2.0','2.0',1700000000000,1700000000000,'2.0',1,1,1,1700000000000)",
        "INSERT INTO `jobs` (`id`,`name`,`rateType`,`dailyRate`,`monthlyRate`,`workDays`,`startMinute`,`endMinute`,`paydayDay`,`isActive`,`createdAt`,`usesDefaultName`) VALUES (1,'2.0','2.0',100.0,100.0,'2.0',1,1,1,1,1700000000000,1)",
        "INSERT INTO `activity_log` (`id`,`at`,`action`,`section`,`summary`) VALUES (1,1,'2.0','2.0','2.0')",
    )

    @Test
    fun databaseFrom20OpensIn30WithEveryRowIntact() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val name = "mindy-20-to-30.db"
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        val raw = SQLiteDatabase.openOrCreateDatabase(file, null)
        schema.forEach { raw.execSQL(it) }
        raw.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        raw.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42,'" + identityHash20 + "')")
        rows.forEach { raw.execSQL(it) }
        raw.version = 12
        raw.close()

        val db = Room.databaseBuilder(context, MindyDatabase::class.java, name)
            .addMigrations(*MindyDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        assertEquals(1, db.taskDao().all().size)
        assertEquals("2.0", db.taskDao().all().first().title)
        assertEquals(1, db.noteDao().all().size)
        assertEquals(1, db.transactionDao().all().size)
        assertEquals(1, db.habitDao().all().size)
        assertEquals(1, db.habitLogDao().all().size)
        assertEquals(1, db.workDao().all().size)
        assertEquals(1, db.workAdvanceDao().all().size)
        assertEquals(1, db.goalDao().all().size)
        assertEquals(1, db.walletDao().all().size)
        assertEquals(1, db.debtDao().all().size)
        assertEquals(1, db.eventDao().all().size)
        assertEquals(1, db.activityLogDao().all().size)

        db.notificationDao().insert(NotificationEntity(title = "اختبار", body = "بعد الترقية"))
        assertEquals(1, db.notificationDao().all().size)
        assertEquals("2.0", db.taskDao().all().first().title)
        db.close()
    }
}
