package com.mindy.app.ui.projects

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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.data.db.ProjectEntity
import com.mindy.app.ui.components.EmptyState
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.components.MindyTextField
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.ui.theme.Palette

/** المشروعات: تجميع المهام في قوائم، وعدد المهام المفتوحة في كل مشروع. */
@Composable
fun ProjectsScreen() {
    val viewModel: ProjectsViewModel = viewModel()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val counts by viewModel.taskCounts.collectAsStateWithLifecycle()
    val open by viewModel.openCounts.collectAsStateWithLifecycle()

    // الأعداد تُحدَّث عند فتح الصفحة: ربط المهام بالمشروعات بيحصل من شاشة المهام.
    LaunchedEffect(Unit) { viewModel.refresh() }

    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<ProjectEntity?>(null) }

    MindyScaffold(
        title = tr("المشروعات"),
        subtitle = tr("نظّم مهامك في قوائم"),
        floatingActionButton = {
            IconButton(onClick = { adding = true }) {
                Icon(Icons.Filled.Add, contentDescription = tr("مشروع جديد"), tint = Palette.current.accent)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (projects.isEmpty()) {
                item {
                    EmptyState(
                        title = tr("مفيش مشروعات"),
                        message = tr("أضف مشروعك الأول من علامة + فوق، وبعدها اربط بيه مهامك.")
                    )
                }
            }
            items(projects) { project ->
                MindyCard {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                project.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = Palette.current.textPrimary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                tr("المهام: ") + (counts[project.id] ?: 0).toString() +
                                    tr(" • المفتوحة: ") + (open[project.id] ?: 0).toString(),
                                style = MaterialTheme.typography.bodySmall,
                                color = Palette.current.textSecondary
                            )
                        }
                        IconButton(onClick = { deleting = project }) {
                            Icon(Icons.Filled.Delete, contentDescription = tr("حذف"), tint = DangerRed)
                        }
                    }
                }
            }
        }
    }

    if (adding) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(tr("مشروع جديد")) },
            text = { MindyTextField(name, { name = it }, tr("اسم المشروع")) },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) viewModel.save(ProjectEntity(name = name.trim()))
                    adding = false
                }) { Text(tr("حفظ")) }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text(tr("إلغاء")) } }
        )
    }
    deleting?.let { project ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(tr("حذف المشروع")) },
            text = { Text(tr("سيتم حذف المشروع. المهام المرتبطة بيه هتفضل موجودة لكن بدون مشروع.")) },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(project); deleting = null }) {
                    Text(tr("حذف"), color = DangerRed)
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(tr("إلغاء")) } }
        )
    }
}
