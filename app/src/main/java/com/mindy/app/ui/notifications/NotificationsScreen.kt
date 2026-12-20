package com.mindy.app.ui.notifications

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mindy.app.MindyApp
import com.mindy.app.data.db.NotificationEntity
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.theme.SuccessGreen
import com.mindy.app.util.Dates
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * شاشة الإشعارات: كل إشعار طلع فعلاً من التطبيق، محفوظ محليًا، الأحدث فوق،
 * مقسّم «اليوم» و«أقدم»، مع تعليم مقروء ومسح للسجل. مفيش أي إشعار مزيف.
 */
@Composable
fun NotificationsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { (context.applicationContext as? MindyApp)?.container?.notifications }
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<NotificationEntity>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    suspend fun reload() {
        items = repo?.recent() ?: emptyList()
        loaded = true
    }

    LaunchedEffect(repo) { reload() }

    val unread = items.count { !it.isRead }
    val today = LocalDate.now()
    val zone = ZoneId.systemDefault()
    fun dayOf(item: NotificationEntity): LocalDate =
        Instant.ofEpochMilli(item.at).atZone(zone).toLocalDate()

    val todayItems = items.filter { dayOf(it) == today }
    val olderItems = items.filter { dayOf(it) != today }

    MindyScaffold(
        title = tr("الإشعارات"),
        subtitle = if (unread > 0) trf("%s غير مقروءة", unread.toString()) else tr("كل الإشعارات مقروءة"),
        onBack = onBack,
        actions = {
            if (items.isNotEmpty()) {
                IconAction(Icons.Filled.Check, tr("تعليم الكل مقروء"), "notifications_read_all") {
                    scope.launch {
                        repo?.markAllRead()
                        items = items.map { it.copy(isRead = true) }
                    }
                }
                Spacer(Modifier.width(6.dp))
                IconAction(Icons.Filled.Delete, tr("مسح"), "notifications_clear") { confirmClear = true }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("notifications_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (loaded && items.isEmpty()) item { EmptyNotifications() }
            if (todayItems.isNotEmpty()) {
                item { SectionLabel(tr("اليوم")) }
                items(todayItems, key = { it.id }) { item ->
                    NotificationRow(item) {
                        scope.launch {
                            repo?.markRead(item.id)
                            items = items.map { if (it.id == item.id) it.copy(isRead = true) else it }
                        }
                    }
                }
            }
            if (olderItems.isNotEmpty()) {
                item { SectionLabel(tr("أقدم")) }
                items(olderItems, key = { it.id }) { item ->
                    NotificationRow(item) {
                        scope.launch {
                            repo?.markRead(item.id)
                            items = items.map { if (it.id == item.id) it.copy(isRead = true) else it }
                        }
                    }
                }
            }
        }

        if (confirmClear) {
            ClearDialog(
                onConfirm = {
                    scope.launch {
                        repo?.clear()
                        items = emptyList()
                        confirmClear = false
                    }
                },
                onDismiss = { confirmClear = false }
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = Palette.current.textTertiary,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
    )
}

@Composable
private fun IconAction(icon: ImageVector, label: String, tag: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .background(Palette.current.surfaceVariant, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = Palette.current.accent, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun NotificationRow(item: NotificationEntity, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Palette.current.surface, RoundedCornerShape(16.dp))
            .border(
                1.dp,
                if (item.isRead) Palette.current.cardBorder else Palette.current.accent.copy(alpha = 0.45f),
                RoundedCornerShape(16.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("notification_${item.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val tint = when (item.channel) {
            "habits" -> SuccessGreen
            else -> Palette.current.accent
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(tint.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when (item.channel) {
                    "backup" -> Icons.Filled.Refresh
                    "habits" -> Icons.Filled.Star
                    "timers" -> Icons.Filled.Warning
                    else -> Icons.Filled.Notifications
                },
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = Palette.current.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.body.isNotBlank()) {
                Text(
                    text = item.body,
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = Dates.formatTime(item.at),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textTertiary
            )
            if (!item.isRead) {
                Spacer(Modifier.height(4.dp))
                Box(modifier = Modifier.size(7.dp).background(Palette.current.accent, CircleShape))
            }
        }
    }
}

@Composable
private fun EmptyNotifications() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 60.dp)
            .testTag("notifications_empty"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(Palette.current.surfaceVariant, RoundedCornerShape(24.dp))
                .border(1.dp, Palette.current.cardBorder, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Notifications,
                contentDescription = null,
                tint = Palette.current.accent,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(tr("مفيش إشعارات لسه"), style = MaterialTheme.typography.titleMedium, color = Palette.current.textPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            tr("أي تنبيه يطلع من التطبيق — تذكير، مؤقت، أو نتيجة نسخة احتياطية — هيظهر هنا."),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.current.textSecondary,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
    }
}

@Composable
private fun ClearDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Palette.current.background.copy(alpha = 0.66f))
            .clickable { onDismiss() }
            .testTag("notifications_clear_dialog"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .background(Palette.current.surface, RoundedCornerShape(24.dp))
                .border(1.dp, Palette.current.cardBorder, RoundedCornerShape(24.dp))
                .clickable(enabled = false) {}
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(tr("مسح كل الإشعارات؟"), style = MaterialTheme.typography.titleLarge, color = Palette.current.textPrimary)
            Spacer(Modifier.height(6.dp))
            Text(
                tr("السجل هيتفضّى. الإشعارات نفسها مش هتتأثر في شريط النظام."),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.current.textSecondary
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .background(Palette.current.surfaceVariant, RoundedCornerShape(14.dp))
                        .clickable { onDismiss() }
                        .testTag("notifications_clear_cancel"),
                    contentAlignment = Alignment.Center
                ) { Text(tr("إلغاء"), style = MaterialTheme.typography.labelLarge, color = Palette.current.textPrimary) }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .background(Palette.current.accent, RoundedCornerShape(14.dp))
                        .clickable { onConfirm() }
                        .testTag("notifications_clear_confirm"),
                    contentAlignment = Alignment.Center
                ) { Text(tr("امسح"), style = MaterialTheme.typography.labelLarge, color = Palette.current.background) }
            }
        }
    }
}
