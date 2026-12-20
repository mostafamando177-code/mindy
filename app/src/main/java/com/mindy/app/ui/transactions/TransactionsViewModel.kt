package com.mindy.app.ui.transactions

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.db.WalletEntity
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.walletDisplayName
import com.mindy.app.util.Dates
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * شاشة المعاملات: كل حركة مالية (دخل، مصروف، تحويل بين محافظ) في قائمة واحدة،
 * مجمّعة باليوم، مع بحث وفلترة. للقراءة فقط — التعديل من شاشة المالية.
 */
class TransactionsViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as MindyApp).container
    private val finance = container.financeRepo
    private val wallets = container.walletRepo

    enum class Kind { INCOME, EXPENSE, TRANSFER }

    data class Row(
        val key: String,
        val kind: Kind,
        val title: String,
        val subtitle: String,
        /** المبلغ بإشارته: موجب للدخل، سالب للمصروف والتحويل الصادر. */
        val amount: Double,
        val date: Long,
        val transaction: TransactionEntity? = null
    )

    data class Day(
        val date: Long,
        val label: String,
        val net: Double,
        val rows: List<Row>
    )

    data class UiState(
        val days: List<Day> = emptyList(),
        val query: String = "",
        val kind: Kind? = null,
        val counts: Map<Kind, Int> = emptyMap(),
        val total: Int = 0
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var allRows: List<Row> = emptyList()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            val transactions = finance.allTransactions()
            val walletList = wallets.all()
            val names: Map<Long, String> = walletList.associate { it.id to walletDisplayName(it) }
            val defaultName = walletList.firstOrNull { it.isDefault }?.let { walletDisplayName(it) }
                ?: tr("المحفظة")

            val rows = transactions.map { item ->
                val wallet = names[item.walletId] ?: defaultName
                val kind = if (item.type == FinanceRepository.INCOME) Kind.INCOME else Kind.EXPENSE
                Row(
                    key = "t${item.id}",
                    kind = kind,
                    title = item.description.ifBlank { item.category.ifBlank { tr("حركة") } },
                    subtitle = item.category.ifBlank { tr("غير مصنّف") } + " · " + wallet,
                    amount = if (kind == Kind.INCOME) item.amount else -item.amount,
                    date = item.date,
                    transaction = item
                )
            } + wallets.allTransfers().map { transfer ->
                Row(
                    key = "w${transfer.id}",
                    kind = Kind.TRANSFER,
                    title = tr("تحويل"),
                    subtitle = (names[transfer.fromWalletId] ?: defaultName) + " → " +
                        (names[transfer.toWalletId] ?: defaultName),
                    amount = -transfer.amount,
                    date = transfer.date
                )
            }

            allRows = rows.sortedByDescending { it.date }
            apply()
        }
    }

    fun setQuery(value: String) {
        _state.value = _state.value.copy(query = value)
        apply()
    }

    fun setKind(kind: Kind?) {
        _state.value = _state.value.copy(kind = kind)
        apply()
    }

    private fun apply() {
        val query = _state.value.query.trim()
        val kind = _state.value.kind
        val filtered = allRows.filter { row ->
            (kind == null || row.kind == kind) &&
                (query.isEmpty() ||
                    row.title.contains(query, true) ||
                    row.subtitle.contains(query, true))
        }
        val days = filtered
            .groupBy { Dates.startOfDay(Dates.toLocalDate(it.date)) }
            .toSortedMap(compareByDescending { it })
            .map { (dayStart, rows) ->
                Day(
                    date = dayStart,
                    label = run {
                        val relative = Dates.relativeDayLabel(dayStart)
                        val weekday = Dates.formatDayName(dayStart)
                        if (relative == Dates.formatDate(dayStart)) {
                            // يوم قديم: التاريخ نفسه كفاية، من غير تكرار الرقم.
                            "$weekday · $relative"
                        } else {
                            "$relative · $weekday ${Dates.toLocalDate(dayStart).dayOfMonth}"
                        }
                    },
                    net = rows.sumOf { it.amount },
                    rows = rows
                )
            }
        val counts = allRows.groupingBy { it.kind }.eachCount()
        _state.value = _state.value.copy(
            days = days,
            counts = counts,
            total = allRows.size
        )
    }
}
