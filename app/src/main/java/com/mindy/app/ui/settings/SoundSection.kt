package com.mindy.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mindy.app.data.prefs.SoundPrefs
import com.mindy.app.data.prefs.SoundStyle
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf
import com.mindy.app.ui.theme.Palette
import com.mindy.app.util.SoundCategory
import com.mindy.app.util.SoundEvent

/**
 * قسم الأصوات: مفتاح رئيسي، مستوى المؤثرات، مفاتيح مستقلة للأزرار والإنجاز والتنبيهات،
 * نمط الأصوات، نغمة افتتاح اختيارية، وزر تجربة لكل تصنيف. كل مفتاح بيعمل حاجة فعلاً.
 */
@Composable
fun SoundSection(
    prefs: SoundPrefs,
    onEnabled: (Boolean) -> Unit,
    onVolume: (Int) -> Unit,
    onButtons: (Boolean) -> Unit,
    onAchievements: (Boolean) -> Unit,
    onAlerts: (Boolean) -> Unit,
    onStyle: (SoundStyle) -> Unit,
    onOpening: (Boolean) -> Unit,
    onPreview: (SoundEvent) -> Unit
) {
    MindyCard {
        Text(tr("الأصوات"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
        Spacer(Modifier.height(8.dp))
        SwitchRow(
            label = tr("أصوات التطبيق"),
            checked = prefs.enabled,
            onCheckedChange = onEnabled
        )
        Spacer(Modifier.height(6.dp))
        Text(
            trf("مستوى المؤثرات: %s%%", prefs.volumePercent.toString()),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.current.textSecondary
        )
        Slider(
            value = prefs.volumePercent.toFloat(),
            onValueChange = { onVolume(it.toInt()) },
            valueRange = 0f..100f,
            steps = 19,
            enabled = prefs.enabled
        )
        Spacer(Modifier.height(6.dp))
        SwitchRow(
            label = tr("أصوات الأزرار"),
            checked = prefs.buttonSounds,
            onCheckedChange = onButtons,
            preview = { onPreview(SoundEvent.sampleFor(SoundCategory.BUTTONS)) },
            enabled = prefs.enabled
        )
        SwitchRow(
            label = tr("أصوات الإنجاز"),
            checked = prefs.achievementSounds,
            onCheckedChange = onAchievements,
            preview = { onPreview(SoundEvent.sampleFor(SoundCategory.ACHIEVEMENTS)) },
            enabled = prefs.enabled
        )
        SwitchRow(
            label = tr("أصوات التنبيهات"),
            checked = prefs.alertSounds,
            onCheckedChange = onAlerts,
            preview = { onPreview(SoundEvent.sampleFor(SoundCategory.ALERTS)) },
            enabled = prefs.enabled
        )
        Spacer(Modifier.height(10.dp))
        Text(tr("نمط الأصوات"), style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MindyChip(tr("هادئ"), prefs.style == SoundStyle.CALM) { onStyle(SoundStyle.CALM) }
            MindyChip(tr("متوازن"), prefs.style == SoundStyle.BALANCED) { onStyle(SoundStyle.BALANCED) }
            MindyChip(tr("تفاعلي"), prefs.style == SoundStyle.INTERACTIVE) { onStyle(SoundStyle.INTERACTIVE) }
        }
        Spacer(Modifier.height(6.dp))
        SwitchRow(
            label = tr("نغمة افتتاح قصيرة"),
            checked = prefs.openingTone,
            onCheckedChange = onOpening,
            enabled = prefs.enabled
        )
        Spacer(Modifier.height(6.dp))
        MindyChip(tr("جرّب الصوت"), false) { onPreview(SoundEvent.ALL_DONE) }
    }
}

/** صف مفتاح: العنوان على اليمين، وزر تجربة اختياري جنبه، والمفتاح على الشمال. */
@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    preview: (() -> Unit)? = null,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) Palette.current.textPrimary else Palette.current.textTertiary
            )
            if (preview != null) {
                Spacer(Modifier.width(8.dp))
                MindyChip(tr("اسمع"), false) { preview() }
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
