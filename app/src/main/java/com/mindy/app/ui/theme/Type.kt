package com.mindy.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.mindy.app.R

/**
 * MINDY 3.0 — الخطوط من ورقة التصميم:
 * Cairo للنصوص العربية (Regular 400 / SemiBold 600 / Bold 700)،
 * وManrope للساعة والأرقام الكبيرة واسم التطبيق (Light 300 / Regular 400 / Bold 700).
 */
val Cairo = FontFamily(
    Font(R.font.cairo_regular, weight = FontWeight.Normal),
    Font(R.font.cairo_semibold, weight = FontWeight.SemiBold),
    Font(R.font.cairo_bold, weight = FontWeight.Bold)
)

val Manrope = FontFamily(
    Font(R.font.manrope_light, weight = FontWeight.Light),
    Font(R.font.manrope_regular, weight = FontWeight.Normal),
    Font(R.font.manrope_bold, weight = FontWeight.Bold)
)

/** ساعة الشاشة الرئيسية: Manrope Light 52، تتباعد الحروف ‎-3٪. */
val ClockStyle = TextStyle(
    fontFamily = Manrope,
    fontWeight = FontWeight.Light,
    fontSize = 52.sp,
    lineHeight = 58.sp,
    letterSpacing = (-1.5).sp
)

/** الأرقام الكبيرة (الرصيد، العدّادات): Manrope Bold بلا تباعد. */
val NumberStyle = TextStyle(
    fontFamily = Manrope,
    fontWeight = FontWeight.Bold,
    fontSize = 26.sp,
    lineHeight = 32.sp
)

/** شعار MINDY 3.0: Manrope Bold بتباعد 34٪ وذهبي. */
val WordmarkStyle = TextStyle(
    fontFamily = Manrope,
    fontWeight = FontWeight.Bold,
    fontSize = 13.sp,
    letterSpacing = 4.4.sp
)

/**
 * Cairo عنده نهايات حروف عربية بتنزل تحت السطر (زي ح، ع، م)، فبنخلي
 * includeFontPadding مفعّل على كل الأنماط عشان النص ما يتقصّش من تحت جوه الأزرار والشرائح.
 */
private fun padded(style: TextStyle): TextStyle =
    style.copy(platformStyle = PlatformTextStyle(includeFontPadding = true))

val MindyTypography = Typography(
    displayLarge = padded(ClockStyle),
    displayMedium = padded(TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Light, fontSize = 40.sp, lineHeight = 48.sp)),
    displaySmall = padded(TextStyle(fontFamily = Cairo, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 38.sp)),
    headlineLarge = padded(TextStyle(fontFamily = Cairo, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 36.sp)),
    headlineMedium = padded(TextStyle(fontFamily = Cairo, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 32.sp)),
    headlineSmall = padded(TextStyle(fontFamily = Cairo, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 29.sp)),
    titleLarge = padded(TextStyle(fontFamily = Cairo, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 27.sp)),
    titleMedium = padded(TextStyle(fontFamily = Cairo, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 24.sp)),
    titleSmall = padded(TextStyle(fontFamily = Cairo, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 22.sp)),
    bodyLarge = padded(TextStyle(fontFamily = Cairo, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 26.sp)),
    bodyMedium = padded(TextStyle(fontFamily = Cairo, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 23.sp)),
    bodySmall = padded(TextStyle(fontFamily = Cairo, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 21.sp)),
    labelLarge = padded(TextStyle(fontFamily = Cairo, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 23.sp)),
    labelMedium = padded(TextStyle(fontFamily = Cairo, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 21.sp)),
    labelSmall = padded(TextStyle(fontFamily = Cairo, fontWeight = FontWeight.Normal, fontSize = 10.sp, lineHeight = 20.sp))
)
