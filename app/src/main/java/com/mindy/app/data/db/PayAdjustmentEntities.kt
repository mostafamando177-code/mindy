package com.mindy.app.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * مكافأة أو خصم على المرتب: سطر مستقل بتاريخه، بيتحسب في فترة الشهر اللي اتسجل فيه.
 *
 * كل سطر بيُكتب مرة واحدة ومفيش تعديل على قيمته: الغلط بيتصلّح بحذف السطر
 * (والحذف نفسه بيتسجل في سجل التدقيق)، فالحركة التاريخية بتفضل معروفة.
 */
@Entity(
    tableName = "pay_adjustments",
    indices = [Index(value = ["jobId", "epochDay"], name = "index_pay_adjustments_job_day")]
)
data class PayAdjustmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val jobId: Long,
    val epochDay: Long,
    /** REWARD أو DEDUCTION */
    val kind: String,
    val amount: Double,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val REWARD = "REWARD"
        const val DEDUCTION = "DEDUCTION"
    }
}

@Dao
interface PayAdjustmentDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: PayAdjustmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<PayAdjustmentEntity>)

    @Query("SELECT * FROM pay_adjustments ORDER BY epochDay DESC, id DESC")
    suspend fun all(): List<PayAdjustmentEntity>

    @Query("SELECT * FROM pay_adjustments ORDER BY epochDay DESC, id DESC")
    fun observeAll(): Flow<List<PayAdjustmentEntity>>

    @Query("SELECT * FROM pay_adjustments WHERE jobId = :jobId ORDER BY epochDay DESC, id DESC")
    suspend fun forJob(jobId: Long): List<PayAdjustmentEntity>

    @Query("SELECT * FROM pay_adjustments WHERE id = :id")
    suspend fun byId(id: Long): PayAdjustmentEntity?

    @Query("DELETE FROM pay_adjustments WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM pay_adjustments")
    suspend fun deleteAll()
}

/** ترحيل ١٠ → ١١: جدول المكافآت والخصومات على المرتب. إضافة فقط. */
object PayAdjustmentSchema {

    val CREATE = """
        CREATE TABLE IF NOT EXISTS `pay_adjustments` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `jobId` INTEGER NOT NULL,
            `epochDay` INTEGER NOT NULL,
            `kind` TEXT NOT NULL,
            `amount` REAL NOT NULL,
            `note` TEXT NOT NULL,
            `createdAt` INTEGER NOT NULL
        )
    """.trimIndent()

    val CREATE_INDEX =
        "CREATE INDEX IF NOT EXISTS `index_pay_adjustments_job_day` ON `pay_adjustments` (`jobId`, `epochDay`)"
}
