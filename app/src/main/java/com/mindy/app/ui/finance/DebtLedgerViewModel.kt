package com.mindy.app.ui.finance

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.DebtPaymentEntity
import com.mindy.app.reminder.DebtReminder
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf
import com.mindy.app.util.DebtLedger
import com.mindy.app.util.Money
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * سجل سداد دين واحد: كل دفعة سطر مستقل، والإجمالي المسدد المحفوظ على الدين هو المرجع
 * في كل الشاشات. الدفعة تزيده، وحذف الدفعة ينقصه بنفس القيمة، ومفيش رقم بيتغير غير كده.
 */
class DebtLedgerViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as MindyApp).container
    private val finance = container.financeRepo
    private val ledger = container.debtPaymentRepo
    private val service = container.debtLedger

    /** حارس ضد الضغط المتكرر: مفيش عمليتين سداد في نفس الوقت من نفس الشاشة. */
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _debtId = MutableStateFlow(0L)

    val debt: StateFlow<DebtEntity?> = combine(_debtId, finance.observeDebts()) { id, list ->
        list.firstOrNull { it.id == id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val currency: StateFlow<String> = container.settings.settings
        .map { it.currency }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Money.defaultCurrency)

    private val _payments = MutableStateFlow<List<DebtPaymentEntity>>(emptyList())
    val payments: StateFlow<List<DebtPaymentEntity>> = _payments.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() { _message.value = null }

    fun bind(debtId: Long) {
        if (_debtId.value == debtId) return
        _debtId.value = debtId
        refresh()
    }

    private fun refresh() {
        val id = _debtId.value
        if (id == 0L) return
        viewModelScope.launch {
            _payments.value = runCatching { ledger.forDebt(id) }.getOrDefault(emptyList())
        }
    }

    /** دفعة جزئية أو كاملة: سطر في السجل + تحديث الإجمالي المسدد. */
    fun addPayment(amount: Double, note: String) {
        val current = debt.value ?: return
        if (amount <= 0.0) {
            _message.value = tr("أدخل مبلغاً صحيحاً.")
            return
        }
        if (DebtLedger.exceedsRemaining(current, amount)) {
            _message.value = trf(
                "المبلغ أكبر من المتبقي (%s).",
                Money.format(DebtLedger.remaining(current), currency.value)
            )
            return
        }
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            try {
                when (val result = runCatching { service.addPayment(current.id, amount, note) }.getOrNull()) {
                    is com.mindy.app.data.repo.DebtLedgerService.Result.Recorded -> {
                        runCatching { DebtReminder.arm(container, result.debt) }
                        _message.value = tr("تم تسجيل الدفعة.")
                    }
                    is com.mindy.app.data.repo.DebtLedgerService.Result.Rejected ->
                        _message.value = trf(
                            "المبلغ أكبر من المتبقي (%s).",
                            Money.format(result.remaining, currency.value)
                        )
                    else -> _message.value = tr("ماحصلش تسجيل الدفعة، حاول تاني.")
                }
                refresh()
            } finally {
                _busy.value = false
            }
        }
    }

    /** حذف دفعة: الإجمالي المسدد يقل بقيمتها، والدين نفسه بيفضل زي ما هو. */
    fun deletePayment(payment: DebtPaymentEntity) {
        val current = debt.value ?: return
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            try {
                when (val result = runCatching { service.deletePayment(payment.id) }.getOrNull()) {
                    is com.mindy.app.data.repo.DebtLedgerService.Result.Recorded -> {
                        runCatching { DebtReminder.arm(container, result.debt) }
                        _message.value = tr("تم حذف الدفعة.")
                    }
                    else -> _message.value = tr("ماحصلش حذف الدفعة، حاول تاني.")
                }
                refresh()
            } finally {
                _busy.value = false
            }
        }
    }
}
