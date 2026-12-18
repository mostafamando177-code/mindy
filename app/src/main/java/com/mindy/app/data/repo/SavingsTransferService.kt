package com.mindy.app.data.repo

import androidx.room.withTransaction
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.SavingsContributionEntity
import com.mindy.app.util.PayRules
import com.mindy.app.util.SavingsTransfer

/**
 * المساهمة الادخارية كحركة داخلية مكتملة الطرفين:
 * سطر مساهمة + تخفيض رصيد المحفظة + زيادة المبلغ المتجمع على الهدف، في معاملة واحدة.
 *
 * الرصيد المتاح بيتقرأ من قاعدة البيانات جوه المعاملة، مش من نسخة الشاشة،
 * فالضغط المتكرر مستحيل يطلع فلوس أكتر من الرصيد أو يخلي الهدف أكبر من مستواه.
 *
 * المبلغ المطلوب ما بيتقصّش بصمت: لو أكبر من المتاح أو من المتبقي على الهدف،
 * المساهمة بتترفض ومعاها المتاح الحقيقي، والمستخدم هو اللي يقرر.
 */
class SavingsTransferService(private val db: MindyDatabase) {

    sealed class Result {
        data class Done(
            val contribution: SavingsContributionEntity,
            val walletBalance: Double,
            val savedAmount: Double
        ) : Result()

        /** available = أقصى مبلغ كان ينفع دلوقتي (أقل من رصيد المحفظة والمتبقي على الهدف). */
        data class Rejected(val reason: Reason, val available: Double) : Result()
        data object NotFound : Result()
    }

    enum class Reason { NO_WALLET, NOTHING_AVAILABLE, INVALID_AMOUNT, EXCEEDS_BALANCE, EXCEEDS_TARGET }

    /** معاينة حذف الهدف: المبلغ اللي هيرجع للمحافظ وعدد الحركات، قبل ما المستخدم يأكد. */
    data class DeletePreview(val restore: Double, val count: Int)

    sealed class DeleteResult {
        data class Deleted(val restored: Double, val reversed: Int) : DeleteResult()
        data object NotFound : DeleteResult()
    }

    suspend fun contribute(
        goalId: Long,
        walletId: Long,
        amount: Double,
        note: String = "",
        at: Long = System.currentTimeMillis()
    ): Result {
        val requested = PayRules.money(amount)
        if (requested <= 0.0) return Result.Rejected(Reason.INVALID_AMOUNT, 0.0)
        return db.withTransaction {
            val goal = db.savingsGoalDao().byId(goalId) ?: return@withTransaction Result.NotFound
            val wallet = db.walletDao().all().firstOrNull { it.id == walletId }
                ?: return@withTransaction Result.Rejected(Reason.NO_WALLET, 0.0)

            val balance = db.walletDao().let { dao ->
                wallet.openingBalance +
                    dao.incomeIn(wallet.id) -
                    dao.expenseIn(wallet.id) +
                    dao.transferredIn(wallet.id) -
                    dao.transferredOut(wallet.id) -
                    dao.savingsOut(wallet.id)
            }
            val availableInWallet = PayRules.money(balance.coerceAtLeast(0.0))
            val remainingTarget = PayRules.money((goal.targetAmount - goal.savedAmount).coerceAtLeast(0.0))

            if (availableInWallet <= 0.0 || remainingTarget <= 0.0) {
                return@withTransaction Result.Rejected(
                    Reason.NOTHING_AVAILABLE,
                    PayRules.money(minOf(availableInWallet, remainingTarget))
                )
            }
            if (requested > availableInWallet) {
                return@withTransaction Result.Rejected(Reason.EXCEEDS_BALANCE, availableInWallet)
            }
            if (requested > remainingTarget) {
                return@withTransaction Result.Rejected(Reason.EXCEEDS_TARGET, remainingTarget)
            }

            val transfer = SavingsTransfer.contribute(
                walletBalance = balance,
                savedAmount = goal.savedAmount,
                targetAmount = goal.targetAmount,
                amount = requested
            )
            if (!transfer.applied) {
                return@withTransaction Result.Rejected(Reason.NOTHING_AVAILABLE, 0.0)
            }

            val id = db.savingsContributionDao().insert(
                SavingsContributionEntity(
                    goalId = goalId,
                    walletId = walletId,
                    amount = transfer.amount,
                    at = at,
                    note = note
                )
            )
            db.savingsGoalDao().insert(goal.copy(savedAmount = transfer.savedAmount))
            com.mindy.app.data.repo.ActivityRecorder.record(
                ActivityLogRepository.Action.ADD, ActivityLogRepository.Section.SAVINGS, "مساهمة ادخار"
            )
            Result.Done(
                contribution = db.savingsContributionDao().byId(id) ?: SavingsContributionEntity(
                    id = id,
                    goalId = goalId,
                    walletId = walletId,
                    amount = transfer.amount,
                    at = at,
                    note = note
                ),
                walletBalance = transfer.walletBalance,
                savedAmount = transfer.savedAmount
            )
        }
    }

    /** تراجع عن مساهمة: السطر بيتعلّم متراجع، والهدف بينقص، والمحفظة بترجع تزيد بنفس المبلغ. */
    suspend fun reverse(contributionId: Long): Result {
        return db.withTransaction {
            val contribution = db.savingsContributionDao().byId(contributionId)
                ?: return@withTransaction Result.NotFound
            if (contribution.reversed) return@withTransaction Result.NotFound
            val goal = db.savingsGoalDao().byId(contribution.goalId)
                ?: return@withTransaction Result.NotFound
            val transfer = SavingsTransfer.reverse(
                walletBalance = 0.0,
                savedAmount = goal.savedAmount,
                amount = contribution.amount
            )
            if (!transfer.applied) return@withTransaction Result.NotFound
            db.savingsContributionDao().markReversed(contributionId)
            db.savingsGoalDao().insert(goal.copy(savedAmount = transfer.savedAmount))
            com.mindy.app.data.repo.ActivityRecorder.record(
                ActivityLogRepository.Action.DELETE, ActivityLogRepository.Section.SAVINGS, "تراجع عن مساهمة"
            )
            Result.Done(
                contribution = contribution.copy(reversed = true),
                walletBalance = transfer.walletBalance,
                savedAmount = transfer.savedAmount
            )
        }
    }

    /**
     * حذف هدف: كل مساهمة سارية بترجع لمحفظتها الأول، وبعدها الهدف بيتشال — كله في معاملة واحدة.
     * من غير ده، حذف هدف كان بيسيب الفلوس مخصومة من المحافظ ومش ظاهرة في أي حتة.
     */
    suspend fun deletionPreview(goalId: Long): DeletePreview {
        val active = db.savingsContributionDao().forGoal(goalId).filter { !it.reversed }
        return DeletePreview(restore = PayRules.money(active.sumOf { it.amount }), count = active.size)
    }

    suspend fun deleteGoal(goalId: Long): DeleteResult {
        return db.withTransaction {
            db.savingsGoalDao().byId(goalId) ?: return@withTransaction DeleteResult.NotFound
            val active = db.savingsContributionDao().forGoal(goalId).filter { !it.reversed }
            active.forEach { db.savingsContributionDao().markReversed(it.id) }
            db.savingsGoalDao().delete(goalId)
            DeleteResult.Deleted(restored = PayRules.money(active.sumOf { it.amount }), reversed = active.size)
        }
    }
}
