package com.mindy.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface JobDao {
    @Query("SELECT * FROM jobs ORDER BY isActive DESC, id ASC")
    suspend fun all(): List<JobEntity>

    @Query("SELECT * FROM jobs WHERE id = :id")
    suspend fun byId(id: Long): JobEntity?

    @Query("SELECT COUNT(*) FROM jobs")
    suspend fun count(): Int

    /** عدد سجلات الحضور المرتبطة بوظيفة — للتأكد إن الوظيفة الافتراضية لسه فاضية. */
    @Query("SELECT COUNT(*) FROM work_entries WHERE jobId = :jobId")
    suspend fun workEntriesFor(jobId: Long): Int

    /** عدد سلف/سجلات القبض المرتبطة بوظيفة. */
    @Query("SELECT COUNT(*) FROM work_advances WHERE jobId = :jobId")
    suspend fun workAdvancesFor(jobId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(job: JobEntity): Long

    @Update
    suspend fun update(job: JobEntity)

    @Query("DELETE FROM jobs WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<JobEntity>)

    @Query("DELETE FROM jobs")
    suspend fun deleteAll()
}

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets ORDER BY isDefault DESC, id ASC")
    suspend fun all(): List<WalletEntity>

    @Query("SELECT * FROM wallets WHERE id = :id")
    suspend fun byId(id: Long): WalletEntity?

    @Query("SELECT COUNT(*) FROM wallets")
    suspend fun count(): Int

    @Query("SELECT * FROM wallets WHERE isDefault = 1 ORDER BY id ASC LIMIT 1")
    suspend fun defaultWallet(): WalletEntity?

    /** الحركات اللي اتعملت قبل ربط المحافظ (walletId = 0) تُنسب للمحفظة الافتراضية. */
    @Query("UPDATE transactions SET walletId = :walletId WHERE walletId = 0")
    suspend fun attributeUnassigned(walletId: Long): Int

    /** كل حركة لازم تشير لمحفظة موجودة: صفر أو محفظة مش موجودة تترد على المحفظة الافتراضية. */
    @Query("UPDATE transactions SET walletId = :walletId WHERE walletId = 0 OR walletId NOT IN (SELECT id FROM wallets)")
    suspend fun reassignMissingWallet(walletId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(wallet: WalletEntity): Long

    @Update
    suspend fun update(wallet: WalletEntity)

    @Query("DELETE FROM wallets WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<WalletEntity>)

    @Query("DELETE FROM wallets")
    suspend fun deleteAll()

    @Query("SELECT COALESCE(SUM(amount), 0) FROM transactions WHERE type = 'INCOME' AND walletId = :walletId")
    suspend fun incomeIn(walletId: Long): Double

    @Query("SELECT COALESCE(SUM(amount), 0) FROM transactions WHERE type = 'EXPENSE' AND walletId = :walletId")
    suspend fun expenseIn(walletId: Long): Double

    /** إجمالي المساهمات الادخارية السارية من المحفظة: بيتخصم من رصيدها. */
    @Query("SELECT COALESCE(SUM(amount), 0) FROM savings_contributions WHERE walletId = :walletId AND reversed = 0")
    suspend fun savingsOut(walletId: Long): Double

    @Query("SELECT COALESCE(SUM(amount), 0) FROM wallet_transfers WHERE fromWalletId = :walletId")
    suspend fun transferredOut(walletId: Long): Double

    @Query("SELECT COALESCE(SUM(amount), 0) FROM wallet_transfers WHERE toWalletId = :walletId")
    suspend fun transferredIn(walletId: Long): Double
}

@Dao
interface WalletTransferDao {
    @Query("SELECT * FROM wallet_transfers ORDER BY date DESC")
    suspend fun all(): List<WalletTransferEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transfer: WalletTransferEntity): Long

    @Query("DELETE FROM wallet_transfers WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM wallet_transfers")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<WalletTransferEntity>)
}

@Dao
interface SavingsGoalDao {
    @Query("SELECT * FROM savings_goals ORDER BY isArchived ASC, id ASC")
    suspend fun all(): List<SavingsGoalEntity>

    @Query("SELECT * FROM savings_goals WHERE id = :id")
    suspend fun byId(id: Long): SavingsGoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(goal: SavingsGoalEntity): Long

    @Update
    suspend fun update(goal: SavingsGoalEntity)

    @Query("DELETE FROM savings_goals WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM savings_goals")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SavingsGoalEntity>)
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY isArchived ASC, id ASC")
    suspend fun all(): List<ProjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(project: ProjectEntity): Long

    @Update
    suspend fun update(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM projects")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ProjectEntity>)
}

@Dao
interface DebtPaymentDao {
    @Query("SELECT * FROM debt_payments ORDER BY date DESC")
    suspend fun all(): List<DebtPaymentEntity>

    @Query("SELECT * FROM debt_payments WHERE debtId = :debtId ORDER BY date ASC")
    suspend fun forDebt(debtId: Long): List<DebtPaymentEntity>

    @Query("SELECT * FROM debt_payments WHERE id = :id")
    suspend fun byId(id: Long): DebtPaymentEntity?

    @Query("SELECT COALESCE(SUM(amount), 0) FROM debt_payments WHERE debtId = :debtId")
    suspend fun paidTotal(debtId: Long): Double

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(payment: DebtPaymentEntity): Long

    @Query("DELETE FROM debt_payments WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM debt_payments")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<DebtPaymentEntity>)
}
