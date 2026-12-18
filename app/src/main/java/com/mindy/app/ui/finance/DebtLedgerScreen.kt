package com.mindy.app.ui.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.DebtPaymentEntity
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.components.MindyTextField
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.theme.SuccessGreen
import com.mindy.app.util.DebtLedger
import com.mindy.app.util.Money
import com.mindy.app.util.toast
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * سجل سداد الدين: الملخص فوق، وبعده كل دفعة بسطرها وتاريخها، وتسجيل دفعة جديدة.
 * الإجمالي المسدد هو رقم الدين المحفوظ؛ السجل بيفسّره بدفعات، وأي مبلغ مسدد قبل
 * وجود السجل بيظهر كسطر منفصل بدل ما يختفي.
 */
@Composable
fun DebtLedgerScreen(debtId: Long, onBack: () -> Unit) {
    val viewModel: DebtLedgerViewModel = viewModel()
    LaunchedEffect(debtId) { viewModel.bind(debtId) }
    val debt by viewModel.debt.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<DebtPaymentEntity?>(null) }

    LaunchedEffect(message) {
        message?.let {
            context.toast(it)
            viewModel.clearMessage()
        }
    }

    MindyScaffold(title = tr("سجل السداد"), onBack = onBack) { padding ->
        val current = debt
        if (current == null) {
            Column(modifier = Modifier.padding(padding).padding(16.dp)) {
                Text(
                    tr("الدين ده مش موجود."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.current.textSecondary
                )
            }
            return@MindyScaffold
        }
        val remaining = DebtLedger.remaining(current)
        val itemized = payments.sumOf { it.amount }
        val untracked = DebtLedger.untracked(current, itemized)

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { LedgerSummary(current, remaining, currency) }
            item {
                Text(
                    tr("الدفعات المسجلة"),
                    style = MaterialTheme.typography.titleSmall,
                    color = Palette.current.accent
                )
            }
            if (payments.isEmpty()) {
                item {
                    Text(
                        tr("مفيش دفعات مفصّلة لسه."),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.current.textSecondary
                    )
                }
            }
            items(payments, key = { it.id }) { payment ->
                PaymentRow(payment, currency, onDelete = { deleting = payment })
            }
            if (untracked > 0.009) {
                item {
                    Text(
                        trf("مسدّد من غير تفصيل: %s (مسجّل على الدين من غير دفعات).", Money.format(untracked, currency)),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.current.textSecondary
                    )
                }
            }
            item {
                if (remaining > 0.0) {
                    TextButton(onClick = { adding = true }) {
                        Text(tr("تسجيل دفعة"), color = Palette.current.accent, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text(
                        tr("الدين مسدد بالكامل"),
                        style = MaterialTheme.typography.bodySmall,
                        color = SuccessGreen
                    )
                }
            }
        }
    }

    val currentDebt = debt
    if (adding && currentDebt != null) {
        PaymentAddDialog(
            debt = currentDebt,
            currency = currency,
            onDismiss = { adding = false },
            onPay = { amount, note ->
                viewModel.addPayment(amount, note)
                adding = false
            }
        )
    }

    deleting?.let { payment ->
        PaymentDeleteDialog(
            payment = payment,
            currency = currency,
            onDismiss = { deleting = null },
            onConfirm = {
                viewModel.deletePayment(payment)
                deleting = null
            }
        )
    }
}

@Composable
private fun LedgerSummary(debt: DebtEntity, remaining: Double, currency: String) {
    MindyCard {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(debt.personName, style = MaterialTheme.typography.titleSmall, color = Palette.current.textPrimary)
                    Text(
                        if (debt.direction == FinanceRepository.LENT) tr("لي") else tr("عليّ"),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (debt.direction == FinanceRepository.LENT) SuccessGreen else DangerRed
                    )
                }
                Text(
                    Money.format(remaining, currency),
                    style = MaterialTheme.typography.titleMedium,
                    color = Palette.current.accent
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                trf("الأصل: %s • المسدد: %s • المتبقي: %s", Money.format(debt.amount, currency), Money.format(debt.paidAmount, currency), Money.format(remaining, currency)),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.current.textSecondary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                dueLabel(debt),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.current.textSecondary
            )
            if (debt.note.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(debt.note, style = MaterialTheme.typography.bodySmall, color = Palette.current.textTertiary)
            }
        }
    }
}

