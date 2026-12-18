package com.mindy.app.util

import com.mindy.app.data.db.DebtEntity

/**
 * حسابات سجل سداد الديون: الإجمالي المسدد المحفوظ على الدين هو المرجع،
 * والدفعات بتفسّره. القواعد هنا نقيّة ومحصورة عشان تتختبر لوحدها:
 *
 * - دفعة جديدة بتزيد المسدد بقيمتها، وبحد أقصى قيمة الدين نفسها.
 * - المبلغ المسدد القديم (قبل وجود السجل) بيفضل كما هو ولا بيتصفّر.
 * - حذف دفعة بينقص المسدد بقيمتها، ومش بينزل تحت صفر.
 * - حالة "مسدد" بتتحسب من المسدد مقابل قيمة الدين.
 */
object DebtLedger {

    const val EPSILON = 0.001

    /** المتبقي على الدين، مش بيبقى سالب. */
    fun remaining(debt: DebtEntity): Double = (debt.amount - debt.paidAmount).coerceAtLeast(0.0)

    /** الجزء المسدد اللي مالوش دفعات مفصّلة (سداد قديم أو تعديل يدوي). */
    fun untracked(debt: DebtEntity, itemizedTotal: Double): Double =
        (debt.paidAmount - itemizedTotal).coerceAtLeast(0.0)

    /** نتيجة تسجيل دفعة: المسدد الجديد وحالة السداد. */
    fun afterPayment(debt: DebtEntity, amount: Double): DebtEntity {
        if (amount <= 0.0) return debt
        val paid = (debt.paidAmount + amount).coerceAtMost(debt.amount)
        return debt.copy(paidAmount = paid, isSettled = isSettled(paid, debt.amount))
    }

    /** نتيجة حذف دفعة: المسدد يقل بقيمتها بدون ما ينزل تحت صفر. */
    fun afterRemoval(debt: DebtEntity, amount: Double): DebtEntity {
        val paid = (debt.paidAmount - amount).coerceAtLeast(0.0)
        return debt.copy(paidAmount = paid, isSettled = isSettled(paid, debt.amount))
    }

    fun isSettled(paid: Double, total: Double): Boolean = total > 0.0 && paid >= total - EPSILON

    /** هل الدفعة أكبر من المتبقي؟ (بيتحسب قبل التسجيل عشان نرفضها برسالة واضحة). */
    fun exceedsRemaining(debt: DebtEntity, amount: Double): Boolean = amount > remaining(debt) + EPSILON
}
