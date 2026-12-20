package com.mindy.app.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.mindy.app.ui.i18n.tr

/**
 * لوحة ألوان ديناميكية: الثيم الليلي الأسود/الذهبي أو الثيم الزجاجي الشفاف (ستايل iOS).
 * تُقرأ داخل الواجهة عبر [Palette.current]، وهي حالة قابلة للمراقبة فيُعاد رسم الشاشات
 * تلقائيًا عند تغيير الثيم من قسم «السمات».
 */
data class MindyPalette(
    val accent: Color,
    val accentSoft: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val surfaceStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val outline: Color,
    val isGlass: Boolean = false,
    val glassAlpha: Float = 0f,
    val blurRadiusDp: Float = 0f,
    val gradient: List<Color> = emptyList()
) {
    /** خلفية الحاوية: شفافة في الثيم الزجاجي حتى يظهر التدرّج خلفها */
    val scaffold: Color get() = if (isGlass) Color.Transparent else background

    /** حدود البطاقات: شعرة بيضاء 5.5٪ في الوضع الليلي، وذهبية 28٪ للبطاقة المميّزة. */
    val cardBorder: Color get() = if (isGlass) Color.White.copy(alpha = 0.18f) else Hairline

    /** حد البطاقة المميّزة (إطار ذهبي رفيع زي فريم الترحيب والملخص المالي). */
    val cardBorderGold: Color get() = if (isGlass) accent.copy(alpha = 0.45f) else HairlineGold

    /**
     * تعبئة البطاقات: معتمة دايمًا، حتى في الثيم الزجاجي — عشان النص يفضل مقروء
     * فوق أي خلفية (صورة المستخدم أو الموجة الذهبية).
     */
    val cardSurface: Color get() = if (isGlass) Color(0xFF11161F) else surface

    /** تعبئة ثانوية جوه البطاقة (الرأس/الشرائح/الأيقونات) — معتمة برضه. */
    val cardSurfaceAlt: Color get() = if (isGlass) Color(0xFF1B2130) else surfaceVariant

    /**
     * تعبئة الحوارات: معتمة دايمًا حتى في الثيم الزجاجي — الحوار بيترسم فوق الصفحة،
     * فلو كان شفاف بيبان اللي وراه والنص بيتلخبط.
     */
    val dialogSurface: Color get() = if (isGlass) Color(0xFF0E141F) else surfaceStrong

    /** لمعة أعلى البطاقة الزجاجية */
    val cardHighlight: Color get() = if (isGlass) Color.White.copy(alpha = 0.10f) else Color.Transparent
}

object Palette {
    var current: MindyPalette by mutableStateOf(defaultPalette())
        internal set
}

object ThemeStyle {
    const val MIDNIGHT = "MIDNIGHT"
    const val GLASS = "GLASS"
}

object AccentOptions {
    data class Option(val id: String, val label: String, val hex: String, val color: Color)

    val all = listOf(
        Option("gold", tr("ذهبي"), "#D4AF37", Color(0xFFD4AF37)),
        Option("blue", tr("أزرق"), "#5D9CE8", Color(0xFF5D9CE8)),
        Option("purple", tr("بنفسجي"), "#B07BE0", Color(0xFFB07BE0)),
        Option("green", tr("أخضر"), "#43C08A", Color(0xFF43C08A)),
        Option("pink", tr("وردي"), "#E88FB0", Color(0xFFE88FB0)),
        Option("orange", tr("برتقالي"), "#E08A3F", Color(0xFFE08A3F))
    )

    fun colorOf(hex: String): Color =
        all.firstOrNull { it.hex.equals(hex, ignoreCase = true) }?.color ?: all.first().color
}

/** الثيم الافتراضي: أسود فاخر مع ذهبي (هوية MINDY الأصلية) */
fun defaultPalette(): MindyPalette = MindyPalette(
    accent = Gold,
    accentSoft = GoldSoft,
    background = Ink,
    surface = SurfaceOne,
    surfaceVariant = SurfaceTwo,
    surfaceStrong = SurfaceThree,
    textPrimary = TextHigh,
    textSecondary = TextMid,
    textTertiary = TextLow,
    outline = OutlineSoft,
    isGlass = false,
    glassAlpha = 0f,
    blurRadiusDp = 0f,
    gradient = emptyList()
)

/**
 * يبني اللوحة حسب اختيارات المستخدم.
 * @param themeStyle MIDNIGHT أو GLASS
 * @param accentHex لون الأزرار والعناصر المهمة
 * @param transparencyPercent ٠ = زجاج كثيف، ١٠٠ = زجاج شفاف جدًا
 * @param blurPercent قوة الضبابية ٠..١٠٠
 */
fun buildPalette(
    themeStyle: String,
    accentHex: String,
    transparencyPercent: Int,
    blurPercent: Int
): MindyPalette {
    val accent = AccentOptions.colorOf(accentHex)
    if (themeStyle != ThemeStyle.GLASS) {
        return defaultPalette().copy(accent = accent, accentSoft = accent.copy(alpha = 0.85f))
    }
    val transparency = transparencyPercent.coerceIn(0, 100)
    val blur = blurPercent.coerceIn(0, 100)
    // زجاج داكن شفاف (ستايل iOS في الوضع الليلي): كل ما الشفافية تزيد، لون اللوحة يخف
    val panelAlpha = 0.78f - (transparency / 100f) * 0.46f
    return MindyPalette(
        accent = accent,
        accentSoft = accent.copy(alpha = 0.85f),
        background = Color(0xFF060810),
        surface = Color(0xFF121826).copy(alpha = panelAlpha),
        surfaceVariant = Color.White.copy(alpha = 0.12f),
        surfaceStrong = Color(0xFF0C111B).copy(alpha = (panelAlpha + 0.14f).coerceAtMost(0.96f)),
        textPrimary = Color.White,
        textSecondary = Color.White.copy(alpha = 0.78f),
        textTertiary = Color.White.copy(alpha = 0.55f),
        outline = Color.White.copy(alpha = 0.18f),
        isGlass = true,
        glassAlpha = panelAlpha,
        blurRadiusDp = (blur / 100f) * 60f,
        gradient = listOf(
            accent.copy(alpha = 0.50f),
            Color(0xFF3B2F7C),
            Color(0xFF123A57),
            Color(0xFF060810)
        )
    )
}
