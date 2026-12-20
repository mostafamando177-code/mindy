package com.mindy.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** إصدار المخطط: مصدر واحد للحقيقة يستخدمه الكود والاختبارات. */
const val MINDY_DB_VERSION = 13

@Database(
    entities = [
        TaskEntity::class,
        EventEntity::class,
        NoteEntity::class,
        TransactionEntity::class,
        DebtEntity::class,
        BudgetEntity::class,
        HabitEntity::class,
        HabitLogEntity::class,
        FocusSessionEntity::class,
        FileSourceEntity::class,
        FileEntryEntity::class,
        WorkEntryEntity::class,
        WorkAdvanceEntity::class,
        JobEntity::class,
        WalletEntity::class,
        WalletTransferEntity::class,
        SavingsGoalEntity::class,
        ProjectEntity::class,
        DebtPaymentEntity::class,
        TaskChecklistEntity::class,
        GoalEntity::class,
        WorkAuditEntity::class,
        SavingsContributionEntity::class,
        PayAdjustmentEntity::class,
        ActivityLogEntity::class,
        NotificationEntity::class
    ],
    version = MINDY_DB_VERSION,
    exportSchema = true
)
abstract class MindyDatabase : RoomDatabase() {
    abstract fun activityLogDao(): ActivityLogDao

    abstract fun notificationDao(): NotificationDao

    abstract fun taskDao(): TaskDao
    abstract fun eventDao(): EventDao
    abstract fun noteDao(): NoteDao
    abstract fun transactionDao(): TransactionDao
    abstract fun debtDao(): DebtDao
    abstract fun budgetDao(): BudgetDao
    abstract fun habitDao(): HabitDao
    abstract fun habitLogDao(): HabitLogDao
    abstract fun focusDao(): FocusDao
    abstract fun fileDao(): FileDao
    abstract fun workDao(): WorkDao
    abstract fun workAdvanceDao(): WorkAdvanceDao
    abstract fun jobDao(): JobDao
    abstract fun walletDao(): WalletDao
    abstract fun walletTransferDao(): WalletTransferDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun projectDao(): ProjectDao
    abstract fun debtPaymentDao(): DebtPaymentDao
    abstract fun taskChecklistDao(): TaskChecklistDao
    abstract fun taskSeriesDao(): TaskSeriesDao
    abstract fun goalDao(): GoalDao
    abstract fun workAuditDao(): WorkAuditDao
    abstract fun savingsContributionDao(): SavingsContributionDao

    abstract fun payAdjustmentDao(): PayAdjustmentDao

