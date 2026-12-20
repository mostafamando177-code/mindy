package com.mindy.app.ui.components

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.ui.theme.Palette

/**
 * شريط خطأ أحمر زي فريم «حالة خطأ»: أيقونة تنبيه، عنوان، سطر توضيحي،
 * وزر إعادة على الشمال. بيظهر جوه الشاشة بدل التوست لما حاجة تفشل.
 */
@Composable
fun MindyErrorBanner(
    title: String,
    body: String,
    retryLabel: String = tr("إعادة"),
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(DangerRed.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
            .border(1.dp, DangerRed.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("error_banner"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(DangerRed.copy(alpha = 0.16f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Warning,
                contentDescription = null,
                tint = DangerRed,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.current.textPrimary)
            Text(body, style = MaterialTheme.typography.labelSmall, color = Palette.current.textSecondary)
        }
        if (onRetry != null) {
            Spacer(Modifier.width(10.dp))
            Row(
                modifier = Modifier
                    .background(Palette.current.surfaceVariant, RoundedCornerShape(12.dp))
                    .clickable { onRetry() }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("error_banner_retry"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(retryLabel, style = MaterialTheme.typography.labelMedium, color = Palette.current.textPrimary)
            }
        }
    }
}

/**
 * حالة خطأ كاملة في نص الشاشة: أيقونة تحذير، عنوان، شرح، وزر ذهبي «حاول تاني».
 * بتستخدم لما الشاشة نفسها ما تقدرش تحمّل بياناتها.
 */
@Composable
fun MindyErrorState(
    title: String = tr("حصل خطأ في المزامنة"),
    body: String = tr("بياناتك المحفوظة على الجهاز زي ما هي، وهنعيد المحاولة لما تحب."),
    retryLabel: String = tr("حاول تاني"),
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp)
            .testTag("error_state"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(74.dp)
                .background(DangerRed.copy(alpha = 0.10f), RoundedCornerShape(24.dp))
                .border(1.dp, DangerRed.copy(alpha = 0.45f), RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Warning,
                contentDescription = null,
                tint = DangerRed,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            color = Palette.current.textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodySmall,
            color = Palette.current.textSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier
                .background(Palette.current.accent, RoundedCornerShape(16.dp))
                .clickable { onRetry() }
                .padding(horizontal = 22.dp, vertical = 12.dp)
                .testTag("error_state_retry"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(retryLabel, style = MaterialTheme.typography.labelLarge, color = Palette.current.background)
        }
    }
}

/** هيكل تحميل: كارت رمادي بخطوط باهتة، زي الفريم قبل ما البيانات توصل. */
@Composable
fun MindySkeletonCard(lines: Int = 2, modifier: Modifier = Modifier) {
    MindyCard(modifier = modifier) {
        repeat(lines) { index ->
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (index == 0) 0.45f else 0.85f)
                    .height(12.dp)
                    .background(Palette.current.surfaceVariant, CircleShape)
            )
            if (index != lines - 1) Spacer(Modifier.height(10.dp))
        }
    }
}
