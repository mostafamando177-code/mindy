package com.mindy.app.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.mindy.app.ui.i18n.LocalAppStrings
import com.mindy.app.ui.i18n.stringsFor

/**
 * هل الثيم بيرسم خلفية (رسمة أو صورة مستخدم) ورا الشاشات؟
 * الشاشات بتستخدم ده عشان ما تغطّيش الخلفية بلون مصمت.
 */
val LocalThemeBackgroundVisible = androidx.compose.runtime.staticCompositionLocalOf { false }

val MindyShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

/**
 * يطبّق الثيم الحالي على التطبيق كله: يحدّث [Palette]، ويبني مخطط ألوان Material 3،
 * ويرسم خلفية التطبيق (سوداء أو تدرّجًا ضبابيًا في الثيم الزجاجي).
 */
@Composable
fun MindyTheme(
    config: MindyThemeConfig = MindyThemeConfig(),
    content: @Composable () -> Unit
) {
    val palette = buildPalette(
        themeStyle = config.themeStyle,
        accentHex = config.accentHex,
        transparencyPercent = config.transparencyPercent,
        blurPercent = config.blurPercent
    )
    // اللغة بتتطبق أثناء التركيب زي ما كانت، وبنرجّع القيمة نفسها عشان remember ما يرجّعش Unit
    // (اللي كان بيطلع خطأ lint حقيقي: remember بيرجّع Unit).
    remember(config.language) {
        com.mindy.app.ui.i18n.Lang.apply(config.language)
        config.language
    }
    SideEffect { Palette.current = palette }

    val scheme = darkColorScheme(
        primary = palette.accent,
        onPrimary = if (palette.isGlass) Color.White else Ink,
        primaryContainer = palette.accent.copy(alpha = 0.25f),
        onPrimaryContainer = palette.textPrimary,
        secondary = palette.accentSoft,
        onSecondary = if (palette.isGlass) Color.White else Ink,
        tertiary = InfoBlue,
        onTertiary = Color.White,
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.surface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceVariant,
        onSurfaceVariant = palette.textSecondary,
        surfaceContainer = palette.surfaceVariant,
        surfaceContainerHigh = palette.dialogSurface,
        outline = palette.outline,
        outlineVariant = palette.outline,
        error = DangerRed,
        onError = Color.White
    )

    val strings = remember(config.language) { stringsFor(config.language) }
    CompositionLocalProvider(LocalAppStrings provides strings) {
    MaterialTheme(colorScheme = scheme, typography = MindyTypography, shapes = MindyShapes) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (palette.isGlass) {
                        Brush.verticalGradient(
                            palette.gradient.ifEmpty { listOf(palette.accent, palette.background) }
                        )
                    } else {
                        Brush.verticalGradient(listOf(palette.background, palette.background))
                    }
                )
        ) {
            val userImageFile = config.backgroundImagePath.takeIf { config.backgroundStyle == "USER" }
                ?.let { java.io.File(it) }
                ?.takeIf { it.isFile && it.length() > 0 }
            // الخلفية الافتراضية بقت صورة MINDY الذهبية، وهي اللي بتترسم ورا كل الشاشات.
            // صورة المستخدم (USER) بتغلب عليها، والتأثيرات الزجاجية بتترسم فوقها مش بدالها.
            val artVisible = true
            if (userImageFile != null) {
                UserImageBackground(userImageFile.absolutePath)
            } else {
                WallpaperBackground()
                if (config.backgroundStyle != "ART") {
                    if (palette.isGlass) {
                        GlassBackdrop(palette)
                    } else if (BackgroundMotion.pulse > 0f) {
                        AccentGlow(palette)
                    }
                }
            }
            androidx.compose.runtime.CompositionLocalProvider(LocalThemeBackgroundVisible provides artVisible) {
                content()
            }
        }
    }
    }
}

/** خلفية صورة المستخدم مع تعتيم يحافظ على قراءة النصوص فوقها. */
@Composable
private fun WallpaperBackground() {
    androidx.compose.foundation.Image(
        painter = androidx.compose.ui.res.painterResource(id = com.mindy.app.R.drawable.mindy_wallpaper),
        contentDescription = null,
        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
    )
    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.52f)))
}

/**
 * خلفية صورة المستخدم. نفس تعتيم رسمة الافتتاح بالظبط (٠٫٧٤ أسود) عشان وضوح النص
 * يفضل زي ما هو على الخلفية الأصلية، والصورة تبان من غير ما تغلب القراءة.
 */
@Composable
private fun UserImageBackground(path: String) {
    // الصورة بتتفك بحجم أقل من الأصل (downsampling) على أساس مقاس الشاشة،
    // فصورة جاليري كبيرة ما تاخدش ذاكرة كاملة ولا تعمل قفزة أو كراش على جهاز ضعيف.
    val bitmap = remember(path) {
        runCatching {
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            val target = 1600
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > target) sample *= 2
            android.graphics.BitmapFactory.decodeFile(
                path,
                android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
            )
        }.getOrNull()
    }
    if (bitmap == null) return
    androidx.compose.foundation.Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
    )
    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.74f)))
}

/** وهج خفيف بلون الثيم يظهر أثناء التنقّل فقط في الثيم الليلي ثم يختفي. */
@Composable
private fun AccentGlow(palette: MindyPalette) {
    val pulse = BackgroundMotion.pulse
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawCircle(
            color = palette.accent.copy(alpha = 0.07f * pulse),
            radius = size.width * (0.55f + 0.12f * pulse),
            center = Offset(size.width * (0.25f + 0.2f * pulse), size.height * 0.18f)
        )
    }
}

/** خلفية زجاجية: كتل لونية ناعمة مع ضبابية حسب قوة الضبط. */
@Composable
private fun GlassBackdrop(palette: MindyPalette) {
    val blurDp = palette.blurRadiusDp.dp
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .then(if (palette.blurRadiusDp > 0f) Modifier.blur(blurDp) else Modifier)
    ) {
        val w = size.width
        val h = size.height
        val pulse = BackgroundMotion.pulse
        val colors = palette.gradient.ifEmpty { listOf(palette.accent, palette.background) }
        drawCircle(
            color = colors.getOrElse(0) { palette.accent }.copy(alpha = 0.55f),
            radius = w * 0.55f,
            center = Offset(w * (0.18f + 0.10f * pulse), h * (0.12f + 0.04f * pulse))
        )
        drawCircle(
            color = colors.getOrElse(2) { palette.background }.copy(alpha = 0.65f),
            radius = w * 0.65f,
            center = Offset(w * (0.85f - 0.08f * pulse), h * 0.30f)
        )
        drawCircle(
            color = colors.getOrElse(1) { palette.accent }.copy(alpha = 0.45f),
            radius = w * 0.70f,
            center = Offset(w * 0.30f, h * 0.88f)
        )
    }
}

/** إعدادات الثيم التي تختارها من قسم «السمات». */
data class MindyThemeConfig(
    val themeStyle: String = ThemeStyle.MIDNIGHT,
    val accentHex: String = "#D4AF37",
    val transparencyPercent: Int = 40,
    val blurPercent: Int = 55,
    val language: String = "AR",
    val backgroundStyle: String = "DEFAULT",
    /** مسار صورة المستخدم لما backgroundStyle = USER. */
    val backgroundImagePath: String = ""
)
