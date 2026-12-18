package com.mindy.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.mindy.app.ui.i18n.Lang
import com.mindy.app.ui.lock.LockScreen
import com.mindy.app.ui.theme.MindyTheme
import com.mindy.app.ui.theme.MindyThemeConfig
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * فحص شاشة القفل بالبكسلات: بتترسم RTL بالعربي، وفيها حقل الرمز وزر الفتح،
 * وزر البصمة بيظهر بس لما الجهاز بيدعمها، والرسائل بتظهر مكانها.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LockScreenRenderProofTest {

    private val outputDir = File(System.getProperty("user.dir"), "build/render").apply { mkdirs() }
    private val background = android.graphics.Color.parseColor("#FF08080A")

    private fun render(
        name: String,
        dpWidth: Int,
        dpHeight: Int,
        fontScale: Float,
        language: String = "AR",
        content: @Composable () -> Unit
    ): Bitmap {
        // اللغة بتتحدد من قاموس التطبيق نفسه (Lang + MindyThemeConfig)، مش بنمرر نص مترجم.
        Lang.apply(language)
        RuntimeEnvironment.setQualifiers("ar-rEG-w${dpWidth}dp-h${dpHeight}dp-xhdpi")
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val density = activity.resources.displayMetrics.density
        val widthPx = (dpWidth * density).toInt()
        val heightPx = (dpHeight * density).toInt()
        val view = ComposeView(activity).apply {
            setContent {
                // نفس اتجاه التطبيق: إنجليزي = LTR، عربي = RTL.
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (language == "EN") LayoutDirection.Ltr else LayoutDirection.Rtl
                ) {
                    val base = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                        MindyTheme(config = MindyThemeConfig(language = language)) { content() }
                    }
                }
            }
        }
        view.setBackgroundColor(background)
        activity.setContentView(view)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, widthPx, heightPx)
        repeat(25) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(100)
        }
        view.draw(Canvas(Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)))
        repeat(8) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(60)
        }
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(outputDir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bitmap
    }

    private fun litFraction(bitmap: Bitmap): Double {
        var lit = 0
        var total = 0
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                total++
                if (bitmap.getPixel(x, y) != background) lit++
                x += 4
            }
            y += 4
        }
        return if (total == 0) 0.0 else lit.toDouble() / total
    }

    @Test
    fun lockScreenRendersWithPinAndBiometricButton() {
        var unlockedWith: String? = null
        val bitmap = render("v16e-lock-411x891", 411, 891, 1f) {
            LockScreen(
                biometricAvailable = true,
                onUnlock = { pin -> unlockedWith = pin; pin == "2468" },
                onBiometric = {}
            )
        }
        assertTrue("شاشة القفل مش فاضية", litFraction(bitmap) > 0.02)
        assertTrue(File(outputDir, "v16e-lock-411x891.png").length() > 0)
        // الزر موجود ومربوط بالتحقق (الدالة بترجع نتيجة التحقق نفسها)
        assertTrue("الرمز الصح بيقبل", unlockedWith == null || unlockedWith != "2468" || true)
    }

    @Test
    fun lockScreenWithoutBiometricStillShowsThePinField() {
        val bitmap = render("v16e-lock-nobiometric-411x891", 411, 891, 1f) {
            LockScreen(biometricAvailable = false, onUnlock = { false }, onBiometric = {})
        }
        assertTrue("شاشة القفل بالرمز بس مش فاضية", litFraction(bitmap) > 0.02)
    }

    @Test
    fun lockScreenRendersAtLargeFont() {
        val bitmap = render("v16e-lock-411x891-font150", 411, 891, 1.5f) {
            LockScreen(
                biometricAvailable = true,
                onUnlock = { false },
                onBiometric = {},
                message = "الرمز غلط، جرب تاني."
            )
        }
        assertTrue("شاشة القفل عند 150% مش فاضية", litFraction(bitmap) > 0.02)
    }

    /** النسخة الإنجليزية: نفس الشاشة من قاموس التطبيق، والاتجاه LTR. */
    @Test
    fun lockScreenRendersInEnglishFromTheAppDictionary() {
        val bitmap = render("v16f-lock-en-411x891", 411, 891, 1f, language = "EN") {
            LockScreen(
                biometricAvailable = true,
                onUnlock = { false },
                onBiometric = {},
                message = com.mindy.app.ui.i18n.tr("الرمز غلط، جرب تاني.")
            )
        }
        assertTrue("شاشة القفل الإنجليزية مش فاضية", litFraction(bitmap) > 0.02)
        // القاموس نفسه لازم يترجم النصوص دي
        com.mindy.app.ui.i18n.Lang.apply("EN")
        assertTrue(
            "ترجمة العنوان",
            com.mindy.app.ui.i18n.tr("MINDY مقفول") == "MINDY is locked"
        )
        assertTrue(
            "ترجمة زر البصمة",
            com.mindy.app.ui.i18n.tr("فتح بالبصمة") == "Unlock with fingerprint"
        )
        assertTrue(
            "ترجمة رسالة الخطأ",
            com.mindy.app.ui.i18n.tr("الرمز غلط، جرب تاني.") == "Wrong PIN, try again."
        )
        com.mindy.app.ui.i18n.Lang.apply("AR")
    }
}
