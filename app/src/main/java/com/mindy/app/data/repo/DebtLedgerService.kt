package com.mindy.app.data.repo

import androidx.room.withTransaction
import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.DebtPaymentEntity
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.util.DebtLedger

/**
 * عمليات سجل سداد الدين كوحدة واحدة.
 *
 * المشكلة اللي بيحلها: الشاشة بتبعت المبلغ، والضغط السريع مرتين ممكن يقرا نفس القيمة القديمة
 * مرتين، فيتسجل صفين والإجمالي يتحسب من نسخة قديمة — أو يدفع أكتر من المتبقي.
 * الحل: القراءة والكتابة جوه معاملة واحدة، والقراءة بتتم من قاعدة البيانات نفسها
 * (مش من نسخة الشاشة)، فالقيمة اللي بتتحسب هي القيمة الحقيقية لحظة التنفيذ.
 */
class DebtLedgerService(private val db: MindyDatabase) {

    sealed class Result {
        data class Recorded(val debt: DebtEntity) : Result()
        data class Rejected(val remaining: Double) : Result()
        data object NotFound : Result()
    }

    suspend fun addPayment(
        debtId: Long,
        amount: Double,
        note: String = "",
        date: Long = System.currentTimeMillis()
    ): Result {
        if (amount <= 0.0) return Result.Rejected(0.0)
        return db.withTransaction {
            val debt = db.debtDao().byId(debtId) ?: return@withTransaction Result.NotFound
            if (DebtLedger.exceedsRemaining(debt, amount)) {
                return@withTransaction Result.Rejected(DebtLedger.remaining(debt))
            }
            db.debtPaymentDao().insert(
                DebtPaymentEntity(debtId = debtId, amount = amount, date = date, note = note)
            )
            val updated = DebtLedger.afterPayment(debt, amount)
            db.debtDao().update(updated)
            Result.Recorded(updated)
        }
    }

    /**
     * حذف دفعة: الإجمالي بيتعاد حسابه من الصفوف الباقية + الجزء غير المفصّل المحفوظ،
     * فمستحيل يفضل الصف محذوف والإجمالي لسه بيحسبه.
     */
    suspend fun deletePayment(paymentId: Long): Result {
        return db.withTransaction {
            val payment = db.debtPaymentDao().byId(paymentId) ?: return@withTransaction Result.NotFound
            val debt = db.debtDao().byId(payment.debtId) ?: return@withTransaction Result.NotFound
            val itemizedBefore = db.debtPaymentDao().paidTotal(payment.debtId)
            val untracked = DebtLedger.untracked(debt, itemizedBefore)
            db.debtPaymentDao().delete(paymentId)
            val itemizedAfter = db.debtPaymentDao().paidTotal(payment.debtId)
            val paid = (untracked + itemizedAfter).coerceAtMost(debt.amount).coerceAtLeast(0.0)
            val updated = debt.copy(paidAmount = paid, isSettled = DebtLedger.isSettled(paid, debt.amount))
            db.debtDao().update(updated)
            Result.Recorded(updated)
        }
    }
}
