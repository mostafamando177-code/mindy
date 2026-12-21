package com.mindy.app.ui.wallets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.res.painterResource
import com.mindy.app.R
import com.mindy.app.ui.components.ProgressLine
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import com.mindy.app.ui.i18n.trf
import com.mindy.app.ui.i18n.walletDisplayName
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.util.toast
import com.mindy.app.ui.theme.Palette
import com.mindy.app.util.Money

/**
 * شاشة المحافظ: رصيد كل محفظة محسوب من الحركات الفعلية، وتحويل بين محفظتين.
 * الرصيد لا يُخزَّن رقماً ثابتاً حتى لا يختلف عن الحركات.
 */
@Composable
fun WalletsScreen() {
    val viewModel: WalletsViewModel = viewModel()
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val wallets = snapshot.wallets
    val balances = snapshot.balances
    val total = snapshot.total
    val net = snapshot.net

    var adding by remember { mutableStateOf(false) }
    var transferring by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<WalletEntity?>(null) }
    var editing by remember { mutableStateOf<WalletEntity?>(null) }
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
        subtitle = tr("إجمالي ") + Money.format(net),
        actions = {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(Palette.current.accent, RoundedCornerShape(14.dp))
                    .clickable { adding = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Add, contentDescription = tr("إضافة محفظة"), tint = Palette.current.background, modifier = Modifier.size(20.dp))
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            tr("صافي الرصيد"),
                            style = MaterialTheme.typography.titleMedium,
                            color = Palette.current.textPrimary
                        )
                        Spacer(Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .background(Palette.current.accent.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                trf("%s محافظ", wallets.size.toString()),
                                style = MaterialTheme.typography.labelSmall,
                                color = Palette.current.accent
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        Money.format(net),
                        style = com.mindy.app.ui.theme.NumberStyle,
                        color = if (net < 0) DangerRed else Palette.current.accent
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        tr("رصيد المحفظة النقدية، ونفس رقم الرئيسية"),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textTertiary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        tr("إجمالي كل المحافظ: ") + Money.format(total),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .background(Palette.current.surfaceVariant, RoundedCornerShape(14.dp))
                                .then(
                                    if (wallets.size >= 2) Modifier.clickable { transferring = true }
                                    else Modifier
                                )
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("↗", style = MaterialTheme.typography.labelLarge, color = if (wallets.size >= 2) Palette.current.accent else Palette.current.textTertiary)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                tr("تحويل"),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (wallets.size >= 2) Palette.current.textPrimary else Palette.current.textTertiary
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .background(Palette.current.accent, RoundedCornerShape(14.dp))
                                .clickable { adding = true }
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = Palette.current.background, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(tr("إضافة محفظة"), style = MaterialTheme.typography.labelLarge, color = Palette.current.background)
                        }
                    }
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
                val balance = balances[wallet.id] ?: 0.0
                val share = if (total == 0.0) 0f else (kotlin.math.abs(balance) / kotlin.math.abs(total)).toFloat().coerceIn(0f, 1f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Palette.current.surface)
                        .border(1.dp, Palette.current.cardBorder, RoundedCornerShape(18.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .background(Palette.current.accent.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(
                                id = when (wallet.kind) {
                                    WalletEntity.KIND_BANK -> R.drawable.ic_chart
                                    WalletEntity.KIND_EWALLET -> R.drawable.ic_folder
                                    else -> R.drawable.ic_wallet
                                }
                            ),
                            contentDescription = null,
                            tint = Palette.current.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            walletDisplayName(wallet),
                            style = MaterialTheme.typography.titleMedium,
                            color = Palette.current.textPrimary
                        )
                        Text(
                            kindLabel(wallet.kind) + " · " + tr("افتتاحي ") + Money.format(wallet.openingBalance),
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.current.textSecondary
                        )
                        Spacer(Modifier.height(6.dp))
                        ProgressLine(
                            fraction = share,
                            color = if (balance < 0) DangerRed else Palette.current.accent,
                            height = 4
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            Money.format(balance),
                            style = MaterialTheme.typography.titleLarge,
                            color = if (balance < 0) DangerRed else Palette.current.accent
                        )
                        Row {
                            IconButton(onClick = { editing = wallet }) {
                                Icon(Icons.Filled.Edit, contentDescription = tr("تعديل الرصيد"), tint = Palette.current.textSecondary, modifier = Modifier.size(16.dp))
                            }
                            if (!wallet.isDefault) {
                                IconButton(onClick = { deleting = wallet }) {
                                    Icon(Icons.Filled.Delete, contentDescription = tr("حذف"), tint = DangerRed, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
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
    editing?.let { wallet ->
        AmountEditorDialog(
            wallet = wallet,
            current = balances[wallet.id] ?: 0.0,
            onDismiss = { editing = null },
            onSave = { value ->
                viewModel.setAmount(wallet, value)
                editing = null
            }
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

/** تعديل رصيد المحفظة باليد: نفس الطريقة للمحفظة النقدية والإلكترونية. */
@Composable
private fun AmountEditorDialog(
    wallet: WalletEntity,
    current: Double,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    var amount by remember(wallet.id) { mutableStateOf(Money.plain(current)) }
    val parsed = amount.trim().toDoubleOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.current.surface,
        title = { Text(tr("تعديل رصيد المحفظة"), color = Palette.current.textPrimary) },
        text = {
            Column {
                Text(
                    walletDisplayName(wallet) + " · " + kindLabel(wallet.kind),
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.current.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                MindyTextField(amount, { amount = it }, tr("الرصيد الجديد"), keyboardType = KeyboardType.Decimal)
                Spacer(Modifier.height(6.dp))
                Text(
                    tr("الرقم اللي تكتبه هو رصيد المحفظة النهائي. الحركات المسجّلة مش بتتغير، والفرق بيتحسب في الرصيد الافتتاحي."),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { parsed?.let(onSave) },
                enabled = parsed != null
            ) { Text(tr("حفظ"), color = Palette.current.accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("إلغاء"), color = Palette.current.textSecondary) } }
    )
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
