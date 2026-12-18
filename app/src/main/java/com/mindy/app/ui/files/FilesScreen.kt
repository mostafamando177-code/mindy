package com.mindy.app.ui.files

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.data.db.FileEntryEntity
import com.mindy.app.data.db.FileSourceEntity
import com.mindy.app.ui.components.ConfirmDialog
import com.mindy.app.ui.components.EmptyState
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.components.MindyTextField
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.util.humanFileSize
import com.mindy.app.util.toast
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.i18n.tr

private val fileCategories = listOf(tr("الكل"), tr("عام"), tr("عمل"), tr("شخصي"), tr("فواتير"), tr("تعليم"), tr("أخرى"))

@Composable
fun FilesScreen() {
    val viewModel: FilesViewModel = viewModel()
    val context = LocalContext.current
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val files by viewModel.visibleFiles.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val category by viewModel.category.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    var categorize by remember { mutableStateOf<FileEntryEntity?>(null) }
    var removeSource by remember { mutableStateOf<FileSourceEntity?>(null) }

    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) viewModel.addFolder(uri)
    }

    LaunchedEffect(message) {
        message?.let {
            context.toast(it)
            viewModel.clearMessage()
        }
    }

    MindyScaffold(
        title = tr("إدارة الملفات"),
        subtitle = "${files.size} ملف • ${sources.size} مجلد",
        actions = {
            TextButton(onClick = { viewModel.scanAll() }) { Text(tr("تحديث"), color = Palette.current.accent) }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { folderLauncher.launch(null) },
                containerColor = Palette.current.accent,
                contentColor = Palette.current.background
            ) { Icon(Icons.Filled.Add, contentDescription = tr("إضافة مجلد")) }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (busy) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = Palette.current.accent,
                    trackColor = Palette.current.surfaceVariant
                )
            }
            if (sources.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sources, key = { it.id }) { source ->
                        Row(
                            modifier = Modifier
                                .background(Palette.current.surfaceVariant, RoundedCornerShape(30.dp))
                                .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                source.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = Palette.current.textPrimary
                            )
                            IconButton(onClick = { removeSource = source }, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = tr("إزالة"),
                                    tint = Palette.current.textTertiary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            MindyTextField(
                value = query,
                onValueChange = viewModel::setQuery,
                label = tr("ابحث عن ملف"),
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(fileCategories) { cat ->
                    MindyChip(cat, category == cat) { viewModel.setCategory(cat) }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (sources.isEmpty()) {
                EmptyState(
                    title = tr("لم تُضف مجلدات"),
                    message = tr("أضف مجلدًا من ذاكرة الهاتف لمنح التطبيق صلاحية قراءة ملفاته فقط، بدون صلاحيات تخزين واسعة.")
                )
            } else if (files.isEmpty()) {
                EmptyState(
                    title = tr("لا توجد ملفات مدعومة"),
                    message = tr("الملفات المدعومة: PDF، TXT، DOCX، XLSX. اضغط تحديث لمسح المجلدات.")
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(files, key = { it.id }) { file ->
                        FileRow(
                            file = file,
                            onOpen = {
                                val error = viewModel.openFile(file)
                                if (error != null) context.toast(error)
                            },
                            onCategorize = { categorize = file },
                            onFavorite = { viewModel.toggleFavorite(file) }
                        )
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }

    categorize?.let { file ->
        Dialog(onDismissRequest = { categorize = null }) {
            Surface(color = Palette.current.surface, shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(18.dp)) {
                    Text(tr("تصنيف الملف"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        file.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.current.textSecondary,
                        maxLines = 2
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(fileCategories.filter { it != "الكل" }) { cat ->
                            MindyChip(cat, file.category == cat) {
                                viewModel.setCategory(file, cat)
                                categorize = null
                            }
                        }
                    }
                }
            }
        }
    }
    removeSource?.let { source ->
        ConfirmDialog(
            title = tr("إزالة المجلد"),
            message = tr("سيتم إلغاء صلاحية الوصول لهذا المجلد وإزالة ملفاته من القائمة."),
            confirmText = tr("إزالة"),
            onConfirm = { viewModel.removeSource(source); removeSource = null },
            onDismiss = { removeSource = null }
        )
    }
}

@Composable
private fun FileRow(
    file: FileEntryEntity,
    onOpen: () -> Unit,
    onCategorize: () -> Unit,
    onFavorite: () -> Unit
) {
    MindyCard(onClick = onOpen, contentPadding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(Palette.current.surfaceVariant, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = file.name.substringAfterLast('.', "").uppercase().take(4).ifBlank { "FILE" },
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.accent,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    file.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.current.textPrimary,
                    maxLines = 1
                )
                Text(
                    "${humanFileSize(file.size)} • ${file.category}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textSecondary
                )
            }
            IconButton(onClick = onFavorite) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = tr("مفضل"),
                    tint = if (file.isFavorite) Palette.current.accent else Palette.current.textTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
            TextButton(onClick = onCategorize) {
                Text(tr("تصنيف"), color = Palette.current.accent, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
