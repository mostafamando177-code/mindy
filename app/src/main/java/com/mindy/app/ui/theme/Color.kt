package com.mindy.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * MINDY 3.0 — Luxury Minimal.
 * الرموز اللونية مأخوذة حرفياً من ورقة نظام التصميم (Color Tokens):
 * Danger، Success، Secondary Text، Primary Text، Secondary Gold، Primary Gold،
 * Pressed، Elevated، Surface، Background.
 */
val Ink = Color(0xFF0B0B0D)            // Background
val InkElevated = Color(0xFF141416)    // Surface
val SurfaceOne = Color(0xFF141416)     // Surface
val SurfaceTwo = Color(0xFF1B1B1E)     // Elevated
val SurfaceThree = Color(0xFF242427)   // Pressed
val Gold = Color(0xFFD4AF37)           // Primary Gold
val GoldSoft = Color(0xFFE8D48A)
val GoldDeep = Color(0xFFA98A35)       // Secondary Gold
val TextHigh = Color(0xFFF5F5F5)       // Primary Text
val TextMid = Color(0xFFA1A1A6)        // Secondary Text
val TextLow = Color(0xFF6E6E74)
val SuccessGreen = Color(0xFF69B78B)   // Success
val DangerRed = Color(0xFFD66B6B)      // Danger
val InfoBlue = Color(0xFF7FA9D4)
val WarnAmber = Color(0xFFD9A441)
val OutlineSoft = Color(0xFF2A2A2E)

/** حدّ شعري: أبيض 5.5٪ على السطح الغامق، أو ذهبي 28٪ للبطاقة المميّزة. */
val Hairline = Color(0x0EFFFFFF)
val HairlineGold = Color(0x47D4AF37)

/** خلفية نجاح/خطأ خفيفة للصفوف والحالات. */
val SuccessWash = Color(0x1F69B78B)
val DangerWash = Color(0x1FD66B6B)

val NoteColors = listOf(
    Color(0xFF241F14),
    Color(0xFF15211C),
    Color(0xFF181A24),
    Color(0xFF241820),
    Color(0xFF1E1E1E)
)

val EventColors = listOf(
    Gold,
    Color(0xFF7FA9D4),
    Color(0xFF69B78B),
    Color(0xFFD66B6B),
    Color(0xFFB07BE0)
)
