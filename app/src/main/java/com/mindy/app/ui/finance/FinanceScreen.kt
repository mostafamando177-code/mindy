package com.mindy.app.ui.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.data.db.BudgetEntity
import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.ui.components.ConfirmDialog
import com.mindy.app.ui.components.EmptyState
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.components.MindyTextField
import com.mindy.app.ui.components.ProgressLine
import com.mindy.app.ui.components.pickDate
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.ui.theme.SuccessGreen
import com.mindy.app.ui.theme.WarnAmber
import com.mindy.app.util.Dates
import com.mindy.app.util.Money
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf

private val incomeCategories = listOf(tr("راتب"), tr("عمل حر"), tr("هدية"), tr("استثمار"), tr("أخرى"))
private val expenseCategories = listOf(tr("طعام"), tr("مواصلات"), tr("فواتير"), tr("تسوق"), tr("صحة"), tr("تعليم"), tr("ترفيه"), tr("أخرى"))

@Composable
fun FinanceScreen(onOpenLedger: (Long) -> Unit = {}) {
    val viewModel: FinanceViewModel = viewModel()
    val tab by viewModel.tab.collectAsStateWithLifecycle()
    val month by viewModel.month.collectAsStateWithLifecycle()
    val monthTransactions by viewModel.monthTransactions.collectAsStateWithLifecycle()
    val debts by viewModel.debts.collectAsStateWithLifecycle()
    val budgets by viewModel.budgets.collectAsStateWithLifecycle()
    val comparison by viewModel.budgetComparison.collectAsStateWithLifecycle()

    var addTransaction by remember { mutableStateOf(false) }
    var editTransaction by remember { mutableStateOf<TransactionEntity?>(null) }
    var addDebt by remember { mutableStateOf(false) }
    var editDebt by remember { mutableStateOf<DebtEntity?>(null) }
    var payDebt by remember { mutableStateOf<DebtEntity?>(null) }
    var addBudget by remember { mutableStateOf(false) }
    var deletingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }

    val income = monthTransactions.filter { it.type == FinanceRepository.INCOME }.sumOf { it.amount }
    val expense = monthTransactions.filter { it.type == FinanceRepository.EXPENSE }.sumOf { it.amount }

    MindyScaffold(
        title = tr("الإدارة المالية"),
        subtitle = Dates.formatMonthYear(month),
        actions = {
            IconButton(onClick = { viewModel.previousMonth() }) {
                Icon(Icons.Filled.KeyboardArrowRight, contentDescription = tr("الشهر السابق"), tint = Palette.current.accent)
            }
            IconButton(onClick = { viewModel.nextMonth() }) {
                Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = tr("الشهر التالي"), tint = Palette.current.accent)
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (tab) {
                        FinanceTab.DEBTS -> addDebt = true
                        FinanceTab.BUDGET -> addBudget = true
                        else -> addTransaction = true
                    }
                },
                containerColor = Palette.current.accent,
                contentColor = Palette.current.background
            ) { Icon(Icons.Filled.Add, contentDescription = tr("إضافة")) }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MindyChip(tr("الدخل"), tab == FinanceTab.INCOME) { viewModel.setTab(FinanceTab.INCOME) }
                MindyChip(tr("المصروفات"), tab == FinanceTab.EXPENSE) { viewModel.setTab(FinanceTab.EXPENSE) }
                MindyChip(tr("الديون"), tab == FinanceTab.DEBTS) { viewModel.setTab(FinanceTab.DEBTS) }
                MindyChip(tr("الميزانية"), tab == FinanceTab.BUDGET) { viewModel.setTab(FinanceTab.BUDGET) }
            }
            Spacer(Modifier.height(10.dp))
            when (tab) {
                FinanceTab.INCOME, FinanceTab.EXPENSE -> {
                    val type = if (tab == FinanceTab.INCOME) FinanceRepository.INCOME else FinanceRepository.EXPENSE
                    val list = monthTransactions.filter { it.type == type }
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            MindyCard(highlighted = true) {
                                Text(
                                    if (tab == FinanceTab.INCOME) tr("إجمالي الدخل") else tr("إجمالي المصروفات"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Palette.current.textSecondary
                                )
                                Text(
                                    Money.format(if (type == FinanceRepository.INCOME) income else expense),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = if (type == FinanceRepository.INCOME) SuccessGreen else DangerRed
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "الصافي: ${Money.format(income - expense)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (income - expense >= 0) SuccessGreen else DangerRed
                                )
                            }
                        }
                        if (list.isEmpty()) {
                            item {
                                EmptyState(
                                    title = tr("لا توجد حركات"),
                                    message = if (tab == FinanceTab.INCOME) tr("سجّل أول مصدر دخل.") else tr("سجّل أول مصروف.")
                                )
                            }
                        } else {
                            items(list, key = { it.id }) { item ->
                                TransactionRow(
                                    item = item,
                                    onClick = { editTransaction = item },
                                    onDelete = { deletingTransaction = item }
                                )
                            }
                        }
                        item { Spacer(Modifier.height(80.dp)) }
                    }
                }
                FinanceTab.DEBTS -> {
                    val lent = debts.filter { it.direction == FinanceRepository.LENT && !it.isSettled }
                    val borrowed = debts.filter { it.direction == FinanceRepository.BORROWED && !it.isSettled }
                    val settled = debts.filter { it.isSettled }
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MindyCard(modifier = Modifier.weight(1f)) {
                                    Text(tr("لي"), style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
                                    Text(
                                        Money.format(lent.sumOf { it.amount - it.paidAmount }),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = SuccessGreen
                                    )
                                }
                                MindyCard(modifier = Modifier.weight(1f)) {
                                    Text(tr("عليّ"), style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
                                    Text(
                                        Money.format(borrowed.sumOf { it.amount - it.paidAmount }),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = DangerRed
                                    )
                                }
                            }
                        }
                        if (debts.isEmpty()) {
                            item { EmptyState(title = tr("لا توجد سلف أو ديون"), message = tr("سجّل ما لك وما عليك لمتابعة السداد.")) }
                        }
                        if (lent.isNotEmpty()) {
                            item { Text(tr("مستحق لي"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent) }
                            items(lent, key = { "l${it.id}" }) { debt ->
                                DebtRow(debt, onClick = { editDebt = debt }, onPay = { payDebt = debt }, onLedger = { onOpenLedger(debt.id) })
                            }
                        }
                        if (borrowed.isNotEmpty()) {
                            item { Text(tr("مستحق عليّ"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent) }
                            items(borrowed, key = { "b${it.id}" }) { debt ->
                                DebtRow(debt, onClick = { editDebt = debt }, onPay = { payDebt = debt }, onLedger = { onOpenLedger(debt.id) })
                            }
                        }
                        if (settled.isNotEmpty()) {
                            item { Text(tr("تم سدادها"), style = MaterialTheme.typography.titleMedium, color = Palette.current.textSecondary) }
                            items(settled, key = { "s${it.id}" }) { debt ->
                                DebtRow(debt, onClick = { editDebt = debt }, onPay = { payDebt = debt }, onLedger = { onOpenLedger(debt.id) })
                            }
                        }
                        item { Spacer(Modifier.height(80.dp)) }
                    }
                }
                FinanceTab.BUDGET -> {
                    val totalBudget = budgets.firstOrNull { it.category.isBlank() }
                    val categoryBudgets = budgets.filter { it.category.isNotBlank() }
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            MindyCard(highlighted = true) {
                                Text(tr("ميزانية الشهر"), style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
                                Text(
                                    totalBudget?.let { Money.format(it.amount) } ?: tr("لم تُحدد بعد"),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Palette.current.accent
                                )
                                if (totalBudget != null) {
                                    Spacer(Modifier.height(8.dp))
                                    val fraction = if (totalBudget.amount <= 0) 0f else (expense / totalBudget.amount).toFloat()
                                    ProgressLine(
                                        fraction = fraction,
                                        color = when {
                                            fraction >= 1f -> DangerRed
                                            fraction >= 0.8f -> WarnAmber
                                            else -> SuccessGreen
                                        }
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "المصروف: ${Money.format(expense)} • المتبقي: ${Money.format(totalBudget.amount - expense)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Palette.current.textSecondary
                                    )
                                    if (fraction >= 0.8f) {
                                        Text(
                                            if (fraction >= 1f) tr("تجاوزت الميزانية!") else tr("اقتربت من حد الميزانية"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (fraction >= 1f) DangerRed else WarnAmber,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                        if (comparison.isNotEmpty()) {
                            item {
                                MindyCard {
                                    Text(
                                        tr("مقارنة بالشهر السابق"),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Palette.current.accent
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    comparison.take(5).forEach { row ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                row.category,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Palette.current.textPrimary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                trf(
                                                    "هذا الشهر %s • الشهر السابق %s",
                                                    Money.format(row.current),
                                                    Money.format(row.previous)
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (row.increased) DangerRed else SuccessGreen
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        trf(
                                            "إجمالي الشهر: %s • الشهر السابق: %s",
                                            Money.format(com.mindy.app.util.BudgetCompare.totalCurrent(comparison)),
                                            Money.format(com.mindy.app.util.BudgetCompare.totalPrevious(comparison))
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Palette.current.textSecondary
                                    )
                                }
                            }
                        }
                        if (categoryBudgets.isEmpty()) {
                            item {
                                EmptyState(
                                    title = tr("لا توجد حدود للتصنيفات"),
                                    message = tr("أضف حدًا شهريًا لكل تصنيف لمتابعة إنفاقك بدقة.")
                                )
                            }
                        } else {
                            items(categoryBudgets, key = { it.id }) { budget ->
                                val spent = monthTransactions
                                    .filter { it.type == FinanceRepository.EXPENSE && it.category == budget.category }
                                    .sumOf { it.amount }
                                val fraction = if (budget.amount <= 0) 0f else (spent / budget.amount).toFloat()
                                MindyCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(budget.category, style = MaterialTheme.typography.titleSmall, color = Palette.current.textPrimary)
                                        Text(
                                            "${Money.format(spent)} / ${Money.format(budget.amount)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when {
                                                fraction >= 1f -> DangerRed
                                                fraction >= 0.8f -> WarnAmber
                                                else -> Palette.current.textSecondary
                                            }
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    ProgressLine(
                                        fraction = fraction,
                                        color = when {
                                            fraction >= 1f -> DangerRed
                                            fraction >= 0.8f -> WarnAmber
                                            else -> Palette.current.accent
                                        }
                                    )
                                }
                            }
                        }
                        item { Spacer(Modifier.height(80.dp)) }
                    }
                }
            }
        }
    }

    if (addTransaction) {
        TransactionDialog(
            type = if (tab == FinanceTab.INCOME) FinanceRepository.INCOME else FinanceRepository.EXPENSE,
            initial = null,
            onDismiss = { addTransaction = false },
            onSave = { item -> viewModel.saveTransaction(item) { addTransaction = false } }
        )
    }
    editTransaction?.let { item ->
        TransactionDialog(
            type = item.type,
            initial = item,
            onDismiss = { editTransaction = null },
            onSave = { updated -> viewModel.saveTransaction(updated) { editTransaction = null } }
        )
    }
    if (addDebt) {
        DebtDialog(
            initial = null,
            onDismiss = { addDebt = false },
            onSave = { item -> viewModel.saveDebt(item) { addDebt = false } }
        )
    }
    editDebt?.let { debt ->
        DebtDialog(
            initial = debt,
            onDismiss = { editDebt = null },
            onSave = { updated -> viewModel.saveDebt(updated) { editDebt = null } },
            onDelete = { viewModel.deleteDebt(debt); editDebt = null }
        )
    }
    payDebt?.let { debt ->
        PaymentDialog(
            debt = debt,
            onDismiss = { payDebt = null },
            onPay = { amount ->
                viewModel.addDebtPayment(debt, amount)
                payDebt = null
            }
        )
    }
    if (addBudget) {
        BudgetDialog(
            monthKey = viewModel.monthKey(),
            existing = budgets,
            onDismiss = { addBudget = false },
            onSave = { item -> viewModel.saveBudget(item) { addBudget = false } }
        )
    }
    deletingTransaction?.let { item ->
        ConfirmDialog(
            title = tr("حذف الحركة"),
            message = tr("سيتم حذف الحركة المالية نهائيًا."),
            onConfirm = { viewModel.deleteTransaction(item); deletingTransaction = null },
            onDismiss = { deletingTransaction = null }
        )
    }
}

@Composable
private fun TransactionRow(item: TransactionEntity, onClick: () -> Unit, onDelete: () -> Unit) {
    val isIncome = item.type == FinanceRepository.INCOME
    MindyCard(onClick = onClick, contentPadding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.category, style = MaterialTheme.typography.titleSmall, color = Palette.current.textPrimary)
                if (item.description.isNotBlank()) {
                    Text(item.description, style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary, maxLines = 1)
                }
                Text(Dates.formatDate(item.date), style = MaterialTheme.typography.labelSmall, color = Palette.current.textTertiary)
            }
            Text(
                text = "${if (isIncome) "+" else "-"}${Money.format(item.amount)}",
                style = MaterialTheme.typography.titleSmall,
                color = if (isIncome) SuccessGreen else DangerRed
            )
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = tr("حذف"), tint = Palette.current.textTertiary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun DebtRow(debt: DebtEntity, onClick: () -> Unit, onPay: () -> Unit, onLedger: () -> Unit) {
    val remaining = (debt.amount - debt.paidAmount).coerceAtLeast(0.0)
    MindyCard(onClick = onClick, contentPadding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(debt.personName, style = MaterialTheme.typography.titleSmall, color = Palette.current.textPrimary)
                Text(
                    if (debt.direction == FinanceRepository.LENT) tr("لي") else tr("عليّ"),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (debt.direction == FinanceRepository.LENT) SuccessGreen else DangerRed
                )
                if (debt.note.isNotBlank()) {
                    Text(debt.note, style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary, maxLines = 1)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Money.format(remaining), style = MaterialTheme.typography.titleSmall, color = Palette.current.accent)
                Text(
                    "من ${Money.format(debt.amount)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary
                )
                if (!debt.isSettled) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onLedger) { Text(tr("السجل"), color = Palette.current.textSecondary) }
                        TextButton(onClick = onPay) { Text(tr("سداد"), color = Palette.current.accent) }
                    }
                } else {
                    Text(tr("مسدد"), style = MaterialTheme.typography.labelSmall, color = SuccessGreen)
                }
            }
        }
    }
}

