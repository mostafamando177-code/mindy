package com.mindy.app.ui.wallets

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.data.db.WalletEntity
import com.mindy.app.ui.components.EmptyState
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.components.MindyTextField
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.walletDisplayName
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.util.toast
import com.mindy.app.ui.theme.Palette
import com.mindy.app.util.Money

/**
 * شاشة المحافظ: رصيد كل محفظة محسوب من الحركات الفعلية، وتحويل بين محفظتين.
 * الرصيد لا يُخزَّن رقمًا ثابتًا حتى لا يختلف عن الحركات.
 */
@Composable
fun WalletsScreen() {
    val viewModel: WalletsViewModel = viewModel()
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val wallets = snapshot.wallets
    val balances = snapshot.balances
    val total = snapshot.total

    var adding by remember { mutableStateOf(false) }
    var transferring by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<WalletEntity?>(null) }
    val message by viewModel.message.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(message) {
        message?.let {
            context.toast(it)
            viewModel.clearMessage()
        }
    }

    MindyScaffold(
        title = tr("المحافظ"),
        subtitle = tr("فلوسك في مكان واحد"),
        floatingActionButton = {
            IconButton(onClick = { adding = true }) {
                Icon(Icons.Filled.Add, contentDescription = tr("إضافة محفظة"), tint = Palette.current.accent)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MindyCard(highlighted = true) {
                    Text(tr("إجمالي الرصيد"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        Money.format(total),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Palette.current.accent
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { transferring = true },
                        enabled = wallets.size >= 2,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Palette.current.accent,
                            contentColor = Palette.current.background
                        )
                    ) { Text(tr("تحويل بين المحافظ")) }
                    if (wallets.size < 2) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            tr("التحويل محتاج محفظتين على الأقل."),
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.current.textTertiary
                        )
                    }
                }
            }

            if (wallets.isEmpty()) {
                item {
                    EmptyState(
                        title = tr("مفيش محافظ بعد"),
                        message = tr("أضف محفظتك الأولى من علامة + فوق.")
                    )
                }
            }

            items(wallets) { wallet ->
                MindyCard {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                walletDisplayName(wallet),
                                style = MaterialTheme.typography.titleMedium,
                                color = Palette.current.textPrimary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                kindLabel(wallet.kind),
                                style = MaterialTheme.typography.labelSmall,
                                color = Palette.current.textTertiary
                            )
                        }
                        if (!wallet.isDefault) {
                            IconButton(onClick = { deleting = wallet }) {
                                Icon(Icons.Filled.Delete, contentDescription = tr("حذف"), tint = DangerRed)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        tr("الرصيد: ") + Money.format(balances[wallet.id] ?: 0.0),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Palette.current.accent
                    )
                    Text(
                        tr("رصيد افتتاحي: ") + Money.format(wallet.openingBalance),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.current.textSecondary
                    )
                }
            }
        }
    }

    if (adding) {
        WalletEditorDialog(
            onDismiss = { adding = false },
            onSave = { viewModel.save(it); adding = false }
        )
    }
    if (transferring) {
        TransferDialog(
            wallets = wallets,
            onDismiss = { transferring = false },
            onConfirm = { from, to, amount ->
                viewModel.transfer(from, to, amount)
                transferring = false
            }
        )
    }
    deleting?.let { wallet ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(tr("حذف المحفظة")) },
            text = { Text(tr("المحفظة اللي عليها حركات أو تحويلات مش هتتحذف، عشان مفيش حركة تفضل بدون محفظة. انقل حركاتها الأول.")) },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(wallet); deleting = null }) {
                    Text(tr("حذف"), color = DangerRed)
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(tr("إلغاء")) } }
        )
    }
}

private fun kindLabel(kind: String): String = when (kind) {
    WalletEntity.KIND_BANK -> tr("بنك")
    WalletEntity.KIND_EWALLET -> tr("محفظة إلكترونية")
    else -> tr("نقدية")
}

@Composable
private fun WalletEditorDialog(onDismiss: () -> Unit, onSave: (WalletEntity) -> Unit) {
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(WalletEntity.KIND_CASH) }
    var opening by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("محفظة جديدة")) },
        text = {
            Column {
                MindyTextField(name, { name = it }, tr("اسم المحفظة"))
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MindyChip(tr("نقدية"), kind == WalletEntity.KIND_CASH) { kind = WalletEntity.KIND_CASH }
                    MindyChip(tr("محفظة إلكترونية"), kind == WalletEntity.KIND_EWALLET) { kind = WalletEntity.KIND_EWALLET }
                    MindyChip(tr("بنك"), kind == WalletEntity.KIND_BANK) { kind = WalletEntity.KIND_BANK }
                }
                Spacer(Modifier.height(8.dp))
                MindyTextField(opening, { opening = it }, tr("رصيد افتتاحي"), keyboardType = KeyboardType.Decimal)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    WalletEntity(
                        name = if (name.isBlank()) tr("محفظة") else name.trim(),
                        kind = kind,
                        openingBalance = opening.trim().toDoubleOrNull() ?: 0.0,
                        usesDefaultName = false
                    )
                )
            }) { Text(tr("حفظ")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("إلغاء")) } }
    )
}

@Composable
private fun TransferDialog(
    wallets: List<WalletEntity>,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long, Double) -> Unit
) {
    var fromId by remember { mutableStateOf(wallets.firstOrNull()?.id ?: 0L) }
    var toId by remember { mutableStateOf(wallets.getOrNull(1)?.id ?: 0L) }
    var amount by remember { mutableStateOf("") }
    val valid = fromId != 0L && toId != 0L && fromId != toId && (amount.trim().toDoubleOrNull() ?: 0.0) > 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("تحويل بين المحافظ")) },
        text = {
            Column {
                Text(tr("من"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    wallets.forEach { wallet ->
                        MindyChip(walletDisplayName(wallet), fromId == wallet.id) { fromId = wallet.id }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(tr("إلى"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    wallets.forEach { wallet ->
                        MindyChip(walletDisplayName(wallet), toId == wallet.id) { toId = wallet.id }
                    }
                }
                Spacer(Modifier.height(10.dp))
                MindyTextField(amount, { amount = it }, tr("المبلغ"), keyboardType = KeyboardType.Decimal)
                if (fromId == toId) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        tr("اختر محفظتين مختلفتين."),
                        style = MaterialTheme.typography.labelSmall,
                        color = DangerRed
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = { onConfirm(fromId, toId, amount.trim().toDouble()) }
            ) { Text(tr("تحويل")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("إلغاء")) } }
    )
}
