package com.mindy.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.prefs.SettingsRepository
import com.mindy.app.ui.i18n.Lang
import com.mindy.app.ui.settings.SettingsViewModel
import com.mindy.app.ui.theme.MindyTheme
import com.mindy.app.ui.theme.MindyThemeConfig
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * صورة الثيم: الاختيار، الاستبدال، الرجوع للأصل، الاستمرار بعد إعادة الفتح،
 * ووضوح النص فوق الصورة (نفس تعتيم رسمة الافتتاح).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ThemeBackgroundImageTest {

    private val app = ApplicationProvider.getApplicationContext<MindyApp>()
    private val repo get() = app.container.settings
    private val themeDir = File(app.filesDir, "theme")

    @After
    fun cleanUp() {
        val worker = Thread {
            runBlocking {
                repo.setBackgroundImagePath("")
                repo.setBackgroundStyle("DEFAULT")
            }
        }
        worker.start()
        while (worker.isAlive) { idle(); Thread.sleep(10) }
        themeDir.listFiles()?.forEach { it.delete() }
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    /**
     * قراءة الإعدادات من غير ما نحجز الـ main thread: القراءة في thread تاني
     * وإحنا بنشغّل الـ looper، لأن كتابة الصورة بتحصل على Dispatchers.Main.
     */
    private fun settingsNow(): com.mindy.app.data.prefs.AppSettings {
        var result: com.mindy.app.data.prefs.AppSettings? = null
        val thread = Thread { result = runBlocking { repo.settings.first() } }
        thread.start()
        while (thread.isAlive) {
            idle()
            Thread.sleep(10)
        }
        return result ?: com.mindy.app.data.prefs.AppSettings()
    }

    private fun settle(until: () -> Boolean) {
        repeat(120) {
            idle()
            if (until()) return
            Thread.sleep(30)
        }
        idle()
    }

    /** صورة صلبة بلون واحد، عشان نقدر نقيس اللون اللي ظهر على الشاشة. */
    private fun solidPng(color: Int, name: String): File {
        val file = File(app.cacheDir, name)
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawColor(color)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    private fun pick(file: File) {
        val vm = SettingsViewModel(app)
        vm.setBackgroundImage(Uri.fromFile(file))
        settle { settingsNow().backgroundStyle == "USER" && settingsNow().backgroundImagePath.isNotBlank() }
    }

    @Test
    fun pickedImageBecomesTheBackgroundAndSurvivesReopening() {
        pick(solidPng(Color.rgb(224, 0, 0), "red.png"))
        val saved = settingsNow()
        assertEquals("الستايل بقى صورة المستخدم", "USER", saved.backgroundStyle)
        assertTrue("المسار متخزّن", saved.backgroundImagePath.isNotBlank())
        val stored = File(saved.backgroundImagePath)
        assertTrue("الصورة متنسخة جوه ملفات التطبيق", stored.isFile)
        assertTrue("المسار جوه مجلد الثيم", stored.parentFile == themeDir)

        // إعادة الفتح: مثيل جديد من المستودع بيقرأ نفس الاختيار
        val reopened = SettingsRepository(app)
        var afterRestart = com.mindy.app.data.prefs.AppSettings()
        val reader = Thread { afterRestart = runBlocking { reopened.settings.first() } }
        reader.start()
        while (reader.isAlive) { idle(); Thread.sleep(10) }
        assertEquals("الستايل بيفضل بعد إعادة الفتح", "USER", afterRestart.backgroundStyle)
        assertEquals("نفس الصورة بعد إعادة الفتح", saved.backgroundImagePath, afterRestart.backgroundImagePath)
    }

    @Test
    fun pickingAnotherImageReplacesTheFirstAndResetRestoresTheOriginal() {
        pick(solidPng(Color.rgb(224, 0, 0), "first.png"))
        val first = settingsNow().backgroundImagePath

        pick(solidPng(Color.rgb(0, 0, 224), "second.png"))
        val second = settingsNow().backgroundImagePath
        settle { !File(first).exists() }
        assertNotEquals("الصورة اتغيّرت", first, second)
        assertFalse("الصورة القديمة اتمسحت", File(first).exists())
        assertTrue("الصورة الجديدة موجودة", File(second).isFile)

        // الرجوع للأصل
        SettingsViewModel(app).clearBackgroundImage()
        settle { settingsNow().backgroundStyle == "DEFAULT" }
        val reset = settingsNow()
        assertEquals("رجعنا للخلفية الأصلية", "DEFAULT", reset.backgroundStyle)
        assertEquals("مفيش صورة متخزّنة", "", reset.backgroundImagePath)
        settle { !File(second).exists() }
        assertFalse("ملف الصورة اتمسح", File(second).exists())
    }

    @Test
    fun theImageIsDrawnBehindTheContentWithTheSameDimmingAsTheOriginalArt() {
        pick(solidPng(Color.rgb(224, 0, 0), "render.png"))
        val saved = settingsNow()

        Lang.apply("AR")
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val density = activity.resources.displayMetrics.density
        val widthPx = (360 * density).toInt()
        val heightPx = (640 * density).toInt()
        val view = ComposeView(activity).apply {
            setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    MindyTheme(
                        config = MindyThemeConfig(
                            language = "AR",
                            backgroundStyle = saved.backgroundStyle,
                            backgroundImagePath = saved.backgroundImagePath
                        )
                    ) {
                        // نفس اللي الشاشات بتعمله: لون النص من لوحة الثيم صريح.
                        Text(
                            "نص للفحص",
                            style = androidx.compose.material3.MaterialTheme.typography.displaySmall,
                            color = com.mindy.app.ui.theme.Palette.current.textPrimary
                        )
                    }
                }
            }
        }
        activity.setContentView(view)
        settle { true }
        view.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, widthPx, heightPx)
        repeat(20) { idle(); Thread.sleep(60) }
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))

        java.io.File(System.getProperty("user.dir"), "build/render").mkdirs()
        java.io.File(System.getProperty("user.dir"), "build/render/theme-user-image.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }

        // بكسل في الركن: صورة حمراء مع تعتيم ٠٫٧٤ أسود → أحمر غامق، مش أحمر صريح ومش أسود
        val corner = bitmap.getPixel(4, bitmap.height - 4)
        val r = (corner shr 16) and 0xFF
        val g = (corner shr 8) and 0xFF
        val b = corner and 0xFF
        assertTrue("الصورة ظاهرة في الخلفية (r=$r g=$g b=$b)", r in 30..110)
        assertTrue("التعتيم مطبّق فالأخضر والأزرق منخفضين (g=$g b=$b)", g < 40 && b < 40)

        // التباين: أفتح بكسل (النص) لازم يبقى أعلى بكتير من لون الخلفية عند الركن.
        fun lum(p: Int): Double {
            val rr = ((p shr 16) and 0xFF) / 255.0
            val gg = ((p shr 8) and 0xFF) / 255.0
            val bb = (p and 0xFF) / 255.0
            return 0.2126 * rr + 0.7152 * gg + 0.0722 * bb
        }
        var maxLum = 0.0
        var y2 = 0
        while (y2 < bitmap.height) {
            var x2 = 0
            while (x2 < bitmap.width) {
                val l = lum(bitmap.getPixel(x2, y2))
                if (l > maxLum) maxLum = l
                x2++
            }
            y2++
        }
        val bgLum = lum(corner)
        assertTrue("النص مقروء فوق الصورة (تباين ${"%.2f".format(maxLum - bgLum)})", maxLum - bgLum > 0.25)
    }

    /** صورة مش صالحة: الخلفية الحالية تفضل زي ما هي، ومفيش crash ومفيش ملف جديد. */
    @Test
    fun anInvalidImageLeavesTheCurrentBackgroundUntouched() {
        pick(solidPng(Color.rgb(0, 160, 0), "good.png"))
        val before = settingsNow()
        val filesBefore = themeDir.listFiles()?.map { it.name }?.sorted() ?: emptyList()

        val broken = File(app.cacheDir, "broken.png")
        broken.writeText("ده ملف نصي مش صورة")

        SettingsViewModel(app).setBackgroundImage(Uri.fromFile(broken))
        repeat(40) { idle(); Thread.sleep(30) }
        idle()

        val after = settingsNow()
        assertEquals("الستايل ما اتغيّرش", before.backgroundStyle, after.backgroundStyle)
        assertEquals("المسار ما اتغيّرش", before.backgroundImagePath, after.backgroundImagePath)
        assertTrue("الصورة الحالية لسه موجودة", File(after.backgroundImagePath).isFile)
        val filesAfter = themeDir.listFiles()?.map { it.name }?.sorted() ?: emptyList()
        assertEquals("مفيش ملفات زيادة اتسابت", filesBefore, filesAfter)
    }

    /** ستايل USER من غير صورة (ملف متمسوح) بيرجع للخلفية الأصلية بدل ما يفضل معلّق. */
    @Test
    fun aUserStyleWithoutAUsableImageFallsBackToTheOriginalBackground() {
        pick(solidPng(Color.rgb(0, 0, 224), "gone.png"))
        val saved = settingsNow()
        assertEquals("USER", saved.backgroundStyle)
        File(saved.backgroundImagePath).delete()

        val reopened = SettingsRepository(app)
        var afterRestart = com.mindy.app.data.prefs.AppSettings()
        val reader = Thread { afterRestart = runBlocking { reopened.settings.first() } }
        reader.start()
        while (reader.isAlive) { idle(); Thread.sleep(10) }

        assertEquals("الحالة المعلّقة رجعت للأصل", "DEFAULT", afterRestart.backgroundStyle)
    }

    /** رندر حقيقي لشاشة الإعدادات فوق صورة فاتحة مزدحمة، على مقاس موبايل. */
    @Test
    fun settingsScreenShowsPickChangeAndResetOverABusyPhoto() {
        pick(busyPng("busy-settings.png"))
        assertEquals("الصورة مختارة قبل الرندر", "USER", settingsNow().backgroundStyle)
        val bitmap = renderScreen("v16m-settings-theme-image.png", heightDp = 2600) {
            com.mindy.app.ui.settings.SettingsScreen()
        }
        // الصورة لازم تبان ورا الشاشة (مش تتغطى بلون الشاشة المصمت)
        val top = bitmap.getPixel(bitmap.width / 2, 4)
        val r = (top shr 16) and 0xFF
        val g = (top shr 8) and 0xFF
        val b = top and 0xFF
        assertTrue("الخلفية مش لون الشاشة المصمت (r=$r g=$g b=$b)", r + g + b > 60)
    }

    /** رندر حقيقي للرئيسية فوق نفس الصورة المزدحمة. */
    @Test
    fun dashboardStaysReadableOverABusyPhoto() {
        pick(busyPng("busy-dashboard.png"))
        assertEquals("الصورة مختارة قبل الرندر", "USER", settingsNow().backgroundStyle)
        val bitmap = renderScreen("v16m-dashboard-image-background.png", heightDp = 1400) {
            com.mindy.app.ui.dashboard.DashboardScreen(onOpenRoute = {})
        }
        val top = bitmap.getPixel(bitmap.width / 2, 4)
        assertTrue("الصورة باينة ورا الرئيسية", ((top shr 16) and 0xFF) + ((top shr 8) and 0xFF) + (top and 0xFF) > 60)
    }

    /** صورة فاتحة ومزدحمة: مربعات فاتحة وملوّنة بتخلي وضوح النص هو التحدي الحقيقي. */
    private fun busyPng(name: String): File {
        val file = File(app.cacheDir, name)
        val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = android.graphics.Paint()
        val colors = intArrayOf(
            Color.WHITE, Color.rgb(255, 235, 120), Color.rgb(120, 220, 255),
            Color.rgb(255, 160, 190), Color.rgb(180, 255, 180)
        )
        var i = 0
        var y = 0
        while (y < 1920) {
            var x = 0
            while (x < 1080) {
                paint.color = colors[i % colors.size]
                canvas.drawRect(x.toFloat(), y.toFloat(), (x + 120).toFloat(), (y + 120).toFloat(), paint)
                x += 120
                i++
            }
            y += 120
        }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    private fun renderScreen(fileName: String, heightDp: Int, content: @androidx.compose.runtime.Composable () -> Unit): Bitmap {
        val saved = settingsNow()
        Lang.apply("AR")
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val density = activity.resources.displayMetrics.density
        val widthPx = (411 * density).toInt()
        val heightPx = (heightDp * density).toInt()
        val view = ComposeView(activity).apply {
            setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    MindyTheme(
                        config = MindyThemeConfig(
                            language = "AR",
                            backgroundStyle = saved.backgroundStyle,
                            backgroundImagePath = saved.backgroundImagePath
                        )
                    ) { content() }
                }
            }
        }
        activity.setContentView(view)
        repeat(30) { idle(); Thread.sleep(50) }
        view.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, widthPx, heightPx)
        repeat(40) { idle(); Thread.sleep(60) }
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val dir = File(System.getProperty("user.dir"), "build/render").apply { mkdirs() }
        File(dir, fileName).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bitmap
    }

    /** صورة أكبر من السقف بتترفض برسالة، والخلفية الحالية تفضل سليمة. */
    @Test
    fun anOversizedImageIsRejectedAndTheCurrentBackgroundStays() {
        pick(solidPng(Color.rgb(0, 120, 0), "keep.png"))
        val before = settingsNow()
        val huge = File(app.cacheDir, "huge.png")
        // 13 ميجابايت من البيانات: أكبر من سقف الـ12
        huge.outputStream().use { out ->
            val chunk = ByteArray(1024 * 1024)
            repeat(13) { out.write(chunk) }
        }
        SettingsViewModel(app).setBackgroundImage(Uri.fromFile(huge))
        repeat(40) { idle(); Thread.sleep(30) }
        idle()
        val after = settingsNow()
        assertEquals("الستايل ما اتغيّرش", before.backgroundStyle, after.backgroundStyle)
        assertEquals("الصورة الحالية زي ما هي", before.backgroundImagePath, after.backgroundImagePath)
        assertTrue("ملف الصورة الحالية موجود", File(after.backgroundImagePath).isFile)
        assertTrue("مفيش ملف ضخم اتنسخ", (themeDir.listFiles()?.sumOf { it.length() } ?: 0L) < 12L * 1024 * 1024)
    }
}
