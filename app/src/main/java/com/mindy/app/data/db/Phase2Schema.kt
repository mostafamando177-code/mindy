package com.mindy.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/** وظيفة أو مصدر دخل مستقل: له جدوله وأجره ويوم قبضه وسجل حضوره. */
@Entity(tableName = "jobs")
data class JobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** DAILY أو MONTHLY */
    val rateType: String = RATE_DAILY,
    val dailyRate: Double = 0.0,
    val monthlyRate: Double = 0.0,
    val workDays: String = "7,1,2,3,4",
    val startMinute: Int = 540,
    val endMinute: Int = 1020,
    val paydayDay: Int = 3,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    /** ١ = الاسم لسه الاسم الافتراضي المزروع، فيُعرض بلغة الواجهة؛ ٠ = المستخدم كتبه */
    @androidx.room.ColumnInfo(defaultValue = "1") val usesDefaultName: Boolean = false
) {
    companion object {
        const val RATE_DAILY = "DAILY"
        const val RATE_MONTHLY = "MONTHLY"
    }
}

/** محفظة مالية: نقدية أو إلكترونية أو بنك، برصيد افتتاحي. */
@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** CASH أو EWALLET أو BANK */
    val kind: String = KIND_CASH,
    val openingBalance: Double = 0.0,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** ١ = الاسم الافتراضي المزروع، ٠ = اسم كتبه المستخدم */
    @androidx.room.ColumnInfo(defaultValue = "1") val usesDefaultName: Boolean = false
) {
    companion object {
        const val KIND_CASH = "CASH"
        const val KIND_EWALLET = "EWALLET"
        const val KIND_BANK = "BANK"
    }
}

/** تحويل بين محفظتين — حركة واحدة تؤثر على الاثنتين. */
@Entity(tableName = "wallet_transfers")
data class WalletTransferEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fromWalletId: Long,
    val toWalletId: Long,
    val amount: Double,
    val note: String = "",
    val date: Long
)

/** هدف ادخار: مبلغ مستهدف وموعد نهائي ومبلغ متجمع. */
@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetAmount: Double,
    val savedAmount: Double = 0.0,
    val deadlineEpochDay: Long? = null,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

/** مشروع أو قائمة مستقلة تُربط بها المهام. */
@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorIndex: Int = 0,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

/** دفعة على دين: سجل مستقل لكل عملية سداد جزئي أو كامل. */
@Entity(tableName = "debt_payments")
data class DebtPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val debtId: Long,
    val amount: Double,
    val date: Long,
    val note: String = ""
)

/**
 * ترحيل ٤ → ٥: إضافة فقط. كل جدول جديد يُنشأ فارغًا، وكل عمود جديد له قيمة افتراضية،
 * والسجلات الموجودة تُنسب إلى وظيفة واحدة ومحفظة نقدية واحدة حتى لا يتغير أي رقم قديم.
 */
object Phase2Schema {

    const val DEFAULT_JOB_NAME = "وظيفتي"
    const val DEFAULT_WALLET_NAME = "نقدية"

    val CREATE_JOBS = """
        CREATE TABLE IF NOT EXISTS `jobs` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `name` TEXT NOT NULL,
            `rateType` TEXT NOT NULL,
            `dailyRate` REAL NOT NULL,
            `monthlyRate` REAL NOT NULL,
            `workDays` TEXT NOT NULL,
            `startMinute` INTEGER NOT NULL,
            `endMinute` INTEGER NOT NULL,
            `paydayDay` INTEGER NOT NULL,
            `isActive` INTEGER NOT NULL,
            `createdAt` INTEGER NOT NULL,
            `usesDefaultName` INTEGER NOT NULL DEFAULT 1
        )
    """.trimIndent()

