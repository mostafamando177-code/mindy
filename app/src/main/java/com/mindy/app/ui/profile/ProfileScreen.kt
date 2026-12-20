package com.mindy.app.ui.profile

import kotlinx.coroutines.launch

import com.mindy.app.ui.components.MindyChip
import com.mindy.app.MindyApp

import androidx.compose.ui.graphics.asImageBitmap

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.BuildConfig
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf
import com.mindy.app.ui.theme.Palette

/** الملف الشخصي: صورة عامة عن حسابك وأرقامك، وكل صف بيفتح الإعدادات. */
@Composable
fun ProfileScreen(onBack: () -> Unit, onOpenSettings: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val avatarStore = remember { (context.applicationContext as MindyApp).container.avatar }
    val avatarPathState = avatarStore.path
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    val viewModel: ProfileViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    MindyScaffold(title = tr("الملف الشخصي"), onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Palette.current.accent.copy(alpha = 0.16f),
                                    Palette.current.surface
                                )
                            )
                        )
                        .border(1.dp, Palette.current.cardBorderGold, RoundedCornerShape(22.dp))
                        .padding(vertical = 20.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val avatarPath by avatarPathState.collectAsStateWithLifecycle()
                    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
                        androidx.activity.result.contract.ActivityResultContracts.GetContent()
                    ) { uri ->
                        if (uri != null) scope.launch { avatarStore.saveFromUri(uri) }
                    }
                    val bitmap = remember(avatarPath) {
                        avatarPath?.let { path ->
                            runCatching {
                                android.graphics.BitmapFactory.decodeFile(path)?.asImageBitmap()
                            }.getOrNull()
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(50))
                            .border(1.dp, Palette.current.accent.copy(alpha = 0.6f), RoundedCornerShape(50))
                            .clickable { picker.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = tr("صورة الملف الشخصي"),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(50))
                            )
                        } else {
                            Text(
                                state.name.trim().take(1).ifBlank { "م" },
                                style = MaterialTheme.typography.displaySmall,
                                color = Palette.current.accent
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MindyChip(text = tr("تغيير الصورة"), selected = false) { picker.launch("image/*") }
                        if (bitmap != null) {
                            MindyChip(text = tr("إزالة الصورة"), selected = false) { avatarStore.clear() }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        state.name.ifBlank { tr("بدون اسم") },
                        style = MaterialTheme.typography.headlineSmall,
                        color = Palette.current.textPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        tr("بياناتك كلها على جهازك، بدون حساب ولا سحابة."),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .background(Palette.current.accent.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                "MINDY " + BuildConfig.VERSION_NAME,
                                style = MaterialTheme.typography.labelSmall,
                                color = Palette.current.accent
                            )
                        }
                        Box(
                            modifier = Modifier
                                .background(Palette.current.surfaceVariant, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                tr("العملة ") + state.currency,
                                style = MaterialTheme.typography.labelSmall,
                                color = Palette.current.textSecondary
                            )
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(tr("محافظ"), state.wallets.toString(), Modifier.weight(1f))
                    StatCard(tr("مهام"), state.tasks.toString(), Modifier.weight(1f))
                    StatCard(tr("عادات"), state.habits.toString(), Modifier.weight(1f))
                }
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Palette.current.surface, RoundedCornerShape(18.dp))
                ) {
                    ProfileRow(tr("البيانات الشخصية"), tr("الاسم والعملة"), Icons.Filled.Person, onOpenSettings)
                    ProfileRow(tr("المظهر والألوان"), tr("الثيم والخلفية والألوان"), Icons.Filled.Settings, onOpenSettings)
                    ProfileRow(tr("اللغة والمنطقة"), tr("العربية أو الإنجليزية"), Icons.Filled.Settings, onOpenSettings)
                    ProfileRow(tr("الخصوصية"), tr("قفل التطبيق والنسخ الاحتياطي"), Icons.Filled.Lock, onOpenSettings)
                }
            }
            item {
                Text(
                    trf("الأرقام دي محسوبة من بياناتك الحالية: %s محفظة، %s مهمة، %s عادة.", state.wallets.toString(), state.tasks.toString(), state.habits.toString()),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary
                )
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(Palette.current.surface, RoundedCornerShape(18.dp))
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = Palette.current.textPrimary)
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Palette.current.textSecondary)
    }
}

@Composable
private fun ProfileRow(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(Palette.current.surfaceVariant, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Palette.current.accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.current.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Palette.current.textSecondary)
        }
        Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = null, tint = Palette.current.textTertiary)
    }
}
