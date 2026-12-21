package com.mindy.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.i18n.tr

@Composable
fun MindyCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    containerColor: Color = Palette.current.surface,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val base = if (onClick != null) modifier.clickable { onClick() } else modifier
    Card(
        modifier = base.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = if (highlighted) {
            BorderStroke(1.dp, Palette.current.cardBorderGold)
        } else {
            BorderStroke(1.dp, Palette.current.cardBorder)
        }
    ) {
        // القص على حدود الكارت: أي محتوى أعرض من الكارت بيتقصّ جوّه،
        // ما ينفعش يترسم فوق الكارت اللي بعده أو على الخلفية.
        Column(
            modifier = Modifier
                .clipToBounds()
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(Palette.current.surfaceVariant, RoundedCornerShape(14.dp))
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.ArrowBack,
                    contentDescription = tr("رجوع"),
                    tint = Palette.current.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = Palette.current.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                // السطر الفرعي بيلفّ على سطرين كحد أقصى، عشان النص ما يتقصش على تكبير الخط الكبير.
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.current.textSecondary,
                    maxLines = 2,
                    softWrap = true,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

@Composable
fun MindyScaffold(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    // لو الثيم بيرسم خلفية (صورة المستخدم أو رسمة MINDY)، الشاشة ما تغطّيهاش بلون مصمت.
    val themeBackground = com.mindy.app.ui.theme.LocalThemeBackgroundVisible.current
    Scaffold(
        containerColor = if (themeBackground) androidx.compose.ui.graphics.Color.Transparent else Palette.current.scaffold,
        topBar = { ScreenHeader(title = title, subtitle = subtitle, onBack = onBack, actions = actions) },
        floatingActionButton = floatingActionButton,
        bottomBar = bottomBar,
        content = content
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        color = Palette.current.accent,
        modifier = modifier.padding(bottom = 8.dp)
    )
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    painter: Painter? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(86.dp)
                .background(Palette.current.accent.copy(alpha = 0.06f), androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
                .border(
                    1.dp,
                    Palette.current.accent.copy(alpha = 0.45f),
                    androidx.compose.foundation.shape.RoundedCornerShape(24.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                painter != null -> Icon(
                    painter = painter,
                    contentDescription = null,
                    tint = Palette.current.accent,
                    modifier = Modifier.size(30.dp)
                )
                icon != null -> Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Palette.current.accent,
                    modifier = Modifier.size(30.dp)
                )
                else -> Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = Palette.current.accent,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = Palette.current.textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.current.textSecondary,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .height(46.dp)
                    .background(Palette.current.accent, androidx.compose.foundation.shape.RoundedCornerShape(50))
                    .clickable { onAction() }
                    .padding(horizontal = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text("+", style = MaterialTheme.typography.titleMedium, color = Palette.current.background)
                Spacer(Modifier.width(6.dp))
                Text(actionLabel, style = MaterialTheme.typography.labelLarge, color = Palette.current.background)
            }
        }
        if (secondaryLabel != null && onSecondary != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                secondaryLabel,
                style = MaterialTheme.typography.labelMedium,
                color = Palette.current.textTertiary,
                modifier = Modifier
                    .clickable { onSecondary() }
                    .padding(6.dp)
            )
        }
    }
}

@Composable
fun MindyTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    supporting: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardType: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        supportingText = supporting?.let { { Text(it) } },
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Palette.current.accent,
            unfocusedBorderColor = Palette.current.outline,
            focusedLabelColor = Palette.current.accent,
            cursorColor = Palette.current.accent,
            focusedTextColor = Palette.current.textPrimary,
            unfocusedTextColor = Palette.current.textPrimary,
            focusedContainerColor = Palette.current.surfaceVariant.copy(alpha = 0.4f),
            unfocusedContainerColor = Palette.current.surfaceVariant.copy(alpha = 0.25f)
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun MindyChip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .background(
                color = if (selected) Palette.current.accent.copy(alpha = 0.14f) else Palette.current.surfaceVariant,
                shape = RoundedCornerShape(10.dp)
            )
            .then(
                if (selected) Modifier.border(1.dp, Palette.current.accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                else Modifier
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Palette.current.accent else Palette.current.textSecondary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
fun ColorDot(color: Color, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .background(color, CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .background(Palette.current.background, CircleShape)
            )
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String = tr("حذف"),
    dismissText: String = tr("إلغاء"),
    destructive: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    // صوت ظهور النافذة المنبثقة، من مكوّن واحد فكل النوافذ بتسمعه.
    val dialogContext = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) {
        (dialogContext.applicationContext as? com.mindy.app.MindyApp)
            ?.container?.sounds?.play(com.mindy.app.util.SoundEvent.PAGE_OPEN)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.current.dialogSurface,
        title = { Text(title, color = Palette.current.textPrimary, style = MaterialTheme.typography.titleMedium) },
        text = { Text(message, color = Palette.current.textSecondary, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmText, color = if (destructive) DangerRed else Palette.current.accent, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(dismissText, color = Palette.current.textSecondary) }
        }
    )
}

@Composable
fun InfoRow(label: String, value: String, valueColor: Color = Palette.current.textPrimary) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = valueColor, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ProgressLine(
    fraction: Float,
    color: Color = Palette.current.accent,
    height: Int = 8,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height.dp)
            .background(Palette.current.surfaceVariant, RoundedCornerShape(height.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(height.dp)
                .background(color, RoundedCornerShape(height.dp))
        )
    }
}

@Composable
fun CloseButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.Filled.Close, contentDescription = tr("إغلاق"), tint = Palette.current.textTertiary)
    }
}
