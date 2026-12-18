package com.mindy.app.util

/**
 * الادخار كحركة داخلية (القاعدة الرابعة): المبلغ بيتنقل من المحفظة المختارة للهدف،
 * مش مصروف ومش تحويل فلوس حقيقية.
 *
 * القواعد:
 * - ما ينفعش يخرج من المحفظة أكتر من رصيدها.
 * - ما ينفعش يتعدى المتبقي على الهدف.
 * - الحركة بتحافظ على المجموع: اللي نقص من المحفظة بيزيد في الهدف بالظبط.
 * - التراجع بيرجّع نفس المبلغ للطرفين، فالمجموع يفضل زي ما هو.
 */
object SavingsTransfer {

    data class Result(
        val amount: Double,
        val walletBalance: Double,
        val savedAmount: Double,
        val applied: Boolean
    )

    /** أقصى مبلغ ممكن للمساهمة: أقل من رصيد المحفظة والمتبقي على الهدف. */
    fun maxContribution(walletBalance: Double, savedAmount: Double, targetAmount: Double): Double {
        val remainingTarget = (targetAmount - savedAmount).coerceAtLeast(0.0)
        return PayRules.money(minOf(walletBalance.coerceAtLeast(0.0), remainingTarget))
    }

    fun contribute(
        walletBalance: Double,
        savedAmount: Double,
        targetAmount: Double,
        amount: Double
    ): Result {
        if (amount <= 0.0) return Result(0.0, walletBalance, savedAmount, applied = false)
        val applied = PayRules.money(minOf(amount, maxContribution(walletBalance, savedAmount, targetAmount)))
        if (applied <= 0.0) return Result(0.0, walletBalance, savedAmount, applied = false)
        return Result(
            amount = applied,
            walletBalance = PayRules.money(walletBalance - applied),
            savedAmount = PayRules.money(savedAmount + applied),
            applied = true
        )
    }

    /** تراجع عن مساهمة سابقة: المبلغ بيرجع للمحفظة وينقص من الهدف، بدون ما يقل الهدف عن صفر. */
    fun reverse(
        walletBalance: Double,
        savedAmount: Double,
        amount: Double
    ): Result {
        if (amount <= 0.0) return Result(0.0, walletBalance, savedAmount, applied = false)
        val applied = PayRules.money(minOf(amount, savedAmount.coerceAtLeast(0.0)))
        if (applied <= 0.0) return Result(0.0, walletBalance, savedAmount, applied = false)
        return Result(
            amount = applied,
            walletBalance = PayRules.money(walletBalance + applied),
            savedAmount = PayRules.money(savedAmount - applied),
            applied = true
        )
    }

    /** الحركة داخلية: مش بتتحسب مصروف ولا دخل، ومش بتغيّر إجمالي المال. */
    val countsAsExpense: Boolean = false
    val countsAsRealWorldTransfer: Boolean = false
}
