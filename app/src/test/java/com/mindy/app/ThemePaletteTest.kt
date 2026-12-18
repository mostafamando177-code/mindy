package com.mindy.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.mindy.app.ui.theme.AccentOptions
import com.mindy.app.ui.theme.ThemeStyle
import com.mindy.app.ui.theme.buildPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** اختبارات لوحة الألوان: الفرق بين الثيم الليلي والزجاجي وأثر أدوات التحكم. */
class ThemePaletteTest {

    @Test
    fun midnightIsOpaqueAndUsesSolidBackground() {
        val p = buildPalette(ThemeStyle.MIDNIGHT, "#D4AF37", 80, 90)
        assertFalse(p.isGlass)
        assertEquals(1f, p.surface.alpha, 0.001f)
        assertEquals(p.background, p.scaffold)
        assertEquals(0f, p.blurRadiusDp, 0.001f)
    }

    @Test
    fun glassSurfaceIsTranslucentAndScaffoldTransparent() {
        val p = buildPalette(ThemeStyle.GLASS, "#D4AF37", 40, 55)
        assertTrue(p.isGlass)
        assertTrue(p.surface.alpha < 1f)
        assertEquals(Color.Transparent, p.scaffold)
        assertTrue(p.blurRadiusDp > 0f)
    }

    @Test
    fun higherTransparencyMeansLowerSurfaceAlpha() {
        val dense = buildPalette(ThemeStyle.GLASS, "#D4AF37", 10, 55)
        val clear = buildPalette(ThemeStyle.GLASS, "#D4AF37", 90, 55)
        assertTrue(clear.surface.alpha < dense.surface.alpha)
    }

    @Test
    fun blurSliderChangesBlurRadius() {
        val none = buildPalette(ThemeStyle.GLASS, "#D4AF37", 40, 0)
        val strong = buildPalette(ThemeStyle.GLASS, "#D4AF37", 40, 100)
        assertEquals(0f, none.blurRadiusDp, 0.001f)
        assertTrue(strong.blurRadiusDp > none.blurRadiusDp)
    }

    @Test
    fun accentChoiceChangesAccentColour() {
        val gold = buildPalette(ThemeStyle.GLASS, "#D4AF37", 40, 55)
        val blue = buildPalette(ThemeStyle.GLASS, "#5D9CE8", 40, 55)
        assertNotEquals(gold.accent, blue.accent)
        assertEquals(Color(0xFF5D9CE8), blue.accent)
    }

    @Test
    fun invalidAccentFallsBackToGold() {
        val broken = buildPalette(ThemeStyle.GLASS, "not-a-colour", 40, 55)
        assertEquals(Color(0xFFD4AF37), broken.accent)
    }

    @Test
    fun accentOptionsResolveByHex() {
        AccentOptions.all.forEach { option ->
            assertEquals(option.color, AccentOptions.colorOf(option.hex))
            assertEquals(option.color, AccentOptions.colorOf(option.hex.lowercase()))
        }
    }

    @Test
    fun textColoursStayReadableOnGlass() {
        val p = buildPalette(ThemeStyle.GLASS, "#D4AF37", 55, 60)
        assertTrue(p.textPrimary.luminance() > 0.5f)
        assertTrue(p.textSecondary.luminance() > 0.2f)
    }
}
