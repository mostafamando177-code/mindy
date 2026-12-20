package com.mindy.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.runBlocking
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import com.mindy.app.ui.nav.MindyNavHost
import com.mindy.app.ui.theme.MindyTheme

class MainActivity : ComponentActivity() {

    private val appLock get() = (application as MindyApp).container.appLock

    override fun onStart() {
        super.onStart()
        // الودجت بيقرأ من نفس قاعدة البيانات، فبنحدّثه مع كل رجوع للتطبيق عشان ما يفضلش قديم.
        runCatching { com.mindy.app.widget.MindyWidgetProvider.refresh(this) }
        // الرجوع للمقدمة: نقفل لو الغياب عدّى المدة اللي المستخدم اختارها.
        runCatching { appLock.onForeground() }
        runCatching {
            (application as MindyApp).container.sounds.resume()
            (application as MindyApp).container.sounds.playOpeningIfEnabled()
        }
    }

    override fun onStop() {
        super.onStop()
        // وبعد أي تعديل بيحصل والتطبيق بيروح للخلفية، الودجت بياخد الأرقام الجديدة.
        runCatching { com.mindy.app.widget.MindyWidgetProvider.refresh(this) }
        runCatching { appLock.onBackground() }
        // الأصوات بتقف لما التطبيق يروح للخلفية، زي ما الطلب نص.
        runCatching { (application as MindyApp).container.sounds.stopAll() }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        com.mindy.app.widget.WidgetNav.offer(intent.getStringExtra(com.mindy.app.widget.WidgetNav.EXTRA_ROUTE))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // منع ظهور محتوى التطبيق في شاشة التطبيقات الأخيرة (recents):
        // على أندرويد 13+ بنستخدم الطريقة المخصصة setRecentsScreenshotEnabled(false) اللي
        // بتعطّل لقطة recents بس وبتسيب المستخدم ياخد سكرين شوت عادي.
        // على الأقدم مفيش واجهة مخصصة، فالبديل هو FLAG_SECURE (بيلغي السكرين شوت كله كمان)،
        // وده السلوك اللي اضطرينا له على الإصدارات القديمة لحماية البيانات.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setRecentsScreenshotEnabled(false)
        } else {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }
        if (savedInstanceState == null) runCatching { appLock.startLocked() }
        // لو التطبيق اتفتح من ويدجت، بنفتح القسم اللي المستخدم داس عليه.
        com.mindy.app.widget.WidgetNav.offer(intent.getStringExtra(com.mindy.app.widget.WidgetNav.EXTRA_ROUTE))
        setContent {
            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { }
            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            LaunchedEffect(Unit) {
                (application as MindyApp).container.settings.settings.collect { value ->
                    com.mindy.app.util.Money.defaultCurrency = value.currency.ifBlank { "ج.م" }
                }
            }
            val container = (application as MindyApp).container
            val appSettings by container.settings.settings.collectAsState(initial = com.mindy.app.data.prefs.AppSettings())
            val direction = if (appSettings.language == "EN") LayoutDirection.Ltr else LayoutDirection.Rtl
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                MindyTheme(
                    config = com.mindy.app.ui.theme.MindyThemeConfig(
                        themeStyle = appSettings.themeStyle,
                        accentHex = appSettings.accentHex,
                        transparencyPercent = appSettings.glassTransparency,
                        blurPercent = appSettings.blurStrength,
                        language = appSettings.language,
                        backgroundStyle = appSettings.backgroundStyle,
                        backgroundImagePath = appSettings.backgroundImagePath
                    )
                ) {
                    val locked by container.appLock.locked.collectAsState()
                    if (locked) {
                        // مقفول: الشاشة دي بس، ومفيش أي محتوى من التطبيق بيتبني تحتها.
                        val biometricAvailable = remember { com.mindy.app.ui.lock.BiometricUnlock.isAvailable(this@MainActivity) }
                        var lockMessage by remember { mutableStateOf<String?>(null) }
                        com.mindy.app.ui.lock.LockScreen(
                            biometricAvailable = biometricAvailable,
                            onUnlock = { pin ->
                                var ok = false
                                // التحقق بيتعمل على الرمز المجزّأ؛ العملية قصيرة وبتتنفذ مرة واحدة عند الضغط.
                                runBlocking { ok = container.appLock.unlock(pin) }
                                if (ok) lockMessage = null
                                ok
                            },
                            onBiometric = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                    com.mindy.app.ui.lock.BiometricUnlock.authenticate(
                                        activity = this@MainActivity,
                                        title = "فتح MINDY",
                                        cancelLabel = "إلغاء",
                                        onSuccess = {
                                            runBlocking { container.appLock.unlockWithBiometric() }
                                        },
                                        onFailure = { lockMessage = it }
                                    )
                                } else {
                                    lockMessage = "البصمة مش متاحة على الجهاز ده."
                                }
                            },
                            message = lockMessage
                        )
                    } else {
                        var showSplash by rememberSaveable { mutableStateOf(true) }
                        LaunchedEffect(Unit) {
                            kotlinx.coroutines.delay(900)
                            showSplash = false
                        }
                        Box(modifier = Modifier.fillMaxSize()) {
                            MindyNavHost()
                            if (showSplash) com.mindy.app.ui.SplashScreen()
                        }
                    }
                }
            }
        }
    }
}
