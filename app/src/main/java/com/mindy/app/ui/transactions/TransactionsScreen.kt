package com.mindy.app.ui.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.components.MindyTextField
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.theme.SuccessGreen
import com.mindy.app.util.Dates
import com.mindy.app.util.Money

/** المعاملات: كل الحركات بالتاريخ، ببحث وفلترة بالدخل والمصروف والتحويل. */
@Composable
fun TransactionsScreen(onBack: () -> Unit) {
    val viewModel: TransactionsViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    MindyScaffold(
        title = tr("المعاملات"),
        subtitle = Dates.formatMonthYear(),
        onBack = onBack
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                MindyTextField(
                    value = state.query,
                    onValueChange = viewModel::setQuery,
                    label = tr("ابحث في المعاملات")
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        MindyChip(
                            text = tr("الكل") + " " + state.total,
                            selected = state.kind == null,
                            onClick = { viewModel.setKind(null) }
                        )
                    }
                    item {
                        MindyChip(
                            text = tr("دخل") + " " + (state.counts[TransactionsViewModel.Kind.INCOME] ?: 0),
                            selected = state.kind == TransactionsViewModel.Kind.INCOME,
                            onClick = { viewModel.setKind(TransactionsViewModel.Kind.INCOME) }
                        )
                    }
                    item {
                        MindyChip(
                            text = tr("مصروف") + " " + (state.counts[TransactionsViewModel.Kind.EXPENSE] ?: 0),
                            selected = state.kind == TransactionsViewModel.Kind.EXPENSE,
                            onClick = { viewModel.setKind(TransactionsViewModel.Kind.EXPENSE) }
                        )
                    }
                    item {
                        MindyChip(
                            text = tr("تحويل") + " " + (state.counts[TransactionsViewModel.Kind.TRANSFER] ?: 0),
                            selected = state.kind == TransactionsViewModel.Kind.TRANSFER,
                            onClick = { viewModel.setKind(TransactionsViewModel.Kind.TRANSFER) }
                        )
                    }
                }
            }
            if (state.days.isEmpty()) {
                item {
                    Text(
                        text = tr("مفيش معاملة في الفترة دي"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.current.textSecondary,
                        modifier = Modifier.padding(vertical = 28.dp)
                    )
                }
            } else {
                state.days.forEach { day ->
                    item(key = "d${day.date}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                day.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = Palette.current.textSecondary
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                Money.format(day.net),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (day.net >= 0) SuccessGreen else DangerRed
                            )
                        }
                    }
                    item(key = "c${day.date}") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Palette.current.surface)
                                .border(1.dp, Palette.current.cardBorder, RoundedCornerShape(18.dp))
                        ) {
                            day.rows.forEachIndexed { index, row ->
                                TransactionLine(row)
                                if (index != day.rows.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        thickness = 1.dp,
                                        color = Palette.current.cardBorder
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Text(
                        trf("%s معاملة", state.days.sumOf { it.rows.size }.toString()),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textTertiary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TransactionLine(row: TransactionsViewModel.Row) {
    val color = when (row.kind) {
        TransactionsViewModel.Kind.INCOME -> SuccessGreen
        TransactionsViewModel.Kind.EXPENSE -> DangerRed
        TransactionsViewModel.Kind.TRANSFER -> Palette.current.accent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                row.title,
                style = MaterialTheme.typography.titleMedium,
                color = Palette.current.textPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                row.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textSecondary
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            (if (row.amount > 0) "+" else "") + Money.format(row.amount),
            style = MaterialTheme.typography.titleMedium,
            color = color
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(38.dp)
                .border(1.dp, Palette.current.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when (row.kind) {
                    TransactionsViewModel.Kind.INCOME -> Icons.Filled.KeyboardArrowDown
                    TransactionsViewModel.Kind.EXPENSE -> Icons.Filled.KeyboardArrowUp
                    TransactionsViewModel.Kind.TRANSFER -> Icons.Filled.KeyboardArrowRight
                },
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