private fun dueLabel(debt: DebtEntity): String {
    val due = debt.dueDate ?: return tr("من غير تاريخ استحقاق")
    if (debt.isSettled) return tr("مسدد")
    val zone = ZoneId.systemDefault()
    val dueDate = Instant.ofEpochMilli(due).atZone(zone).toLocalDate()
    val days = ChronoUnit.DAYS.between(LocalDate.now(), dueDate)
    return when {
        days > 1L -> trf("مستحق بعد %d يوم", days)
        days == 1L -> tr("مستحق بكرة")
        days == 0L -> tr("مستحق النهاردة")
        else -> trf("متأخر %d يوم", -days)
    }
}

@Composable
private fun PaymentRow(payment: DebtPaymentEntity, currency: String, onDelete: () -> Unit) {
    MindyCard(contentPadding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    Money.format(payment.amount, currency),
                    style = MaterialTheme.typography.titleSmall,
                    color = Palette.current.textPrimary
                )
                Text(
                    paymentDate(payment.date),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary
                )
                if (payment.note.isNotBlank()) {
                    Text(payment.note, style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = tr("حذف"), tint = Palette.current.textTertiary)
            }
        }
    }
}

private fun paymentDate(millis: Long): String {
    val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    return String.format("%04d-%02d-%02d", date.year, date.monthValue, date.dayOfMonth)
}

@Composable
private fun PaymentAddDialog(
    debt: DebtEntity,
    currency: String,
    onDismiss: () -> Unit,
    onPay: (Double, String) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val remaining = DebtLedger.remaining(debt)

    Dialog(onDismissRequest = onDismiss) {
        Surface(color = Palette.current.surface, shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(18.dp)) {
                Text(tr("تسجيل دفعة"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                Spacer(Modifier.height(8.dp))
                Text(
                    trf("المتبقي: %s", Money.format(remaining, currency)),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.current.textSecondary
                )
                Spacer(Modifier.height(10.dp))
                MindyTextField(amount, { amount = it }, tr("المبلغ المسدد"), keyboardType = KeyboardType.Decimal)
                Spacer(Modifier.height(8.dp))
                MindyTextField(note, { note = it }, tr("ملاحظة (اختياري)"))
                if (error != null) {
                    Text(error!!, color = DangerRed, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(tr("إلغاء"), color = Palette.current.textSecondary) }
                    TextButton(onClick = {
                        val value = Money.parse(amount)
                        if (value == null || value <= 0.0) {
                            error = tr("أدخل مبلغًا صحيحًا.")
                        } else if (value > remaining + 0.01) {
                            error = trf("المبلغ أكبر من المتبقي (%s).", Money.format(remaining, currency))
                        } else {
                            onPay(value, note)
                        }
                    }) { Text(tr("تأكيد"), color = Palette.current.accent, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun PaymentDeleteDialog(
    payment: DebtPaymentEntity,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(color = Palette.current.surface, shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(18.dp)) {
                Text(tr("حذف دفعة"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                Spacer(Modifier.height(8.dp))
                Text(
                    trf("هتتحذف دفعة %s، والمبلغ المسدد هيقل بقيمتها. الدين نفسه هيفضل.", Money.format(payment.amount, currency)),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.current.textSecondary
                )
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(tr("إلغاء"), color = Palette.current.textSecondary) }
                    TextButton(onClick = onConfirm) {
                        Text(tr("حذف"), color = DangerRed, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
