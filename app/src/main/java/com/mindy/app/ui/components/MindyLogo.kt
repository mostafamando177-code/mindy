package com.mindy.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mindy.app.R

/**
 * شعار MINDY الحقيقي: حلقة ذهبية وفيها حرف M من نفس أصل الأيقونة، وتحتها الاسم لو مطلوب.
 * هو نفس اللي شاشة البداية بترسمه، ومكانه واحد — فالشاشتين ما يختلفوش أبداً.
 */
@Composable
fun MindyLogo(
    size: Dp,
    modifier: Modifier = Modifier,
    showWordmark: Boolean = false,
    logoTestTag: String? = null,
    wordmarkTestTag: String? = null
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(Color(0xFF12100B))
                .border((1.6f * size.value / 104f).dp, Color(0xFFE3C070).copy(alpha = 0.75f), CircleShape)
                .let { if (logoTestTag != null) it.testTag(logoTestTag) else it },
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier.size(size * 0.75f)
            )
        }
        if (showWordmark) {
            Text(
                text = "MINDY",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFE3C070),
                modifier = if (wordmarkTestTag != null) Modifier.testTag(wordmarkTestTag) else Modifier
            )
        }
    }
}
