package com.mindy.app.ui.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mindy.app.ui.components.MindyTextField
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.ui.theme.Palette

/**
 * شاشة القفل: إدخال الرمز، وزر البصمة لو الجهاز بيدعمها. مفيش أي بيانات من التطبيق
 * بتتبني هنا، فمفيش أي حاجة تبان قبل الفتح.
 */
@Composable
fun LockScreen(
    biometricAvailable: Boolean,
    onUnlock: (String) -> Boolean,
    onBiometric: () -> Unit,
    message: String? = null
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Palette.current.background)
            .testTag("lock_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = tr("MINDY مقفول"),
                style = MaterialTheme.typography.titleLarge,
                color = Palette.current.accent,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = tr("اكتب الرمز عشان تفتح التطبيق"),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.current.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            MindyTextField(
                value = pin,
                onValueChange = {
                    if (it.length <= 12) {
                        pin = it.filter { ch -> ch.isDigit() }
                        error = null
                    }
                },
                label = tr("الرمز"),
                keyboardType = KeyboardType.NumberPassword
            )
            Spacer(Modifier.height(10.dp))
            val shown = error ?: message
            if (shown != null) {
                Text(
                    text = shown,
                    style = MaterialTheme.typography.labelSmall,
                    color = DangerRed,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(Palette.current.accent, RoundedCornerShape(16.dp))
                    .clickable {
                        if (pin.isBlank()) {
                            error = tr("اكتب الرمز الأول.")
                        } else if (onUnlock(pin)) {
                            pin = ""
                            error = null
                        } else {
                            error = tr("الرمز غلط، جرب تاني.")
                        }
                    }
                    .testTag("lock_unlock"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tr("فتح"),
                    style = MaterialTheme.typography.titleMedium,
                    color = Palette.current.background,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (biometricAvailable) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .clickable { onBiometric() }
                        .padding(8.dp)
                        .testTag("lock_biometric"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(Palette.current.accent, RoundedCornerShape(5.dp))
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = tr("فتح بالبصمة"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.current.accent
                    )
                }
            }
        }
    }
}
