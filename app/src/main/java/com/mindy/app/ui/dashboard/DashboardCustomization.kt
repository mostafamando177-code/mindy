package com.mindy.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf
import com.mindy.app.ui.theme.Palette

/** شاشة «إدارة الأدوات»: تشغيل/إخفاء كل أداة، وشوفة الحجم الحالي، واستعادة المخفي. */
/** زر صغير لزيادة/تقليل العرض درجة واحدة. */
@Composable
private fun StepButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .background(Palette.current.surfaceVariant, RoundedCornerShape(10.dp))
            .border(1.dp, Palette.current.cardBorder, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled) { onClick() }
            .testTag("width_step_${if (label == "+") "plus" else "minus"}"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = if (enabled) Palette.current.accent else Palette.current.textTertiary
        )
    }
}

@Composable
fun WidgetManager(
    draft: DashboardLayout,
    onChange: (DashboardLayout) -> Unit,
    onClose: () -> Unit,
    onSave: () -> Unit
) {
    val visibleCount = DashboardWidgets.all.count { draft.isVisible(it.id) }
    val hiddenCount = DashboardWidgets.all.count { !draft.isVisible(it.id) && !it.fixed }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Palette.current.background)
            .testTag("widget_manager")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // في RTL: زر الرجوع على اليمين، العنوان بعده، وزر الحفظ على الشمال — زي فريم 3.0.
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(Palette.current.surfaceVariant, RoundedCornerShape(14.dp))
                    .clickable { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.KeyboardArrowLeft,
                    contentDescription = tr("رجوع"),
                    tint = Palette.current.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    tr("إدارة الأدوات"),
                    style = MaterialTheme.typography.headlineSmall,
                    color = Palette.current.textPrimary
                )
                Text(
                    trf("%s من %s ظاهرة على الداشبورد", visibleCount.toString(), DashboardWidgets.all.size.toString()),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textSecondary
                )
            }
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .background(Palette.current.accent, RoundedCornerShape(14.dp))
                    .clickable { onSave() }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = Palette.current.background,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    tr("حفظ"),
                    style = MaterialTheme.typography.labelLarge,
                    color = Palette.current.background
                )
            }
        }
        Text(
            text = tr("الترتيب من فوق لتحت هو ترتيب ظهورهم في الرئيسية"),
            style = MaterialTheme.typography.labelSmall,
            color = Palette.current.textTertiary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            DashboardWidgets.all.forEach { widget ->
                WidgetManagerRow(
                    widget = widget,
                    visible = draft.isVisible(widget.id),
                    size = draft.sizeOf(widget.id),
                    onToggle = { visible ->
                        if (!widget.fixed) onChange(draft.withVisibility(widget.id, visible))
                    }
                )
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = trf("%s أدوات مخفية محفوظة", hiddenCount.toString()),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary
                )
                Text(
                    text = tr("استعادة المخفي"),
                    style = MaterialTheme.typography.labelLarge,
                    color = Palette.current.accent,
                    modifier = Modifier
                        .clickable { onChange(draft.withAllVisible()) }
                        .padding(vertical = 6.dp)
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun WidgetManagerRow(
    widget: DashboardWidget,
    visible: Boolean,
    size: WidgetSize,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Palette.current.surface, RoundedCornerShape(18.dp))
            .border(1.dp, Palette.current.cardBorder, RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("widget_row_${widget.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Switch(
            checked = visible,
            onCheckedChange = onToggle,
            enabled = !widget.fixed,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Palette.current.background,
                checkedTrackColor = Palette.current.accent,
                uncheckedThumbColor = Palette.current.textTertiary,
                uncheckedTrackColor = Palette.current.surfaceVariant,
                uncheckedBorderColor = Palette.current.cardBorder,
                disabledCheckedThumbColor = Palette.current.background,
                disabledCheckedTrackColor = Palette.current.accent.copy(alpha = 0.55f),
                disabledUncheckedThumbColor = Palette.current.textTertiary,
                disabledUncheckedTrackColor = Palette.current.surfaceVariant
            )
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (widget.fixed || size != WidgetSize.STANDARD) {
                    Box(
                        modifier = Modifier
                            .background(Palette.current.accent.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (widget.fixed) tr("مثبت") else sizeLabel(size),
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.current.accent
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = widget.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Palette.current.textPrimary,
                    maxLines = 1
                )
            }
            Text(
                text = widget.description,
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(Palette.current.accent.copy(alpha = 0.10f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            when {
                widget.iconRes != null -> Icon(
                    painterResource(id = widget.iconRes),
                    contentDescription = null,
                    tint = Palette.current.accent,
                    modifier = Modifier.size(18.dp)
                )
                widget.icon != null -> Icon(
                    widget.icon,
                    contentDescription = null,
                    tint = Palette.current.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/** شيت اختيار حجم الأداة: مضغوط / قياسي / موسّع، بمعاينة صغيرة لكل مقاس. */
@Composable
fun SizeSheet(
    widget: DashboardWidget,
    current: WidgetSize,
    currentWidth: Float = 1f,
    onWidth: (Float) -> Unit = {},
    onPick: (WidgetSize) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    var picked by remember(widget.id, current) { mutableStateOf(current) }
    var width by remember(widget.id, currentWidth) { mutableStateOf(currentWidth.coerceIn(0.45f, 1f)) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Palette.current.background.copy(alpha = 0.62f))
            .clickable { onDismiss() }
            .testTag("size_sheet"),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Palette.current.surface, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .border(1.dp, Palette.current.cardBorder, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .clickable(enabled = false) {}
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 22.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(44.dp)
                    .height(4.dp)
                    .background(Palette.current.surfaceStrong, RoundedCornerShape(2.dp))
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(Palette.current.accent.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        widget.iconRes != null -> Icon(
                            painterResource(id = widget.iconRes),
                            contentDescription = null,
                            tint = Palette.current.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        widget.icon != null -> Icon(
                            widget.icon,
                            contentDescription = null,
                            tint = Palette.current.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                    Text(
                        tr("حجم الأداة"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Palette.current.textPrimary
                    )
                    Text(
                        trf("%s · اختر الحجم المناسب", widget.title),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textSecondary
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                tr("العرض"),
                style = MaterialTheme.typography.labelMedium,
                color = Palette.current.textSecondary
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WidthPreset.entries.forEach { preset ->
                    val chosen = kotlin.math.abs(width - preset.fraction) < 0.02f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                if (chosen) Palette.current.accent.copy(alpha = 0.16f) else Palette.current.surfaceVariant,
                                RoundedCornerShape(14.dp)
                            )
                            .border(
                                1.dp,
                                if (chosen) Palette.current.accent else Palette.current.cardBorder,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                width = preset.fraction
                                onWidth(preset.fraction)
                            }
                            .padding(vertical = 10.dp)
                            .testTag("width_${preset.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                tr(preset.label),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (chosen) Palette.current.accent else Palette.current.textPrimary
                            )
                            Text(
                                tr(preset.hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = Palette.current.textTertiary
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WidgetSize.entries.forEach { size ->
                    SizeOption(
                        modifier = Modifier.weight(1f),
                        size = size,
                        selected = picked == size,
                        onClick = { picked = size }
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Palette.current.accent.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("الحجم الموسّع بيضيف صف تفاصيل كمان، والمضغوط بيشيل الأرقام الثانوية"),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textSecondary
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .background(Palette.current.accent, RoundedCornerShape(14.dp))
                        .clickable {
                            onPick(picked)
                            onSave()
                        }
                        .testTag("size_save"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = Palette.current.background,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        tr("حفظ الحجم"),
                        style = MaterialTheme.typography.labelLarge.copy(lineHeight = 26.sp),
                        color = Palette.current.background
                    )
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .background(Palette.current.surfaceVariant, RoundedCornerShape(14.dp))
                        .clickable { onDismiss() },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        tr("إلغاء"),
                        style = MaterialTheme.typography.labelLarge.copy(lineHeight = 26.sp),
                        color = Palette.current.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun SizeOption(
    modifier: Modifier,
    size: WidgetSize,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .background(
                if (selected) Palette.current.accent.copy(alpha = 0.10f) else Palette.current.surfaceVariant,
                RoundedCornerShape(14.dp)
            )
            .then(
                if (selected) Modifier.border(1.dp, Palette.current.accent, RoundedCornerShape(14.dp))
                else Modifier.border(1.dp, Palette.current.cardBorder, RoundedCornerShape(14.dp))
            )
            .clickable { onClick() }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // معاينة مصغّرة لشكل الأداة في المقاس ده
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .background(Palette.current.background, RoundedCornerShape(8.dp))
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(0.5f)
                    .height(4.dp)
                    .background(Palette.current.textTertiary, RoundedCornerShape(2.dp))
                    .align(Alignment.End)
            )
            Box(
                Modifier
                    .fillMaxWidth(if (size == WidgetSize.WIDE) 0.9f else 0.65f)
                    .height(8.dp)
                    .background(Palette.current.accent, RoundedCornerShape(3.dp))
                    .align(Alignment.End)
            )
            if (size != WidgetSize.COMPACT) {
                Box(
                    Modifier
                        .fillMaxWidth(0.45f)
                        .height(4.dp)
                        .background(Palette.current.textTertiary, RoundedCornerShape(2.dp))
                        .align(Alignment.End)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selected) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = Palette.current.accent,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = sizeLabel(size),
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) Palette.current.accent else Palette.current.textSecondary
            )
        }
    }
}

/** تأكيد إعادة الداشبورد للافتراضي: بيرجّع الترتيب والأحجام، والمخفي بيفضل زي ما هو. */
@Composable
fun ResetDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Palette.current.background.copy(alpha = 0.66f))
            .clickable { onDismiss() }
            .testTag("reset_dialog"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .background(Palette.current.surface, RoundedCornerShape(26.dp))
                .border(1.dp, Palette.current.cardBorder, RoundedCornerShape(26.dp))
                .clickable(enabled = false) {}
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(Palette.current.accent.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
                    .border(1.dp, Palette.current.accent.copy(alpha = 0.4f), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = null,
                    tint = Palette.current.accent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = tr("إعادة الداشبورد للافتراضي؟"),
                style = MaterialTheme.typography.titleLarge,
                color = Palette.current.textPrimary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = tr("هيرجع ترتيب الكروت، وأحجامها، وكل عرض وارتفاع ظبّطته بإيدك للوضع الأصلي. الأدوات اللي خفيتها هتفضل محفوظة وتقدر ترجعها في أي وقت."),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.current.textSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .background(Palette.current.accent, RoundedCornerShape(14.dp))
                        .clickable { onConfirm() }
                        .testTag("reset_confirm"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = null,
                        tint = Palette.current.background,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        tr("إعادة"),
                        style = MaterialTheme.typography.labelLarge.copy(lineHeight = 26.sp),
                        color = Palette.current.background
                    )
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .background(Palette.current.surfaceVariant, RoundedCornerShape(14.dp))
                        .clickable { onDismiss() },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        tr("إلغاء"),
                        style = MaterialTheme.typography.labelLarge.copy(lineHeight = 26.sp),
                        color = Palette.current.textPrimary
                    )
                }
            }
        }
    }
}
