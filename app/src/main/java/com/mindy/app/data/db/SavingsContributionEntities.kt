package com.mindy.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * مساهمة ادخار: حركة داخلية من محفظة لهدف.
 *
 * كل مساهمة سطر مستقل، ومفيش تعديل على قيمته: التراجع بيسجّل صف تراجع منفصل
 * (reversed = 1) بدل ما يمسح السطر، فالتاريخ بيفضل شاهد على اللي حصل.
 */
@Entity(
    tableName = "savings_contributions",
    indices = [Index(value = ["walletId"], name = "index_savings_contributions_wallet")]
)
data class SavingsContributionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val walletId: Long,
    val amount: Double,
    @ColumnInfo(defaultValue = "0") val reversed: Boolean = false,
    val at: Long = System.currentTimeMillis(),
    val note: String = ""
)

@Dao
interface SavingsContributionDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: SavingsContributionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SavingsContributionEntity>)

    @Query("SELECT * FROM savings_contributions ORDER BY at DESC, id DESC")
    suspend fun all(): List<SavingsContributionEntity>

    @Query("SELECT * FROM savings_contributions ORDER BY at DESC, id DESC")
    fun observeAll(): Flow<List<SavingsContributionEntity>>

    @Query("SELECT * FROM savings_contributions WHERE goalId = :goalId ORDER BY at ASC, id ASC")
    suspend fun forGoal(goalId: Long): List<SavingsContributionEntity>

    @Query("SELECT * FROM savings_contributions WHERE id = :id")
    suspend fun byId(id: Long): SavingsContributionEntity?

    /** إجمالي المساهمات السارية على محفظة: هو اللي بيتخصم من رصيدها. */
    @Query("SELECT COALESCE(SUM(amount), 0) FROM savings_contributions WHERE walletId = :walletId AND reversed = 0")
    suspend fun activeTotalForWallet(walletId: Long): Double

    /** إجمالي المساهمات السارية على هدف: المفروض يساوي المبلغ المتجمع. */
    @Query("SELECT COALESCE(SUM(amount), 0) FROM savings_contributions WHERE goalId = :goalId AND reversed = 0")
    suspend fun activeTotalForGoal(goalId: Long): Double

    @Query("UPDATE savings_contributions SET reversed = 1 WHERE id = :id")
    suspend fun markReversed(id: Long)

    @Query("DELETE FROM savings_contributions")
    suspend fun deleteAll()
}

/** ترحيل ٩ → ١٠: جدول مساهمات الادخار. إضافة فقط، ومفيش تغيير في أي جدول موجود. */
object SavingsContributionSchema {

    val CREATE = """
        CREATE TABLE IF NOT EXISTS `savings_contributions` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `goalId` INTEGER NOT NULL,
            `walletId` INTEGER NOT NULL,
            `amount` REAL NOT NULL,
            `reversed` INTEGER NOT NULL DEFAULT 0,
            `at` INTEGER NOT NULL,
            `note` TEXT NOT NULL
        )
    """.trimIndent()

    val CREATE_INDEX =
        "CREATE INDEX IF NOT EXISTS `index_savings_contributions_wallet` ON `savings_contributions` (`walletId`)"
}
