package com.mindy.app.ui.search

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Menu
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
import com.mindy.app.R
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.components.MindyTextField
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf
import com.mindy.app.ui.theme.Palette

/** البحث الشامل: نص واحد يلف على المهام والمواعيد والمعاملات والملاحظات. */
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenKind: (SearchViewModel.Kind) -> Unit,
    initialQuery: String = ""
) {
    val viewModel: SearchViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank()) viewModel.setQuery(initialQuery)
    }

    MindyScaffold(title = tr("البحث الشامل"), subtitle = tr("في كل التطبيق"), onBack = onBack) { padding ->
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
                    label = tr("ابحث عن أي حاجة")
                )
            }
            if (state.query.isNotBlank()) {
                item {
                    val total = state.counts.values.sum()
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            MindyChip(tr("الكل") + " " + total, state.kind == null) { viewModel.setKind(null) }
                        }
                        item {
                            MindyChip(tr("مهام") + " " + (state.counts[SearchViewModel.Kind.TASKS] ?: 0), state.kind == SearchViewModel.Kind.TASKS) {
                                viewModel.setKind(SearchViewModel.Kind.TASKS)
                            }
                        }
                        item {
                            MindyChip(tr("مواعيد") + " " + (state.counts[SearchViewModel.Kind.EVENTS] ?: 0), state.kind == SearchViewModel.Kind.EVENTS) {
                                viewModel.setKind(SearchViewModel.Kind.EVENTS)
                            }
                        }
                        item {
                            MindyChip(tr("معاملات") + " " + (state.counts[SearchViewModel.Kind.TRANSACTIONS] ?: 0), state.kind == SearchViewModel.Kind.TRANSACTIONS) {
                                viewModel.setKind(SearchViewModel.Kind.TRANSACTIONS)
                            }
                        }
                        item {
                            MindyChip(tr("ملاحظات") + " " + (state.counts[SearchViewModel.Kind.NOTES] ?: 0), state.kind == SearchViewModel.Kind.NOTES) {
                                viewModel.setKind(SearchViewModel.Kind.NOTES)
                            }
                        }
                    }
                }
                if (state.groups.isEmpty()) {
                    item {
                        Text(
                            tr("مفيش نتائج بالكلمة دي"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.current.textSecondary,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    }
                } else {
                    state.groups.forEach { group ->
                        item(key = "h${group.kind}") {
                            Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(group.title, style = MaterialTheme.typography.titleSmall, color = Palette.current.textPrimary)
                                Spacer(Modifier.weight(1f))
                                Text(trf("%s نتيجة", group.hits.size.toString()), style = MaterialTheme.typography.labelSmall, color = Palette.current.accent)
                            }
                        }
                        item(key = "g${group.kind}") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Palette.current.surface)
                                    .border(1.dp, Palette.current.cardBorder, RoundedCornerShape(18.dp))
                            ) {
                                group.hits.forEach { hit ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenKind(group.kind) }
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .border(1.dp, Palette.current.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            when (group.kind) {
                                                SearchViewModel.Kind.TASKS -> Icon(Icons.Filled.CheckCircle, null, tint = Palette.current.accent, modifier = Modifier.size(18.dp))
                                                SearchViewModel.Kind.EVENTS -> Icon(Icons.Filled.DateRange, null, tint = Palette.current.accent, modifier = Modifier.size(18.dp))
                                                SearchViewModel.Kind.TRANSACTIONS -> Icon(
                                                    painter = androidx.compose.ui.res.painterResource(R.drawable.ic_wallet),
                                                    contentDescription = null,
                                                    tint = Palette.current.accent,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                SearchViewModel.Kind.NOTES -> Icon(Icons.Filled.Menu, null, tint = Palette.current.accent, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(hit.title, style = MaterialTheme.typography.titleSmall, color = Palette.current.textPrimary, maxLines = 1)
                                            Text(hit.subtitle, style = MaterialTheme.typography.labelSmall, color = Palette.current.textSecondary, maxLines = 1)
                                        }
                                        Icon(Icons.Filled.KeyboardArrowLeft, null, tint = Palette.current.textTertiary)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    Text(
                        tr("اكتب أي كلمة، وهنلف بيها على المهام والمواعيد والمعاملات والملاحظات."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.current.textSecondary,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                }
            }
        }
    }
}
