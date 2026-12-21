package com.mindy.app.ui.finance

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.data.db.BudgetEntity
import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.repo.DebtLedgerService
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.reminder.DebtReminder
import com.mindy.app.reminder.Notifier
import com.mindy.app.util.BudgetAlert
import com.mindy.app.util.Dates
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import com.mindy.app.ui.i18n.tr

enum class FinanceTab { INCOME, EXPENSE, DEBTS, BUDGET }

class FinanceViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as MindyApp).container
    private val repo = container.financeRepo
    private val notifier = container.notifier

    private val _tab = MutableStateFlow(FinanceTab.EXPENSE)
    val tab: StateFlow<FinanceTab> = _tab.asStateFlow()

    private val _month = MutableStateFlow(LocalDate.now().withDayOfMonth(1))
    val month: StateFlow<LocalDate> = _month.asStateFlow()

    val transactions: StateFlow<List<TransactionEntity>> = repo.observeTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val debts: StateFlow<List<DebtEntity>> = repo.observeDebts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val budgets: StateFlow<List<BudgetEntity>> = _month
        .flatMapLatest { month -> repo.observeBudgets(Dates.monthKey(month)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monthTransactions: StateFlow<List<TransactionEntity>> = transactions.map { list ->
        val start = Dates.startOfMonth(java.time.YearMonth.from(_month.value))
        val end = Dates.endOfMonth(java.time.YearMonth.from(_month.value))
        list.filter { it.date in start..end }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** حركات الشهر السابق: أساس مقارنة الإنفاق شهر بشهر. */
    val previousMonthTransactions: StateFlow<List<TransactionEntity>> = combine(transactions, _month) { list, month ->
        val previous = month.minusMonths(1)
        val start = Dates.startOfMonth(java.time.YearMonth.from(previous))
        val end = Dates.endOfMonth(java.time.YearMonth.from(previous))
        list.filter { it.date in start..end }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** مقارنة الإنفاق بالتصنيف بين الشهر الحالي والشهر السابق. */
    val budgetComparison: StateFlow<List<com.mindy.app.util.BudgetCompare.Row>> =
        combine(monthTransactions, previousMonthTransactions) { current, previous ->
            fun byCategory(items: List<TransactionEntity>) = items
                .filter { it.type == FinanceRepository.EXPENSE }
                .groupBy { it.category.ifBlank { tr("غير مصنّف") } }
                .mapValues { (_, list) -> list.sumOf { it.amount } }
            com.mindy.app.util.BudgetCompare.rows(byCategory(previous), byCategory(current))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setTab(tab: FinanceTab) { _tab.value = tab }

    fun previousMonth() { _month.value = _month.value.minusMonths(1) }
    fun nextMonth() { _month.value = _month.value.plusMonths(1) }

    fun saveTransaction(item: TransactionEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repo.saveTransaction(item)
            checkBudgetAlerts(item)
            onDone()
        }
    }

    /** ينبّه المستخدم عند الاقتراب من حد الميزانية أو تجاوزه (إشعار نظام وليس بصرياً فقط) */
    private suspend fun checkBudgetAlerts(item: TransactionEntity) {
        if (item.type != FinanceRepository.EXPENSE) return
        val date = Dates.toLocalDate(item.date)
        val ym = java.time.YearMonth.from(date)
        val from = Dates.toMillis(ym.atDay(1))
        val to = Dates.endOfMonth(ym)
        val monthKey = Dates.monthKey(date)
        val budgetsNow = repo.observeBudgets(monthKey).first()
        if (budgetsNow.isEmpty()) return
        val all = repo.allTransactions().filter {
            it.type == FinanceRepository.EXPENSE && it.date in from..to
        }
        val spentTotal = all.sumOf { it.amount }
        val spentCategory = all.filter { it.category == item.category }.sumOf { it.amount }
        val currency = container.settings.settings.first().currency

        val totalBudget = budgetsNow.firstOrNull { it.category.isBlank() }
        if (totalBudget != null) {
            val threshold = BudgetAlert.crossedThreshold(spentTotal - item.amount, spentTotal, totalBudget.amount)
            if (threshold != null) {
                notifier.notify(
                    id = 50_000 + threshold,
                    title = if (threshold >= BudgetAlert.OVER_PERCENT) tr("تجاوز الميزانية") else tr("تنبيه ميزانية"),
                    text = BudgetAlert.messageFor(threshold, tr("ميزانية الشهر"), spentTotal, totalBudget.amount, currency),
                    channel = Notifier.CHANNEL_REMINDERS
                )
            }
        }
        val categoryBudget = budgetsNow.firstOrNull { it.category == item.category }
        if (categoryBudget != null) {
            val threshold = BudgetAlert.crossedThreshold(spentCategory - item.amount, spentCategory, categoryBudget.amount)
            if (threshold != null) {
                notifier.notify(
                    id = 51_000 + threshold,
                    title = if (threshold >= BudgetAlert.OVER_PERCENT) tr("تجاوز حد التصنيف") else tr("تنبيه حد التصنيف"),
                    text = BudgetAlert.messageFor(threshold, "تصنيف ${item.category}", spentCategory, categoryBudget.amount, currency),
                    channel = Notifier.CHANNEL_REMINDERS
                )
            }
        }
    }

    fun deleteTransaction(item: TransactionEntity) {
        viewModelScope.launch { repo.deleteTransaction(item) }
    }

    fun saveDebt(item: DebtEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val id = repo.saveDebt(item)
            runCatching { DebtReminder.arm(container, if (item.id == 0L) item.copy(id = id) else item) }
            onDone()
        }
    }

    /**
     * تسجيل سداد: سطر في سجل الدفعات + تحديث الإجمالي المسدد على الدين.
     * الإجمالي هو المرجع والسجل بيفسّره، فمفيش مبلغ بيتحسب مرتين.
     */
    fun addDebtPayment(debt: DebtEntity, amount: Double, note: String = "") {
        if (amount <= 0.0) return
        viewModelScope.launch {
            // المسار الوحيد للتسجيل هو الخدمة الذرية: هي اللي بتقرا الدين الحقيقي،
            // بتكتب السطر، وبتحدّث المسدد في معاملة واحدة. أي مسار تاني بيسيب الإجمالي غلط.
            when (val result = container.debtLedger.addPayment(debt.id, amount, note)) {
                is DebtLedgerService.Result.Recorded ->
                    runCatching { DebtReminder.arm(container, result.debt) }
                else -> Unit
            }
        }
    }

    /** حذف الدين بيشيل دفعاته المسجلة معاه ومنبّه استحقاقه. */
    fun deleteDebt(item: DebtEntity) {
        viewModelScope.launch {
            runCatching {
                container.debtPaymentRepo.forDebt(item.id).forEach { container.debtPaymentRepo.delete(it.id) }
            }
            DebtReminder.cancel(container, item.id)
            repo.deleteDebt(item)
        }
    }

    fun saveBudget(item: BudgetEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repo.saveBudget(item)
            onDone()
        }
    }

    fun deleteBudget(item: BudgetEntity) {
        viewModelScope.launch { repo.deleteBudget(item) }
    }

    fun monthKey(): String = Dates.monthKey(_month.value)

    fun sumOf(type: String): Double =
        monthTransactions.value.filter { it.type == type }.sumOf { it.amount }

    fun expenseByCategory(): List<Pair<String, Double>> =
        monthTransactions.value
            .filter { it.type == FinanceRepository.EXPENSE }
            .groupBy { it.category }
            .map { entry -> entry.key to entry.value.sumOf { it.amount } }
            .sortedByDescending { it.second }

    fun incomeByCategory(): List<Pair<String, Double>> =
        monthTransactions.value
            .filter { it.type == FinanceRepository.INCOME }
            .groupBy { it.category }
            .map { entry -> entry.key to entry.value.sumOf { it.amount } }
            .sortedByDescending { it.second }

    fun categorySpent(category: String): Double =
        monthTransactions.value
            .filter { it.type == FinanceRepository.EXPENSE && it.category == category }
            .sumOf { it.amount }
}