    val CREATE_WALLETS = """
        CREATE TABLE IF NOT EXISTS `wallets` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `name` TEXT NOT NULL,
            `kind` TEXT NOT NULL,
            `openingBalance` REAL NOT NULL,
            `isDefault` INTEGER NOT NULL,
            `createdAt` INTEGER NOT NULL,
            `usesDefaultName` INTEGER NOT NULL DEFAULT 1
        )
    """.trimIndent()

    val CREATE_TRANSFERS = """
        CREATE TABLE IF NOT EXISTS `wallet_transfers` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `fromWalletId` INTEGER NOT NULL,
            `toWalletId` INTEGER NOT NULL,
            `amount` REAL NOT NULL,
            `note` TEXT NOT NULL,
            `date` INTEGER NOT NULL
        )
    """.trimIndent()

    val CREATE_SAVINGS = """
        CREATE TABLE IF NOT EXISTS `savings_goals` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `name` TEXT NOT NULL,
            `targetAmount` REAL NOT NULL,
            `savedAmount` REAL NOT NULL,
            `deadlineEpochDay` INTEGER,
            `isArchived` INTEGER NOT NULL,
            `createdAt` INTEGER NOT NULL
        )
    """.trimIndent()

    val CREATE_PROJECTS = """
        CREATE TABLE IF NOT EXISTS `projects` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `name` TEXT NOT NULL,
            `colorIndex` INTEGER NOT NULL,
            `isArchived` INTEGER NOT NULL,
            `createdAt` INTEGER NOT NULL
        )
    """.trimIndent()

    val CREATE_DEBT_PAYMENTS = """
        CREATE TABLE IF NOT EXISTS `debt_payments` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `debtId` INTEGER NOT NULL,
            `amount` REAL NOT NULL,
            `date` INTEGER NOT NULL,
            `note` TEXT NOT NULL
        )
    """.trimIndent()

    val ADD_WORK_ENTRY_JOB = "ALTER TABLE `work_entries` ADD COLUMN `jobId` INTEGER NOT NULL DEFAULT 0"
    val ADD_WORK_ADVANCE_JOB = "ALTER TABLE `work_advances` ADD COLUMN `jobId` INTEGER NOT NULL DEFAULT 0"
    val ADD_TRANSACTION_WALLET = "ALTER TABLE `transactions` ADD COLUMN `walletId` INTEGER NOT NULL DEFAULT 0"
    val ADD_TASK_PROJECT = "ALTER TABLE `tasks` ADD COLUMN `projectId` INTEGER"
    val ADD_WORK_ADVANCE_REPAID = "ALTER TABLE `work_advances` ADD COLUMN `repaidAmount` REAL NOT NULL DEFAULT 0"

    /**
     * وظيفة الافتراضية للترقية بس: بتتعمل فقط لو فيه سجلات شغل قديمة محتاجة تتنسّب لوظيفة.
     * تثبيت جديد أو مستخدم ماعندوش سجلات شغل = مفيش وظيفة بتتزرع.
     */
    fun seedDefaultJob(): String =
        "INSERT INTO `jobs` (`name`, `rateType`, `dailyRate`, `monthlyRate`, `workDays`, " +
            "`startMinute`, `endMinute`, `paydayDay`, `isActive`, `createdAt`) " +
            "SELECT '$DEFAULT_JOB_NAME', '${JobEntity.RATE_DAILY}', 0, 0, '7,1,2,3,4', 540, 1020, 3, 1, " +
            "CAST(strftime('%s','now') AS INTEGER) * 1000 " +
            "WHERE EXISTS (SELECT 1 FROM `work_entries`) OR EXISTS (SELECT 1 FROM `work_advances`)"

    fun seedDefaultWallet(): String =
        "INSERT INTO `wallets` (`name`, `kind`, `openingBalance`, `isDefault`, `createdAt`) VALUES " +
            "('$DEFAULT_WALLET_NAME', '${WalletEntity.KIND_CASH}', 0, 1, " +
            "CAST(strftime('%s','now') AS INTEGER) * 1000)"
}
