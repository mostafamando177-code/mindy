package com.mindy.app.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * حركة خفيفة في خلفية التطبيق أثناء التنقّل بين الصفحات فقط.
 * القيمة 0 = سكون تام، وأثناء الانتقال ترتفع ثم ترجع لصفر، فلا يبقى تحريك دائم.
 * تُلغى الحركة إذا كان المستخدم قافلاً حركة النظام (animator duration scale = 0).
 */
object BackgroundMotion {
    var pulse by mutableFloatStateOf(0f)
        internal set
}

@Composable
fun motionDurationMs(base: Int = 520): Int {
    val context = LocalContext.current
    val scale = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
    }
    return if (scale <= 0f) 0 else (base * scale).toInt().coerceAtLeast(1)
}

/** يشغّل نبضة الخلفية عند كل تغيير في المسار ثم يعيدها للسكون. */
@Composable
fun BackgroundPulse(route: String?) {
    val duration = motionDurationMs()
    val anim = remember { Animatable(0f) }
    LaunchedEffect(route, duration) {
        if (duration <= 0) {
            BackgroundMotion.pulse = 0f
            return@LaunchedEffect
        }
        anim.snapTo(0f)
        anim.animateTo(1f, tween(duration))
        anim.animateTo(0f, tween((duration * 1.4f).toInt()))
    }
    val value by anim.asState()
    BackgroundMotion.pulse = value
}
