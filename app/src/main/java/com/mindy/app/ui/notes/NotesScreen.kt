package com.mindy.app.ui.notes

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.data.db.NoteEntity
import com.mindy.app.ui.components.ColorDot
import com.mindy.app.ui.components.ConfirmDialog
import com.mindy.app.ui.components.EmptyState
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.components.MindyTextField
import com.mindy.app.ui.theme.NoteColors
import com.mindy.app.util.Dates
import com.mindy.app.util.toast
import com.mindy.app.util.writeTextToUri
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.i18n.tr

@Composable
fun NotesScreen() {
    val viewModel: NotesViewModel = viewModel()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<NoteEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<NoteEntity?>(null) }

    MindyScaffold(
        title = tr("الملاحظات"),
        subtitle = "${notes.size} ملاحظة",
        floatingActionButton = {
            FloatingActionButton(
                onClick = { creating = true },
                containerColor = Palette.current.accent,
                contentColor = Palette.current.background
            ) { Icon(Icons.Filled.Add, contentDescription = tr("ملاحظة جديدة")) }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            MindyTextField(
                value = query,
                onValueChange = viewModel::setQuery,
                label = tr("ابحث في الملاحظات"),
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            if (notes.isEmpty()) {
                EmptyState(
                    title = tr("لا توجد ملاحظات"),
                    message = tr("اكتب أفكارك ومهامك السريعة في مكان واحد.")
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(notes, key = { it.id }) { note ->
                        NoteCard(
                            note = note,
                            onClick = { editing = note },
                            onPin = { viewModel.togglePin(note) }
                        )
                    }
                }
            }
        }
    }

    if (creating) {
        NoteEditorDialog(
            initial = null,
            onDismiss = { creating = false },
            onSave = { note -> viewModel.save(note) },
            onDelete = null
        )
    }
    editing?.let { note ->
        NoteEditorDialog(
            initial = note,
            onDismiss = { editing = null },
            onSave = { updated -> viewModel.save(updated) },
            onDelete = {
                viewModel.delete(note)
                editing = null
            }
        )
    }
    deleting?.let { note ->
        ConfirmDialog(
            title = tr("حذف الملاحظة"),
            message = tr("سيتم حذف الملاحظة نهائيًا."),
            onConfirm = {
                viewModel.delete(note)
                deleting = null
            },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun NoteCard(note: NoteEntity, onClick: () -> Unit, onPin: () -> Unit) {
    val color = NoteColors[note.colorIndex.coerceIn(0, NoteColors.lastIndex)]
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(color, RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = note.title.ifBlank { tr("بدون عنوان") },
                style = MaterialTheme.typography.titleSmall,
                color = Palette.current.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (note.isPinned) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = tr("مثبتة"),
                    tint = Palette.current.accent,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable { onPin() }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = note.content.ifBlank { "..." },
            style = MaterialTheme.typography.bodySmall,
            color = Palette.current.textSecondary,
            maxLines = 5,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .background(Palette.current.surfaceVariant.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(note.category, style = MaterialTheme.typography.labelSmall, color = Palette.current.textTertiary)
            }
            Spacer(Modifier.width(6.dp))
            Text(
                Dates.formatShortDate(note.updatedAt),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textTertiary
            )
        }
    }
}

@Composable
fun NoteEditorDialog(
    initial: NoteEntity?,
    onDismiss: () -> Unit,
    onSave: (NoteEntity) -> Unit,
    onDelete: (() -> Unit)?
) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var noteId by remember { mutableStateOf(initial?.id ?: 0L) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var content by remember { mutableStateOf(initial?.content ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: tr("عام")) }
    var colorIndex by remember { mutableStateOf(initial?.colorIndex ?: 0) }
    var pinned by remember { mutableStateOf(initial?.isPinned ?: false) }
    var savedOnce by remember { mutableStateOf(false) }

    val createdAt = initial?.createdAt ?: System.currentTimeMillis()

    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    writeTextToUri(context, uri, "${title.ifBlank { tr("ملاحظة") }}\n\n$content")
                    context.toast(tr("تم تصدير الملاحظة"))
                } catch (e: Exception) {
                    context.toast("تعذر التصدير: ${e.message}")
                }
            }
        }
    }

    LaunchedEffect(title, content, category, colorIndex, pinned) {
        if (!savedOnce) return@LaunchedEffect
        delay(700)
        onSave(
            NoteEntity(
                id = noteId,
                title = title.trim(),
                content = content,
                category = category.ifBlank { tr("عام") },
                colorIndex = colorIndex,
                isPinned = pinned,
                createdAt = createdAt,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Palette.current.surface,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (initial == null) tr("ملاحظة جديدة") else tr("تعديل الملاحظة"),
                        style = MaterialTheme.typography.titleLarge,
                        color = Palette.current.accent,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        pinned = !pinned
                        savedOnce = true
                    }) {
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = tr("تثبيت"),
                            tint = if (pinned) Palette.current.accent else Palette.current.textTertiary
                        )
                    }
                    IconButton(onClick = {
                        exportLauncher.launch("note-${System.currentTimeMillis()}.txt")
                    }) {
                        Icon(Icons.Filled.Share, contentDescription = tr("تصدير"), tint = Palette.current.textTertiary)
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.Delete, contentDescription = tr("حذف"), tint = Palette.current.textTertiary)
                        }
                    }
                }
                MindyTextField(title, { title = it; savedOnce = true }, tr("العنوان"))
                Spacer(Modifier.height(10.dp))
                MindyTextField(
                    content,
                    { content = it; savedOnce = true },
                    tr("اكتب ملاحظتك..."),
                    singleLine = false,
                    minLines = 6
                )
                Spacer(Modifier.height(12.dp))
                MindyTextField(category, { category = it; savedOnce = true }, tr("التصنيف"))
                Spacer(Modifier.height(10.dp))
                Text(tr("اللون"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(NoteColors.size) { index ->
                        ColorDot(
                            color = NoteColors[index],
                            selected = colorIndex == index,
                            onClick = { colorIndex = index; savedOnce = true }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = {
                        if (title.isNotBlank() || content.isNotBlank()) {
                            onSave(
                                NoteEntity(
                                    id = noteId,
                                    title = title.trim(),
                                    content = content,
                                    category = category.ifBlank { tr("عام") },
                                    colorIndex = colorIndex,
                                    isPinned = pinned,
                                    createdAt = createdAt,
                                    updatedAt = System.currentTimeMillis()
                                )
                            )
                        }
                        onDismiss()
                    }) {
                        Text(tr("تم"), color = Palette.current.accent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
