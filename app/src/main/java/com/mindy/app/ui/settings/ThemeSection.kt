package com.mindy.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mindy.app.data.prefs.AppSettings
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.theme.AccentOptions
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.theme.ThemeStyle
import com.mindy.app.ui.theme.buildPalette
import com.mindy.app.ui.i18n.tr

/**
 * قسم «السمات»: اختيار الثيم الزجاجي أو الليلي، والتحكم في قوة الضبابية وشفافية الزجاج
 * ولون الأزرار — وكل تغيير يُطبَّق على التطبيق كله فوراً (معاينة حيّة).
 */
@Composable
fun ThemeSection(
    settings: AppSettings,
    onStyleChange: (String) -> Unit,
    onTransparencyChange: (Int) -> Unit,
    onBlurChange: (Int) -> Unit,
    onAccentChange: (String) -> Unit,
    onBackgroundChange: (String) -> Unit = {},
    onPickImage: () -> Unit = {},
    onResetImage: () -> Unit = {}
) {
    val isGlass = settings.themeStyle == ThemeStyle.GLASS
    val preview = buildPalette(
        themeStyle = settings.themeStyle,
        accentHex = settings.accentHex,
        transparencyPercent = settings.glassTransparency,
        blurPercent = settings.blurStrength
    )

    MindyCard {
        Text(tr("السمات"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
        Spacer(Modifier.height(4.dp))
        Text(
            tr("اختر مظهر التطبيق، وعدّل الزجاج واللون. التغيير يظهر فوراً في كل الشاشات."),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.current.textSecondary
        )
        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MindyChip(tr("ليلي أسود وذهبي"), !isGlass) { onStyleChange(ThemeStyle.MIDNIGHT) }
            MindyChip(tr("زجاج شفاف (iOS)"), isGlass) { onStyleChange(ThemeStyle.GLASS) }
        }

        Spacer(Modifier.height(14.dp))
        ThemePreview(
            style = settings.themeStyle,
            accent = preview.accent,
            surface = preview.surface,
            border = preview.cardBorder,
            background = preview.background,
            textPrimary = preview.textPrimary,
            textSecondary = preview.textSecondary
        )

        Spacer(Modifier.height(14.dp))
        SliderRow(
            label = tr("شفافية الزجاج"),
            value = settings.glassTransparency,
            enabled = isGlass,
            startLabel = tr("كثيف"),
            endLabel = tr("شفاف"),
            onChange = onTransparencyChange
        )
        SliderRow(
            label = tr("قوة الضبابية"),
            value = settings.blurStrength,
            enabled = isGlass,
            startLabel = tr("بدون"),
            endLabel = tr("قوية"),
            onChange = onBlurChange
        )
        if (isGlass) {
            Text(
                tr("الضبابية الحقيقية تعمل على أندرويد 12 وأحدث. على الإصدارات الأقدم يظهر الزجاج الشفاف بدون ضبابية، وقد تزيد الضبابية القوية استهلاك المعالج على الأجهزة الأضعف."),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textTertiary
            )
            Spacer(Modifier.height(10.dp))
        }

        Text(
            tr("لون الأزرار والتمييز"),
            style = MaterialTheme.typography.labelMedium,
            color = Palette.current.textSecondary
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentOptions.all.forEach { option ->
                val selected = settings.accentHex.equals(option.hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(option.color, CircleShape)
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) Palette.current.textPrimary else Palette.current.outline,
                            shape = CircleShape
                        )
                        .clickable { onAccentChange(option.hex) }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            AccentOptions.all.firstOrNull { it.hex.equals(settings.accentHex, ignoreCase = true) }?.label
                ?: tr("ذهبي"),
            style = MaterialTheme.typography.labelSmall,
            color = Palette.current.textTertiary
        )

        Spacer(Modifier.height(14.dp))
        Text(
            tr("خلفية التطبيق"),
            style = MaterialTheme.typography.labelMedium,
            color = Palette.current.textSecondary
        )
        Spacer(Modifier.height(8.dp))
        val hasUserImage = settings.backgroundImagePath.isNotBlank() && java.io.File(settings.backgroundImagePath).isFile
        val isUser = settings.backgroundStyle == "USER" && hasUserImage
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MindyChip(
                text = tr("بدون صورة"),
                selected = settings.backgroundStyle != "ART" && !isUser,
                modifier = Modifier.testTag("background_default")
            ) { onBackgroundChange("DEFAULT") }
            MindyChip(
                text = tr("صورة MINDY"),
                selected = settings.backgroundStyle == "ART",
                modifier = Modifier.testTag("background_art")
            ) { onBackgroundChange("ART") }
            MindyChip(
                text = if (isUser) tr("صورتي") else tr("صورة من المعرض"),
                selected = isUser,
                modifier = Modifier.testTag("background_user")
            ) { onPickImage() }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            tr("الصورة هي نفس رسمة شاشة الافتتاح، وتظهر خلف كل الشاشات مع تعتيم يحافظ على وضوح النص."),
            style = MaterialTheme.typography.labelSmall,
            color = Palette.current.textTertiary
        )
        if (isUser) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MindyChip(
                    text = tr("تغيير الصورة"),
                    selected = false,
                    modifier = Modifier.testTag("background_user_change")
                ) { onPickImage() }
                MindyChip(
                    text = tr("رجوع للخلفية الأصلية"),
                    selected = false,
                    modifier = Modifier.testTag("background_user_reset")
                ) { onResetImage() }
            }
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Int,
    enabled: Boolean,
    startLabel: String,
    endLabel: String,
    onChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.current.textPrimary)
        Text(
            "$value%",
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) Palette.current.accent else Palette.current.textTertiary
        )
    }
    Slider(
        value = value.toFloat(),
        onValueChange = { onChange(it.toInt()) },
        valueRange = 0f..100f,
        enabled = enabled,
        colors = SliderDefaults.colors(
            thumbColor = Palette.current.accent,
            activeTrackColor = Palette.current.accent,
            inactiveTrackColor = Palette.current.surfaceVariant
        )
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(startLabel, style = MaterialTheme.typography.labelSmall, color = Palette.current.textTertiary)
        Text(endLabel, style = MaterialTheme.typography.labelSmall, color = Palette.current.textTertiary)
    }
    Spacer(Modifier.height(10.dp))
}

/** معاينة حيّة صغيرة تُظهر شكل البطاقة والزر بلون الثيم الحالي. */
@Composable
private fun ThemePreview(
    style: String,
    accent: Color,
    surface: Color,
    border: Color,
    background: Color,
    textPrimary: Color,
    textSecondary: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .background(
                if (style == ThemeStyle.GLASS) {
                    Brush.linearGradient(listOf(accent.copy(alpha = 0.45f), background))
                } else {
                    Brush.linearGradient(listOf(background, background))
                },
                RoundedCornerShape(18.dp)
            )
            .padding(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(surface, RoundedCornerShape(14.dp))
                .border(1.dp, border, RoundedCornerShape(14.dp))
                .padding(12.dp)
        ) {
            Text(tr("معاينة"), style = MaterialTheme.typography.labelSmall, color = textSecondary)
            Text(
                tr("مهمة اليوم"),
                style = MaterialTheme.typography.titleSmall,
                color = textPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .background(accent, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    tr("زر بلون الثيم"),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (style == ThemeStyle.GLASS) Color.White else Color(0xFF08080A)
                )
            }
        }
    }
}