@Composable
fun TransactionDialog(
    type: String,
    initial: TransactionEntity?,
    onDismiss: () -> Unit,
    onSave: (TransactionEntity) -> Unit
) {
    val context = LocalContext.current
    var amount by remember { mutableStateOf(initial?.let { Money.plain(it.amount) } ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var date by remember { mutableStateOf(initial?.date ?: System.currentTimeMillis()) }
    var error by remember { mutableStateOf<String?>(null) }
    val categories = if (type == FinanceRepository.INCOME) incomeCategories else expenseCategories

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = Palette.current.surface, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Column(
                modifier = Modifier
                    .heightIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Text(
                    if (type == FinanceRepository.INCOME) tr("إضافة دخل") else tr("إضافة مصروف"),
                    style = MaterialTheme.typography.titleLarge,
                    color = Palette.current.accent
                )
                Spacer(Modifier.height(10.dp))
                MindyTextField(
                    amount,
                    { amount = it },
                    tr("المبلغ"),
                    keyboardType = KeyboardType.Decimal
                )
                Spacer(Modifier.height(10.dp))
                Text(tr("التصنيف"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { cat ->
                        MindyChip(cat, category == cat) { category = cat }
                    }
                }
                Spacer(Modifier.height(10.dp))
                MindyTextField(description, { description = it }, tr("الوصف (اختياري)"))
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = { pickDate(context, date) { date = it } }) {
                    Text(Dates.formatDate(date), color = Palette.current.accent)
                }
                if (error != null) {
                    Text(error!!, color = DangerRed, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(tr("إلغاء"), color = Palette.current.textSecondary) }
                    TextButton(onClick = {
                        val value = Money.parse(amount)
                        when {
                            value == null || value <= 0 -> error = tr("أدخل مبلغًا صحيحًا أكبر من صفر.")
                            category.isBlank() -> error = tr("اختر تصنيفًا.")
                            else -> onSave(
                                TransactionEntity(
                                    id = initial?.id ?: 0L,
                                    type = type,
                                    amount = value,
                                    category = category,
                                    description = description.trim(),
                                    date = date,
                                    createdAt = initial?.createdAt ?: System.currentTimeMillis()
                                )
                            )
                        }
                    }) { Text(tr("حفظ"), color = Palette.current.accent, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
fun DebtDialog(
    initial: DebtEntity?,
    onDismiss: () -> Unit,
    onSave: (DebtEntity) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var person by remember { mutableStateOf(initial?.personName ?: "") }
    var amount by remember { mutableStateOf(initial?.let { Money.plain(it.amount) } ?: "") }
    var paid by remember { mutableStateOf(initial?.let { Money.plain(it.paidAmount) } ?: "0") }
    var direction by remember { mutableStateOf(initial?.direction ?: FinanceRepository.LENT) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var date by remember { mutableStateOf(initial?.date ?: System.currentTimeMillis()) }
    var dueDate by remember { mutableStateOf(initial?.dueDate) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = Palette.current.surface, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Column(
                modifier = Modifier
                    .heightIn(max = 620.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (initial == null) tr("سلفة أو دين") else tr("تعديل الدين"),
                        style = MaterialTheme.typography.titleLarge,
                        color = Palette.current.accent,
                        modifier = Modifier.weight(1f)
                    )
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.Delete, contentDescription = tr("حذف"), tint = Palette.current.textTertiary)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MindyChip(tr("لي (أنا أقرضت)"), direction == FinanceRepository.LENT) {
                        direction = FinanceRepository.LENT
                    }
                    MindyChip(tr("عليّ (أنا استلفت)"), direction == FinanceRepository.BORROWED) {
                        direction = FinanceRepository.BORROWED
                    }
                }
                Spacer(Modifier.height(10.dp))
                MindyTextField(person, { person = it }, tr("اسم الشخص"))
                Spacer(Modifier.height(10.dp))
                MindyTextField(amount, { amount = it }, tr("المبلغ"), keyboardType = KeyboardType.Decimal)
                Spacer(Modifier.height(10.dp))
                MindyTextField(paid, { paid = it }, tr("المسدد حتى الآن"), keyboardType = KeyboardType.Decimal)
                Spacer(Modifier.height(10.dp))
                MindyTextField(note, { note = it }, tr("ملاحظة (اختياري)"))
                Spacer(Modifier.height(10.dp))
                Row {
                    TextButton(onClick = { pickDate(context, date) { date = it } }) {
                        Text(tr("التاريخ: ${Dates.formatShortDate(date)}"), color = Palette.current.accent)
                    }
                    TextButton(onClick = {
                        pickDate(context, dueDate ?: System.currentTimeMillis()) { dueDate = it }
                    }) {
                        Text(
                            dueDate?.let { "السداد: ${Dates.formatShortDate(it)}" } ?: tr("تاريخ السداد"),
                            color = Palette.current.accent
                        )
                    }
                }
                if (error != null) {
                    Text(error!!, color = DangerRed, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(tr("إلغاء"), color = Palette.current.textSecondary) }
                    TextButton(onClick = {
                        val total = Money.parse(amount)
                        val paidValue = Money.parse(paid) ?: 0.0
                        when {
                            person.isBlank() -> error = tr("اكتب اسم الشخص.")
                            total == null || total <= 0 -> error = tr("أدخل مبلغًا صحيحًا.")
                            paidValue > total -> error = tr("المسدد أكبر من إجمالي المبلغ.")
                            else -> onSave(
                                DebtEntity(
                                    id = initial?.id ?: 0L,
                                    personName = person.trim(),
                                    direction = direction,
                                    amount = total,
                                    paidAmount = paidValue,
                                    date = date,
                                    dueDate = dueDate,
                                    note = note.trim(),
                                    isSettled = paidValue >= total,
                                    createdAt = initial?.createdAt ?: System.currentTimeMillis()
                                )
                            )
                        }
                    }) { Text(tr("حفظ"), color = Palette.current.accent, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
fun PaymentDialog(debt: DebtEntity, onDismiss: () -> Unit, onPay: (Double) -> Unit) {
    var amount by remember { mutableStateOf(Money.plain((debt.amount - debt.paidAmount).coerceAtLeast(0.0))) }
    var error by remember { mutableStateOf<String?>(null) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(color = Palette.current.surface, shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(18.dp)) {
                Text(tr("تسجيل سداد"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                Spacer(Modifier.height(8.dp))
                Text(
                    "المتبقي: ${Money.format((debt.amount - debt.paidAmount).coerceAtLeast(0.0))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.current.textSecondary
                )
                Spacer(Modifier.height(10.dp))
                MindyTextField(amount, { amount = it }, tr("المبلغ المسدد"), keyboardType = KeyboardType.Decimal)
                if (error != null) {
                    Text(error!!, color = DangerRed, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(tr("إلغاء"), color = Palette.current.textSecondary) }
                    TextButton(onClick = {
                        val value = Money.parse(amount)
                        if (value == null || value <= 0) error = tr("أدخل مبلغًا صحيحًا.")
                        else onPay(value)
                    }) { Text(tr("تأكيد"), color = Palette.current.accent, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
fun BudgetDialog(
    monthKey: String,
    existing: List<BudgetEntity>,
    onDismiss: () -> Unit,
    onSave: (BudgetEntity) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val allCategories = incomeCategories + expenseCategories

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = Palette.current.surface, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Column(Modifier.padding(18.dp)) {
                Text(tr("حد الميزانية"), style = MaterialTheme.typography.titleLarge, color = Palette.current.accent)
                Spacer(Modifier.height(4.dp))
                Text(
                    tr("اختر تصنيفًا أو اتركه فارغًا للميزانية الكلية للشهر."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.current.textSecondary
                )
                Spacer(Modifier.height(10.dp))
                MindyTextField(amount, { amount = it }, tr("المبلغ"), keyboardType = KeyboardType.Decimal)
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { MindyChip(tr("الكلية"), category.isBlank()) { category = "" } }
                    items(allCategories) { cat ->
                        MindyChip(cat, category == cat) { category = cat }
                    }
                }
                if (error != null) {
                    Text(error!!, color = DangerRed, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(tr("إلغاء"), color = Palette.current.textSecondary) }
                    TextButton(onClick = {
                        val value = Money.parse(amount)
                        if (value == null || value <= 0) {
                            error = tr("أدخل مبلغًا صحيحًا.")
                        } else {
                            val existingItem = existing.firstOrNull { it.category == category }
                            onSave(
                                BudgetEntity(
                                    id = existingItem?.id ?: 0L,
                                    month = monthKey,
                                    category = category,
                                    amount = value
                                )
                            )
                        }
                    }) { Text(tr("حفظ"), color = Palette.current.accent, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
