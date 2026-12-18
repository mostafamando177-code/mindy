package com.mindy.app.reminder

import com.mindy.app.AppContainer
import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.util.Money
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * منبّه استحقاق الدين: يوم الاستحقاق الساعة ٩ صباحًا، بهوية ثابتة لكل دين.
 *
 * بيتلغي لوحده لما الدين يتسدد أو تاريخ الاستحقاق يتشال، وبيرجع يتجدول عند
 * إعادة تشغيل الجهاز وتغيير الوقت واستعادة النسخة الاحتياطية، وعند أي تعديل
 * في الدين أو دفعاته.
 */
object DebtReminder {

    const val KIND_DEBT_DUE = "debt_due"
    const val REQUEST_BASE = 4_000_000
    const val HOUR = 9

    fun identity(debtId: Long): String = "debt:$debtId"

    fun requestCode(debtId: Long): Int = REQUEST_BASE + (debtId % 100_000L).toInt()

    fun arm(container: AppContainer, debt: DebtEntity) {
        val due = debt.dueDate
        val remaining = (debt.amount - debt.paidAmount).coerceAtLeast(0.0)
        if (due == null || debt.isSettled || remaining <= 0.0) {
            cancel(container, debt.id)
            return
        }
        val zone = ZoneId.systemDefault()
        val dueDate = Instant.ofEpochMilli(due).atZone(zone).toLocalDate()
        val triggerAt = dueDate.atTime(LocalTime.of(HOUR, 0)).atZone(zone).toInstant().toEpochMilli()
        val side = if (debt.direction == FinanceRepository.LENT) "ليه" else "عليه"
        container.reminders.scheduleFor(
            identity = identity(debt.id),
            triggerAt = triggerAt,
            preferredCode = requestCode(debt.id),
            title = "استحقاق دين",
            text = "${debt.personName}: المتبقي ${Money.format(remaining)} $side. الرقم من سجلك.",
            channel = Notifier.CHANNEL_REMINDERS,
            kind = KIND_DEBT_DUE
        )
    }

    fun cancel(container: AppContainer, debtId: Long) {
        runCatching { container.reminders.cancelIdentity(identity(debtId)) }
    }
}