    companion object {
        const val VERSION = MINDY_DB_VERSION

        /** إضافة جدولة أيام العادات دون فقدان أي بيانات موجودة */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habits ADD COLUMN daysOfWeek TEXT NOT NULL DEFAULT ''")
            }
        }

        /** إضافة جدول تسجيل الحضور دون المساس بأي بيانات موجودة */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(WorkSchema.DROP_WORK_ADVANCES)
                db.execSQL(WorkSchema.DROP_WORK_ENTRIES)
                db.execSQL(WorkSchema.CREATE_WORK_ENTRIES)
                db.execSQL(WorkSchema.CREATE_WORK_ENTRIES_INDEX)
                db.execSQL(WorkSchema.CREATE_WORK_ADVANCES)
            }
        }

        /** إضافة عمود الغياب الصريح دون فقدان أي سجل */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `work_entries` ADD COLUMN `isAbsent` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * ترحيل ٤ → ٥: إضافة جداول الوظائف والمحافظ وأهداف الادخار والمشروعات وسجل سداد الديون،
         * وأعمدة ربط اختيارية. لا حذف ولا تغيير في أي قيمة موجودة:
         * السجلات القديمة تُنسب لوظيفة واحدة ومحفظة نقدية واحدة برصيد افتتاحي صفر،
         * فكل الأرقام القديمة تفضل زي ما هي.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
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
                // الحضور بقى لكل وظيفة على حدة: الفهرس الفريد القديم كان على اليوم فقط
                // فكان بيمنع وظيفتين في نفس اليوم. كل الصفوف القديمة على وظيفة واحدة فمفيش تعارض.
                db.execSQL("DROP INDEX IF EXISTS `index_work_entries_epochDay`")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_work_entries_epochDay_jobId` " +
                        "ON `work_entries` (`epochDay`, `jobId`)"
                )
            }
        }

        /**
         * ترحيل ٥ → ٦: ميزات المهام فقط (تكرار، مهام فرعية، قوائم تحقق، ربط بموعد).
         * إضافة فقط: المهام القديمة تفضل بقيمها وتُقرأ كأنها غير متكررة.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(TaskFeatureSchema.ADD_TASK_REPEAT_RULE)
                db.execSQL(TaskFeatureSchema.ADD_TASK_REPEAT_EVERY)
                db.execSQL(TaskFeatureSchema.ADD_TASK_REPEAT_ANCHOR)
                db.execSQL(TaskFeatureSchema.ADD_TASK_EVENT)
                db.execSQL(TaskFeatureSchema.ADD_TASK_PARENT)
                db.execSQL(TaskFeatureSchema.ADD_TASK_SERIES)
                db.execSQL(TaskFeatureSchema.ADD_TASK_OCCURRENCE)
                db.execSQL(TaskFeatureSchema.CREATE_TASK_CHECKLIST)
                db.execSQL(TaskFeatureSchema.CREATE_TASK_CHECKLIST_INDEX)
            }
        }

        /** ترحيل ٦ → ٧: جدول الأهداف الأسبوعية والشهرية. إضافة جدول جديد بس. */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(GoalSchema.CREATE_GOALS)
            }
        }

        /** ترحيل ٧ → ٨: ربط جلسة التركيز بمهمة. عمود اختياري بس. */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(TaskFeatureSchema.ADD_FOCUS_SESSION_TASK)
            }
        }

        /** ترحيل ٨ → ٩: سجل تدقيق الحضور والسلف. جدول جديد بإضافة فقط. */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(WorkAuditSchema.CREATE_WORK_AUDIT)
                db.execSQL(WorkAuditSchema.CREATE_WORK_AUDIT_INDEX)
            }
        }

        /** ترحيل ٩ → ١٠: مساهمات الادخار كحركة داخلية قابلة للتراجع. */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(SavingsContributionSchema.CREATE)
                db.execSQL(SavingsContributionSchema.CREATE_INDEX)
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(PayAdjustmentSchema.CREATE)
                db.execSQL(PayAdjustmentSchema.CREATE_INDEX)
            }
        }

        /** سجل النشاط: جدول جديد بفهارس الوقت والقسم والعملية. */
        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(ActivityLogSchema.CREATE)
                db.execSQL(ActivityLogSchema.CREATE_INDEX_AT)
                db.execSQL(ActivityLogSchema.CREATE_INDEX_SECTION)
                db.execSQL(ActivityLogSchema.CREATE_INDEX_ACTION)
            }
        }

        /**
         * سجل الإشعارات: جدول جديد بس، بلا أي لمس للجداول الموجودة.
         * CREATE TABLE IF NOT EXISTS فلو الجدول موجود بالفعل (استعادة أو إعادة تشغيل) مش بيتأثر.
         */
        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(NotificationSchema.CREATE)
                db.execSQL(NotificationSchema.CREATE_INDEX_AT)
                db.execSQL(NotificationSchema.CREATE_INDEX_READ)
            }
        }

        /** كل الترحيلات في مكان واحد: أي إضافة جديدة تُسجَّل هنا مرة واحدة. */
        val ALL_MIGRATIONS = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
            MIGRATION_12_13
        )

        @Volatile
        private var INSTANCE: MindyDatabase? = null

        fun get(context: Context): MindyDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                MindyDatabase::class.java,
                "mindy.db"
            )
                .addMigrations(*ALL_MIGRATIONS)
                .build()
                .also { INSTANCE = it }
        }
    }
}

